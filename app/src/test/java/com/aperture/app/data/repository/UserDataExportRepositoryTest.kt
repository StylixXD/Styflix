package com.aperture.app.data.repository

import com.aperture.app.data.addon.AddonManifest
import com.aperture.app.data.addon.InstalledAddon
import com.aperture.app.data.local.DownloadEntity
import com.aperture.app.data.local.LibraryItemEntity
import com.aperture.app.data.local.RecentSearchEntity
import com.aperture.app.data.local.WatchProgressEntity
import com.aperture.app.data.preferences.AddonWatchAttribution
import com.aperture.app.domain.model.MediaCategory
import com.aperture.app.domain.model.UserPreferences
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserDataExportRepositoryTest {

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    @Test
    fun buildExportPayload_includesAllSectionsAndComputesSummary() {
        val library = listOf(
            LibraryItemEntity(
                subjectId = "tt1375666",
                detailPath = "inception-tt1375666",
                title = "Inception",
                posterUrl = "https://example.com/p.jpg",
                backdropUrl = "https://example.com/b.jpg",
                releaseYear = "2010",
                rating = "8.8",
                categoryValue = MediaCategory.MOVIE.subjectTypeValue,
                genresCsv = "Sci-Fi, Action",
                inWatchlist = true,
                isFavorite = true,
                addedAtMs = 1_700_000_000_000L,
                profileId = "local",
            ),
            LibraryItemEntity(
                subjectId = "anime-42",
                detailPath = "frieren",
                title = "Frieren",
                posterUrl = "",
                backdropUrl = "",
                releaseYear = "2023",
                rating = "9.1",
                categoryValue = MediaCategory.ANIME.subjectTypeValue,
                genresCsv = "Fantasy",
                inWatchlist = true,
                isFavorite = false,
                addedAtMs = 1_700_000_100_000L,
                profileId = "local",
            ),
        )
        val progress = listOf(
            WatchProgressEntity(
                key = "tt1375666:0:0",
                subjectId = "tt1375666",
                detailPath = "inception-tt1375666",
                title = "Inception",
                posterUrl = "",
                backdropUrl = "",
                categoryValue = MediaCategory.MOVIE.subjectTypeValue,
                season = 0,
                episode = 0,
                positionMs = 4_500_000L,
                durationMs = 8_880_000L,
                lastWatchedAtMs = 1_700_000_200_000L,
                completed = false,
                profileId = "local",
            ),
            WatchProgressEntity(
                key = "anime-42:1:3",
                subjectId = "anime-42",
                detailPath = "frieren",
                title = "Frieren",
                posterUrl = "",
                backdropUrl = "",
                categoryValue = MediaCategory.ANIME.subjectTypeValue,
                season = 1,
                episode = 3,
                positionMs = 1_400_000L,
                durationMs = 1_440_000L,
                lastWatchedAtMs = 1_700_000_300_000L,
                completed = true,
                profileId = "local",
            ),
        )
        val searches = listOf(
            RecentSearchEntity(query = "Inception", timestampMs = 1_700_000_050_000L, profileId = "local"),
        )
        val downloads = listOf(
            DownloadEntity(
                downloadId = 10L,
                subjectId = "tt1375666",
                title = "Inception",
                posterUrl = "",
                backdropUrl = "",
                categoryValue = MediaCategory.MOVIE.subjectTypeValue,
                season = 0,
                episode = 0,
                qualityLabel = "1080p",
                relativePath = "Movies/Aperture/Inception",
                fileName = "Inception.mp4",
                sizeBytes = 2_000_000_000L,
                createdAtMs = 1_700_000_400_000L,
            ),
        )
        val addons = listOf(
            InstalledAddon(
                manifest = AddonManifest(
                    id = "stremio.test",
                    name = "Test Addon",
                    ecosystem = "stremio",
                    type = AddonManifest.TYPE_STREMIO_HTTP,
                    baseUrl = "https://addon.example.com/",
                ),
                sourceUrl = "https://addon.example.com/manifest.json",
                isEnabled = true,
            ),
        )
        val attributions = mapOf(
            "anime-42" to AddonWatchAttribution(addonId = "ani.pm"),
        )

        val payload = UserDataExportRepository.buildExportPayload(
            profileId = "local",
            appVersion = "2.0.0",
            libraryItems = library,
            watchProgress = progress,
            recentSearches = searches,
            downloads = downloads,
            attributions = attributions,
            hiddenCategories = listOf("Trending"),
            addons = addons,
            preferences = UserPreferences(),
            nowMs = 1_700_000_500_000L,
        )

        assertEquals(1, payload.schemaVersion)
        assertEquals(2, payload.summary.watchlistCount)
        assertEquals(1, payload.summary.favoritesCount)
        assertEquals(2, payload.summary.watchHistoryCount)
        assertEquals(1, payload.summary.continueWatchingCount)
        assertEquals(1, payload.summary.recentSearchesCount)
        assertEquals(1, payload.summary.hiddenCategoriesCount)
        assertEquals(1, payload.summary.installedAddonsCount)
        assertEquals(1, payload.summary.downloadsCount)

        val inceptionHistory = payload.watchHistory.first { it.subjectId == "tt1375666" }
        assertEquals("tt1375666", inceptionHistory.imdbId)
        assertEquals("movie", inceptionHistory.mediaType)
        assertEquals(50, inceptionHistory.progressPercent)
        assertNull(inceptionHistory.addonId)

        val animeHistory = payload.watchHistory.first { it.subjectId == "anime-42" }
        assertNull(animeHistory.imdbId)
        assertEquals("anime", animeHistory.mediaType)
        assertEquals("ani.pm", animeHistory.addonId)

        val encoded = json.encodeToString(payload)
        assertTrue(encoded.contains("\"schemaVersion\": 1"))
        assertTrue(encoded.contains("\"Inception\""))
        assertTrue(encoded.contains("\"tt1375666\""))
    }
}
