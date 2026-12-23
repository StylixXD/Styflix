package com.aperture.app.data.addon

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AniListMetadataClientTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Test
    fun parsePageResponse_mapsMetadataAndFiltersAdultInSafeMode() {
        val raw = """
            {
              "data": {
                "Page": {
                  "pageInfo": { "currentPage": 2, "hasNextPage": true },
                  "media": [
                    {
                      "id": 154587,
                      "idMal": 52991,
                      "title": { "english": "Frieren: Beyond Journey's End", "romaji": "Sousou no Frieren" },
                      "description": "An elf mage reflects on mortality.<br><br><i>Award-winning &amp; beloved.</i>",
                      "episodes": 28,
                      "averageScore": 93,
                      "season": "FALL",
                      "seasonYear": 2023,
                      "format": "TV",
                      "status": "FINISHED",
                      "genres": ["Adventure", "Drama", "Fantasy"],
                      "isAdult": false,
                      "bannerImage": "https://s4.anilist.co/banner.jpg",
                      "coverImage": { "extraLarge": "https://s4.anilist.co/cover.jpg" },
                      "studios": { "nodes": [{ "name": "MADHOUSE" }] }
                    },
                    {
                      "id": 999999,
                      "idMal": 999999,
                      "title": { "english": "Blocked Adult Entry" },
                      "episodes": 12,
                      "isAdult": true,
                      "genres": ["Hentai"]
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val safePage = AniListMetadataClient.parsePageResponse(raw, allowNsfwContent = false, json = json)
        assertEquals(2, safePage.currentPage)
        assertTrue(safePage.hasNextPage)
        assertEquals(1, safePage.items.size)
        assertEquals("154587", safePage.items.first().id)
        assertEquals("9.3", safePage.items.first().rating)

        val meta = safePage.metaById["154587"]!!
        assertEquals(52991, meta.malId)
        assertEquals(28, meta.episodes)
        assertEquals("MADHOUSE", meta.studios.first())
        assertEquals("An elf mage reflects on mortality.\n\nAward-winning & beloved.", meta.description)
    }

    @Test
    fun isAnimeAddon_detectsAniPmAndAnimeManifestsOnly() {
        val aniPm = AddonManifest(
            id = "pm.ani.official",
            name = "Ani.pm (Official Anime API)",
            baseUrl = "https://ani.pm/api/partner/v1",
            capabilities = listOf("search", "detail", "lookup", "embed_playback"),
        )
        val movies = AddonManifest(
            id = "com.example.movies",
            name = "Classic Cinema",
            baseUrl = "https://movies.example.com/api",
            capabilities = listOf("search", "detail"),
        )
        assertTrue(AniListMetadataClient.isAnimeAddon(aniPm))
        assertFalse(AniListMetadataClient.isAnimeAddon(movies))
    }

    @Test
    fun parseSeriesDetail_extractsLanguagesAndQualitiesWhenPresent() {
        val manifest = AddonManifest(
            id = "pm.ani.official",
            name = "Ani.pm",
            baseUrl = "https://ani.pm/api/partner/v1",
        )
        val raw = """
            {
              "data": {
                "id": "154587",
                "title": "Frieren",
                "episodeCount": 28,
                "languages": ["sub", "dub", "SUB"],
                "qualities": ["1080p", "720p", "480p"]
              }
            }
        """.trimIndent()
        val detail = RestEmbedAddonClient.parseSeriesDetail(raw, fallbackId = "154587", manifest = manifest, json = json)!!
        assertEquals(listOf("sub", "dub"), detail.availableLanguages)
        assertEquals(listOf("1080p", "720p", "480p"), detail.availableQualities)
    }
}
