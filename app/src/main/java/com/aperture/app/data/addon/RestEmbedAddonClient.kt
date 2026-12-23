package com.aperture.app.data.addon

import com.aperture.app.data.logging.AppLogger
import com.aperture.app.data.repository.EpisodeMetadataMatcher
import com.aperture.app.domain.model.MediaCategory
import com.aperture.app.domain.model.MediaItem
import com.aperture.app.domain.model.ProviderResolutionResult
import com.aperture.app.domain.model.SkipSegmentParser
import com.aperture.app.domain.model.StreamSource
import com.aperture.app.domain.model.SubtitleTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class AddonSeriesDetail(
    val animeId: String,
    val title: String,
    val description: String,
    val posterUrl: String,
    val backdropUrl: String,
    val totalEpisodes: Int,
    val isAdult: Boolean,
    val malId: Int? = null,
    val anilistId: Int? = null,
    val addonId: String,
    val addonName: String,
    val availableLanguages: List<String> = emptyList(),
    val availableQualities: List<String> = emptyList(),
)

/**
 * Generic REST client for declarative JSON addons (Aperture, Nuvio/CloudStream/Zangetsu HTTPS bridges).
 *
 * Uses Aperture's singleton OkHttpClient so every request automatically inherits
 * TrackerBlockInterceptor and DNT / Sec-GPC headers.
 */
@Singleton
class RestEmbedAddonClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val appLogger: AppLogger,
) {
    suspend fun searchTitles(
        manifest: AddonManifest,
        query: String,
        limit: Int = 20,
        allowNsfwContent: Boolean,
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        val template = manifest.endpoints.searchPath
        if (template.isBlank() || query.isBlank()) return@withContext emptyList()
        fetchFeedList(
            manifest = manifest,
            pathTemplate = template,
            params = mapOf(
                "query" to query.trim(),
                "q" to query.trim(),
                "limit" to limit.coerceIn(1, 50).toString(),
            ),
            allowNsfwContent = allowNsfwContent,
        )
    }

    suspend fun fetchFeedList(
        manifest: AddonManifest,
        pathTemplate: String,
        params: Map<String, String> = emptyMap(),
        allowNsfwContent: Boolean,
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        if (pathTemplate.isBlank()) return@withContext emptyList()
        val rawUrl = buildFullUrl(
            baseUrl = manifest.baseUrl,
            pathTemplate = pathTemplate,
            params = params,
        )
        val safeUrl = AddonValidator.applySafetyParam(rawUrl, manifest.safetyParam, allowNsfwContent)
        if (AddonValidator.validateAddonEndpointUrl(safeUrl) == null) return@withContext emptyList()

        val body = executeGet(safeUrl) ?: return@withContext emptyList()
        parseSearchResults(body, manifest, allowNsfwContent, json)
    }

    suspend fun getSeriesDetail(
        manifest: AddonManifest,
        animeId: String,
        allowNsfwContent: Boolean,
    ): AddonSeriesDetail? = withContext(Dispatchers.IO) {
        val template = manifest.endpoints.detailPath
        if (template.isBlank() || animeId.isBlank()) return@withContext null

        val rawUrl = buildFullUrl(
            baseUrl = manifest.baseUrl,
            pathTemplate = template,
            params = mapOf("id" to animeId.trim(), "anime" to animeId.trim()),
        )
        val safeUrl = AddonValidator.applySafetyParam(rawUrl, manifest.safetyParam, allowNsfwContent)
        if (AddonValidator.validateAddonEndpointUrl(safeUrl) == null) return@withContext null

        val body = executeGet(safeUrl) ?: return@withContext null
        val detail = parseSeriesDetail(body, fallbackId = animeId.trim(), manifest = manifest, json = json)
            ?: return@withContext null
        if (!allowNsfwContent && detail.isAdult) null else detail
    }

    suspend fun lookupByMalId(
        manifest: AddonManifest,
        malId: Int,
        allowNsfwContent: Boolean,
    ): AddonSeriesDetail? = withContext(Dispatchers.IO) {
        val template = manifest.endpoints.lookupPath
        if (template.isBlank() || malId <= 0) return@withContext null

        val rawUrl = buildFullUrl(
            baseUrl = manifest.baseUrl,
            pathTemplate = template,
            params = mapOf("mal" to malId.toString()),
        )
        val safeUrl = AddonValidator.applySafetyParam(rawUrl, manifest.safetyParam, allowNsfwContent)
        if (AddonValidator.validateAddonEndpointUrl(safeUrl) == null) return@withContext null

        val body = executeGet(safeUrl) ?: return@withContext null
        val firstMatch = parseSeriesDetail(body, fallbackId = "", manifest = manifest, json = json)
            ?: return@withContext null
        if (!allowNsfwContent && firstMatch.isAdult) null else firstMatch
    }

    /**
     * Resolves a playable addon series entry for an AniList metadata record.
     * Tries direct AniList ID first, then MAL lookup, then scored search across title & romajiTitle.
     */
    suspend fun resolvePlayableSeries(
        manifest: AddonManifest,
        anilistId: Int?,
        malId: Int?,
        title: String,
        allowNsfwContent: Boolean,
        romajiTitle: String? = null,
        seasonYear: Int? = null,
    ): AddonSeriesDetail? = withContext(Dispatchers.IO) {
        if (anilistId != null && anilistId > 0) {
            getSeriesDetail(manifest, anilistId.toString(), allowNsfwContent)?.let { return@withContext it }
        }
        if (malId != null && malId > 0) {
            lookupByMalId(manifest, malId, allowNsfwContent)?.let { return@withContext it }
        }
        val searchQueries = listOfNotNull(
            title.trim().takeIf { it.isNotEmpty() },
            romajiTitle?.trim()?.takeIf { it.isNotEmpty() && !it.equals(title.trim(), ignoreCase = true) },
        )
        var bestMatch: MediaItem? = null
        var bestScore = -1.0
        for (q in searchQueries) {
            val candidates = searchTitles(manifest, q, limit = 8, allowNsfwContent = allowNsfwContent)
            for (cand in candidates) {
                val candYear = cand.releaseYear.trim().toIntOrNull()
                val score = EpisodeMetadataMatcher.scoreCandidate(
                    query = q,
                    candidateTitles = listOf(cand.title),
                    targetYear = seasonYear,
                    candidateYear = candYear,
                )
                if (score > bestScore) {
                    bestScore = score
                    bestMatch = cand
                }
            }
            if (bestScore >= 0.90) break
        }
        val chosen = bestMatch?.takeIf { bestScore >= EpisodeMetadataMatcher.MIN_MATCH_SCORE }
            ?: return@withContext null

        getSeriesDetail(manifest, chosen.id, allowNsfwContent)
            ?: AddonSeriesDetail(
                animeId = chosen.id,
                title = chosen.title,
                description = chosen.description,
                posterUrl = chosen.posterUrl,
                backdropUrl = chosen.backdropUrl,
                totalEpisodes = 1,
                isAdult = false,
                malId = malId,
                anilistId = anilistId,
                addonId = manifest.id,
                addonName = manifest.name,
            )
    }

    /**
     * Resolves playable streams from REST bridge addons (such as Nuvio, CloudStream, Zangetsu,
     * or Aperture HTTPS manifests) that declare `endpoints.streamPath`.
     */
    suspend fun fetchBridgeStreams(
        manifest: AddonManifest,
        subjectId: String,
        season: Int,
        episode: Int,
        title: String,
    ): ProviderResolutionResult? = withContext(Dispatchers.IO) {
        val template = manifest.endpoints.streamPath
        if (template.isBlank()) return@withContext null
        val displayProviderName = "${manifest.resolvedEcosystem.displayName} • ${manifest.name}"
        val rawUrl = buildFullUrl(
            baseUrl = manifest.baseUrl,
            pathTemplate = template,
            params = mapOf(
                "id" to subjectId.trim(),
                "subjectId" to subjectId.trim(),
                "anime" to subjectId.trim(),
                "season" to season.coerceAtLeast(0).toString(),
                "episode" to episode.coerceAtLeast(0).toString(),
                "title" to title.trim(),
            ),
        )
        val safeUrl = AddonValidator.validateAddonEndpointUrl(rawUrl)
            ?: return@withContext ProviderResolutionResult(
                providerId = manifest.id,
                providerName = displayProviderName,
                streams = emptyList(),
                subtitles = emptyList(),
                error = "Invalid stream endpoint on ${manifest.name}",
            )

        val body = executeGet(safeUrl)
            ?: return@withContext ProviderResolutionResult(
                providerId = manifest.id,
                providerName = displayProviderName,
                streams = emptyList(),
                subtitles = emptyList(),
                error = "No response from ${manifest.name}",
            )

        val parsed = parseBridgeStreams(body, manifest, displayProviderName, json)
        if (parsed.streams.isEmpty() && parsed.error == null) {
            parsed.copy(error = "No playable streams returned by ${manifest.name}")
        } else {
            parsed
        }
    }

    private fun executeGet(url: String): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .get()
            .build()
        okHttpClient.newCall(req).execute().use { resp ->
            val apiVer = resp.header("X-AniPM-API-Version")
            if (!resp.isSuccessful) {
                appLogger.w(TAG, "Addon request HTTP ${resp.code}${apiVer?.let { " (v$it)" }.orEmpty()}")
                return@use null
            }
            resp.body?.string()
        }
    }.onFailure { err ->
        appLogger.w(TAG, "Addon request failed: ${err.javaClass.simpleName}")
    }.getOrNull()

    private fun buildFullUrl(baseUrl: String, pathTemplate: String, params: Map<String, String>): String {
        val resolvedPath = AddonValidator.resolveTemplate(pathTemplate, params)
        return if (resolvedPath.startsWith("https://", ignoreCase = true) ||
            resolvedPath.startsWith("http://", ignoreCase = true)
        ) {
            resolvedPath
        } else {
            val cleanPath = if (resolvedPath.startsWith("/")) resolvedPath else "/$resolvedPath"
            baseUrl.trimEnd('/') + cleanPath
        }
    }

    companion object {
        private const val TAG = "RestEmbedAddonClient"

        fun parseSearchResults(
            rawJson: String,
            manifest: AddonManifest,
            allowNsfwContent: Boolean,
            json: Json,
        ): List<MediaItem> {
            val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: return emptyList()
            val array = findResultArray(root) ?: return emptyList()

            val items = mutableListOf<MediaItem>()
            for (el in array) {
                val obj = el as? JsonObject ?: continue
                val isAdult = obj.boolAny("adult", "isAdult", "nsfw") ?: false
                if (!allowNsfwContent && isAdult) continue

                val id = obj.stringAny("id", "animeId", "anilistId", "malId", "slug").orEmpty().trim()
                val title = obj.extractTitle().trim()
                if (id.isEmpty() || title.isEmpty()) continue

                val poster = obj.stringAny("poster", "cover", "coverImage", "image", "thumbnail")
                    .orEmpty()
                    .normalizeImageUrl()
                val backdrop = obj.stringAny("banner", "bannerImage", "backdrop", "stills")
                    .orEmpty()
                    .normalizeImageUrl()
                    .ifBlank { poster }

                items.add(
                    MediaItem(
                        id = id,
                        detailPath = "${manifest.id}:$id",
                        title = title,
                        posterUrl = poster,
                        backdropUrl = backdrop,
                        releaseYear = obj.stringAny("year", "releaseYear", "seasonYear").orEmpty().take(4),
                        rating = obj.stringAny("rating", "score", "averageScore").orEmpty(),
                        category = MediaCategory.ANIME,
                        description = obj.stringAny("description", "synopsis", "overview").orEmpty(),
                        cornerBadge = manifest.name.substringBefore(' '),
                        hasResource = true,
                        contentRating = if (isAdult) "18+" else "",
                    ),
                )
            }
            return items.distinctBy { it.id }
        }

        fun parseSeriesDetail(
            rawJson: String,
            fallbackId: String,
            manifest: AddonManifest,
            json: Json,
        ): AddonSeriesDetail? {
            val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: return null
            val obj = when (root) {
                is JsonArray -> root.firstOrNull() as? JsonObject
                is JsonObject -> {
                    (root["data"] as? JsonObject)
                        ?: (root["series"] as? JsonObject)
                        ?: (root["item"] as? JsonObject)
                        ?: (findResultArray(root)?.firstOrNull() as? JsonObject)
                        ?: root
                }
                else -> null
            } ?: return null

            val isAdult = obj.boolAny("adult", "isAdult", "nsfw") ?: false
            val id = obj.stringAny("id", "animeId", "anilistId", "malId")
                .orEmpty()
                .ifBlank { fallbackId }
                .trim()
            if (id.isEmpty()) return null

            val epCount = obj.intAny("episodeCount", "totalEpisodes", "episodesCount")
                ?: (obj["episodes"] as? JsonArray)?.size
                ?: obj.intAny("episodes")
                ?: 1

            val poster = obj.stringAny("poster", "cover", "coverImage", "image").orEmpty().normalizeImageUrl()
            val backdrop = obj.stringAny("banner", "bannerImage", "backdrop").orEmpty().normalizeImageUrl().ifBlank { poster }

            val availableLanguages = obj.stringListAny("languages", "audio", "audioLanguages", "tracks")
                .map { it.lowercase() }
                .filter { it == "sub" || it == "dub" || it == "raw" }
                .distinct()
            val availableQualities = obj.stringListAny("qualities", "resolutions")
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .distinct()

            return AddonSeriesDetail(
                animeId = id,
                title = obj.extractTitle().ifBlank { "Anime #$id" },
                description = obj.stringAny("description", "synopsis", "overview").orEmpty(),
                posterUrl = poster,
                backdropUrl = backdrop,
                totalEpisodes = epCount.coerceAtLeast(1),
                isAdult = isAdult,
                malId = obj.intAny("mal", "malId", "mal_id"),
                anilistId = obj.intAny("anilist", "anilistId", "anilist_id"),
                addonId = manifest.id,
                addonName = manifest.name,
                availableLanguages = availableLanguages,
                availableQualities = availableQualities,
            )
        }

        private fun findResultArray(root: JsonElement): JsonArray? = when (root) {
            is JsonArray -> root
            is JsonObject -> {
                (root["items"] as? JsonArray)
                    ?: (root["results"] as? JsonArray)
                    ?: (root["titles"] as? JsonArray)
                    ?: (root["data"] as? JsonArray)
                    ?: (root["data"] as? JsonObject)?.let(::findResultArray)
            }
            else -> null
        }

        private fun JsonObject.extractTitle(): String {
            stringAny("title", "name", "displayTitle")?.takeIf { it.isNotBlank() }?.let { return it }
            val titleObj = this["title"] as? JsonObject
            if (titleObj != null) {
                titleObj.stringAny("english", "romaji", "native", "userPreferred")
                    ?.takeIf { it.isNotBlank() }
                    ?.let { return it }
            }
            return ""
        }

        private fun JsonObject.stringAny(vararg keys: String): String? {
            for (k in keys) {
                val el = this[k] ?: continue
                when (el) {
                    is JsonPrimitive -> el.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }?.let { return it }
                    is JsonObject -> el.stringAny("large", "extraLarge", "medium", "url")?.let { return it }
                    else -> Unit
                }
            }
            return null
        }

        private fun JsonObject.intAny(vararg keys: String): Int? {
            for (k in keys) {
                val prim = this[k] as? JsonPrimitive ?: continue
                prim.intOrNull?.let { return it }
                prim.contentOrNull?.toIntOrNull()?.let { return it }
            }
            return null
        }

        private fun JsonObject.boolAny(vararg keys: String): Boolean? {
            for (k in keys) {
                val prim = this[k] as? JsonPrimitive ?: continue
                prim.booleanOrNull?.let { return it }
            }
            return null
        }

        private fun JsonObject.stringListAny(vararg keys: String): List<String> {
            for (k in keys) {
                val arr = this[k] as? JsonArray ?: continue
                val values = arr.mapNotNull { el ->
                    when (el) {
                        is JsonPrimitive -> el.contentOrNull?.trim()?.takeIf(String::isNotEmpty)
                        is JsonObject -> el.stringAny("code", "label", "quality", "name")
                        else -> null
                    }
                }
                if (values.isNotEmpty()) return values
            }
            return emptyList()
        }

        private fun String.normalizeImageUrl(): String = when {
            startsWith("//") -> "https:$this"
            startsWith("https://", ignoreCase = true) || startsWith("http://", ignoreCase = true) -> this
            else -> ""
        }

        fun parseBridgeStreams(
            rawJson: String,
            manifest: AddonManifest,
            providerLabel: String,
            json: Json,
        ): ProviderResolutionResult {
            val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull()
                ?: return ProviderResolutionResult(
                    providerId = manifest.id,
                    providerName = providerLabel,
                    streams = emptyList(),
                    subtitles = emptyList(),
                    error = "Invalid JSON returned by ${manifest.name}",
                )

            val rootObj = root as? JsonObject
            val rootSkipSegments = SkipSegmentParser.parseFromJsonElement(root)
            val rawStreamList: List<JsonObject> = when (root) {
                is JsonArray -> root.mapNotNull { it as? JsonObject }
                is JsonObject -> {
                    val direct = (root["streams"] as? JsonArray)
                        ?: (root["sources"] as? JsonArray)
                        ?: (root["links"] as? JsonArray)
                        ?: (root["data"] as? JsonArray)
                        ?: ((root["data"] as? JsonObject)?.let { dataObj ->
                            (dataObj["streams"] as? JsonArray)
                                ?: (dataObj["sources"] as? JsonArray)
                                ?: (dataObj["links"] as? JsonArray)
                        })
                    direct?.mapNotNull { it as? JsonObject }.orEmpty()
                }
                else -> emptyList()
            }

            val streams = mutableListOf<StreamSource>()
            rawStreamList.forEachIndexed { idx, obj ->
                val rawUrl = obj.stringAny("url", "file", "src", "streamUrl", "link").orEmpty()
                val safeUrl = AddonValidator.validateStreamUrl(rawUrl) ?: return@forEachIndexed
                val rawQuality = obj.stringAny("quality", "label", "name", "title", "resolution").orEmpty()
                val providerTag = obj.stringAny("provider", "server", "source").orEmpty()
                val res = Regex("(\\d{3,4})").find(rawQuality)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    ?: when {
                        rawQuality.contains("4k", ignoreCase = true) || rawQuality.contains("uhd", ignoreCase = true) -> 2160
                        else -> 720
                    }
                val qualityText = buildString {
                    append(rawQuality.ifBlank { if (res >= 2160) "4K" else "${res}p" })
                    if (providerTag.isNotBlank() && !rawQuality.contains(providerTag, ignoreCase = true)) {
                        append(" ($providerTag)")
                    }
                }.take(40)
                val lowerUrl = safeUrl.lowercase(Locale.ROOT)
                val format = obj.stringAny("format", "type")?.uppercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
                    ?: when {
                        lowerUrl.startsWith("magnet:") -> "MAGNET"
                        lowerUrl.contains(".m3u8") -> "HLS"
                        lowerUrl.contains(".mpd") -> "DASH"
                        lowerUrl.contains(".mkv") -> "MKV"
                        else -> "MP4"
                    }

                val headers = mutableMapOf<String, String>()
                (obj["headers"] as? JsonObject)?.forEach { (k, v) ->
                    val valStr = (v as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                    if (k.isNotBlank() && valStr.isNotEmpty() && !k.equals("Host", ignoreCase = true)) {
                        headers[k] = valStr
                    }
                }
                val streamSkipSegments = SkipSegmentParser.merge(
                    SkipSegmentParser.parseFromJsonObject(obj),
                    rootSkipSegments,
                )

                streams.add(
                    StreamSource(
                        id = "${manifest.id}_bridge_$idx",
                        url = safeUrl,
                        qualityLabel = qualityText,
                        resolution = res,
                        format = format,
                        providerId = manifest.id,
                        providerName = providerLabel,
                        headers = headers,
                        skipSegments = streamSkipSegments,
                    ),
                )
            }

            val subArr = (rootObj?.get("subtitles") as? JsonArray)
                ?: (rootObj?.get("captions") as? JsonArray)
                ?: ((rootObj?.get("data") as? JsonObject)?.get("subtitles") as? JsonArray)
            val subtitles = subArr?.mapIndexedNotNull { idx, elem ->
                val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
                val subUrl = AddonValidator.validateAddonEndpointUrl(
                    obj.stringAny("url", "file", "src").orEmpty(),
                ) ?: return@mapIndexedNotNull null
                val lang = obj.stringAny("lang", "language", "code").orEmpty().ifBlank { "en" }
                val label = obj.stringAny("label", "name").orEmpty().ifBlank { lang.uppercase(Locale.ROOT) }
                SubtitleTrack(
                    id = "${manifest.id}_bsub_$idx",
                    languageCode = lang,
                    languageName = label,
                    url = subUrl,
                )
            }.orEmpty()

            val mergedSkipSegments = SkipSegmentParser.merge(
                rootSkipSegments,
                streams.flatMap { it.skipSegments },
            )

            return ProviderResolutionResult(
                providerId = manifest.id,
                providerName = providerLabel,
                streams = streams.distinctBy { it.url }.sortedByDescending { it.resolution },
                subtitles = subtitles.distinctBy { it.url },
                skipSegments = mergedSkipSegments,
            )
        }
    }
}
