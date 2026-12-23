package com.aperture.app.data.addon

import com.aperture.app.data.logging.AppLogger
import com.aperture.app.domain.model.ContentSafetyFilter
import com.aperture.app.domain.model.HomeSection
import com.aperture.app.domain.model.MediaCategory
import com.aperture.app.domain.model.MediaItem
import com.aperture.app.domain.model.SkipSegment
import com.aperture.app.domain.model.SkipSegmentParser
import com.aperture.app.domain.model.StreamSource
import com.aperture.app.domain.model.SubtitleTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class StremioEpisodeItem(
    val videoId: String,
    val title: String,
    val season: Int,
    val episode: Int,
    val thumbnail: String = "",
    val overview: String = "",
    val released: String = "",
    val durationMinutes: Int = 0,
    val rating: String = "",
    val skipSegments: List<SkipSegment> = emptyList(),
)

data class StremioMetaDetail(
    val id: String,
    val type: String,
    val title: String,
    val description: String,
    val posterUrl: String,
    val backdropUrl: String,
    val releaseYear: String,
    val genres: List<String>,
    val rating: String,
    val seasons: Map<Int, List<StremioEpisodeItem>>,
    val skipSegments: List<SkipSegment> = emptyList(),
)

data class StremioStreamsResult(
    val streams: List<StreamSource>,
    val subtitles: List<SubtitleTrack>,
    val hadTorrentOnlyStreams: Boolean = false,
    val skipSegments: List<SkipSegment> = emptyList(),
)

/**
 * Pure HTTPS REST JSON client for Stremio-protocol addons (catalog, meta, stream, subtitles).
 *
 * All requests inherit Aperture's singleton OkHttpClient (`TrackerBlockInterceptor`, DNT/Sec-GPC)
 * and validate public HTTPS URLs without executing any external JavaScript or binary code.
 */
@Singleton
class StremioHttpClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val appLogger: AppLogger,
) {

    suspend fun fetchHomeFeed(
        manifest: AddonManifest,
        allowNsfwContent: Boolean,
    ): Pair<List<MediaItem>, List<HomeSection>> = coroutineScope {
        val catalogs = manifest.stremioCatalogs
            .filter { it.id.isNotBlank() && !it.requiresSearch }
            .distinctBy { "${it.type}:${it.id}" }
            .take(6)
        if (catalogs.isEmpty()) return@coroutineScope emptyList<MediaItem>() to emptyList()

        val fetched = catalogs.map { cat ->
            cat to async {
                fetchCatalog(manifest, cat, searchQuery = null, allowNsfwContent = allowNsfwContent)
            }
        }
        val sections = mutableListOf<HomeSection>()
        fetched.forEach { (cat, deferred) ->
            val items = deferred.await().distinctBy { it.id }
            if (items.isNotEmpty()) {
                val label = cat.name.ifBlank {
                    "${cat.type.replaceFirstChar { it.uppercase() }} (${cat.id})"
                }
                sections.add(HomeSection(title = label, items = items))
            }
        }
        val banners = sections.flatMap { it.items }
            .distinctBy { it.id }
            .filter { it.backdropUrl.isNotBlank() || it.posterUrl.isNotBlank() }
            .take(6)
        banners to sections
    }

    suspend fun fetchCatalog(
        manifest: AddonManifest,
        catalog: StremioCatalogEntry,
        searchQuery: String? = null,
        genre: String? = null,
        skip: Int? = null,
        allowNsfwContent: Boolean,
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        val url = buildCatalogUrl(
            baseUrl = manifest.baseUrl,
            catalog = catalog,
            searchQuery = searchQuery,
            genre = genre,
            skip = skip,
        )
        val safeUrl = AddonValidator.validateAddonEndpointUrl(url) ?: return@withContext emptyList()
        val body = executeGet(safeUrl) ?: return@withContext emptyList()
        parseCatalogMetas(body, allowNsfwContent)
    }

    suspend fun searchCatalogs(
        manifest: AddonManifest,
        query: String,
        allowNsfwContent: Boolean,
    ): List<MediaItem> = coroutineScope {
        val clean = query.trim()
        if (clean.isEmpty()) return@coroutineScope emptyList()
        val searchable = manifest.stremioCatalogs.filter { it.supportsSearch }
        val targets = if (searchable.isNotEmpty()) {
            searchable.take(4)
        } else {
            manifest.stremioCatalogs
                .distinctBy { it.type }
                .take(3)
        }
        if (targets.isEmpty()) return@coroutineScope emptyList()

        targets.map { cat ->
            async {
                fetchCatalog(manifest, cat, searchQuery = clean, allowNsfwContent = allowNsfwContent)
            }
        }.awaitAll()
            .flatten()
            .distinctBy { it.id }
    }

    suspend fun fetchMeta(
        manifest: AddonManifest,
        type: String,
        id: String,
        allowNsfwContent: Boolean,
    ): StremioMetaDetail? = withContext(Dispatchers.IO) {
        val base = manifest.baseUrl.trimEnd('/')
        val encType = encodeSegment(type.ifBlank { "movie" })
        val encId = encodeSegment(id)
        val safeUrl = AddonValidator.validateAddonEndpointUrl("$base/meta/$encType/$encId.json")
            ?: return@withContext null
        val body = executeGet(safeUrl) ?: return@withContext null
        parseMetaDetail(body, fallbackType = type, fallbackId = id, allowNsfwContent = allowNsfwContent)
    }

    suspend fun fetchStreams(
        manifest: AddonManifest,
        type: String,
        videoId: String,
    ): StremioStreamsResult = withContext(Dispatchers.IO) {
        val base = manifest.baseUrl.trimEnd('/')
        val encType = encodeSegment(type.ifBlank { "movie" })
        val encId = encodeSegment(videoId)
        val safeUrl = AddonValidator.validateAddonEndpointUrl("$base/stream/$encType/$encId.json")
            ?: return@withContext StremioStreamsResult(emptyList(), emptyList())
        val body = executeGet(safeUrl)
            ?: return@withContext StremioStreamsResult(emptyList(), emptyList())
        parseStreams(body, manifest)
    }

    suspend fun fetchSubtitles(
        manifest: AddonManifest,
        type: String,
        videoId: String,
    ): List<SubtitleTrack> = withContext(Dispatchers.IO) {
        if (!manifest.supportsStremioSubtitles) return@withContext emptyList()
        val base = manifest.baseUrl.trimEnd('/')
        val encType = encodeSegment(type.ifBlank { "movie" })
        val encId = encodeSegment(videoId)
        val safeUrl = AddonValidator.validateAddonEndpointUrl("$base/subtitles/$encType/$encId.json")
            ?: return@withContext emptyList()
        val body = executeGet(safeUrl) ?: return@withContext emptyList()
        parseSubtitleArray(body, manifest.id)
    }

    suspend fun resolveImdbIdByTitle(
        catalogAddons: List<InstalledAddon>,
        title: String,
        isSeries: Boolean,
        year: String?,
        allowNsfwContent: Boolean,
    ): Pair<String, String>? {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return null
        val preferredType = if (isSeries) "series" else "movie"

        for (addon in catalogAddons) {
            if (!addon.isEnabled || !addon.manifest.isStremioHttp) continue
            val candidateCatalogs = addon.manifest.stremioCatalogs
                .filter { it.supportsSearch || it.type.equals(preferredType, ignoreCase = true) }
                .sortedByDescending { it.type.equals(preferredType, ignoreCase = true) }
                .take(2)
            for (cat in candidateCatalogs) {
                val results = fetchCatalog(
                    manifest = addon.manifest,
                    catalog = cat,
                    searchQuery = cleanTitle,
                    allowNsfwContent = allowNsfwContent,
                )
                val best = results
                    .filter { it.id.startsWith("tt", ignoreCase = true) }
                    .maxByOrNull { cand ->
                        var score = 0
                        if (cand.title.equals(cleanTitle, ignoreCase = true)) score += 100
                        else if (cand.title.contains(cleanTitle, ignoreCase = true) ||
                            cleanTitle.contains(cand.title, ignoreCase = true)
                        ) {
                            score += 60
                        }
                        if (!year.isNullOrBlank() && cand.releaseYear == year) score += 20
                        score
                    }
                if (best != null) {
                    val resolvedType = stremioTypeForCategory(best.category, fallback = preferredType)
                    return resolvedType to best.id
                }
            }
        }
        return null
    }

    private fun parseCatalogMetas(body: String, allowNsfwContent: Boolean): List<MediaItem> {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject
            ?: return emptyList()
        val metas = (root["metas"] as? JsonArray)
            ?: (root["metasDetailed"] as? JsonArray)
            ?: return emptyList()
        return metas.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val id = obj.str("id")
            val title = obj.str("name").ifBlank { obj.str("title") }
            if (id.isBlank() || title.isBlank()) return@mapNotNull null
            val rawType = obj.str("type").lowercase(Locale.ROOT)
            val category = categoryForStremioType(rawType)
            val poster = sanitizeImageUrl(obj.str("poster"))
            val backdrop = sanitizeImageUrl(obj.str("background")).ifBlank { poster }
            val releaseYear = extractYear(obj.str("releaseInfo").ifBlank { obj.str("year") })
            val rating = obj.str("imdbRating").ifBlank { obj.str("rating") }
            val genres = obj.strList("genres")
            val item = MediaItem(
                id = id,
                detailPath = rawType.ifBlank { "movie" },
                title = title,
                description = obj.str("description").ifBlank { obj.str("overview") },
                posterUrl = poster,
                backdropUrl = backdrop,
                category = category,
                releaseYear = releaseYear,
                rating = rating,
                genres = genres,
                hasResource = true,
            )
            if (allowNsfwContent || ContentSafetyFilter.isSafe(item)) item else null
        }
    }

    internal fun parseMetaDetail(
        body: String,
        fallbackType: String,
        fallbackId: String,
        allowNsfwContent: Boolean,
    ): StremioMetaDetail? = parseMetaDetail(
        body = body,
        fallbackType = fallbackType,
        fallbackId = fallbackId,
        allowNsfwContent = allowNsfwContent,
        json = json,
    )
    // Parsed via companion.parseMetaDetail / companion.parseDurationMinutes

    internal fun parseStreams(body: String, manifest: AddonManifest): StremioStreamsResult =
        parseStreams(body = body, manifest = manifest, json = json)

    private fun parseSubtitleArray(body: String, addonId: String): List<SubtitleTrack> {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject
            ?: return emptyList()
        val subs = root["subtitles"] as? JsonArray ?: return emptyList()
        return subs.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val subUrl = AddonValidator.validateAddonEndpointUrl(obj.str("url")) ?: return@mapIndexedNotNull null
            val lang = obj.str("lang").ifBlank { "en" }
            SubtitleTrack(
                id = "${addonId}_extsub_$idx",
                languageCode = lang,
                languageName = obj.str("label").ifBlank { lang.uppercase(Locale.ROOT) },
                url = subUrl,
            )
        }.distinctBy { it.url }
    }

    private fun executeGet(url: String): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .get()
            .build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body?.string().orEmpty()
            body.takeIf { it.isNotBlank() }
        }
    }.onFailure { err ->
        appLogger.w(TAG, "Stremio HTTP request failed (${url.substringBefore('?')}): ${err.javaClass.simpleName}")
    }.getOrNull()

    private fun encodeSegment(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")

    companion object {
        private const val TAG = "StremioHttpClient"

        internal fun parseStreams(
            body: String,
            manifest: AddonManifest,
            json: Json,
        ): StremioStreamsResult {
            val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject
                ?: return StremioStreamsResult(emptyList(), emptyList())
            val rootSkipSegments = SkipSegmentParser.parseFromJsonObject(root)
            val rawStreams = root["streams"] as? JsonArray
                ?: return StremioStreamsResult(
                    streams = emptyList(),
                    subtitles = emptyList(),
                    skipSegments = rootSkipSegments,
                )

            val streams = mutableListOf<StreamSource>()
            val inlineSubs = mutableListOf<SubtitleTrack>()
            var hadTorrentOnly = false
            val providerLabel = "${manifest.resolvedEcosystem.displayName} • ${manifest.name}"

            rawStreams.forEachIndexed { idx, elem ->
                val obj = elem as? JsonObject ?: return@forEachIndexed
                val directUrl = obj.str("url")
                val externalUrl = obj.str("externalUrl")
                val infoHash = obj.str("infoHash").trim()
                val rawUrl = when {
                    directUrl.isNotBlank() -> directUrl
                    infoHash.isNotBlank() -> buildMagnetUri(infoHash, obj.str("name").ifBlank { obj.str("title") }, obj.strList("sources"))
                    externalUrl.isNotBlank() -> externalUrl
                    else -> ""
                }
                if (rawUrl.isBlank()) {
                    return@forEachIndexed
                }
                if (directUrl.isBlank() && infoHash.isNotBlank()) {
                    hadTorrentOnly = true
                }
                val safeStreamUrl = AddonValidator.validateStreamUrl(rawUrl) ?: return@forEachIndexed

                val nameText = obj.str("name")
                val titleText = obj.str("title").ifBlank { obj.str("description") }
                val combinedLabel = listOf(nameText, titleText)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                    .replace('\n', ' ')
                    .trim()
                val resolution = detectResolution(combinedLabel)
                val qualityBadge = buildQualityLabel(nameText, titleText, resolution)
                val format = when {
                    safeStreamUrl.startsWith("magnet:", ignoreCase = true) -> "MAGNET"
                    directUrl.isBlank() && externalUrl.isNotBlank() -> "EXTERNAL"
                    else -> detectStreamFormat(safeStreamUrl, combinedLabel)
                }

                val headers = mutableMapOf<String, String>()
                val hints = obj["behaviorHints"] as? JsonObject
                val proxyHeaders = hints?.get("proxyHeaders") as? JsonObject
                val requestHeaders = proxyHeaders?.get("request") as? JsonObject
                requestHeaders?.forEach { (k, v) ->
                    val valueStr = (v as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                    if (k.isNotBlank() && valueStr.isNotEmpty() && !k.equals("Host", ignoreCase = true)) {
                        headers[k] = valueStr
                    }
                }
                val streamSkipSegments = SkipSegmentParser.merge(
                    SkipSegmentParser.parseFromJsonObject(obj),
                    rootSkipSegments,
                )

                streams.add(
                    StreamSource(
                        id = "${manifest.id}_stremio_$idx",
                        url = safeStreamUrl,
                        qualityLabel = qualityBadge,
                        resolution = resolution,
                        format = format,
                        providerId = manifest.id,
                        providerName = providerLabel,
                        headers = headers,
                        skipSegments = streamSkipSegments,
                    ),
                )

                val subArr = obj["subtitles"] as? JsonArray
                subArr?.forEachIndexed { sIdx, sElem ->
                    val sObj = sElem as? JsonObject ?: return@forEachIndexed
                    val subUrl = AddonValidator.validateAddonEndpointUrl(sObj.str("url")) ?: return@forEachIndexed
                    val lang = sObj.str("lang").ifBlank { "en" }
                    inlineSubs.add(
                        SubtitleTrack(
                            id = "${manifest.id}_sub_${idx}_$sIdx",
                            languageCode = lang,
                            languageName = sObj.str("label").ifBlank { lang.uppercase(Locale.ROOT) },
                            url = subUrl,
                        ),
                    )
                }
            }

            val mergedSkipSegments = SkipSegmentParser.merge(
                rootSkipSegments,
                streams.flatMap { it.skipSegments },
            )

            return StremioStreamsResult(
                streams = streams.distinctBy { it.url }.sortedByDescending { it.resolution },
                subtitles = inlineSubs.distinctBy { it.url },
                hadTorrentOnlyStreams = hadTorrentOnly && streams.isEmpty(),
                skipSegments = mergedSkipSegments,
            )
        }

        private fun detectResolution(text: String): Int {
            val lower = text.lowercase(Locale.ROOT)
            return when {
                lower.contains("2160") || lower.contains("4k") || lower.contains("uhd") -> 2160
                lower.contains("1080") || lower.contains("fhd") -> 1080
                lower.contains("720") -> 720
                lower.contains("480") -> 480
                lower.contains("360") -> 360
                else -> 720
            }
        }

        private fun buildQualityLabel(nameText: String, titleText: String, resolution: Int): String {
            val resPrefix = if (resolution >= 2160) "4K" else "${resolution}p"
            val cleanName = nameText.replace('\n', ' ').trim()
            val cleanTitle = titleText.replace('\n', ' ').trim()
            val tag = when {
                cleanName.isNotBlank() && !cleanName.equals(resPrefix, ignoreCase = true) -> cleanName.take(28)
                cleanTitle.isNotBlank() -> cleanTitle.take(28)
                else -> ""
            }
            return if (tag.isNotBlank() && !tag.contains(resPrefix, ignoreCase = true)) {
                "$resPrefix ($tag)"
            } else if (tag.isNotBlank()) {
                tag
            } else {
                resPrefix
            }
        }

        private fun detectStreamFormat(url: String, label: String): String {
            val lowerUrl = url.lowercase(Locale.ROOT)
            val lowerLabel = label.lowercase(Locale.ROOT)
            return when {
                lowerUrl.contains(".m3u8") || lowerLabel.contains("hls") -> "HLS"
                lowerUrl.contains(".mpd") || lowerLabel.contains("dash") -> "DASH"
                lowerUrl.contains(".mkv") || lowerLabel.contains("mkv") -> "MKV"
                else -> "MP4"
            }
        }

        internal fun buildCatalogUrl(
            baseUrl: String,
            catalog: StremioCatalogEntry,
            searchQuery: String? = null,
            genre: String? = null,
            skip: Int? = null,
        ): String {
            val base = baseUrl.trimEnd('/')
            val encType = URLEncoder.encode(catalog.type.ifBlank { "movie" }, StandardCharsets.UTF_8.name()).replace("+", "%20")
            val encId = URLEncoder.encode(catalog.id, StandardCharsets.UTF_8.name()).replace("+", "%20")
            val extras = buildList {
                if (!searchQuery.isNullOrBlank()) {
                    val encQ = URLEncoder.encode(searchQuery.trim(), StandardCharsets.UTF_8.name()).replace("+", "%20")
                    add("search=$encQ")
                }
                if (!genre.isNullOrBlank()) {
                    val encG = URLEncoder.encode(genre.trim(), StandardCharsets.UTF_8.name()).replace("+", "%20")
                    add("genre=$encG")
                }
                if (skip != null && skip > 0) {
                    add("skip=$skip")
                }
            }
            return if (extras.isEmpty()) {
                "$base/catalog/$encType/$encId.json"
            } else {
                "$base/catalog/$encType/$encId/${extras.joinToString("&")}.json"
            }
        }

        private fun buildMagnetUri(
            infoHash: String,
            name: String,
            sources: List<String>,
        ): String {
            val cleanHash = infoHash.trim().lowercase(Locale.ROOT)
            val sb = StringBuilder("magnet:?xt=urn:btih:").append(cleanHash)
            if (name.isNotBlank()) {
                sb.append("&dn=").append(URLEncoder.encode(name.take(80), StandardCharsets.UTF_8.name()))
            }
            sources.filter { it.startsWith("tracker:", true) || it.startsWith("http", true) || it.startsWith("udp", true) }
                .take(8)
                .forEach { src ->
                    val tracker = src.removePrefix("tracker:").trim()
                    if (tracker.isNotBlank()) {
                        sb.append("&tr=").append(URLEncoder.encode(tracker, StandardCharsets.UTF_8.name()))
                    }
                }
            return sb.toString()
        }

        internal fun sanitizeImageUrl(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return ""
            return AddonValidator.validateAddonEndpointUrl(trimmed).orEmpty()
        }

        internal fun extractYear(raw: String): String {
            val match = Regex("\\b(19\\d{2}|20\\d{2})\\b").find(raw)
            return match?.groupValues?.getOrNull(1).orEmpty()
        }

        internal fun parseDurationMinutes(raw: String): Int {
            if (raw.isBlank()) return 0
            raw.toIntOrNull()?.let { return it.coerceIn(0, 600) }
            val hourMatch = Regex("(\\d+)\\s*h").find(raw.lowercase(Locale.ROOT))?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            val minMatch = Regex("(\\d+)\\s*m").find(raw.lowercase(Locale.ROOT))?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (hourMatch > 0 || minMatch != null) {
                return (hourMatch * 60 + (minMatch ?: 0)).coerceIn(0, 600)
            }
            return Regex("(\\d+)").find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 600) ?: 0
        }

        internal fun parseMetaDetail(
            body: String,
            fallbackType: String,
            fallbackId: String,
            allowNsfwContent: Boolean,
            json: Json,
        ): StremioMetaDetail? {
            val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject
                ?: return null
            val obj = root["meta"] as? JsonObject ?: root
            val id = obj.str("id").ifBlank { fallbackId }
            val rawType = obj.str("type").ifBlank { fallbackType }.lowercase(Locale.ROOT)
            val title = obj.str("name").ifBlank { obj.str("title") }
            if (title.isBlank()) return null

            val desc = obj.str("description").ifBlank { obj.str("overview") }
            if (!allowNsfwContent && !ContentSafetyFilter.isSafeMetadata(title, desc)) {
                return null
            }

            val poster = sanitizeImageUrl(obj.str("poster"))
            val backdrop = sanitizeImageUrl(obj.str("background")).ifBlank { poster }
            val year = extractYear(obj.str("releaseInfo").ifBlank { obj.str("year") })
            val rating = obj.str("imdbRating").ifBlank { obj.str("rating") }
            val showRuntime = parseDurationMinutes(obj.str("runtime").ifBlank { obj.str("duration") })
            val genres = obj.strList("genres")

            val episodesBySeason = linkedMapOf<Int, MutableList<StremioEpisodeItem>>()
            val videos = obj["videos"] as? JsonArray
            videos?.forEachIndexed { idx, vElem ->
                val vObj = vElem as? JsonObject ?: return@forEachIndexed
                val vid = vObj.str("id")
                if (vid.isBlank()) return@forEachIndexed
                val season = vObj.intVal("season") ?: 1
                if (season <= 0) return@forEachIndexed
                val epNum = vObj.intVal("episode") ?: vObj.intVal("number") ?: (idx + 1)
                val epTitle = vObj.str("title").ifBlank { vObj.str("name") }.ifBlank { "Episode $epNum" }
                val thumb = sanitizeImageUrl(vObj.str("thumbnail"))
                val overview = vObj.str("overview").ifBlank { vObj.str("description") }
                val released = vObj.str("released")
                    .ifBlank { vObj.str("firstAired") }
                    .ifBlank { vObj.str("airDate") }
                    .take(10)
                val epDuration = (vObj.intVal("runtime") ?: vObj.intVal("duration")
                    ?: parseDurationMinutes(vObj.str("runtime").ifBlank { vObj.str("duration") }))
                    .takeIf { it > 0 } ?: showRuntime
                val epRating = vObj.str("rating").ifBlank { vObj.str("imdbRating") }
                val epSkipSegments = SkipSegmentParser.parseFromJsonObject(vObj)
                episodesBySeason.getOrPut(season) { mutableListOf() }.add(
                    StremioEpisodeItem(
                        videoId = vid,
                        title = epTitle,
                        season = season,
                        episode = epNum,
                        thumbnail = thumb,
                        overview = overview,
                        released = released,
                        durationMinutes = epDuration,
                        rating = epRating,
                        skipSegments = epSkipSegments,
                    ),
                )
            }

            val sortedSeasons = episodesBySeason.toSortedMap().mapValues { (_, list) ->
                list.sortedBy { it.episode }
            }
            val metaSkipSegments = SkipSegmentParser.parseFromJsonObject(obj)

            return StremioMetaDetail(
                id = id,
                type = rawType.ifBlank { "movie" },
                title = title,
                description = desc,
                posterUrl = poster,
                backdropUrl = backdrop,
                releaseYear = year,
                genres = genres,
                rating = rating,
                seasons = sortedSeasons,
                skipSegments = metaSkipSegments,
            )
        }

        fun categoryForStremioType(type: String): MediaCategory = when (type.trim().lowercase(Locale.ROOT)) {
            "movie" -> MediaCategory.MOVIE
            "anime" -> MediaCategory.ANIME
            "series", "tv" -> MediaCategory.TV_SERIES
            else -> MediaCategory.TV_SERIES
        }

        fun stremioTypeForCategory(category: MediaCategory, fallback: String = "movie"): String = when (category) {
            MediaCategory.MOVIE -> "movie"
            MediaCategory.ANIME, MediaCategory.TV_SERIES -> "series"
            else -> fallback
        }
    }
}

private fun JsonObject.str(key: String): String =
    (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

private fun JsonObject.intVal(key: String): Int? {
    val prim = this[key] as? JsonPrimitive ?: return null
    return prim.intOrNull ?: prim.contentOrNull?.toIntOrNull()
}

private fun JsonObject.strList(key: String): List<String> {
    val arr = this[key] as? JsonArray ?: return emptyList()
    return arr.mapNotNull { elem ->
        (elem as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
    }
}
