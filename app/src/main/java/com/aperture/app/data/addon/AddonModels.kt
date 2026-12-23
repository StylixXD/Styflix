package com.aperture.app.data.addon

import com.aperture.app.data.network.TrackerBlocker
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.InetAddress
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

@Serializable
data class AddonSafetyParam(
    val query: String = "adult",
    val safeValue: String = "0",
)

enum class AddonEcosystem(
    val key: String,
    val displayName: String,
    val summary: String,
) {
    STREMIO(
        key = "stremio",
        displayName = "Stremio",
        summary = "HTTPS catalog, meta, stream & subtitle JSON addons",
    ),
    NUVIO(
        key = "nuvio",
        displayName = "Nuvio",
        summary = "Nuvio-compatible HTTPS manifest & stream providers",
    ),
    CLOUDSTREAM(
        key = "cloudstream",
        displayName = "CloudStream",
        summary = "CloudStream HTTP/Stremio JSON bridge sources by recloudstream",
    ),
    ZANGETSU(
        key = "zangetsu",
        displayName = "Zangetsu",
        summary = "Zangetsu anime/series HTTPS provider bridges by Spyou",
    ),
    APERTURE(
        key = "aperture",
        displayName = "Aperture",
        summary = "Native REST catalog & direct/embed JSON addons (Styflix by @StylixXD)",
    ),
    OTHERS(
        key = "others",
        displayName = "Others",
        summary = "Other third-party & custom addon sources",
    );

    companion object {
        private val OWNER_HOSTS = setOf("raw.githubusercontent.com", "github.com", "codeberg.org", "gitlab.com")

        fun extractRepoOwner(rawUrl: String): String {
            val parsed = rawUrl.trim().toHttpUrlOrNull() ?: return ""
            val host = parsed.host.lowercase(Locale.ROOT)
            if (host !in OWNER_HOSTS) return ""
            return parsed.pathSegments.firstOrNull { it.isNotBlank() }
                ?.trim()
                ?.removePrefix("@")
                ?.lowercase(Locale.ROOT)
                .orEmpty()
        }

        private fun matchesCreator(owner: String, maintainer: String, target: String): Boolean {
            if (owner == target) return true
            val clean = maintainer.trim().removePrefix("@").lowercase(Locale.ROOT)
            if (clean.isEmpty()) return false
            if (clean == target) return true
            return Regex("""(?:^|[^a-z0-9])@?${Regex.escape(target)}(?:$|[^a-z0-9])""").containsMatchIn(clean)
        }

        fun fromKey(raw: String?): AddonEcosystem? {
            val clean = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
            if (clean.isEmpty()) return null
            return when {
                clean.contains("recloudstream") || clean.contains("cloudstream") || clean == "cs" || clean == "cs3" -> CLOUDSTREAM
                clean.contains("spyou") || clean.contains("zangetsu") -> ZANGETSU
                clean.contains("ayush9942") || clean.contains("aperture") -> APERTURE
                clean.contains("nuvio") -> NUVIO
                clean.contains("stremio") -> STREMIO
                clean.contains("other") || clean == "custom" ||
                    clean.contains("aniyomi") || clean.contains("tachiyomi") ||
                    clean.contains("keiyoushi") || clean.contains("sora") -> OTHERS
                else -> entries.firstOrNull { it.key == clean }
            }
        }

        fun detect(
            explicitEcosystem: String = "",
            type: String = "",
            id: String = "",
            name: String = "",
            description: String = "",
            baseUrl: String = "",
            sourceUrl: String = "",
            maintainer: String = "",
        ): AddonEcosystem {
            val owner = extractRepoOwner(sourceUrl).ifBlank { extractRepoOwner(baseUrl) }
            when {
                matchesCreator(owner, maintainer, "recloudstream") -> return CLOUDSTREAM
                matchesCreator(owner, maintainer, "spyou") -> return ZANGETSU
                matchesCreator(owner, maintainer, "ayush9942") -> return APERTURE
            }
            fromKey(explicitEcosystem)?.let { return it }
            val combined = "$id $name $description $baseUrl $sourceUrl $maintainer".lowercase(Locale.ROOT)
            return when {
                combined.contains("recloudstream") || combined.contains("cloudstream") -> CLOUDSTREAM
                combined.contains("spyou") || combined.contains("zangetsu") -> ZANGETSU
                combined.contains("ayush9942") || combined.contains("aperture") -> APERTURE
                combined.contains("nuvio") -> NUVIO
                type.equals(AddonManifest.TYPE_STREMIO_HTTP, ignoreCase = true) ||
                    combined.contains("stremio") -> STREMIO
                else -> OTHERS
            }
        }
    }
}

enum class AddonContentCategory(
    val key: String,
    val label: String,
    val shortLabel: String,
    val description: String,
) {
    MOVIES_TV(
        key = "movies_tv",
        label = "Movies & TV Shows",
        shortLabel = "Movies & TV",
        description = "Streaming catalogs, metadata & subtitles",
    ),
    ANIME(
        key = "anime",
        label = "Anime",
        shortLabel = "Anime",
        description = "Subbed & dubbed anime providers",
    ),
    MANGA(
        key = "manga",
        label = "Manga",
        shortLabel = "Manga",
        description = "Chapters, scans & reader sources",
    ),
    NOVELS(
        key = "novels",
        label = "Novels",
        shortLabel = "Novels",
        description = "Light novels & web novel sources",
    );

    companion object {
        fun fromRawTypes(
            types: Iterable<String>,
            ecosystem: AddonEcosystem? = null,
            id: String = "",
            name: String = "",
            description: String = "",
        ): Set<AddonContentCategory> {
            val result = linkedSetOf<AddonContentCategory>()
            types.forEach { raw ->
                val t = raw.trim().lowercase(Locale.ROOT)
                when {
                    t in setOf("movie", "movies", "series", "tv", "tvseries", "tvshow", "tvshows", "show", "kdrama", "asian", "documentary", "live", "iptv", "channel") ->
                        result.add(MOVIES_TV)
                    t in setOf("anime", "ova", "ona", "donghua") ->
                        result.add(ANIME)
                    t in setOf("manga", "manhwa", "manhua", "comic", "comics", "webtoon", "doujinshi") ->
                        result.add(MANGA)
                    t in setOf("novel", "novels", "lightnovel", "light_novel", "light-novel", "webnovel", "book", "books", "epub") ->
                        result.add(NOVELS)
                }
            }
            if (result.isEmpty()) {
                val combined = "$id $name $description".lowercase(Locale.ROOT)
                if (combined.contains("manga") || combined.contains("manhwa") || combined.contains("webtoon")) {
                    result.add(MANGA)
                }
                if (combined.contains("novel") || combined.contains("lightnovel") || combined.contains("epub")) {
                    result.add(NOVELS)
                }
                if (combined.contains("anime") || ecosystem == AddonEcosystem.ZANGETSU || AddonHubConfig.isAniPmAddon(id, name)) {
                    result.add(ANIME)
                }
                if (combined.contains("movie") || combined.contains("series") || combined.contains("tv") || AddonHubConfig.isMovieBoxAddon(id, name)) {
                    result.add(MOVIES_TV)
                }
                if (result.isEmpty()) {
                    result.add(MOVIES_TV)
                }
            }
            return result
        }
    }
}

@Serializable
data class AddonProviderEntry(
    val id: String = "",
    val name: String = "",
    val types: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    val sourceUrl: String = "",
    val streamPath: String = "",
    val format: String = "",
    val scriptFormat: String = "",
    val logoUrl: String = "",
    val description: String = "",
    val isEnabled: Boolean = true,
    val inlineScript: String = "",
    val maintainer: String = "",
    val isNsfw: Boolean = false,
)

@Serializable
data class AddonExtractorEntry(
    val id: String = "",
    val name: String = "",
    val hosts: List<String> = emptyList(),
    val sourceUrl: String = "",
    val inlineScript: String = "",
)

@Serializable
data class AddonSettingSpec(
    val key: String = "",
    val title: String = "",
    val type: String = "text",
    val defaultValue: String = "",
    val options: List<String> = emptyList(),
    val required: Boolean = false,
)

@Serializable
data class StremioResourceSpec(
    val name: String = "",
    val types: List<String> = emptyList(),
    val idPrefixes: List<String> = emptyList(),
)

@Serializable
data class AddonEndpoints(
    val searchPath: String = "",
    val detailPath: String = "",
    val lookupPath: String = "",
    val homePath: String = "",
    val trendingPath: String = "",
    val popularPath: String = "",
    val latestPath: String = "",
    val streamPath: String = "",
    val embedSdkUrl: String = "",
    val embedPageTemplate: String = "",
)

@Serializable
data class StremioCatalogEntry(
    val type: String = "movie",
    val id: String = "",
    val name: String = "",
    val supportsSearch: Boolean = false,
    val supportsGenre: Boolean = false,
    val supportsSkip: Boolean = false,
    val requiresSearch: Boolean = false,
    val genres: List<String> = emptyList(),
)

@Serializable
data class AddonManifest(
    val id: String,
    val name: String,
    val version: String = "1.0.0",
    val description: String = "",
    val type: String = TYPE_REST_EMBED,
    val ecosystem: String = "",
    val baseUrl: String,
    val websiteUrl: String = "",
    val capabilities: List<String> = emptyList(),
    val providers: List<AddonProviderEntry> = emptyList(),
    val extractors: List<AddonExtractorEntry> = emptyList(),
    val configFields: List<AddonSettingSpec> = emptyList(),
    val safetyParam: AddonSafetyParam? = null,
    val endpoints: AddonEndpoints = AddonEndpoints(),
    val allowedEmbedHosts: List<String> = emptyList(),
    val supportsDirectDownload: Boolean = false,
    val stremioResources: List<String> = emptyList(),
    val stremioResourceSpecs: List<StremioResourceSpec> = emptyList(),
    val stremioTypes: List<String> = emptyList(),
    val stremioCatalogs: List<StremioCatalogEntry> = emptyList(),
    val stremioIdPrefixes: List<String> = emptyList(),
    val pluginLists: List<String> = emptyList(),
    val logoUrl: String = "",
    val maintainer: String = "",
    val isNsfw: Boolean = false,
) {
    val isEmbedOnly: Boolean
        get() = type.equals(TYPE_REST_EMBED, ignoreCase = true) ||
            (!isStremioHttp && !isProviderRepo && !supportsDirectDownload)

    val isDirectRestCatalog: Boolean
        get() = type.equals(TYPE_REST_DIRECT, ignoreCase = true) && endpoints.searchPath.isNotBlank()

    val isStremioHttp: Boolean
        get() = type.equals(TYPE_STREMIO_HTTP, ignoreCase = true)

    val isProviderRepo: Boolean
        get() = type.equals(TYPE_PROVIDER_REPO, ignoreCase = true)

    val supportsStremioStream: Boolean
        get() = isStremioHttp && (
            stremioResources.any { it.equals("stream", ignoreCase = true) } ||
                (stremioResources.isEmpty() && stremioCatalogs.isEmpty())
            )

    val supportsStremioMeta: Boolean
        get() = isStremioHttp && stremioResources.any { it.equals("meta", ignoreCase = true) }

    val supportsStremioSubtitles: Boolean
        get() = isStremioHttp && stremioResources.any { it.equals("subtitles", ignoreCase = true) }

    fun supportsStremioResource(resourceName: String, mediaType: String, contentId: String): Boolean {
        if (!isStremioHttp) return false
        val target = resourceName.trim().lowercase(Locale.ROOT)
        if (target == "catalog") {
            return stremioCatalogs.any { cat ->
                cat.type.equals(mediaType, ignoreCase = true) ||
                    (mediaType.equals("tv", true) && cat.type.equals("series", true)) ||
                    (mediaType.equals("series", true) && cat.type.equals("tv", true))
            }
        }
        val specs = stremioResourceSpecs.filter { it.name.equals(target, ignoreCase = true) }
        if (specs.isEmpty()) {
            // Fall back to flat manifest fields for manifests saved prior to resource specs
            val hasName = stremioResources.any { it.equals(target, ignoreCase = true) } ||
                (target == "stream" && stremioResources.isEmpty() && stremioCatalogs.isEmpty())
            if (!hasName) return false
            val typeOk = stremioTypes.isEmpty() || matchesStremioType(stremioTypes, mediaType)
            val prefixOk = stremioIdPrefixes.isEmpty() ||
                stremioIdPrefixes.any { contentId.startsWith(it, ignoreCase = true) }
            return typeOk && prefixOk
        }
        return specs.any { spec ->
            val effectiveTypes = spec.types.ifEmpty { stremioTypes }
            val effectivePrefixes = spec.idPrefixes.ifEmpty { stremioIdPrefixes }
            val typeOk = effectiveTypes.isEmpty() || matchesStremioType(effectiveTypes, mediaType)
            val prefixOk = effectivePrefixes.isEmpty() ||
                effectivePrefixes.any { contentId.startsWith(it, ignoreCase = true) }
            typeOk && prefixOk
        }
    }

    private fun matchesStremioType(declaredTypes: List<String>, targetType: String): Boolean {
        val target = targetType.trim().lowercase(Locale.ROOT)
        return declaredTypes.any { raw ->
            val t = raw.trim().lowercase(Locale.ROOT)
            t == target ||
                (target == "tv" && t == "series") ||
                (target == "series" && t == "tv") ||
                (target == "anime" && (t == "series" || t == "tv" || t == "movie"))
        }
    }

    val supportsRestStreamBridge: Boolean
        get() = !isStremioHttp && endpoints.streamPath.isNotBlank()

    val supportsStreamResolution: Boolean
        get() = supportsStremioStream ||
            supportsRestStreamBridge ||
            isDirectRestCatalog ||
            resolvedProviders.any {
                it.isEnabled && (
                    it.format.equals("js", ignoreCase = true) ||
                        it.scriptFormat.isNotBlank() ||
                        it.streamPath.isNotBlank() ||
                        it.format.equals("stremio", ignoreCase = true) ||
                        it.format.equals("cs3", ignoreCase = true)
                    )
            }

    val resolvedEcosystem: AddonEcosystem
        get() = AddonEcosystem.detect(
            explicitEcosystem = ecosystem,
            type = type,
            id = id,
            name = name,
            description = description,
            baseUrl = baseUrl,
            sourceUrl = websiteUrl,
            maintainer = maintainer,
        )

    val resolvedProviders: List<AddonProviderEntry>
        get() {
            if (providers.isNotEmpty()) return providers
            val inferredTypes = (stremioTypes + stremioCatalogs.map { it.type })
                .map { it.trim().lowercase(Locale.ROOT) }
                .filter { it.isNotEmpty() }
                .distinct()
            val derivedCatalogs = stremioCatalogs.map { cat ->
                AddonProviderEntry(
                    id = "${cat.type}:${cat.id}",
                    name = cat.name.ifBlank { "${cat.type.replaceFirstChar { c -> c.uppercase() }} (${cat.id})" },
                    types = listOf(cat.type),
                )
            }
            if (derivedCatalogs.isNotEmpty()) return derivedCatalogs
            return listOf(
                AddonProviderEntry(
                    id = id,
                    name = AddonHubConfig.displayNameFor(this),
                    types = inferredTypes,
                ),
            )
        }

    companion object {
        const val TYPE_REST_EMBED = "REST_EMBED"
        const val TYPE_REST_DIRECT = "REST_DIRECT"
        const val TYPE_STREMIO_HTTP = "STREMIO_HTTP"
        const val TYPE_PROVIDER_REPO = "PROVIDER_REPO"
    }
}

object AddonHubConfig {
    const val ANIPM_ADDON_ID = "pm.ani.official"
    const val ANIPM_ADDON_NAME = "Ani.pm"
    const val MOVIEBOX_ADDON_ID = "ph.moviebox.aperture"
    const val MOVIEBOX_DISPLAY_NAME = "MovieBox Aperture"
    const val ANILIST_ANIME_CATALOG_ID = "anilist_anime"
    const val ANILIST_MANGA_CATALOG_ID = "anilist_manga"

    fun isBuiltInAniListCatalog(id: String?): Boolean =
        id == ANILIST_ANIME_CATALOG_ID || id == ANILIST_MANGA_CATALOG_ID

    fun isAniPmAddon(id: String, name: String): Boolean =
        id == ANIPM_ADDON_ID ||
            id.contains("anipm", ignoreCase = true) ||
            name.contains("ani.pm", ignoreCase = true)

    fun isMovieBoxAddon(id: String, name: String): Boolean =
        id == MOVIEBOX_ADDON_ID ||
            id.contains("moviebox", ignoreCase = true) ||
            name.contains("moviebox", ignoreCase = true)

    fun displayNameFor(manifest: AddonManifest): String =
        if (isMovieBoxAddon(manifest.id, manifest.name)) MOVIEBOX_DISPLAY_NAME else manifest.name
}

@Serializable
data class InstalledAddon(
    val manifest: AddonManifest,
    val sourceUrl: String = "",
    val isEnabled: Boolean = true,
    val installedAtMs: Long = 0L,
    val lastRefreshedAtMs: Long = 0L,
    val repositoryId: String = "",
    val preferredLanguage: String = "",
    val availableUpdateVersion: String = "",
)

@Serializable
data class SavedAddonRepository(
    val id: String,
    val name: String,
    val url: String,
    val ecosystem: String = "",
    val description: String = "",
    val logoUrl: String = "",
    val providers: List<AddonProviderEntry> = emptyList(),
    val manifest: AddonManifest? = null,
    val addedAtMs: Long = 0L,
    val lastFetchedAtMs: Long = 0L,
) {
    val resolvedEcosystem: AddonEcosystem
        get() = AddonEcosystem.detect(
            explicitEcosystem = ecosystem,
            id = id,
            name = name,
            description = description,
            sourceUrl = url,
            maintainer = manifest?.maintainer.orEmpty(),
        )
}

enum class AddonTestMode(val key: String, val label: String) {
    PING("ping", "Ping"),
    BASIC("basic", "Basic"),
    FULL("full", "Full"),
}

data class AddonTestResult(
    val addonId: String,
    val addonName: String,
    val isSuccess: Boolean,
    val httpStatus: Int? = null,
    val latencyMs: Long = 0L,
    val capabilities: List<String> = emptyList(),
    val enabledProviders: Int = 0,
    val totalProviders: Int = 0,
    val message: String = "",
    val mode: AddonTestMode = AddonTestMode.BASIC,
    val testedAtMs: Long = System.currentTimeMillis(),
)

fun AddonManifest.supportedCategories(): Set<AddonContentCategory> {
    val allTypes = buildList {
        addAll(stremioTypes)
        addAll(stremioCatalogs.map { it.type })
        addAll(providers.flatMap { it.types })
    }
    return AddonContentCategory.fromRawTypes(
        types = allTypes,
        ecosystem = resolvedEcosystem,
        id = id,
        name = name,
        description = description,
    )
}

fun AddonProviderEntry.supportedCategories(parentManifest: AddonManifest? = null): Set<AddonContentCategory> {
    val rawTypes = if (types.isNotEmpty()) {
        types
    } else {
        parentManifest?.let { it.stremioTypes + it.stremioCatalogs.map { cat -> cat.type } }.orEmpty()
    }
    return AddonContentCategory.fromRawTypes(
        types = rawTypes,
        ecosystem = parentManifest?.resolvedEcosystem,
        id = id,
        name = name,
        description = description,
    )
}

fun AddonManifest.supportedLanguages(): List<String> =
    providers.flatMap { it.languages }
        .map { it.trim().lowercase(Locale.ROOT) }
        .filter { it.isNotEmpty() }
        .distinct()

/**
 * Strict validator and URL builder for declarative JSON addons.
 * Rejects non-HTTPS URLs, private/loopback/metadata addresses, tracker domains,
 * oversized payloads, and invalid manifest identifiers.
 */
object AddonValidator {

    const val MAX_MANIFEST_BYTES = 8 * 1024 * 1024 // 8 MB (supports large repos, scripts & multi-provider packs)
    const val MAX_INLINE_SCRIPT_CHARS = 2 * 1024 * 1024 // 2 MB max per JS plugin script
    private val ID_REGEX = Regex("^[a-zA-Z0-9][a-zA-Z0-9._-]{2,79}\$")
    private val ALLOWED_TYPES = setOf(
        AddonManifest.TYPE_REST_EMBED,
        AddonManifest.TYPE_REST_DIRECT,
        AddonManifest.TYPE_STREMIO_HTTP,
        AddonManifest.TYPE_PROVIDER_REPO,
    )
    private val SAFE_QUERY_KEY_REGEX = Regex("^[a-zA-Z0-9_-]{1,32}\$")
    private val SAFE_QUERY_VALUE_REGEX = Regex("^[a-zA-Z0-9._-]{1,32}\$")

    fun normalizeManifestInputUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        return if (trimmed.startsWith("stremio://", ignoreCase = true)) {
            "https://${trimmed.substring("stremio://".length)}"
        } else {
            trimmed
        }
    }

    fun validateHttpsPublicUrl(rawUrl: String): String? {
        val trimmed = normalizeManifestInputUrl(rawUrl)
        if (trimmed.isEmpty() || trimmed.length > 1024) return null
        val parsed = trimmed.toHttpUrlOrNull() ?: return null
        if (!parsed.isHttps) return null

        val host = parsed.host.lowercase(Locale.ROOT).trimEnd('.')
        if (host.isEmpty() || isPrivateOrLocalHost(host)) return null
        if (TrackerBlocker.isBlocked(parsed)) return null

        return parsed.toString()
    }

    /**
     * Permissive validator for user-installed addons: accepts HTTPS, HTTP, stremio://,
     * and local/self-hosted LAN addresses without blocking private hosts.
     */
    fun validateAddonEndpointUrl(rawUrl: String): String? {
        val trimmed = normalizeManifestInputUrl(rawUrl)
        if (trimmed.isEmpty() || trimmed.length > 2048) return null
        val parsed = trimmed.toHttpUrlOrNull() ?: return null
        val host = parsed.host.lowercase(Locale.ROOT).trimEnd('.')
        if (host.isEmpty()) return null
        if (TrackerBlocker.isBlocked(parsed)) return null
        return parsed.toString()
    }

    /**
     * Permissive stream validator: accepts HTTP/HTTPS direct streams, LAN hosts, and magnet URIs.
     */
    fun validateStreamUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.length > 4096) return null
        if (trimmed.startsWith("magnet:?", ignoreCase = true) && trimmed.length > 16) {
            return trimmed
        }
        return validateAddonEndpointUrl(trimmed)
    }

    fun validateManifest(manifest: AddonManifest): Result<AddonManifest> {
        val cleanId = manifest.id.trim()
        if (!ID_REGEX.matches(cleanId)) {
            return Result.failure(IllegalArgumentException("Invalid addon ID. Use 3–80 letters, digits, '.', '_', or '-'."))
        }

        val cleanName = manifest.name.trim()
        if (cleanName.isEmpty() || cleanName.length > 80) {
            return Result.failure(IllegalArgumentException("Addon name must be between 1 and 80 characters."))
        }

        val normalizedType = manifest.type.trim().uppercase(Locale.ROOT)
        if (normalizedType !in ALLOWED_TYPES) {
            return Result.failure(IllegalArgumentException("Unsupported addon type: ${manifest.type}."))
        }

        val validBaseUrl = validateAddonEndpointUrl(manifest.baseUrl)?.trimEnd('/')
            ?: return Result.failure(IllegalArgumentException("Addon baseUrl must be a valid HTTP or HTTPS URL."))

        val rawWebsiteUrl = manifest.websiteUrl.trim()
        val validWebsiteUrl = if (rawWebsiteUrl.isNotEmpty()) {
            validateAddonEndpointUrl(rawWebsiteUrl)
                ?: return Result.failure(IllegalArgumentException("Addon websiteUrl must be a valid HTTP or HTTPS URL."))
        } else {
            ""
        }

        val sdkUrl = manifest.endpoints.embedSdkUrl.trim()
        val validSdkUrl = if (sdkUrl.isNotEmpty()) {
            validateAddonEndpointUrl(sdkUrl)
                ?: return Result.failure(IllegalArgumentException("embedSdkUrl must be a valid HTTP or HTTPS URL."))
        } else {
            ""
        }

        val pageTemplate = manifest.endpoints.embedPageTemplate.trim()
        if (pageTemplate.isNotEmpty()) {
            val probeUrl = pageTemplate
                .replace("{id}", "1")
                .replace("{subjectId}", "1")
                .replace("{detailPath}", "sample")
                .replace("{anime}", "1")
                .replace("{episode}", "1")
                .replace("{season}", "1")
                .replace("{lang}", "sub")
            if (validateAddonEndpointUrl(probeUrl) == null) {
                return Result.failure(IllegalArgumentException("embedPageTemplate must resolve to a valid HTTP or HTTPS URL."))
            }
        }

        val sanitizedHosts = manifest.allowedEmbedHosts
            .map { it.trim().lowercase(Locale.ROOT).trimEnd('.') }
            .filter { it.isNotEmpty() && !TrackerBlocker.isBlockedHost(it) }
            .distinct()

        // Ensure base host (and website/SDK hosts if provided) are included in allowed embed hosts when absent
        val derivedHosts = buildSet {
            addAll(sanitizedHosts)
            validBaseUrl.toHttpUrlOrNull()?.host?.lowercase(Locale.ROOT)?.let(::add)
            if (validWebsiteUrl.isNotEmpty()) {
                validWebsiteUrl.toHttpUrlOrNull()?.host?.lowercase(Locale.ROOT)?.let(::add)
            }
            if (validSdkUrl.isNotEmpty()) {
                validSdkUrl.toHttpUrlOrNull()?.host?.lowercase(Locale.ROOT)?.let(::add)
            }
        }.filter { !TrackerBlocker.isBlockedHost(it) }

        val cleanSafety = manifest.safetyParam?.let { sp ->
            val key = sp.query.trim()
            val value = sp.safeValue.trim()
            if (SAFE_QUERY_KEY_REGEX.matches(key) && SAFE_QUERY_VALUE_REGEX.matches(value)) {
                AddonSafetyParam(query = key, safeValue = value)
            } else {
                null
            }
        }

        val validLogoUrl = manifest.logoUrl.trim().takeIf { it.isNotEmpty() }?.let { rawLogo ->
            validateAddonEndpointUrl(rawLogo).orEmpty()
        }.orEmpty()

        val cleanStremioCatalogs = manifest.stremioCatalogs
            .mapNotNull { cat ->
                val catId = cat.id.trim()
                val catType = cat.type.trim().lowercase(Locale.ROOT).ifBlank { "movie" }
                if (catId.isEmpty()) null
                else StremioCatalogEntry(
                    type = catType,
                    id = catId,
                    name = cat.name.trim().ifBlank { "$catType ($catId)" },
                    supportsSearch = cat.supportsSearch,
                    supportsGenre = cat.supportsGenre,
                    supportsSkip = cat.supportsSkip,
                    requiresSearch = cat.requiresSearch,
                    genres = cat.genres.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                )
            }
            .distinctBy { "${it.type}:${it.id}" }

        val cleanProviders = manifest.providers
            .mapNotNull { entry ->
                val cleanEntryName = entry.name.trim().take(64)
                val cleanEntryId = entry.id.trim().take(64)
                if (cleanEntryName.isEmpty() && cleanEntryId.isEmpty()) {
                    null
                } else {
                    val safeSourceUrl = entry.sourceUrl.trim().takeIf { it.isNotEmpty() }?.let {
                        validateAddonEndpointUrl(it).orEmpty()
                    }.orEmpty()
                    val safeLogoUrl = entry.logoUrl.trim().takeIf { it.isNotEmpty() }?.let {
                        validateAddonEndpointUrl(it).orEmpty()
                    }.orEmpty()
                    if (entry.inlineScript.length > MAX_INLINE_SCRIPT_CHARS) {
                        return Result.failure(
                            IllegalArgumentException("Plugin script '${cleanEntryName.ifBlank { cleanEntryId }}' exceeds ${MAX_INLINE_SCRIPT_CHARS / 1024} KB limit."),
                        )
                    }
                    AddonProviderEntry(
                        id = cleanEntryId.ifBlank { cleanEntryName.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9._-]+"), "-") },
                        name = cleanEntryName.ifBlank { cleanEntryId },
                        types = entry.types.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.distinct(),
                        languages = entry.languages.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.distinct(),
                        sourceUrl = safeSourceUrl,
                        streamPath = entry.streamPath.trim().take(256),
                        format = entry.format.trim().lowercase(Locale.ROOT).take(24),
                        scriptFormat = entry.scriptFormat.trim().lowercase(Locale.ROOT).take(24),
                        logoUrl = safeLogoUrl,
                        description = entry.description.trim().take(240),
                        isEnabled = entry.isEnabled,
                        inlineScript = entry.inlineScript,
                        maintainer = entry.maintainer.trim().take(48),
                        isNsfw = entry.isNsfw,
                    )
                }
            }
            .distinctBy { it.id.ifBlank { it.name.lowercase(Locale.ROOT) } }

        val cleanExtractors = manifest.extractors
            .mapNotNull { ext ->
                val cleanExtId = ext.id.trim().take(64)
                val cleanExtName = ext.name.trim().take(64)
                val safeUrl = ext.sourceUrl.trim().takeIf { it.isNotEmpty() }?.let {
                    validateAddonEndpointUrl(it).orEmpty()
                }.orEmpty()
                val cleanHosts = ext.hosts
                    .map { it.trim().lowercase(Locale.ROOT).removePrefix("https://").removePrefix("http://").substringBefore('/').trimEnd('.') }
                    .filter { it.isNotEmpty() && !TrackerBlocker.isBlockedHost(it) }
                    .distinct()
                if (cleanExtId.isEmpty() && cleanExtName.isEmpty() && safeUrl.isEmpty()) {
                    null
                } else {
                    if (ext.inlineScript.length > MAX_INLINE_SCRIPT_CHARS) {
                        return Result.failure(
                            IllegalArgumentException("Extractor '${cleanExtName.ifBlank { cleanExtId }}' exceeds size limit."),
                        )
                    }
                    AddonExtractorEntry(
                        id = cleanExtId.ifBlank { cleanExtName.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9._-]+"), "-") },
                        name = cleanExtName.ifBlank { cleanExtId },
                        hosts = cleanHosts,
                        sourceUrl = safeUrl,
                        inlineScript = ext.inlineScript,
                    )
                }
            }
            .distinctBy { it.id.ifBlank { it.name.lowercase(Locale.ROOT) } }

        val cleanConfigFields = manifest.configFields
            .mapNotNull { field ->
                val k = field.key.trim().take(64)
                if (k.isEmpty()) null else AddonSettingSpec(
                    key = k,
                    title = field.title.trim().ifBlank { k }.take(80),
                    type = field.type.trim().lowercase(Locale.ROOT).ifBlank { "text" }.take(24),
                    defaultValue = field.defaultValue.take(256),
                    options = field.options.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                    required = field.required,
                )
            }
            .distinctBy { it.key }

        val cleanResourceSpecs = manifest.stremioResourceSpecs
            .mapNotNull { spec ->
                val n = spec.name.trim().lowercase(Locale.ROOT)
                if (n.isEmpty()) null else StremioResourceSpec(
                    name = n,
                    types = spec.types.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.distinct(),
                    idPrefixes = spec.idPrefixes.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                )
            }
            .distinctBy { "${it.name}:${it.types.joinToString(",")}:${it.idPrefixes.joinToString(",")}" }

        val resolvedEcosystemKey = AddonEcosystem.detect(
            explicitEcosystem = manifest.ecosystem,
            type = normalizedType,
            id = cleanId,
            name = cleanName,
            description = manifest.description,
            baseUrl = validBaseUrl,
            sourceUrl = validWebsiteUrl,
            maintainer = manifest.maintainer,
        ).key

        return Result.success(
            manifest.copy(
                id = cleanId,
                name = cleanName,
                version = manifest.version.trim().ifBlank { "1.0.0" }.take(32),
                description = manifest.description.trim().take(240),
                type = normalizedType,
                ecosystem = resolvedEcosystemKey,
                baseUrl = validBaseUrl,
                websiteUrl = validWebsiteUrl,
                capabilities = manifest.capabilities.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.distinct(),
                providers = cleanProviders,
                extractors = cleanExtractors,
                configFields = cleanConfigFields,
                safetyParam = cleanSafety,
                endpoints = manifest.endpoints.copy(
                    searchPath = manifest.endpoints.searchPath.trim(),
                    detailPath = manifest.endpoints.detailPath.trim(),
                    lookupPath = manifest.endpoints.lookupPath.trim(),
                    homePath = manifest.endpoints.homePath.trim(),
                    trendingPath = manifest.endpoints.trendingPath.trim(),
                    popularPath = manifest.endpoints.popularPath.trim(),
                    latestPath = manifest.endpoints.latestPath.trim(),
                    streamPath = manifest.endpoints.streamPath.trim(),
                    embedSdkUrl = validSdkUrl,
                    embedPageTemplate = pageTemplate,
                ),
                allowedEmbedHosts = derivedHosts,
                stremioResources = manifest.stremioResources
                    .map { it.trim().lowercase(Locale.ROOT) }
                    .filter { it.isNotEmpty() }
                    .distinct(),
                stremioResourceSpecs = cleanResourceSpecs,
                stremioTypes = manifest.stremioTypes
                    .map { it.trim().lowercase(Locale.ROOT) }
                    .filter { it.isNotEmpty() }
                    .distinct(),
                stremioCatalogs = cleanStremioCatalogs,
                stremioIdPrefixes = manifest.stremioIdPrefixes
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct(),
                pluginLists = manifest.pluginLists
                    .mapNotNull { validateAddonEndpointUrl(it) }
                    .distinct(),
                logoUrl = validLogoUrl,
                maintainer = manifest.maintainer.trim().take(48),
                isNsfw = manifest.isNsfw || cleanProviders.any { it.isNsfw },
            ),
        )
    }

    fun isHostAllowedForEmbed(urlString: String, allowedHosts: List<String>): Boolean {
        val parsed = urlString.trim().toHttpUrlOrNull() ?: return false
        if (!parsed.isHttps) return false
        val host = parsed.host.lowercase(Locale.ROOT).trimEnd('.')
        if (isPrivateOrLocalHost(host) || TrackerBlocker.isBlocked(parsed)) return false
        if (allowedHosts.isEmpty()) return false
        return allowedHosts.any { rawAllowed ->
            val allowed = rawAllowed.lowercase(Locale.ROOT).trimEnd('.')
            host == allowed || host.endsWith(".$allowed")
        }
    }

    fun isPermissiveEmbedAllowed(urlString: String, allowedHosts: List<String>): Boolean {
        val parsed = urlString.trim().toHttpUrlOrNull() ?: return false
        if (TrackerBlocker.isBlocked(parsed)) return false
        val host = parsed.host.lowercase(Locale.ROOT).trimEnd('.')
        if (host.isEmpty()) return false
        if (allowedHosts.isEmpty()) return true
        return allowedHosts.any { rawAllowed ->
            val allowed = rawAllowed.lowercase(Locale.ROOT).trimEnd('.')
            host == allowed || host.endsWith(".$allowed")
        }
    }

    fun applySafetyParam(
        url: String,
        safetyParam: AddonSafetyParam?,
        allowNsfwContent: Boolean,
    ): String {
        if (allowNsfwContent || safetyParam == null) return url
        val parsed = url.toHttpUrlOrNull() ?: return url
        if (parsed.queryParameter(safetyParam.query) != null) return url
        return parsed.newBuilder()
            .addQueryParameter(safetyParam.query, safetyParam.safeValue)
            .build()
            .toString()
    }

    fun extractHost(rawUrl: String): String? {
        val parsed = rawUrl.trim().toHttpUrlOrNull() ?: return null
        return parsed.host.lowercase(Locale.ROOT).trimEnd('.').takeIf { it.isNotEmpty() }
    }

    fun extractOrigin(rawUrl: String): String? {
        val parsed = rawUrl.trim()
            .replace("{id}", "1")
            .replace("{subjectId}", "1")
            .replace("{detailPath}", "sample")
            .replace("{anime}", "1")
            .replace("{episode}", "1")
            .replace("{season}", "1")
            .replace("{lang}", "en")
            .toHttpUrlOrNull() ?: return null
        val host = parsed.host.lowercase(Locale.ROOT).trimEnd('.')
        if (host.isEmpty() || TrackerBlocker.isBlocked(parsed)) return null
        val scheme = parsed.scheme.lowercase(Locale.ROOT)
        val isDefaultPort = (scheme == "https" && parsed.port == 443) || (scheme == "http" && parsed.port == 80)
        return if (isDefaultPort) "$scheme://$host" else "$scheme://$host:${parsed.port}"
    }

    fun resolveTemplate(template: String, params: Map<String, String>): String {
        var resolved = template
        params.forEach { (key, value) ->
            val encoded = URLEncoder.encode(value, StandardCharsets.UTF_8.name())
            resolved = resolved.replace("{$key}", encoded)
        }
        return resolved
    }

    internal fun isPrivateOrLocalHost(rawHost: String): Boolean {
        val host = rawHost.lowercase(Locale.ROOT).trim('[', ']', '.')
        if (host.isEmpty()) return true
        if (host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local")) return true

        // Fast literal IPv4 checks (avoids DNS calls on JVM/Android)
        val ipv4Parts = host.split('.')
        if (ipv4Parts.size == 4 && ipv4Parts.all { it.toIntOrNull() in 0..255 }) {
            val a = ipv4Parts[0].toInt()
            val b = ipv4Parts[1].toInt()
            return a == 0 ||
                a == 10 ||
                a == 127 ||
                (a == 169 && b == 254) ||
                (a == 172 && b in 16..31) ||
                (a == 192 && b == 168) ||
                (a == 100 && b in 64..127)
        }

        // Literal IPv6 checks
        if (host.contains(':')) {
            return runCatching {
                val addr = InetAddress.getByName(host)
                addr.isAnyLocalAddress ||
                    addr.isLoopbackAddress ||
                    addr.isLinkLocalAddress ||
                    addr.isSiteLocalAddress
            }.getOrDefault(true)
        }

        return false
    }
}
