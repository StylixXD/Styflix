package com.aperture.app.data.addon

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AddonCategoryAndEcosystemTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun `detects creators unambiguously and routes AniYomi Sora and unknown addons to Others`() {
        assertEquals(
            AddonEcosystem.CLOUDSTREAM,
            AddonEcosystem.detect(
                explicitEcosystem = "nuvio",
                name = "Extensions",
                sourceUrl = "https://raw.githubusercontent.com/recloudstream/cloudstream-extensions/master/repo.json",
            ),
        )
        assertEquals(
            AddonEcosystem.ZANGETSU,
            AddonEcosystem.detect(
                explicitEcosystem = "nuvio",
                name = "Anime Sources",
                sourceUrl = "https://raw.githubusercontent.com/Spyou/zangetsu-repo/main/repo.json",
            ),
        )
        assertEquals(
            AddonEcosystem.APERTURE,
            AddonEcosystem.detect(
                explicitEcosystem = "others",
                name = "Community Pack",
                maintainer = "@ayush9942",
                description = "Also compatible with Stremio and CloudStream",
            ),
        )
        assertEquals(
            AddonEcosystem.OTHERS,
            AddonEcosystem.detect(name = "AniYomi Manga Pack", baseUrl = "https://repo.aniyomi.org"),
        )
        assertEquals(
            AddonEcosystem.OTHERS,
            AddonEcosystem.detect(name = "Sora Module Hub", baseUrl = "https://sora.example.com"),
        )
        assertEquals(
            AddonEcosystem.OTHERS,
            AddonEcosystem.detect(name = "Random Custom Addon", baseUrl = "https://custom.example.com"),
        )
        assertEquals(
            AddonEcosystem.NUVIO,
            AddonEcosystem.detect(name = "Nuvio Streams"),
        )
        assertEquals(AddonEcosystem.OTHERS, AddonEcosystem.fromKey("aniyomi"))
        assertEquals(AddonEcosystem.OTHERS, AddonEcosystem.fromKey("sora"))
    }

    @Test
    fun `maps manifests and providers to all applicable content categories`() {
        val multiManifest = AddonManifest(
            id = "com.example.multi",
            name = "Multi Hub",
            type = AddonManifest.TYPE_STREMIO_HTTP,
            baseUrl = "https://multi.example.com",
            stremioTypes = listOf("movie", "series", "anime", "manga", "novel"),
        )
        val cats = multiManifest.supportedCategories()
        assertTrue(AddonContentCategory.MOVIES_TV in cats)
        assertTrue(AddonContentCategory.ANIME in cats)
        assertTrue(AddonContentCategory.MANGA in cats)
        assertTrue(AddonContentCategory.NOVELS in cats)
    }

    @Test
    fun `preserves MovieBox Aperture identity and Movies_TV category`() {
        val movieBox = AddonManifest(
            id = AddonHubConfig.MOVIEBOX_ADDON_ID,
            name = "MovieBox",
            type = AddonManifest.TYPE_REST_DIRECT,
            baseUrl = "https://moviebox.example.com",
        )
        assertTrue(AddonHubConfig.isMovieBoxAddon(movieBox.id, movieBox.name))
        assertEquals(AddonHubConfig.MOVIEBOX_DISPLAY_NAME, AddonHubConfig.displayNameFor(movieBox))
        assertTrue(AddonContentCategory.MOVIES_TV in movieBox.supportedCategories())
    }

    @Test
    fun `SavedAddonRepository and InstalledAddon serialize cleanly`() {
        val repo = SavedAddonRepository(
            id = "com.example.repo",
            name = "Example Repo",
            url = "https://example.com/repo.json",
            ecosystem = AddonEcosystem.OTHERS.key,
            providers = listOf(
                AddonProviderEntry(
                    id = "prov1",
                    name = "Provider One",
                    types = listOf("anime", "manga"),
                    languages = listOf("en", "ja"),
                ),
            ),
        )
        val encoded = json.encodeToString(repo)
        val decoded = json.decodeFromString<SavedAddonRepository>(encoded)
        assertEquals(repo.id, decoded.id)
        assertEquals(AddonEcosystem.OTHERS, decoded.resolvedEcosystem)
        assertEquals(1, decoded.providers.size)
    }
}
