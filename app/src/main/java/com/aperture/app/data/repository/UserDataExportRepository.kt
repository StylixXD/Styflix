package com.aperture.app.data.repository

import android.content.Context
import android.net.Uri
import com.aperture.app.BuildConfig
import com.aperture.app.data.addon.AddonRepository
import com.aperture.app.data.addon.InstalledAddon
import com.aperture.app.data.cloud.ActiveProfileStore
import com.aperture.app.data.local.DownloadDao
import com.aperture.app.data.local.DownloadEntity
import com.aperture.app.data.local.LibraryDao
import com.aperture.app.data.local.LibraryItemEntity
import com.aperture.app.data.local.RecentSearchDao
import com.aperture.app.data.local.RecentSearchEntity
import com.aperture.app.data.local.WatchProgressDao
import com.aperture.app.data.local.WatchProgressEntity
import com.aperture.app.data.preferences.AddonWatchAttribution
import com.aperture.app.data.preferences.AddonWatchHistoryRepository
import com.aperture.app.data.preferences.HiddenCategoriesRepository
import com.aperture.app.data.preferences.UserPreferencesRepository
import com.aperture.app.domain.model.ExpressiveColorTheme
import com.aperture.app.domain.model.MediaCategory
import com.aperture.app.domain.model.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class ExportSummary(
    val watchlistCount: Int,
    val favoritesCount: Int,
    val watchHistoryCount: Int,
    val continueWatchingCount: Int,
    val recentSearchesCount: Int,
    val hiddenCategoriesCount: Int,
    val installedAddonsCount: Int,
    val downloadsCount: Int,
)

@Serializable
data class ExportedLibraryEntry(
    val subjectId: String,
    val imdbId: String? = null,
    val detailPath: String = "",
    val title: String,
    val releaseYear: String = "",
    val rating: String = "",
    val mediaType: String,
    val categoryValue: Int,
    val genres: List<String> = emptyList(),
    val inWatchlist: Boolean,
    val isFavorite: Boolean,
    val addedAtMs: Long,
    val addedAtIso: String,
)

@Serializable
data class ExportedWatchEntry(
    val key: String,
    val subjectId: String,
    val imdbId: String? = null,
    val detailPath: String = "",
    val title: String,
    val mediaType: String,
    val categoryValue: Int,
    val season: Int,
    val episode: Int,
    val positionMs: Long,
    val durationMs: Long,
    val progressPercent: Int,
    val completed: Boolean,
    val lastWatchedAtMs: Long,
    val lastWatchedAtIso: String,
    val addonId: String? = null,
)

@Serializable
data class ExportedSearchEntry(
    val query: String,
    val timestampMs: Long,
    val timestampIso: String,
)

@Serializable
data class ExportedAddonEntry(
    val id: String,
    val name: String,
    val ecosystem: String,
    val type: String,
    val manifestUrl: String,
    val enabled: Boolean,
)

@Serializable
data class ExportedDownloadEntry(
    val title: String,
    val mediaType: String,
    val season: Int,
    val episode: Int,
    val qualityLabel: String,
    val fileName: String,
    val relativePath: String,
    val sizeBytes: Long,
    val createdAtMs: Long,
    val createdAtIso: String,
)

@Serializable
data class ExportedPreferences(
    val uiStyle: String,
    val expressiveColorTheme: String = ExpressiveColorTheme.DYNAMIC.key,
    val amoledBlackMode: Boolean,
    val preferredQuality: String,
    val preferredAudioLanguage: String,
    val defaultAspectMode: String,
    val playbackSpeed: Float,
    val subtitleEnabled: Boolean,
    val subtitleLanguage: String,
    val allowNsfwContent: Boolean,
)

@Serializable
data class ApertureUserDataExport(
    val schemaVersion: Int = 1,
    val exportedAtMs: Long,
    val exportedAtIso: String,
    val appVersion: String,
    val profileId: String,
    val summary: ExportSummary,
    val watchlist: List<ExportedLibraryEntry>,
    val favorites: List<ExportedLibraryEntry>,
    val watchHistory: List<ExportedWatchEntry>,
    val continueWatching: List<ExportedWatchEntry>,
    val recentSearches: List<ExportedSearchEntry>,
    val hiddenCategories: List<String>,
    val installedAddons: List<ExportedAddonEntry>,
    val downloads: List<ExportedDownloadEntry>,
    val preferences: ExportedPreferences,
)

/**
 * Exports all local profile data (watchlist, favorites, watch history, continue watching,
 * recent searches, hidden categories, installed addons, downloads, and playback preferences)
 * to a portable JSON document for backup or external tracker import (Trakt, Simkl, MDBList).
 */
@Singleton
class UserDataExportRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val activeProfileStore: ActiveProfileStore,
    private val libraryDao: LibraryDao,
    private val watchProgressDao: WatchProgressDao,
    private val recentSearchDao: RecentSearchDao,
    private val downloadDao: DownloadDao,
    private val addonWatchHistoryRepository: AddonWatchHistoryRepository,
    private val hiddenCategoriesRepository: HiddenCategoriesRepository,
    private val addonRepository: AddonRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
) {
    private val exportJson = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    fun suggestedFileName(nowMs: Long = System.currentTimeMillis()): String {
        val date = DateTimeFormatter.ISO_LOCAL_DATE
            .withZone(ZoneOffset.UTC)
            .format(Instant.ofEpochMilli(nowMs))
        return "aperture-data-$date.json"
    }

    suspend fun exportToUri(uri: Uri): Result<ExportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = collectExportPayload()
            val encoded = exportJson.encodeToString(payload)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(encoded.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Unable to open destination file for writing")
            payload.summary
        }
    }

    suspend fun exportToCacheFile(): Result<Pair<File, ExportSummary>> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = collectExportPayload()
            val encoded = exportJson.encodeToString(payload)
            val exportDir = File(context.cacheDir, "shared_logs").apply { mkdirs() }
            val outFile = File(exportDir, suggestedFileName(payload.exportedAtMs))
            outFile.writeText(encoded, Charsets.UTF_8)
            outFile to payload.summary
        }
    }

    private suspend fun collectExportPayload(): ApertureUserDataExport {
        val profileKey = activeProfileStore.currentKey()
        val libraryItems = libraryDao.getAllItemsForProfile(profileKey)
        val watchHistory = watchProgressDao.getAllHistoryForProfile(profileKey)
        val recentSearches = recentSearchDao.getAllForProfile(profileKey)
        val downloads = downloadDao.observeAll().first()
        val attributions = addonWatchHistoryRepository.attributions.first()
        val hiddenCategories = hiddenCategoriesRepository.hiddenCategories.first()
        val addons = addonRepository.addons.first()
        val preferences = userPreferencesRepository.preferences.first()

        return buildExportPayload(
            profileId = profileKey,
            appVersion = BuildConfig.VERSION_NAME,
            libraryItems = libraryItems,
            watchProgress = watchHistory,
            recentSearches = recentSearches,
            downloads = downloads,
            attributions = attributions,
            hiddenCategories = hiddenCategories,
            addons = addons,
            preferences = preferences,
        )
    }

    companion object {
        private val IMDB_REGEX = Regex("(tt\\d{5,})")

        internal fun buildExportPayload(
            profileId: String,
            appVersion: String,
            libraryItems: List<LibraryItemEntity>,
            watchProgress: List<WatchProgressEntity>,
            recentSearches: List<RecentSearchEntity>,
            downloads: List<DownloadEntity>,
            attributions: Map<String, AddonWatchAttribution>,
            hiddenCategories: List<String>,
            addons: List<InstalledAddon>,
            preferences: UserPreferences,
            nowMs: Long = System.currentTimeMillis(),
        ): ApertureUserDataExport {
            val watchlist = libraryItems
                .filter { it.inWatchlist }
                .sortedByDescending { it.addedAtMs }
                .map { it.toExported() }

            val favorites = libraryItems
                .filter { it.isFavorite }
                .sortedByDescending { it.addedAtMs }
                .map { it.toExported() }

            val exportedHistory = watchProgress
                .sortedByDescending { it.lastWatchedAtMs }
                .map { it.toExported(attributions[it.subjectId]?.addonId) }

            val continueWatching = exportedHistory
                .filter { !it.completed && it.positionMs > 5_000L }

            val exportedSearches = recentSearches
                .sortedByDescending { it.timestampMs }
                .map {
                    ExportedSearchEntry(
                        query = it.query,
                        timestampMs = it.timestampMs,
                        timestampIso = toIso(it.timestampMs),
                    )
                }

            val exportedAddons = addons.map {
                ExportedAddonEntry(
                    id = it.manifest.id,
                    name = it.manifest.name,
                    ecosystem = it.manifest.ecosystem,
                    type = it.manifest.type,
                    manifestUrl = it.sourceUrl,
                    enabled = it.isEnabled,
                )
            }

            val exportedDownloads = downloads
                .sortedByDescending { it.createdAtMs }
                .map {
                    ExportedDownloadEntry(
                        title = it.title,
                        mediaType = mediaTypeLabel(it.categoryValue),
                        season = it.season,
                        episode = it.episode,
                        qualityLabel = it.qualityLabel,
                        fileName = it.fileName,
                        relativePath = it.relativePath,
                        sizeBytes = it.sizeBytes,
                        createdAtMs = it.createdAtMs,
                        createdAtIso = toIso(it.createdAtMs),
                    )
                }

            val summary = ExportSummary(
                watchlistCount = watchlist.size,
                favoritesCount = favorites.size,
                watchHistoryCount = exportedHistory.size,
                continueWatchingCount = continueWatching.size,
                recentSearchesCount = exportedSearches.size,
                hiddenCategoriesCount = hiddenCategories.size,
                installedAddonsCount = exportedAddons.size,
                downloadsCount = exportedDownloads.size,
            )

            return ApertureUserDataExport(
                exportedAtMs = nowMs,
                exportedAtIso = toIso(nowMs),
                appVersion = appVersion,
                profileId = profileId,
                summary = summary,
                watchlist = watchlist,
                favorites = favorites,
                watchHistory = exportedHistory,
                continueWatching = continueWatching,
                recentSearches = exportedSearches,
                hiddenCategories = hiddenCategories,
                installedAddons = exportedAddons,
                downloads = exportedDownloads,
                preferences = ExportedPreferences(
                    uiStyle = preferences.uiStyle,
                    expressiveColorTheme = preferences.expressiveColorTheme,
                    amoledBlackMode = preferences.amoledBlackMode,
                    preferredQuality = preferences.preferredQuality,
                    preferredAudioLanguage = preferences.preferredAudioLanguage,
                    defaultAspectMode = preferences.defaultAspectMode,
                    playbackSpeed = preferences.defaultPlaybackSpeed,
                    subtitleEnabled = preferences.subtitleEnabled,
                    subtitleLanguage = preferences.subtitleLanguage,
                    allowNsfwContent = preferences.allowNsfwContent,
                ),
            )
        }

        private fun LibraryItemEntity.toExported(): ExportedLibraryEntry = ExportedLibraryEntry(
            subjectId = subjectId,
            imdbId = extractImdbId(subjectId, detailPath),
            detailPath = detailPath,
            title = title,
            releaseYear = releaseYear,
            rating = rating,
            mediaType = mediaTypeLabel(categoryValue),
            categoryValue = categoryValue,
            genres = genresCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() },
            inWatchlist = inWatchlist,
            isFavorite = isFavorite,
            addedAtMs = addedAtMs,
            addedAtIso = toIso(addedAtMs),
        )

        private fun WatchProgressEntity.toExported(addonId: String?): ExportedWatchEntry {
            val percent = if (durationMs > 0L) {
                ((positionMs.toDouble() / durationMs.toDouble()) * 100.0).toInt().coerceIn(0, 100)
            } else {
                0
            }
            return ExportedWatchEntry(
                key = key,
                subjectId = subjectId,
                imdbId = extractImdbId(subjectId, detailPath),
                detailPath = detailPath,
                title = title,
                mediaType = mediaTypeLabel(categoryValue),
                categoryValue = categoryValue,
                season = season,
                episode = episode,
                positionMs = positionMs,
                durationMs = durationMs,
                progressPercent = percent,
                completed = completed,
                lastWatchedAtMs = lastWatchedAtMs,
                lastWatchedAtIso = toIso(lastWatchedAtMs),
                addonId = addonId,
            )
        }

        private fun extractImdbId(subjectId: String, detailPath: String): String? =
            IMDB_REGEX.find(subjectId)?.groupValues?.getOrNull(1)
                ?: IMDB_REGEX.find(detailPath)?.groupValues?.getOrNull(1)

        private fun mediaTypeLabel(categoryValue: Int): String =
            when (MediaCategory.fromSubjectType(categoryValue)) {
                MediaCategory.MOVIE -> "movie"
                MediaCategory.TV_SERIES -> "series"
                MediaCategory.ANIME -> "anime"
                MediaCategory.MANGA -> "manga"
                MediaCategory.NOVEL -> "novel"
                MediaCategory.ALL -> "other"
            }

        private fun toIso(epochMs: Long): String =
            Instant.ofEpochMilli(epochMs.coerceAtLeast(0L)).toString()
    }
}
