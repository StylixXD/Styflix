package com.aperture.app.data.addon

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aperture.app.data.logging.AppLogger
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton

private val Context.addonsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aperture_addons",
)

/**
 * Manages user-installed addons across Stremio, Nuvio, CloudStream, Zangetsu, and Aperture.
 * Supports JSON manifests, provider repository arrays, `.js` provider descriptors/scripts,
 * and `.cs3` ZIP metadata descriptors (strictly skipping `.dex`/executable code).
 *
 * Stored in an isolated DataStore (`aperture_addons`) so existing Room v4 tables
 * require no migration.
 */
@Singleton
class AddonRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    baseOkHttpClient: OkHttpClient,
    private val json: Json,
    private val appLogger: AppLogger,
    private val scriptStore: AddonScriptStore,
) {
    private object Keys {
        val INSTALLED_ADDONS_JSON = stringPreferencesKey("installed_addons_json")
        val ACTIVE_CATALOG_ADDON_ID = stringPreferencesKey("active_catalog_addon_id")
        val ACTIVE_HOME_ADDON_ID = stringPreferencesKey("active_home_addon_id")
        val SAVED_REPOSITORIES_JSON = stringPreferencesKey("saved_repositories_json")
        val DEFAULT_REPO_SEEDED = booleanPreferencesKey("default_repo_seeded_v2")
    }

    private val httpClient: OkHttpClient = baseOkHttpClient.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    val addons: Flow<List<InstalledAddon>> = context.addonsDataStore.data.map { prefs ->
        decodeAddons(prefs[Keys.INSTALLED_ADDONS_JSON].orEmpty())
    }

    val repositories: Flow<List<SavedAddonRepository>> = context.addonsDataStore.data.map { prefs ->
        decodeRepositories(prefs[Keys.SAVED_REPOSITORIES_JSON].orEmpty())
    }

    val activeCatalogAddonId: Flow<String> = context.addonsDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_CATALOG_ADDON_ID].orEmpty()
    }

    val activeHomeAddonId: Flow<String> = context.addonsDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_HOME_ADDON_ID].orEmpty()
    }

    suspend fun ensureDefaultRepository() = withContext(Dispatchers.IO) {
        if (DEFAULT_REPO_URL.isBlank() || DEFAULT_ADDON_SLUGS.isEmpty()) return@withContext
        val prefs = context.addonsDataStore.data.first()
        if (prefs[Keys.DEFAULT_REPO_SEEDED] == true) return@withContext

        try {
            val repoJson = context.assets.open("default_repo/repo.json")
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            val repoResult = parseAndSaveRepository(
                rawJson = repoJson,
                sourceUrl = DEFAULT_REPO_URL,
                ecosystemHint = AddonEcosystem.APERTURE.key,
            )
            val savedRepoId = repoResult.getOrNull()?.id ?: DEFAULT_REPO_ID

            val now = System.currentTimeMillis()
            for (slug in DEFAULT_ADDON_SLUGS) {
                val manifestText = runCatching {
                    context.assets.open("default_repo/$slug/manifest.json")
                        .bufferedReader(Charsets.UTF_8)
                        .use { it.readText() }
                }.getOrNull() ?: continue

                val manifestUrl = ""
                val parsed = AddonManifestParser.parse(
                    rawJson = manifestText,
                    sourceUrl = manifestUrl,
                    json = json,
                    ecosystemHint = AddonEcosystem.APERTURE.key,
                ).getOrNull() ?: continue

                val localScript = runCatching {
                    context.assets.open("default_repo/$slug/provider.js")
                        .bufferedReader(Charsets.UTF_8)
                        .use { it.readText() }
                }.getOrNull()

                val updatedProviders = if (!localScript.isNullOrBlank()) {
                    parsed.resolvedProviders.map { prov ->
                        runCatching { scriptStore.saveScript(parsed.id, prov.id, localScript) }
                        prov.copy(isEnabled = true)
                    }
                } else {
                    parsed.providers
                }

                val entry = InstalledAddon(
                    manifest = parsed.copy(providers = updatedProviders),
                    sourceUrl = manifestUrl,
                    isEnabled = true,
                    installedAtMs = now,
                    lastRefreshedAtMs = now,
                    repositoryId = savedRepoId,
                )
                upsertAddon(entry)
            }

            context.addonsDataStore.edit { editPrefs ->
                if (editPrefs[Keys.ACTIVE_CATALOG_ADDON_ID].isNullOrBlank()) {
                    editPrefs[Keys.ACTIVE_CATALOG_ADDON_ID] = DEFAULT_CATALOG_ADDON_ID
                }
                if (editPrefs[Keys.ACTIVE_HOME_ADDON_ID].isNullOrBlank()) {
                    editPrefs[Keys.ACTIVE_HOME_ADDON_ID] = DEFAULT_CATALOG_ADDON_ID
                }
                editPrefs[Keys.DEFAULT_REPO_SEEDED] = true
            }
            appLogger.i(TAG, "Preinstalled default Aperture addons repo ($savedRepoId) with ${DEFAULT_ADDON_SLUGS.size} addons.")
        } catch (e: Exception) {
            appLogger.w(TAG, "Failed to preinstall default Aperture addons repo: ${e.message}")
        }
    }

    suspend fun setActiveCatalogAddonId(addonId: String) {
        context.addonsDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_CATALOG_ADDON_ID] = addonId.trim()
        }
    }

    suspend fun setActiveHomeAddonId(addonId: String) {
        context.addonsDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_HOME_ADDON_ID] = addonId.trim()
        }
    }

    suspend fun getActiveCatalogAddon(): InstalledAddon? {
        val prefs = context.addonsDataStore.data.first()
        val list = decodeAddons(prefs[Keys.INSTALLED_ADDONS_JSON].orEmpty())
        val enabledDirect = list.filter { it.isEnabled && it.manifest.isDirectRestCatalog }
        if (enabledDirect.isEmpty()) return null
        val preferredId = prefs[Keys.ACTIVE_CATALOG_ADDON_ID].orEmpty()
        return enabledDirect.firstOrNull { it.manifest.id == preferredId }
            ?: enabledDirect.first()
    }

    suspend fun getEnabledAddons(): List<InstalledAddon> =
        addons.first().filter { it.isEnabled }

    suspend fun getAddonById(id: String): InstalledAddon? =
        addons.first().firstOrNull { it.manifest.id == id }

    suspend fun installFromUrl(
        rawUrl: String,
        ecosystemHint: String = "",
    ): Result<InstalledAddon> = withContext(Dispatchers.IO) {
        val validUrl = AddonValidator.validateAddonEndpointUrl(rawUrl)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Enter a valid HTTP, HTTPS, or stremio:// addon URL."),
            )

        val candidateUrls = buildList {
            add(validUrl)
            val withoutQuery = validUrl.substringBefore('?').trimEnd('/')
            val hasFileExt = withoutQuery.endsWith(".json", ignoreCase = true) ||
                withoutQuery.endsWith(".js", ignoreCase = true) ||
                withoutQuery.endsWith(".cs3", ignoreCase = true) ||
                withoutQuery.endsWith(".apk", ignoreCase = true)
            if (!hasFileExt) {
                add("$withoutQuery/manifest.json")
            }
        }

        var lastError: Throwable? = null
        for (targetUrl in candidateUrls) {
            val fetchRes = fetchAddonPayload(targetUrl)
            val bytes = fetchRes.getOrNull()
            if (bytes == null) {
                lastError = fetchRes.exceptionOrNull()
            } else {
                val parsed = installFromPayloadBytes(
                    bytes = bytes,
                    sourceUrl = targetUrl,
                    ecosystemHint = ecosystemHint,
                )
                if (parsed.isSuccess || targetUrl == candidateUrls.last()) {
                    return@withContext parsed
                }
                lastError = parsed.exceptionOrNull()
            }
        }

        Result.failure(
            lastError ?: IllegalStateException("Could not fetch addon from URL."),
        )
    }

    private fun fetchAddonPayload(targetUrl: String, maxBytes: Int = MAX_CS3_ARCHIVE_BYTES): Result<ByteArray> {
        val request = Request.Builder()
            .url(targetUrl)
            .header("Accept", "application/json, text/javascript, application/javascript, application/zip, */*")
            .get()
            .build()

        return try {
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return Result.failure(
                        IllegalStateException("Could not fetch addon manifest (HTTP ${resp.code})."),
                    )
                }
                val declaredLen = resp.body?.contentLength() ?: -1L
                if (declaredLen > maxBytes) {
                    return Result.failure(
                        IllegalArgumentException("Addon file exceeds maximum allowed size."),
                    )
                }
                val body = resp.body
                val bytes = if (body == null) {
                    ByteArray(0)
                } else {
                    val maxRead = maxBytes + 1
                    body.source().use { src ->
                        src.request(maxRead.toLong())
                        val size = minOf(src.buffer.size, maxRead.toLong()).toInt()
                        src.buffer.readByteArray(size.toLong())
                    }
                }
                if (bytes.isEmpty() || bytes.size > maxBytes) {
                    return Result.failure(
                        IllegalArgumentException("Addon payload must be between 1 byte and ${maxBytes / 1024} KB."),
                    )
                }
                Result.success(bytes)
            }
        } catch (e: Exception) {
            appLogger.w(TAG, "Failed fetching addon payload: ${e.javaClass.simpleName}")
            Result.failure(
                IllegalStateException(e.message ?: "Network error while fetching addon."),
            )
        }
    }

    suspend fun installFromUri(
        uri: Uri,
        ecosystemHint: String = "",
    ): Result<InstalledAddon> = withContext(Dispatchers.IO) {
        val bytes = try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(4096)
                var total = 0
                while (true) {
                    val read = input.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_CS3_ARCHIVE_BYTES) {
                        return@withContext Result.failure(
                            IllegalArgumentException("Addon file exceeds 4 MB limit."),
                        )
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            } ?: return@withContext Result.failure(
                IllegalArgumentException("Unable to open the selected file."),
            )
        } catch (e: Exception) {
            appLogger.w(TAG, "Failed reading addon file URI: ${e.javaClass.simpleName}")
            return@withContext Result.failure(
                IllegalStateException("Could not read the selected addon file."),
            )
        }

        if (bytes.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Selected addon file is empty."),
            )
        }

        val hintName = uri.lastPathSegment.orEmpty()
        val pseudoSource = if (hintName.endsWith(".js", true) ||
            hintName.endsWith(".cs3", true) ||
            hintName.endsWith(".apk", true)
        ) {
            "https://local.import/${hintName.substringAfterLast('/')}"
        } else {
            ""
        }

        installFromPayloadBytes(
            bytes = bytes,
            sourceUrl = pseudoSource,
            ecosystemHint = ecosystemHint,
            clearPseudoSource = true,
        )
    }

    private suspend fun installFromPayloadBytes(
        bytes: ByteArray,
        sourceUrl: String,
        ecosystemHint: String,
        clearPseudoSource: Boolean = false,
    ): Result<InstalledAddon> {
        val effectiveSourceUrl = if (clearPseudoSource) "" else sourceUrl
        if (isZipArchive(bytes)) {
            val cleanName = sourceUrl.substringAfterLast('/').substringBefore('?')
            val isApkArchive = cleanName.endsWith(".apk", ignoreCase = true)
            val defaultEco = when {
                ecosystemHint.isNotBlank() -> ecosystemHint
                isApkArchive -> AddonEcosystem.OTHERS.key
                else -> AddonEcosystem.CLOUDSTREAM.key
            }
            val cs3Json = extractCs3MetadataJson(bytes)
                ?: buildFallbackArchiveManifestJson(cleanName, defaultEco, isApkArchive)
            val parsedArchive = AddonManifestParser.parse(
                rawJson = cs3Json,
                sourceUrl = sourceUrl,
                json = json,
                ecosystemHint = defaultEco,
            ).getOrElse { return Result.failure(it) }

            val entryFormat = if (isApkArchive) "apk" else "cs3"
            val markedProviders = parsedArchive.resolvedProviders.map { p ->
                p.copy(
                    format = entryFormat,
                    sourceUrl = p.sourceUrl.ifBlank { effectiveSourceUrl },
                )
            }
            val finalManifest = parsedArchive.copy(
                ecosystem = defaultEco,
                providers = markedProviders,
            )
            return saveInstalledManifest(finalManifest, effectiveSourceUrl)
        }

        if (bytes.size > AddonValidator.MAX_MANIFEST_BYTES) {
            return Result.failure(
                IllegalArgumentException("Addon manifest/script exceeds 8 MB limit."),
            )
        }

        val rawText = bytes.toString(Charsets.UTF_8)
        return installFromJson(
            rawJson = rawText,
            sourceUrl = sourceUrl,
            ecosystemHint = ecosystemHint,
            clearSourceUrl = clearPseudoSource,
        )
    }

    suspend fun installFromJson(
        rawJson: String,
        sourceUrl: String = "",
        ecosystemHint: String = "",
        clearSourceUrl: Boolean = false,
    ): Result<InstalledAddon> = withContext(Dispatchers.IO) {
        var validated = AddonManifestParser.parse(
            rawJson = rawJson,
            sourceUrl = sourceUrl,
            json = json,
            ecosystemHint = ecosystemHint,
        ).getOrElse { err ->
            return@withContext Result.failure(err)
        }

        // If this is a CloudStream / multi-list repository with pluginLists, resolve those provider lists now
        if (validated.pluginLists.isNotEmpty()) {
            val aggregatedProviders = mutableListOf<AddonProviderEntry>()
            aggregatedProviders.addAll(validated.providers)
            validated.pluginLists.take(MAX_PLUGIN_LISTS).forEach { listUrl ->
                val listBytes = fetchAddonPayload(listUrl, maxBytes = AddonValidator.MAX_MANIFEST_BYTES).getOrNull()
                    ?: return@forEach
                val listText = listBytes.toString(Charsets.UTF_8)
                AddonManifestParser.parse(
                    rawJson = listText,
                    sourceUrl = listUrl,
                    json = json,
                    ecosystemHint = validated.ecosystem,
                ).getOrNull()?.let { parsedList ->
                    aggregatedProviders.addAll(parsedList.providers)
                }
            }
            if (aggregatedProviders.isNotEmpty()) {
                validated = validated.copy(
                    providers = aggregatedProviders.distinctBy {
                        it.id.ifBlank { it.name.lowercase(Locale.ROOT) }
                    },
                )
            }
        }

        val savedUrl = if (clearSourceUrl) "" else sourceUrl
        saveInstalledManifest(validated, savedUrl)
    }

    private suspend fun saveInstalledManifest(
        validated: AddonManifest,
        sourceUrl: String,
        overwriteCachedScripts: Boolean = false,
    ): Result<InstalledAddon> {
        val now = System.currentTimeMillis()
        var prefetchedCount = 0
        val compactedProviders = validated.providers.map { prov ->
            val savedInline = if (prov.inlineScript.isNotBlank()) {
                runCatching {
                    scriptStore.saveScript(validated.id, prov.id, prov.inlineScript)
                    prov.copy(inlineScript = "")
                }.getOrDefault(prov)
            } else {
                prov
            }
            val shouldPrefetch = prefetchedCount < MAX_PREFETCH_SCRIPTS &&
                savedInline.isEnabled &&
                (savedInline.format.equals("js", ignoreCase = true) ||
                    savedInline.scriptFormat in setOf("zangetsu", "nuvio", "sora", "seanime", "lnreader")) &&
                savedInline.sourceUrl.isNotBlank() &&
                (overwriteCachedScripts || scriptStore.readScript(validated.id, savedInline.id).isNullOrBlank())
            if (shouldPrefetch) {
                prefetchedCount++
                val safeUrl = AddonValidator.validateAddonEndpointUrl(savedInline.sourceUrl)
                if (safeUrl != null) {
                    val bytes = fetchAddonPayload(safeUrl, maxBytes = AddonValidator.MAX_INLINE_SCRIPT_CHARS).getOrNull()
                    val code = bytes?.toString(Charsets.UTF_8)
                    if (!code.isNullOrBlank() && code.length <= AddonValidator.MAX_INLINE_SCRIPT_CHARS) {
                        runCatching { scriptStore.saveScript(validated.id, savedInline.id, code) }
                    }
                }
            }
            savedInline
        }
        val compactedExtractors = validated.extractors.map { ext ->
            val savedInline = if (ext.inlineScript.isNotBlank()) {
                runCatching {
                    scriptStore.saveExtractorScript(validated.id, ext.id, ext.inlineScript)
                    ext.copy(inlineScript = "")
                }.getOrDefault(ext)
            } else {
                ext
            }
            val shouldPrefetch = prefetchedCount < MAX_PREFETCH_SCRIPTS &&
                savedInline.sourceUrl.isNotBlank() &&
                (overwriteCachedScripts || scriptStore.readExtractorScript(validated.id, savedInline.id).isNullOrBlank())
            if (shouldPrefetch) {
                prefetchedCount++
                val safeUrl = AddonValidator.validateAddonEndpointUrl(savedInline.sourceUrl)
                if (safeUrl != null) {
                    val bytes = fetchAddonPayload(safeUrl, maxBytes = AddonValidator.MAX_INLINE_SCRIPT_CHARS).getOrNull()
                    val code = bytes?.toString(Charsets.UTF_8)
                    if (!code.isNullOrBlank() && code.length <= AddonValidator.MAX_INLINE_SCRIPT_CHARS) {
                        runCatching { scriptStore.saveExtractorScript(validated.id, savedInline.id, code) }
                    }
                }
            }
            savedInline
        }
        val compactedManifest = validated.copy(
            providers = compactedProviders,
            extractors = compactedExtractors,
        )
        val entry = InstalledAddon(
            manifest = compactedManifest,
            sourceUrl = sourceUrl,
            isEnabled = true,
            installedAtMs = now,
            lastRefreshedAtMs = now,
        )

        upsertAddon(entry)
        appLogger.i(
            TAG,
            "Installed addon '${validated.id}' v${validated.version} (${validated.resolvedEcosystem.displayName} / ${validated.type}, ${validated.resolvedProviders.size} providers, prefetched $prefetchedCount scripts)",
        )
        return Result.success(entry)
    }

    suspend fun refreshAddon(addonId: String): Result<InstalledAddon> {
        val existing = getAddonById(addonId)
            ?: return Result.failure(IllegalArgumentException("Addon not found."))
        if (existing.sourceUrl.isBlank()) {
            return Result.failure(IllegalArgumentException("This addon was imported locally and has no remote URL to refresh."))
        }
        val previousDisabledIds = existing.manifest.resolvedProviders
            .filter { !it.isEnabled }
            .map { it.id }
            .toSet()
        return installFromUrl(
            rawUrl = existing.sourceUrl,
            ecosystemHint = existing.manifest.ecosystem,
        ).map { updated ->
            val preservedProviders = updated.manifest.resolvedProviders.map { prov ->
                if (prov.id in previousDisabledIds) prov.copy(isEnabled = false) else prov
            }
            val merged = updated.copy(
                manifest = updated.manifest.copy(providers = preservedProviders),
                isEnabled = existing.isEnabled,
                installedAtMs = existing.installedAtMs,
            )
            // Force overwrite cached remote JS scripts so updates on GitHub take effect immediately.
            saveInstalledManifest(merged.manifest, merged.sourceUrl, overwriteCachedScripts = true)
            upsertAddon(merged)
            merged
        }
    }

    suspend fun setAddonEnabled(addonId: String, enabled: Boolean) {
        context.addonsDataStore.edit { prefs ->
            val current = decodeAddons(prefs[Keys.INSTALLED_ADDONS_JSON].orEmpty())
            val updated = current.map { addon ->
                if (addon.manifest.id == addonId) addon.copy(isEnabled = enabled) else addon
            }
            prefs[Keys.INSTALLED_ADDONS_JSON] = encodeAddons(updated)
            if (!enabled && prefs[Keys.ACTIVE_CATALOG_ADDON_ID] == addonId) {
                prefs[Keys.ACTIVE_CATALOG_ADDON_ID] = updated
                    .firstOrNull { it.isEnabled && it.manifest.isDirectRestCatalog }
                    ?.manifest?.id.orEmpty()
            } else if (enabled) {
                val target = updated.firstOrNull { it.manifest.id == addonId }
                if (target != null && target.manifest.isDirectRestCatalog &&
                    prefs[Keys.ACTIVE_CATALOG_ADDON_ID].isNullOrBlank()
                ) {
                    prefs[Keys.ACTIVE_CATALOG_ADDON_ID] = addonId
                }
            }
            if (!enabled && prefs[Keys.ACTIVE_HOME_ADDON_ID] == addonId) {
                prefs[Keys.ACTIVE_HOME_ADDON_ID] = updated
                    .firstOrNull { it.isEnabled && it.manifest.isDirectRestCatalog }
                    ?.manifest?.id
                    ?: updated.firstOrNull { it.isEnabled }?.manifest?.id.orEmpty()
            } else if (enabled && prefs[Keys.ACTIVE_HOME_ADDON_ID].isNullOrBlank()) {
                prefs[Keys.ACTIVE_HOME_ADDON_ID] = addonId
            }
        }
    }

    suspend fun setProviderEnabled(addonId: String, providerId: String, enabled: Boolean) {
        context.addonsDataStore.edit { prefs ->
            val current = decodeAddons(prefs[Keys.INSTALLED_ADDONS_JSON].orEmpty())
            val updated = current.map { addon ->
                if (addon.manifest.id != addonId) {
                    addon
                } else {
                    val baseProviders = addon.manifest.resolvedProviders
                    val nextProviders = baseProviders.map { prov ->
                        if (prov.id == providerId) prov.copy(isEnabled = enabled) else prov
                    }
                    addon.copy(
                        manifest = addon.manifest.copy(providers = nextProviders),
                    )
                }
            }
            prefs[Keys.INSTALLED_ADDONS_JSON] = encodeAddons(updated)
        }
    }

    suspend fun setAllProvidersEnabled(addonId: String, enabled: Boolean) {
        context.addonsDataStore.edit { prefs ->
            val current = decodeAddons(prefs[Keys.INSTALLED_ADDONS_JSON].orEmpty())
            val updated = current.map { addon ->
                if (addon.manifest.id != addonId) {
                    addon
                } else {
                    val nextProviders = addon.manifest.resolvedProviders.map { prov ->
                        prov.copy(isEnabled = enabled)
                    }
                    addon.copy(
                        manifest = addon.manifest.copy(providers = nextProviders),
                    )
                }
            }
            prefs[Keys.INSTALLED_ADDONS_JSON] = encodeAddons(updated)
        }
    }

    suspend fun removeAddon(addonId: String) {
        scriptStore.deleteScriptsForAddon(addonId)
        context.addonsDataStore.edit { prefs ->
            val current = decodeAddons(prefs[Keys.INSTALLED_ADDONS_JSON].orEmpty())
            val updated = current.filterNot { it.manifest.id == addonId }
            prefs[Keys.INSTALLED_ADDONS_JSON] = encodeAddons(updated)
            if (prefs[Keys.ACTIVE_CATALOG_ADDON_ID] == addonId) {
                prefs[Keys.ACTIVE_CATALOG_ADDON_ID] = updated
                    .firstOrNull { it.isEnabled && it.manifest.isDirectRestCatalog }
                    ?.manifest?.id.orEmpty()
            }
            if (prefs[Keys.ACTIVE_HOME_ADDON_ID] == addonId) {
                prefs[Keys.ACTIVE_HOME_ADDON_ID] = updated
                    .firstOrNull { it.isEnabled && it.manifest.isDirectRestCatalog }
                    ?.manifest?.id
                    ?: updated.firstOrNull { it.isEnabled }?.manifest?.id.orEmpty()
            }
        }
        appLogger.i(TAG, "Removed addon '$addonId'")
    }

    private suspend fun upsertAddon(entry: InstalledAddon) {
        context.addonsDataStore.edit { prefs ->
            val current = decodeAddons(prefs[Keys.INSTALLED_ADDONS_JSON].orEmpty())
            val existingIdx = current.indexOfFirst { it.manifest.id == entry.manifest.id }
            val updated = if (existingIdx >= 0) {
                val previous = current[existingIdx]
                current.toMutableList().apply {
                    this[existingIdx] = entry.copy(
                        installedAtMs = previous.installedAtMs.takeIf { it > 0L } ?: entry.installedAtMs,
                        repositoryId = entry.repositoryId.ifBlank { previous.repositoryId },
                        preferredLanguage = entry.preferredLanguage.ifBlank { previous.preferredLanguage },
                        availableUpdateVersion = "",
                    )
                }
            } else {
                current + entry
            }
            prefs[Keys.INSTALLED_ADDONS_JSON] = encodeAddons(updated)
        }
    }

    suspend fun fetchRepositoryFromUrl(
        rawUrl: String,
        ecosystemHint: String = "",
    ): Result<SavedAddonRepository> = withContext(Dispatchers.IO) {
        val validUrl = AddonValidator.validateAddonEndpointUrl(rawUrl)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Enter a valid HTTP, HTTPS, or stremio:// repository URL."),
            )

        val candidateUrls = buildList {
            add(validUrl)
            val withoutQuery = validUrl.substringBefore('?').trimEnd('/')
            val hasFileExt = withoutQuery.endsWith(".json", ignoreCase = true) ||
                withoutQuery.endsWith(".js", ignoreCase = true) ||
                withoutQuery.endsWith(".cs3", ignoreCase = true) ||
                withoutQuery.endsWith(".apk", ignoreCase = true)
            if (!hasFileExt) {
                add("$withoutQuery/manifest.json")
                add("$withoutQuery/repo.json")
                add("$withoutQuery/index.json")
                add("$withoutQuery/index.min.json")
            }
        }

        var lastError: Throwable? = null
        for (targetUrl in candidateUrls) {
            val bytes = fetchAddonPayload(targetUrl).getOrElse {
                lastError = it
                null
            } ?: continue
            if (bytes.size > AddonValidator.MAX_MANIFEST_BYTES && !isZipArchive(bytes)) {
                lastError = IllegalArgumentException("Repository manifest exceeds 8 MB limit.")
                continue
            }
            val rawText = if (isZipArchive(bytes)) {
                val cleanName = targetUrl.substringAfterLast('/').substringBefore('?')
                val isApk = cleanName.endsWith(".apk", ignoreCase = true)
                val eco = ecosystemHint.ifBlank { if (isApk) AddonEcosystem.OTHERS.key else AddonEcosystem.CLOUDSTREAM.key }
                extractCs3MetadataJson(bytes) ?: buildFallbackArchiveManifestJson(cleanName, eco, isApk)
            } else {
                bytes.toString(Charsets.UTF_8)
            }
            val parsed = parseAndSaveRepository(
                rawJson = rawText,
                sourceUrl = targetUrl,
                ecosystemHint = ecosystemHint,
            )
            if (parsed.isSuccess || targetUrl == candidateUrls.last()) {
                return@withContext parsed
            }
            lastError = parsed.exceptionOrNull()
        }

        Result.failure(lastError ?: IllegalStateException("Could not fetch repository from URL."))
    }

    suspend fun fetchRepositoryFromJson(
        rawJson: String,
        sourceUrl: String = "",
        ecosystemHint: String = "",
    ): Result<SavedAddonRepository> = withContext(Dispatchers.IO) {
        parseAndSaveRepository(
            rawJson = rawJson,
            sourceUrl = sourceUrl,
            ecosystemHint = ecosystemHint,
        )
    }

    suspend fun fetchRepositoryFromUri(
        uri: Uri,
        ecosystemHint: String = "",
    ): Result<SavedAddonRepository> = withContext(Dispatchers.IO) {
        val bytes = try {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to open selected file."))
        } catch (e: Exception) {
            return@withContext Result.failure(IllegalStateException("Could not read selected file."))
        }
        if (bytes.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Selected file is empty."))
        }
        val cleanName = uri.lastPathSegment.orEmpty().substringAfterLast('/')
        val isApk = cleanName.endsWith(".apk", ignoreCase = true)
        val rawText = if (isZipArchive(bytes)) {
            val eco = ecosystemHint.ifBlank { if (isApk) AddonEcosystem.OTHERS.key else AddonEcosystem.CLOUDSTREAM.key }
            extractCs3MetadataJson(bytes) ?: buildFallbackArchiveManifestJson(cleanName, eco, isApk)
        } else {
            if (bytes.size > AddonValidator.MAX_MANIFEST_BYTES) {
                return@withContext Result.failure(IllegalArgumentException("File exceeds 8 MB limit."))
            }
            bytes.toString(Charsets.UTF_8)
        }
        parseAndSaveRepository(
            rawJson = rawText,
            sourceUrl = "",
            ecosystemHint = ecosystemHint,
        )
    }

    private suspend fun parseAndSaveRepository(
        rawJson: String,
        sourceUrl: String,
        ecosystemHint: String,
    ): Result<SavedAddonRepository> {
        var validated = AddonManifestParser.parse(
            rawJson = rawJson,
            sourceUrl = sourceUrl,
            json = json,
            ecosystemHint = ecosystemHint,
        ).getOrElse { return Result.failure(it) }

        if (validated.pluginLists.isNotEmpty()) {
            val aggregated = mutableListOf<AddonProviderEntry>()
            aggregated.addAll(validated.providers)
            validated.pluginLists.take(MAX_PLUGIN_LISTS).forEach { listUrl ->
                val listBytes = fetchAddonPayload(listUrl, maxBytes = AddonValidator.MAX_MANIFEST_BYTES).getOrNull()
                    ?: return@forEach
                AddonManifestParser.parse(
                    rawJson = listBytes.toString(Charsets.UTF_8),
                    sourceUrl = listUrl,
                    json = json,
                    ecosystemHint = validated.ecosystem,
                ).getOrNull()?.let { parsedList ->
                    aggregated.addAll(parsedList.providers)
                }
            }
            if (aggregated.isNotEmpty()) {
                validated = validated.copy(
                    providers = aggregated.distinctBy { it.id.ifBlank { it.name.lowercase(Locale.ROOT) } },
                )
            }
        }

        val now = System.currentTimeMillis()
        val resolvedProviders = validated.resolvedProviders
        val repo = SavedAddonRepository(
            id = validated.id,
            name = AddonHubConfig.displayNameFor(validated),
            url = sourceUrl,
            ecosystem = validated.ecosystem,
            description = validated.description,
            logoUrl = validated.logoUrl,
            providers = resolvedProviders,
            manifest = validated,
            addedAtMs = now,
            lastFetchedAtMs = now,
        )

        context.addonsDataStore.edit { prefs ->
            val current = decodeRepositories(prefs[Keys.SAVED_REPOSITORIES_JSON].orEmpty())
            val idx = current.indexOfFirst { it.id == repo.id || (repo.url.isNotBlank() && it.url == repo.url) }
            val updated = if (idx >= 0) {
                val prev = current[idx]
                current.toMutableList().apply {
                    this[idx] = repo.copy(addedAtMs = prev.addedAtMs.takeIf { it > 0L } ?: now)
                }
            } else {
                current + repo
            }
            prefs[Keys.SAVED_REPOSITORIES_JSON] = encodeRepositories(updated)
        }
        appLogger.i(TAG, "Fetched repository '${repo.name}' (${resolvedProviders.size} providers)")
        return Result.success(repo)
    }

    suspend fun refreshRepository(repoId: String): Result<SavedAddonRepository> {
        val existing = repositories.first().firstOrNull { it.id == repoId }
            ?: return Result.failure(IllegalArgumentException("Repository not found."))
        if (existing.url.isBlank()) {
            return Result.failure(IllegalArgumentException("Locally imported repository has no remote URL."))
        }
        return fetchRepositoryFromUrl(existing.url, existing.ecosystem)
    }

    suspend fun removeRepository(repoId: String) {
        context.addonsDataStore.edit { prefs ->
            val current = decodeRepositories(prefs[Keys.SAVED_REPOSITORIES_JSON].orEmpty())
            prefs[Keys.SAVED_REPOSITORIES_JSON] = encodeRepositories(current.filterNot { it.id == repoId })
        }
    }

    suspend fun installSelectedProvidersFromRepository(
        repoId: String,
        selectedProviderIds: Set<String>,
        preferredLanguage: String = "",
    ): Result<InstalledAddon> = withContext(Dispatchers.IO) {
        if (selectedProviderIds.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Select at least one provider to install."))
        }
        val repo = repositories.first().firstOrNull { it.id == repoId }
            ?: return@withContext Result.failure(IllegalArgumentException("Repository not found."))
        val baseManifest = repo.manifest
            ?: return@withContext Result.failure(IllegalArgumentException("Repository manifest is missing."))

        val chosenProviders = repo.providers.filter { it.id in selectedProviderIds }
        if (chosenProviders.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No matching providers found in repository."))
        }

        val cleanLang = preferredLanguage.trim().lowercase(Locale.ROOT)
        val (manifestEntries, directProviderEntries) = chosenProviders.partition { prov ->
            val cleanUrl = prov.sourceUrl.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
            cleanUrl.endsWith(".json") && prov.sourceUrl.isNotBlank()
        }

        var lastInstalled: InstalledAddon? = null
        var lastError: Throwable? = null

        for (entry in manifestEntries) {
            val installRes = installFromUrl(
                rawUrl = entry.sourceUrl,
                ecosystemHint = repo.ecosystem,
            )
            installRes.onSuccess { addon ->
                val enriched = addon.copy(
                    repositoryId = repo.id,
                    preferredLanguage = cleanLang.ifBlank { addon.preferredLanguage },
                )
                upsertAddon(enriched)
                lastInstalled = enriched
            }.onFailure { err ->
                lastError = err
            }
        }

        if (directProviderEntries.isNotEmpty()) {
            val normalizedProviders = directProviderEntries.map { prov ->
                val langs = if (cleanLang.isNotEmpty() && prov.languages.none { it.equals(cleanLang, true) }) {
                    (listOf(cleanLang) + prov.languages).distinct()
                } else {
                    prov.languages
                }
                prov.copy(isEnabled = true, languages = langs)
            }

            val existingAddon = getAddonById(baseManifest.id)
            val mergedProviders = if (existingAddon != null) {
                val existingById = existingAddon.manifest.resolvedProviders.associateBy { it.id }
                (existingById + normalizedProviders.associateBy { it.id }).values.toList()
            } else {
                normalizedProviders
            }

            val finalManifest = baseManifest.copy(providers = mergedProviders)
            val now = System.currentTimeMillis()
            val entry = InstalledAddon(
                manifest = finalManifest,
                sourceUrl = repo.url,
                isEnabled = existingAddon?.isEnabled ?: true,
                installedAtMs = existingAddon?.installedAtMs?.takeIf { it > 0L } ?: now,
                lastRefreshedAtMs = now,
                repositoryId = repo.id,
                preferredLanguage = cleanLang.ifBlank { existingAddon?.preferredLanguage.orEmpty() },
            )
            upsertAddon(entry)
            lastInstalled = entry
        }

        val finalEntry = lastInstalled
        if (finalEntry != null) {
            Result.success(finalEntry)
        } else {
            Result.failure(lastError ?: IllegalStateException("Could not install selected addon."))
        }
    }

    suspend fun setAddonPreferredLanguage(addonId: String, language: String) {
        val cleanLang = language.trim().lowercase(Locale.ROOT)
        context.addonsDataStore.edit { prefs ->
            val current = decodeAddons(prefs[Keys.INSTALLED_ADDONS_JSON].orEmpty())
            val updated = current.map { addon ->
                if (addon.manifest.id == addonId) addon.copy(preferredLanguage = cleanLang) else addon
            }
            prefs[Keys.INSTALLED_ADDONS_JSON] = encodeAddons(updated)
        }
    }

    suspend fun reorderAddons(orderedIds: List<String>) {
        context.addonsDataStore.edit { prefs ->
            val current = decodeAddons(prefs[Keys.INSTALLED_ADDONS_JSON].orEmpty())
            val byId = current.associateBy { it.manifest.id }
            val reordered = buildList {
                orderedIds.forEach { id -> byId[id]?.let(::add) }
                current.forEach { addon ->
                    if (addon.manifest.id !in orderedIds) add(addon)
                }
            }
            prefs[Keys.INSTALLED_ADDONS_JSON] = encodeAddons(reordered)
        }
    }

    suspend fun moveAddon(addonId: String, direction: Int) {
        context.addonsDataStore.edit { prefs ->
            val current = decodeAddons(prefs[Keys.INSTALLED_ADDONS_JSON].orEmpty()).toMutableList()
            val idx = current.indexOfFirst { it.manifest.id == addonId }
            if (idx < 0) return@edit
            val targetIdx = (idx + direction).coerceIn(0, current.lastIndex)
            if (targetIdx == idx) return@edit
            val item = current.removeAt(idx)
            current.add(targetIdx, item)
            prefs[Keys.INSTALLED_ADDONS_JSON] = encodeAddons(current)
        }
    }

    suspend fun checkForAddonUpdates(): Result<Int> = withContext(Dispatchers.IO) {
        val current = addons.first()
        var updatesFound = 0
        val updatedList = current.map { addon ->
            if (addon.sourceUrl.isBlank()) return@map addon
            val remoteManifest = fetchRemoteManifestOnly(addon.sourceUrl, addon.manifest.ecosystem)
                ?: return@map addon
            val hasUpdate = remoteManifest.version.isNotBlank() &&
                remoteManifest.version != addon.manifest.version
            if (hasUpdate) {
                updatesFound++
                addon.copy(availableUpdateVersion = remoteManifest.version)
            } else {
                addon.copy(availableUpdateVersion = "")
            }
        }
        context.addonsDataStore.edit { prefs ->
            prefs[Keys.INSTALLED_ADDONS_JSON] = encodeAddons(updatedList)
        }
        Result.success(updatesFound)
    }

    suspend fun updateAllPendingAddons(): Result<Int> = withContext(Dispatchers.IO) {
        val targets = addons.first().filter {
            it.sourceUrl.isNotBlank() && it.availableUpdateVersion.isNotBlank()
        }
        var updatedCount = 0
        targets.forEach { addon ->
            if (refreshAddon(addon.manifest.id).isSuccess) {
                updatedCount++
            }
        }
        Result.success(updatedCount)
    }

    private fun fetchRemoteManifestOnly(sourceUrl: String, ecosystemHint: String): AddonManifest? {
        val bytes = fetchAddonPayload(sourceUrl, maxBytes = AddonValidator.MAX_MANIFEST_BYTES).getOrNull()
            ?: return null
        val text = if (isZipArchive(bytes)) extractCs3MetadataJson(bytes) else bytes.toString(Charsets.UTF_8)
        if (text.isNullOrBlank()) return null
        return AddonManifestParser.parse(
            rawJson = text,
            sourceUrl = sourceUrl,
            json = json,
            ecosystemHint = ecosystemHint,
        ).getOrNull()
    }

    suspend fun testAddon(
        addonId: String,
        mode: AddonTestMode = AddonTestMode.BASIC,
        query: String = "Chainsaw Man",
    ): AddonTestResult = withContext(Dispatchers.IO) {
        val addon = getAddonById(addonId)
            ?: return@withContext AddonTestResult(
                addonId = addonId,
                addonName = addonId,
                isSuccess = false,
                mode = mode,
                message = "Addon not found.",
            )
        val manifest = addon.manifest
        val displayName = AddonHubConfig.displayNameFor(manifest)
        val caps = buildList {
            if (manifest.isDirectRestCatalog || manifest.stremioCatalogs.isNotEmpty() || "catalog" in manifest.capabilities || manifest.endpoints.trendingPath.isNotBlank() || manifest.endpoints.homePath.isNotBlank()) add("Catalog")
            if (manifest.supportsStremioMeta || manifest.endpoints.detailPath.isNotBlank() || "meta" in manifest.capabilities) add("Metadata")
            if (manifest.supportsStreamResolution) add("Stream")
            if (manifest.supportsStremioSubtitles || "subtitles" in manifest.capabilities) add("Subtitles")
            if (manifest.endpoints.searchPath.isNotBlank() || manifest.stremioCatalogs.any { it.supportsSearch }) add("Search")
            if (manifest.isEmbedOnly) add("Embed")
        }.distinct()
        val providers = manifest.resolvedProviders
        val enabledCount = providers.count { it.isEnabled }
        val cleanQuery = query.trim().ifBlank { "Chainsaw Man" }

        val startNs = System.nanoTime()
        return@withContext try {
            when {
                manifest.isDirectRestCatalog -> testDirectRestAddon(
                    manifest = manifest,
                    displayName = displayName,
                    caps = caps,
                    enabledCount = enabledCount,
                    totalCount = providers.size,
                    mode = mode,
                    cleanQuery = cleanQuery,
                    startNs = startNs,
                )
                manifest.isStremioHttp -> testStremioAddon(
                    manifest = manifest,
                    displayName = displayName,
                    caps = caps,
                    enabledCount = enabledCount,
                    totalCount = providers.size,
                    mode = mode,
                    cleanQuery = cleanQuery,
                    startNs = startNs,
                )
                manifest.isProviderRepo -> testProviderRepoAddon(
                    addon = addon,
                    displayName = displayName,
                    caps = caps,
                    enabledCount = enabledCount,
                    totalCount = providers.size,
                    mode = mode,
                    startNs = startNs,
                )
                else -> testRestEmbedAddon(
                    addon = addon,
                    displayName = displayName,
                    caps = caps,
                    enabledCount = enabledCount,
                    totalCount = providers.size,
                    mode = mode,
                    cleanQuery = cleanQuery,
                    startNs = startNs,
                )
            }
        } catch (e: Exception) {
            val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            AddonTestResult(
                addonId = manifest.id,
                addonName = displayName,
                isSuccess = false,
                latencyMs = latencyMs,
                capabilities = caps,
                enabledProviders = enabledCount,
                totalProviders = providers.size,
                message = e.message ?: e.javaClass.simpleName,
                mode = mode,
            )
        }
    }

    private fun testDirectRestAddon(
        manifest: AddonManifest,
        displayName: String,
        caps: List<String>,
        enabledCount: Int,
        totalCount: Int,
        mode: AddonTestMode,
        cleanQuery: String,
        startNs: Long,
    ): AddonTestResult {
        val apiBase = manifest.baseUrl.trim().trimEnd('/')
        val homePath = manifest.endpoints.homePath.trim().ifBlank { "/home" }
        val searchPath = manifest.endpoints.searchPath.trim().ifBlank { "/subject/search" }
        val embedHost = AddonValidator.extractHost(manifest.endpoints.embedPageTemplate)
        val apiHost = AddonValidator.extractHost(apiBase)
        val cleanHosts = manifest.allowedEmbedHosts
            .map { it.trim().lowercase(Locale.ROOT).trimEnd('.') }
            .filter { it.isNotEmpty() }
            .distinct()
        val hostPool = cleanHosts
            .filter { it != embedHost && it != apiHost }
            .ifEmpty { cleanHosts.filter { it != embedHost } }
            .ifEmpty { listOfNotNull(apiHost) }

        val tzId = TimeZone.getDefault().id
        val userAgent = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
        var lastStatus: Int? = null
        var lastErr = "No reachable host"

        for (rawHost in hostPool.ifEmpty { listOf("") }) {
            val host = rawHost.removePrefix("https://").removePrefix("http://").trimEnd('/')
            val encHost = java.net.URLEncoder.encode(host, "UTF-8")
            val homeUrl = if (host.isNotBlank()) "$apiBase$homePath?host=$encHost" else "$apiBase$homePath"
            val reqBuilder = Request.Builder()
                .url(homeUrl)
                .header("User-Agent", userAgent)
                .header("X-Client-Info", """{"timezone":"$tzId"}""")
                .header("X-Request-Lang", "en")
                .header("Accept", "application/json")
                .get()
            if (host.isNotBlank()) {
                reqBuilder.header("Referer", "https://$host/")
                reqBuilder.header("Origin", "https://$host")
            }

            try {
                val (homeOk, homeCode, token) = httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    val xUser = resp.header("x-user")
                    val headerTok = if (!xUser.isNullOrBlank()) {
                        runCatching {
                            json.parseToJsonElement(xUser).jsonObject["token"]?.jsonPrimitive?.content.orEmpty()
                        }.getOrDefault("")
                    } else ""
                    val cookieTok = if (headerTok.isBlank()) {
                        resp.headers("set-cookie").firstNotNullOfOrNull { c ->
                            Regex("token=([^;]+)").find(c)?.groupValues?.getOrNull(1)
                        }.orEmpty()
                    } else ""
                    Triple(resp.isSuccessful, resp.code, headerTok.ifBlank { cookieTok })
                }
                lastStatus = homeCode
                if (!homeOk) {
                    lastErr = "Home returned HTTP $homeCode"
                    continue
                }
                if (mode == AddonTestMode.PING) {
                    val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                    return AddonTestResult(
                        addonId = manifest.id,
                        addonName = displayName,
                        isSuccess = true,
                        httpStatus = homeCode,
                        latencyMs = latencyMs,
                        capabilities = caps,
                        enabledProviders = enabledCount,
                        totalProviders = totalCount,
                        message = "Aperture API reachable (HTTP $homeCode) • ${latencyMs}ms",
                        mode = mode,
                    )
                }

                // BASIC / FULL: verify authenticated search endpoint via POST (matching MediaRepository.search)
                val searchUrl = if (host.isNotBlank()) "$apiBase$searchPath?host=$encHost" else "$apiBase$searchPath"
                val payload = """{"keyword":${kotlinx.serialization.json.JsonPrimitive(cleanQuery)},"page":1,"perPage":5}"""
                val searchReqBuilder = Request.Builder()
                    .url(searchUrl)
                    .header("User-Agent", userAgent)
                    .header("X-Client-Info", """{"timezone":"$tzId"}""")
                    .header("X-Request-Lang", "en")
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/json")
                    .post(payload.toRequestBody("application/json".toMediaType()))
                if (host.isNotBlank()) {
                    searchReqBuilder.header("Referer", "https://$host/")
                    searchReqBuilder.header("Origin", "https://$host")
                }
                if (token.isNotBlank()) {
                    searchReqBuilder.header("Authorization", "Bearer $token")
                }
                httpClient.newCall(searchReqBuilder.build()).execute().use { sResp ->
                    val sBody = sResp.body?.string().orEmpty()
                    val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                    val ok = sResp.isSuccessful && sBody.isNotBlank()
                    val msg = if (ok) {
                        if (mode == AddonTestMode.FULL) {
                            "Full query \"$cleanQuery\" passed (HTTP ${sResp.code}, ${sBody.length} B)"
                        } else {
                            "Aperture API & search working (HTTP ${sResp.code})"
                        }
                    } else {
                        "Search endpoint returned HTTP ${sResp.code}"
                    }
                    return AddonTestResult(
                        addonId = manifest.id,
                        addonName = displayName,
                        isSuccess = ok,
                        httpStatus = sResp.code,
                        latencyMs = latencyMs,
                        capabilities = caps,
                        enabledProviders = enabledCount,
                        totalProviders = totalCount,
                        message = "$msg • ${latencyMs}ms",
                        mode = mode,
                    )
                }
            } catch (e: Exception) {
                lastErr = e.message ?: e.javaClass.simpleName
            }
        }

        val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        return AddonTestResult(
            addonId = manifest.id,
            addonName = displayName,
            isSuccess = false,
            httpStatus = lastStatus,
            latencyMs = latencyMs,
            capabilities = caps,
            enabledProviders = enabledCount,
            totalProviders = totalCount,
            message = "$lastErr • ${latencyMs}ms",
            mode = mode,
        )
    }

    private fun testStremioAddon(
        manifest: AddonManifest,
        displayName: String,
        caps: List<String>,
        enabledCount: Int,
        totalCount: Int,
        mode: AddonTestMode,
        cleanQuery: String,
        startNs: Long,
    ): AddonTestResult {
        val base = manifest.baseUrl.trimEnd('/')
        val manifestUrl = "$base/manifest.json"
        val req = Request.Builder()
            .url(manifestUrl)
            .header("Accept", "application/json, */*")
            .get()
            .build()
        return httpClient.newCall(req).execute().use { resp ->
            val manifestBody = resp.body?.string().orEmpty()
            var finalOk = resp.isSuccessful && manifestBody.isNotBlank()
            var finalStatus = resp.code
            var msg = if (finalOk) "Stremio manifest reachable (HTTP ${resp.code})" else "Manifest returned HTTP ${resp.code}"

            if (finalOk && mode != AddonTestMode.PING && manifest.stremioCatalogs.isNotEmpty()) {
                val cat = manifest.stremioCatalogs.firstOrNull { mode == AddonTestMode.FULL && it.supportsSearch }
                    ?: manifest.stremioCatalogs.firstOrNull { !it.requiresSearch }
                    ?: manifest.stremioCatalogs.first()
                val encQuery = java.net.URLEncoder.encode(cleanQuery, "UTF-8").replace("+", "%20")
                val catUrl = if (cat.requiresSearch || (mode == AddonTestMode.FULL && cat.supportsSearch)) {
                    "$base/catalog/${cat.type}/${cat.id}/search=$encQuery.json"
                } else {
                    "$base/catalog/${cat.type}/${cat.id}.json"
                }
                val catReq = Request.Builder()
                    .url(catUrl)
                    .header("Accept", "application/json, */*")
                    .get()
                    .build()
                httpClient.newCall(catReq).execute().use { cResp ->
                    val cBody = cResp.body?.string().orEmpty()
                    finalStatus = cResp.code
                    finalOk = cResp.isSuccessful && cBody.isNotBlank()
                    msg = if (finalOk) {
                        if (mode == AddonTestMode.FULL) {
                            "Full catalog \"${cat.name}\" passed (HTTP ${cResp.code}, ${cBody.length} B)"
                        } else {
                            "Catalog \"${cat.name}\" reachable (HTTP ${cResp.code})"
                        }
                    } else {
                        "Catalog returned HTTP ${cResp.code}"
                    }
                }
            }
            val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            AddonTestResult(
                addonId = manifest.id,
                addonName = displayName,
                isSuccess = finalOk,
                httpStatus = finalStatus,
                latencyMs = latencyMs,
                capabilities = caps,
                enabledProviders = enabledCount,
                totalProviders = totalCount,
                message = "$msg • ${latencyMs}ms",
                mode = mode,
            )
        }
    }

    private fun testProviderRepoAddon(
        addon: InstalledAddon,
        displayName: String,
        caps: List<String>,
        enabledCount: Int,
        totalCount: Int,
        mode: AddonTestMode,
        startNs: Long,
    ): AddonTestResult {
        val manifest = addon.manifest
        val providers = manifest.resolvedProviders
        var finalOk = true
        var finalStatus: Int? = null
        val messages = mutableListOf<String>()

        if (addon.sourceUrl.isNotBlank() && AddonValidator.validateAddonEndpointUrl(addon.sourceUrl) != null) {
            val req = Request.Builder()
                .url(addon.sourceUrl)
                .header("Accept", "application/json, text/javascript, application/javascript, */*")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                finalStatus = resp.code
                finalOk = resp.isSuccessful
                messages.add(if (resp.isSuccessful) "Index reachable (HTTP ${resp.code})" else "Index returned HTTP ${resp.code}")
            }
        } else {
            messages.add("Local package ($enabledCount/$totalCount active)")
        }

        if (finalOk && mode != AddonTestMode.PING) {
            val targetJs = providers.firstOrNull {
                it.isEnabled && (it.format.equals("js", true) || it.scriptFormat in setOf("zangetsu", "nuvio", "sora", "seanime", "lnreader"))
            }
            if (targetJs != null) {
                val cached = scriptStore.readScript(manifest.id, targetJs.id)
                val scriptText = when {
                    targetJs.inlineScript.isNotBlank() -> targetJs.inlineScript
                    !cached.isNullOrBlank() -> cached
                    targetJs.sourceUrl.isNotBlank() && AddonValidator.validateAddonEndpointUrl(targetJs.sourceUrl) != null -> {
                        val sReq = Request.Builder()
                            .url(targetJs.sourceUrl)
                            .header("Accept", "application/javascript, text/javascript, text/plain, */*")
                            .get()
                            .build()
                        httpClient.newCall(sReq).execute().use { sResp ->
                            finalStatus = sResp.code
                            if (sResp.isSuccessful) sResp.body?.string().orEmpty() else {
                                finalOk = false
                                messages.add("${targetJs.name} script HTTP ${sResp.code}")
                                ""
                            }
                        }
                    }
                    else -> ""
                }
                if (scriptText.isNotBlank()) {
                    val detectedExports = listOf(
                        "getHome", "popular", "search", "searchResults", "getDetail",
                        "getEpisodes", "getVideoSources", "getStreams", "extractStreamUrl",
                        "findEpisodes", "findEpisodeServer", "popularNovels", "parseNovel", "parseChapter",
                    ).filter { fn -> scriptText.contains(fn, ignoreCase = false) }
                    if (mode == AddonTestMode.FULL) {
                        messages.add("${targetJs.name} exports: ${detectedExports.take(5).joinToString(", ").ifBlank { "none detected" }}")
                    } else {
                        messages.add("${targetJs.name} JS ready (${scriptText.length} B)")
                    }
                }
            } else {
                messages.add("$enabledCount/$totalCount descriptors ready")
            }
        }

        val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        return AddonTestResult(
            addonId = manifest.id,
            addonName = displayName,
            isSuccess = finalOk,
            httpStatus = finalStatus,
            latencyMs = latencyMs,
            capabilities = caps,
            enabledProviders = enabledCount,
            totalProviders = totalCount,
            message = "${messages.joinToString(" • ")} • ${latencyMs}ms",
            mode = mode,
        )
    }

    private fun testRestEmbedAddon(
        addon: InstalledAddon,
        displayName: String,
        caps: List<String>,
        enabledCount: Int,
        totalCount: Int,
        mode: AddonTestMode,
        cleanQuery: String,
        startNs: Long,
    ): AddonTestResult {
        val manifest = addon.manifest
        val base = manifest.baseUrl.trimEnd('/')
        val ep = manifest.endpoints
        val functionalTemplate = listOf(
            ep.searchPath to mapOf("query" to cleanQuery, "q" to cleanQuery, "limit" to "5"),
            ep.trendingPath to emptyMap(),
            ep.popularPath to emptyMap(),
            ep.homePath to emptyMap(),
            ep.detailPath to mapOf("id" to "1", "anime" to "1"),
        ).firstOrNull { it.first.isNotBlank() }

        val probeCandidates = buildList {
            if (mode != AddonTestMode.PING && functionalTemplate != null) {
                val resolved = AddonValidator.resolveTemplate(functionalTemplate.first, functionalTemplate.second)
                val full = if (resolved.startsWith("http://", true) || resolved.startsWith("https://", true)) {
                    resolved
                } else {
                    "$base${if (resolved.startsWith("/")) resolved else "/$resolved"}"
                }
                add(AddonValidator.applySafetyParam(full, manifest.safetyParam, allowNsfwContent = false))
            }
            if (addon.sourceUrl.isNotBlank()) add(addon.sourceUrl)
            if (functionalTemplate != null) {
                val resolved = AddonValidator.resolveTemplate(functionalTemplate.first, functionalTemplate.second)
                val full = if (resolved.startsWith("http://", true) || resolved.startsWith("https://", true)) {
                    resolved
                } else {
                    "$base${if (resolved.startsWith("/")) resolved else "/$resolved"}"
                }
                add(AddonValidator.applySafetyParam(full, manifest.safetyParam, allowNsfwContent = false))
            }
            add(base)
        }.distinct().filter { AddonValidator.validateAddonEndpointUrl(it) != null }

        var lastStatus: Int? = null
        var lastErr = "No valid endpoint configured"
        for (url in probeCandidates) {
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json, text/html, */*")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    lastStatus = resp.code
                    if (resp.isSuccessful) {
                        val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                        val detailMsg = when {
                            mode == AddonTestMode.FULL && functionalTemplate != null ->
                                "Full query \"$cleanQuery\" passed (HTTP ${resp.code}, ${body.length} B)"
                            mode == AddonTestMode.BASIC && functionalTemplate != null ->
                                "Endpoint reachable (HTTP ${resp.code})"
                            else -> "Reachable (HTTP ${resp.code})"
                        }
                        return AddonTestResult(
                            addonId = manifest.id,
                            addonName = displayName,
                            isSuccess = true,
                            httpStatus = resp.code,
                            latencyMs = latencyMs,
                            capabilities = caps,
                            enabledProviders = enabledCount,
                            totalProviders = totalCount,
                            message = "$detailMsg • ${latencyMs}ms",
                            mode = mode,
                        )
                    } else {
                        lastErr = "Endpoint returned HTTP ${resp.code}"
                    }
                }
            } catch (e: Exception) {
                lastErr = e.message ?: e.javaClass.simpleName
            }
        }

        val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        return AddonTestResult(
            addonId = manifest.id,
            addonName = displayName,
            isSuccess = false,
            httpStatus = lastStatus,
            latencyMs = latencyMs,
            capabilities = caps,
            enabledProviders = enabledCount,
            totalProviders = totalCount,
            message = "$lastErr • ${latencyMs}ms",
            mode = mode,
        )
    }

    private fun buildFallbackArchiveManifestJson(
        fileName: String,
        ecosystem: String,
        isApk: Boolean,
    ): String {
        val baseTitle = fileName
            .substringBeforeLast('.')
            .replace('-', ' ')
            .replace('_', ' ')
            .trim()
            .ifBlank { if (isApk) "Extension APK" else "CloudStream Package" }
        val safeId = baseTitle
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9._-]+"), ".")
            .trim('.')
            .ifBlank { if (isApk) "apk.extension" else "cs3.extension" }
        val formatTag = if (isApk) "apk" else "cs3"
        return """{"id":"$safeId","name":"$baseTitle","version":"1.0.0","ecosystem":"$ecosystem","type":"PROVIDER_REPO","baseUrl":"https://addons.aperture.local","providers":[{"id":"$safeId","name":"$baseTitle","format":"$formatTag","types":["${if (isApk) "manga" else "movie"}"]}]}"""
    }

    private fun decodeAddons(raw: String): List<InstalledAddon> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<InstalledAddon>>(raw)
        }.getOrDefault(emptyList())
    }

    private fun encodeAddons(list: List<InstalledAddon>): String =
        json.encodeToString(list)

    private fun decodeRepositories(raw: String): List<SavedAddonRepository> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<SavedAddonRepository>>(raw)
        }.getOrDefault(emptyList())
    }

    private fun encodeRepositories(list: List<SavedAddonRepository>): String =
        json.encodeToString(list)

    companion object {
        private const val TAG = "AddonRepository"
        const val DEFAULT_REPO_URL = ""
        const val DEFAULT_REPO_ID = ""
        const val DEFAULT_CATALOG_ADDON_ID = ""
        val DEFAULT_ADDON_SLUGS = emptyList<String>()
        private const val MAX_CS3_ARCHIVE_BYTES = 16 * 1024 * 1024 // 16 MB
        private const val MAX_PLUGIN_LISTS = 6
        private const val MAX_PREFETCH_SCRIPTS = 24

        internal fun isZipArchive(bytes: ByteArray): Boolean =
            bytes.size >= 4 &&
                bytes[0] == 0x50.toByte() &&
                bytes[1] == 0x4B.toByte()

        /**
         * Safely reads ONLY `manifest.json` or `plugin.json` from a CloudStream `.cs3` ZIP archive.
         * Never extracts or executes `classes.dex` or native binaries.
         */
        internal fun extractCs3MetadataJson(zipBytes: ByteArray): String? {
            if (!isZipArchive(zipBytes)) return null
            return runCatching {
                ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val name = entry.name.substringAfterLast('/').lowercase(Locale.ROOT)
                        if (!entry.isDirectory && (name == "manifest.json" || name == "plugin.json")) {
                            val out = ByteArrayOutputStream()
                            val buf = ByteArray(2048)
                            var total = 0
                            while (true) {
                                val read = zis.read(buf)
                                if (read <= 0) break
                                total += read
                                if (total > 64 * 1024) break
                                out.write(buf, 0, read)
                            }
                            val text = out.toString(Charsets.UTF_8.name()).trim()
                            if (text.startsWith("{")) return@runCatching text
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                    null
                }
            }.getOrNull()
        }
    }
}
