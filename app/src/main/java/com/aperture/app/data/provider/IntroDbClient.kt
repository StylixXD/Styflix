package com.aperture.app.data.provider

import com.aperture.app.data.addon.AddonRepository
import com.aperture.app.data.addon.StremioHttpClient
import com.aperture.app.data.logging.AppLogger
import com.aperture.app.data.repository.EpisodeMetadataMatcher
import com.aperture.app.domain.model.MediaCategory
import com.aperture.app.domain.model.SkipSegment
import com.aperture.app.domain.model.SkipSegmentParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fallback skip-segment provider querying the public anonymous IntroDB API
 * (`https://api.introdb.app/segments`) ONLY when user-installed addons did not
 * supply skip timings for the active movie, TV series, or anime episode.
 */
@Singleton
class IntroDbClient @Inject constructor(
    baseOkHttpClient: OkHttpClient,
    private val json: Json,
    private val addonRepository: AddonRepository,
    private val stremioHttpClient: StremioHttpClient,
    private val appLogger: AppLogger,
) {
    private val httpClient: OkHttpClient = baseOkHttpClient.newBuilder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(7, TimeUnit.SECONDS)
        .build()

    private data class CachedImdb(val imdbId: String?, val expiresAtMs: Long)
    private data class CachedSegments(val segments: List<SkipSegment>, val expiresAtMs: Long)

    private val imdbCache = ConcurrentHashMap<String, CachedImdb>()
    private val segmentCache = ConcurrentHashMap<String, CachedSegments>()

    suspend fun fetchFallbackSkipSegments(
        subjectId: String,
        sourceItemId: String,
        detailPath: String,
        title: String,
        categoryValue: Int,
        season: Int,
        episode: Int,
    ): List<SkipSegment> = withContext(Dispatchers.IO) {
        val isSeries = season > 0 && episode > 0
        val imdbId = resolveImdbId(
            subjectId = subjectId,
            sourceItemId = sourceItemId,
            detailPath = detailPath,
            title = title,
            isSeries = isSeries,
            categoryValue = categoryValue,
        ) ?: return@withContext emptyList()

        val cacheKey = if (isSeries) "${imdbId}_s${season}_e$episode" else "${imdbId}_movie"
        val now = System.currentTimeMillis()
        segmentCache[cacheKey]?.takeIf { now < it.expiresAtMs }?.let { cached ->
            return@withContext cached.segments
        }

        val url = if (isSeries) {
            "$INTRODB_BASE_URL/segments?imdb_id=$imdbId&season=$season&episode=$episode"
        } else {
            "$INTRODB_BASE_URL/segments?imdb_id=$imdbId&is_movie=true"
        }

        val rawBody = executeGet(url)
        val parsed = if (!rawBody.isNullOrBlank()) {
            SkipSegmentParser.parseFromJsonString(rawBody, json)
        } else {
            emptyList()
        }

        val ttl = if (parsed.isNotEmpty()) POSITIVE_CACHE_TTL_MS else NEGATIVE_CACHE_TTL_MS
        if (segmentCache.size >= MAX_CACHE_ENTRIES) segmentCache.clear()
        segmentCache[cacheKey] = CachedSegments(parsed, now + ttl)
        if (parsed.isNotEmpty()) {
            appLogger.i(TAG, "IntroDB fallback resolved ${parsed.size} segment(s) for $cacheKey")
        }
        parsed
    }

    private suspend fun resolveImdbId(
        subjectId: String,
        sourceItemId: String,
        detailPath: String,
        title: String,
        isSeries: Boolean,
        categoryValue: Int,
    ): String? {
        extractImdbId(subjectId, sourceItemId, detailPath)?.let { return it }

        val cleanTitle = EpisodeMetadataMatcher.cleanShowTitle(title).ifBlank { title.trim() }
        if (cleanTitle.isBlank()) return null

        val typeKey = if (isSeries) "series" else "movie"
        val cacheKey = "${typeKey}:${cleanTitle.lowercase(Locale.ROOT)}"
        val now = System.currentTimeMillis()
        imdbCache[cacheKey]?.takeIf { now < it.expiresAtMs }?.let { return it.imdbId }

        // 1. Try installed Stremio catalog addons first
        val stremioCatalogs = runCatching {
            addonRepository.getEnabledAddons().filter {
                it.isEnabled && it.manifest.isStremioHttp && it.manifest.stremioCatalogs.isNotEmpty()
            }
        }.getOrDefault(emptyList())

        if (stremioCatalogs.isNotEmpty()) {
            val resolved = runCatching {
                stremioHttpClient.resolveImdbIdByTitle(
                    catalogAddons = stremioCatalogs,
                    title = cleanTitle,
                    isSeries = isSeries,
                    year = null,
                    allowNsfwContent = true,
                )?.second
            }.getOrNull()
            if (!resolved.isNullOrBlank() && IMDB_REGEX.matches(resolved)) {
                cacheImdb(cacheKey, resolved, now)
                return resolved
            }
        }

        // 2. Fall back to Cinemeta public catalog for IMDb ID mapping (movies, series, anime)
        val cinemetaType = if (isSeries || categoryValue == MediaCategory.TV_SERIES.subjectTypeValue || categoryValue == MediaCategory.ANIME.subjectTypeValue) {
            "series"
        } else {
            "movie"
        }
        lookupCinemetaImdbId(cleanTitle, cinemetaType)?.let { found ->
            cacheImdb(cacheKey, found, now)
            return found
        }

        // 3. For TV / Anime, also check TVMaze externals.imdb
        if (isSeries) {
            lookupTvMazeImdbId(cleanTitle)?.let { found ->
                cacheImdb(cacheKey, found, now)
                return found
            }
        }

        cacheImdb(cacheKey, null, now)
        return null
    }

    private fun lookupCinemetaImdbId(title: String, stremioType: String): String? {
        val enc = URLEncoder.encode(title, StandardCharsets.UTF_8.name()).replace("+", "%20")
        val url = "$CINEMETA_BASE_URL/catalog/$stremioType/top/search=$enc.json"
        val body = executeGet(url) ?: return null
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null
        val metas = root["metas"] as? JsonArray ?: return null

        var bestId: String? = null
        var bestScore = -1.0
        for (el in metas) {
            val obj = el as? JsonObject ?: continue
            val id = (obj["id"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            val imdbMatch = IMDB_REGEX.find(id)?.groupValues?.getOrNull(1) ?: continue
            val name = (obj["name"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (name.isBlank()) continue
            val score = EpisodeMetadataMatcher.scoreCandidate(
                query = title,
                candidateTitles = listOf(name),
                targetYear = null,
                candidateYear = null,
            )
            if (score > bestScore) {
                bestScore = score
                bestId = imdbMatch
            }
            if (bestScore >= 0.95) break
        }
        return bestId?.takeIf { bestScore >= EpisodeMetadataMatcher.MIN_MATCH_SCORE }
    }

    private fun lookupTvMazeImdbId(title: String): String? {
        val enc = URLEncoder.encode(title, StandardCharsets.UTF_8.name())
        val body = executeGet("$TVMAZE_SEARCH_URL$enc") ?: return null
        val arr = runCatching { json.parseToJsonElement(body) as? JsonArray }.getOrNull() ?: return null

        var bestId: String? = null
        var bestScore = -1.0
        for (el in arr) {
            val entry = el as? JsonObject ?: continue
            val show = entry["show"] as? JsonObject ?: continue
            val externals = show["externals"] as? JsonObject ?: continue
            val imdb = (externals["imdb"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            val imdbMatch = IMDB_REGEX.find(imdb)?.groupValues?.getOrNull(1) ?: continue
            val name = (show["name"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (name.isBlank()) continue
            val score = EpisodeMetadataMatcher.scoreCandidate(
                query = title,
                candidateTitles = listOf(name),
                targetYear = null,
                candidateYear = null,
            )
            if (score > bestScore) {
                bestScore = score
                bestId = imdbMatch
            }
            if (bestScore >= 0.95) break
        }
        return bestId?.takeIf { bestScore >= EpisodeMetadataMatcher.MIN_MATCH_SCORE }
    }

    private fun cacheImdb(key: String, imdbId: String?, now: Long) {
        if (imdbCache.size >= MAX_CACHE_ENTRIES) imdbCache.clear()
        val ttl = if (imdbId != null) POSITIVE_CACHE_TTL_MS else NEGATIVE_CACHE_TTL_MS
        imdbCache[key] = CachedImdb(imdbId, now + ttl)
    }

    private fun executeGet(url: String): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            resp.body?.string()?.takeIf { it.isNotBlank() }
        }
    }.getOrNull()

    companion object {
        private const val TAG = "IntroDbClient"
        private const val INTRODB_BASE_URL = "https://api.introdb.app"
        private const val CINEMETA_BASE_URL = "https://v3-cinemeta.strem.io"
        private const val TVMAZE_SEARCH_URL = "https://api.tvmaze.com/search/shows?q="
        private const val POSITIVE_CACHE_TTL_MS = 30 * 60 * 1000L
        private const val NEGATIVE_CACHE_TTL_MS = 10 * 60 * 1000L
        private const val MAX_CACHE_ENTRIES = 128

        private val IMDB_REGEX = Regex("""\b(tt\d{5,10})\b""", RegexOption.IGNORE_CASE)

        internal fun extractImdbId(vararg candidates: String): String? {
            for (raw in candidates) {
                if (raw.isBlank()) continue
                IMDB_REGEX.find(raw)?.groupValues?.getOrNull(1)?.let { return it.lowercase(Locale.ROOT) }
            }
            return null
        }
    }
}
