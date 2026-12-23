package com.aperture.app.data.remote

import com.aperture.app.data.addon.AddonManifest
import com.aperture.app.data.addon.AddonValidator
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaApiConfigTest {

    @Test
    fun `tab ids and subject types match expected values`() {
        assertEquals(0, MediaApiConfig.TabId.ALL.value)
        assertEquals(2, MediaApiConfig.TabId.MOVIE.value)
        assertEquals(5, MediaApiConfig.TabId.TV_SERIES.value)
        assertEquals(8, MediaApiConfig.TabId.ANIME.value)
        assertEquals(MediaApiConfig.SubjectType.MOVIES, MediaApiConfig.SubjectType.fromInt(1))
        assertEquals(MediaApiConfig.SubjectType.TV_SERIES, MediaApiConfig.SubjectType.fromInt(2))
    }

    @Test
    fun `moviebox REST_DIRECT manifest validates including detailPath placeholder`() {
        val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            isLenient = true
        }
        val rawManifest = """
            {
              "id": "com.aperture.moviebox",
              "name": "MovieBox",
              "version": "1.0.0",
              "description": "MovieBox (Aoneroom BFF) catalog and direct MP4/HLS/DASH stream addon with subtitle caption support.",
              "type": "REST_DIRECT",
              "baseUrl": "https://h5-api.aoneroom.com/wefeed-h5api-bff",
              "capabilities": ["search", "detail", "direct_stream", "subtitles"],
              "safetyParam": null,
              "endpoints": {
                "searchPath": "/subject/search",
                "detailPath": "/detail",
                "lookupPath": "",
                "embedSdkUrl": "",
                "embedPageTemplate": "https://netfilm.world/spa/videoPlayPage/movies/{detailPath}?id={id}&type=/movie/detail&detailSe={season}&detailEp={episode}&lang=en"
              },
              "allowedEmbedHosts": [
                "movieboxhd.net", "moviebox.ph", "movie-box.co", "movieboxonline.net",
                "123moviesfree.club", "sflix.film", "netnaija.film", "netfilm.world"
              ],
              "supportsDirectDownload": true
            }
        """.trimIndent()

        val parsed = json.decodeFromString(AddonManifest.serializer(), rawManifest)
        val validated = AddonValidator.validateManifest(parsed).getOrThrow()

        assertTrue(validated.isDirectRestCatalog)
        assertFalse(validated.isEmbedOnly)
        assertEquals("/subject/search", validated.endpoints.searchPath)
        assertEquals("/detail", validated.endpoints.detailPath)
        assertEquals("https://netfilm.world", AddonValidator.extractOrigin(validated.endpoints.embedPageTemplate))
        assertEquals("netfilm.world", AddonValidator.extractHost(validated.endpoints.embedPageTemplate))
    }
}
