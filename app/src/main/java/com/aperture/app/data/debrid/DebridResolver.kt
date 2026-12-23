package com.aperture.app.data.debrid

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aperture.app.data.logging.AppLogger
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

private val Context.debridDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aperture_debrid",
)

@Serializable
enum class DebridProviderType(val key: String, val displayName: String) {
    NONE("none", "Disabled"),
    REAL_DEBRID("real_debrid", "Real-Debrid"),
    ALL_DEBRID("all_debrid", "AllDebrid"),
    TORBOX("torbox", "TorBox");

    companion object {
        fun fromKey(raw: String?): DebridProviderType {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull { it.key.equals(clean, ignoreCase = true) } ?: NONE
        }
    }
}

@Serializable
data class DebridConfig(
    val provider: DebridProviderType = DebridProviderType.NONE,
    val apiKey: String = "",
) {
    val isConfigured: Boolean
        get() = provider != DebridProviderType.NONE && apiKey.isNotBlank()
}

/**
 * User-supplied Debrid HTTPS resolver for Real-Debrid, AllDebrid, and TorBox.
 *
 * Strictly disabled by default until the user enters their own API key in Settings.
 * Aperture ships zero API keys and only contacts the official documented REST API
 * of the provider explicitly selected by the user.
 */
@Singleton
class DebridResolver @Inject constructor(
    @ApplicationContext private val context: Context,
    baseOkHttpClient: OkHttpClient,
    private val json: Json,
    private val appLogger: AppLogger,
) {
    private val httpClient: OkHttpClient = baseOkHttpClient.newBuilder()
        .callTimeout(20, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    val config: Flow<DebridConfig> = context.debridDataStore.data.map { prefs ->
        DebridConfig(
            provider = DebridProviderType.fromKey(prefs[KEY_PROVIDER]),
            apiKey = prefs[KEY_API_KEY].orEmpty().trim(),
        )
    }

    suspend fun updateConfig(provider: DebridProviderType, apiKey: String) {
        val cleanKey = apiKey.trim()
        context.debridDataStore.edit { prefs ->
            prefs[KEY_PROVIDER] = provider.key
            prefs[KEY_API_KEY] = cleanKey
        }
    }

    suspend fun resolveMagnetToHttps(
        magnetOrHash: String,
        fileHint: String = "",
    ): Result<String> = withContext(Dispatchers.IO) {
        val cfg = config.first()
        if (!cfg.isConfigured) {
            return@withContext Result.failure(IllegalStateException("Debrid provider is not configured."))
        }
        val magnetUri = toMagnetUri(magnetOrHash)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid magnet URI or info-hash."))

        val result = when (cfg.provider) {
            DebridProviderType.NONE -> Result.failure(IllegalStateException("Debrid provider is disabled."))
            DebridProviderType.REAL_DEBRID -> resolveRealDebrid(cfg.apiKey, magnetUri, fileHint)
            DebridProviderType.ALL_DEBRID -> resolveAllDebrid(cfg.apiKey, magnetUri, fileHint)
            DebridProviderType.TORBOX -> resolveTorBox(cfg.apiKey, magnetUri, fileHint)
        }

        result.onFailure { err ->
            appLogger.w(TAG, "${cfg.provider.displayName} resolution failed: ${err.message ?: "unknown error"}")
        }
        result
    }

    private suspend fun resolveRealDebrid(
        apiKey: String,
        magnetUri: String,
        fileHint: String,
    ): Result<String> {
        val addReq = Request.Builder()
            .url("$RD_BASE_URL/torrents/addMagnet")
            .header("Authorization", "Bearer $apiKey")
            .post(FormBody.Builder().add("magnet", magnetUri).build())
            .build()

        val addObj = executeJsonObject(addReq).getOrElse { return Result.failure(it) }
        val torrentId = addObj.str("id")
        if (torrentId.isBlank()) {
            return Result.failure(IllegalStateException("Real-Debrid did not return a torrent id."))
        }

        val infoObj = fetchRealDebridInfo(apiKey, torrentId).getOrElse { return Result.failure(it) }
        val selectedFileId = pickRealDebridFileId(infoObj["files"] as? JsonArray, fileHint)
        val filesParam = selectedFileId?.toString() ?: "all"

        val selectReq = Request.Builder()
            .url("$RD_BASE_URL/torrents/selectFiles/$torrentId")
            .header("Authorization", "Bearer $apiKey")
            .post(FormBody.Builder().add("files", filesParam).build())
            .build()
        executeNoContent(selectReq).getOrElse { return Result.failure(it) }

        var readyLinks = emptyList<String>()
        var attempt = 0
        while (attempt < MAX_POLL_ATTEMPTS && readyLinks.isEmpty()) {
            val pollObj = fetchRealDebridInfo(apiKey, torrentId).getOrElse { return Result.failure(it) }
            val linksArr = pollObj["links"] as? JsonArray
            readyLinks = linksArr.orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { s -> s.isNotBlank() } }
            if (readyLinks.isEmpty()) {
                attempt++
                if (attempt < MAX_POLL_ATTEMPTS) delay(POLL_DELAY_MS)
            }
        }

        val targetLink = readyLinks.firstOrNull()
            ?: return Result.failure(IllegalStateException("Real-Debrid torrent is not cached/ready yet."))

        val unrestrictReq = Request.Builder()
            .url("$RD_BASE_URL/unrestrict/link")
            .header("Authorization", "Bearer $apiKey")
            .post(FormBody.Builder().add("link", targetLink).build())
            .build()
        val unrestrictObj = executeJsonObject(unrestrictReq).getOrElse { return Result.failure(it) }
        val downloadUrl = unrestrictObj.str("download")
        return validateHttpsUrl(downloadUrl, "Real-Debrid")
    }

    private fun fetchRealDebridInfo(apiKey: String, torrentId: String): Result<JsonObject> {
        val req = Request.Builder()
            .url("$RD_BASE_URL/torrents/info/$torrentId")
            .header("Authorization", "Bearer $apiKey")
            .get()
            .build()
        return executeJsonObject(req)
    }

    private fun pickRealDebridFileId(files: JsonArray?, fileHint: String): Int? {
        if (files == null || files.isEmpty()) return null
        val candidates = files.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val id = (obj["id"] as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null
            val path = obj.str("path")
            val bytes = (obj["bytes"] as? JsonPrimitive)?.longOrNull ?: 0L
            Triple(id, path, bytes)
        }
        if (candidates.isEmpty()) return null
        val videoCandidates = candidates.filter { isVideoFile(it.second) }.ifEmpty { candidates }
        val hinted = if (fileHint.isNotBlank()) {
            videoCandidates.firstOrNull { it.second.contains(fileHint, ignoreCase = true) }
        } else {
            null
        }
        return (hinted ?: videoCandidates.maxByOrNull { it.third })?.first
    }

    private suspend fun resolveAllDebrid(
        apiKey: String,
        magnetUri: String,
        fileHint: String,
    ): Result<String> {
        val encodedMagnet = URLEncoder.encode(magnetUri, StandardCharsets.UTF_8.name())
        val uploadReq = Request.Builder()
            .url("$AD_BASE_URL/magnet/upload?agent=$AD_AGENT&magnets[]=$encodedMagnet")
            .header("Authorization", "Bearer $apiKey")
            .get()
            .build()

        val uploadObj = executeJsonObject(uploadReq).getOrElse { return Result.failure(it) }
        val uploadData = uploadObj["data"] as? JsonObject
            ?: return Result.failure(IllegalStateException(uploadObj.str("status").ifBlank { "AllDebrid upload failed." }))
        val magnetsArr = uploadData["magnets"] as? JsonArray
        val firstMagnet = magnetsArr?.firstOrNull() as? JsonObject
            ?: return Result.failure(IllegalStateException("AllDebrid did not return magnet metadata."))
        val magnetId = (firstMagnet["id"] as? JsonPrimitive)?.longOrNull
            ?: return Result.failure(IllegalStateException("AllDebrid did not return a magnet id."))

        var linksArr: JsonArray? = null
        var attempt = 0
        while (attempt < MAX_POLL_ATTEMPTS && (linksArr == null || linksArr.isEmpty())) {
            val statusReq = Request.Builder()
                .url("$AD_BASE_URL/magnet/status?agent=$AD_AGENT&id=$magnetId")
                .header("Authorization", "Bearer $apiKey")
                .get()
                .build()
            val statusObj = executeJsonObject(statusReq).getOrElse { return Result.failure(it) }
            val statusData = statusObj["data"] as? JsonObject
            val magnetStatus = statusData?.get("magnets") as? JsonObject
            val ready = (magnetStatus?.get("ready") as? JsonPrimitive)?.booleanOrNull == true
            val candidateLinks = magnetStatus?.get("links") as? JsonArray
            if (ready && candidateLinks != null && candidateLinks.isNotEmpty()) {
                linksArr = candidateLinks
            } else {
                attempt++
                if (attempt < MAX_POLL_ATTEMPTS) delay(POLL_DELAY_MS)
            }
        }

        val linkCandidates = linksArr.orEmpty().mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val url = obj.str("link")
            val filename = obj.str("filename")
            val size = (obj["size"] as? JsonPrimitive)?.longOrNull ?: 0L
            if (url.isBlank()) null else Triple(url, filename, size)
        }
        if (linkCandidates.isEmpty()) {
            return Result.failure(IllegalStateException("AllDebrid magnet is not cached/ready yet."))
        }
        val videoCandidates = linkCandidates.filter { isVideoFile(it.second) }.ifEmpty { linkCandidates }
        val chosen = (if (fileHint.isNotBlank()) {
            videoCandidates.firstOrNull { it.second.contains(fileHint, ignoreCase = true) }
        } else {
            null
        } ?: videoCandidates.maxByOrNull { it.third })?.first
            ?: return Result.failure(IllegalStateException("AllDebrid returned no playable file links."))

        val encodedLink = URLEncoder.encode(chosen, StandardCharsets.UTF_8.name())
        val unlockReq = Request.Builder()
            .url("$AD_BASE_URL/link/unlock?agent=$AD_AGENT&link=$encodedLink")
            .header("Authorization", "Bearer $apiKey")
            .get()
            .build()
        val unlockObj = executeJsonObject(unlockReq).getOrElse { return Result.failure(it) }
        val unlockData = unlockObj["data"] as? JsonObject
            ?: return Result.failure(IllegalStateException("AllDebrid link unlock returned no data."))
        return validateHttpsUrl(unlockData.str("link"), "AllDebrid")
    }

    private suspend fun resolveTorBox(
        apiKey: String,
        magnetUri: String,
        fileHint: String,
    ): Result<String> {
        val createBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("magnet", magnetUri)
            .build()
        val createReq = Request.Builder()
            .url("$TORBOX_BASE_URL/torrents/createtorrent")
            .header("Authorization", "Bearer $apiKey")
            .post(createBody)
            .build()

        val createObj = executeJsonObject(createReq).getOrElse { return Result.failure(it) }
        val createData = createObj["data"] as? JsonObject
            ?: return Result.failure(IllegalStateException("TorBox create torrent returned no data."))
        val torrentId = (createData["torrent_id"] as? JsonPrimitive)?.longOrNull
            ?: return Result.failure(IllegalStateException("TorBox did not return a torrent_id."))

        var filesArr: JsonArray? = null
        var attempt = 0
        while (attempt < MAX_POLL_ATTEMPTS && (filesArr == null || filesArr.isEmpty())) {
            val listReq = Request.Builder()
                .url("$TORBOX_BASE_URL/torrents/mylist?id=$torrentId")
                .header("Authorization", "Bearer $apiKey")
                .get()
                .build()
            val listObj = executeJsonObject(listReq).getOrElse { return Result.failure(it) }
            val listData = when (val elem = listObj["data"]) {
                is JsonObject -> elem
                is JsonArray -> elem.firstOrNull() as? JsonObject
                else -> null
            }
            val candidateFiles = listData?.get("files") as? JsonArray
            val downloadPresent = (listData?.get("download_present") as? JsonPrimitive)?.booleanOrNull == true
            if (candidateFiles != null && candidateFiles.isNotEmpty() && (downloadPresent || attempt == MAX_POLL_ATTEMPTS - 1)) {
                filesArr = candidateFiles
            } else {
                attempt++
                if (attempt < MAX_POLL_ATTEMPTS) delay(POLL_DELAY_MS)
            }
        }

        val fileCandidates = filesArr.orEmpty().mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val id = (obj["id"] as? JsonPrimitive)?.longOrNull ?: return@mapNotNull null
            val name = obj.str("name").ifBlank { obj.str("short_name") }
            val size = (obj["size"] as? JsonPrimitive)?.longOrNull ?: 0L
            Triple(id, name, size)
        }
        if (fileCandidates.isEmpty()) {
            return Result.failure(IllegalStateException("TorBox torrent is not cached/ready yet."))
        }
        val videoCandidates = fileCandidates.filter { isVideoFile(it.second) }.ifEmpty { fileCandidates }
        val chosenFileId = (if (fileHint.isNotBlank()) {
            videoCandidates.firstOrNull { it.second.contains(fileHint, ignoreCase = true) }
        } else {
            null
        } ?: videoCandidates.maxByOrNull { it.third })?.first ?: 0L

        val encodedToken = URLEncoder.encode(apiKey, StandardCharsets.UTF_8.name())
        val dlReq = Request.Builder()
            .url("$TORBOX_BASE_URL/torrents/requestdl?token=$encodedToken&torrent_id=$torrentId&file_id=$chosenFileId")
            .header("Authorization", "Bearer $apiKey")
            .get()
            .build()
        val dlObj = executeJsonObject(dlReq).getOrElse { return Result.failure(it) }
        val downloadUrl = dlObj.str("data")
        return validateHttpsUrl(downloadUrl, "TorBox")
    }

    private fun executeJsonObject(request: Request): Result<JsonObject> = runCatching {
        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                return@runCatching Result.failure(
                    IllegalStateException("Debrid API HTTP ${response.code}"),
                )
            }
            val parsed = json.parseToJsonElement(body) as? JsonObject
                ?: return@runCatching Result.failure(IllegalStateException("Debrid API returned non-object JSON."))
            Result.success(parsed)
        }
    }.getOrElse { Result.failure(it) }

    private fun executeNoContent(request: Request): Result<Unit> = runCatching {
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                return@runCatching Result.failure(
                    IllegalStateException("Debrid API HTTP ${response.code}"),
                )
            }
            Result.success(Unit)
        }
    }.getOrElse { Result.failure(it) }

    private fun validateHttpsUrl(rawUrl: String, providerName: String): Result<String> {
        val clean = rawUrl.trim()
        val parsed = clean.toHttpUrlOrNull()
        if (parsed == null || (parsed.scheme != "https" && parsed.scheme != "http")) {
            return Result.failure(IllegalStateException("$providerName returned an invalid download URL."))
        }
        return Result.success(parsed.toString())
    }

    private fun isVideoFile(name: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        return VIDEO_EXTENSIONS.any { lower.endsWith(it) }
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

    companion object {
        private const val TAG = "DebridResolver"
        private const val RD_BASE_URL = "https://api.real-debrid.com/rest/1.0"
        private const val AD_BASE_URL = "https://api.alldebrid.com/v4"
        private const val AD_AGENT = "aperture"
        private const val TORBOX_BASE_URL = "https://api.torbox.app/v1/api"
        private const val MAX_POLL_ATTEMPTS = 3
        private const val POLL_DELAY_MS = 1_000L

        private val KEY_PROVIDER = stringPreferencesKey("provider")
        private val KEY_API_KEY = stringPreferencesKey("api_key")

        private val HEX_INFO_HASH_REGEX = Regex("^[a-fA-F0-9]{40}$")
        private val BASE32_INFO_HASH_REGEX = Regex("^[A-Za-z2-7]{32}$")
        private val BTIH_REGEX = Regex("xt=urn:btih:([^&\\s]+)", RegexOption.IGNORE_CASE)
        private val VIDEO_EXTENSIONS = listOf(".mkv", ".mp4", ".avi", ".mov", ".webm", ".m4v", ".ts", ".m3u8")

        internal fun extractInfoHash(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null

            val candidate = if (trimmed.startsWith("magnet:", ignoreCase = true)) {
                BTIH_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            } else {
                trimmed
            }

            if (HEX_INFO_HASH_REGEX.matches(candidate)) {
                return candidate.lowercase(Locale.ROOT)
            }
            if (BASE32_INFO_HASH_REGEX.matches(candidate)) {
                return base32ToHex(candidate)
            }
            return null
        }

        internal fun toMagnetUri(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val hash = extractInfoHash(trimmed) ?: return null
            return if (trimmed.startsWith("magnet:?", ignoreCase = true)) {
                trimmed
            } else {
                "magnet:?xt=urn:btih:$hash"
            }
        }

        private fun base32ToHex(base32: String): String? {
            val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
            var buffer = 0
            var bitsLeft = 0
            val out = ArrayList<Byte>(20)
            for (ch in base32.uppercase(Locale.ROOT)) {
                val value = alphabet.indexOf(ch)
                if (value < 0) return null
                buffer = (buffer shl 5) or value
                bitsLeft += 5
                if (bitsLeft >= 8) {
                    bitsLeft -= 8
                    out.add(((buffer shr bitsLeft) and 0xFF).toByte())
                }
            }
            if (out.size != 20) return null
            return buildString(40) {
                for (b in out) {
                    val v = b.toInt() and 0xFF
                    append(HEX_CHARS[v ushr 4])
                    append(HEX_CHARS[v and 0x0F])
                }
            }
        }

        private const val HEX_CHARS = "0123456789abcdef"
    }
}
