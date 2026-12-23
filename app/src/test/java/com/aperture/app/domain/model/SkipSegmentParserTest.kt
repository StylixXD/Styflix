package com.aperture.app.domain.model

import com.aperture.app.data.addon.AddonEcosystem
import com.aperture.app.data.addon.AddonManifest
import com.aperture.app.data.addon.NuvioJsRunner
import com.aperture.app.data.addon.RestEmbedAddonClient
import com.aperture.app.data.addon.StremioHttpClient
import com.aperture.app.data.provider.IntroDbClient
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SkipSegmentParserTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Test
    fun `parses skipTimings object with seconds clock strings and open ended outro`() {
        val raw = """
            {
              "skipTimings": {
                "intro": { "start": 10, "end": 95 },
                "recap": ["0:00", "0:45"],
                "outro": { "start": "21:30", "end": "23:00" },
                "post_credits": { "start": 1410 }
              }
            }
        """.trimIndent()

        val parsed = SkipSegmentParser.parseFromJsonString(raw, json)
        assertEquals(4, parsed.size)

        assertEquals(SkipSegmentType.RECAP, parsed[0].type)
        assertEquals(0L, parsed[0].startMs)
        assertEquals(45_000L, parsed[0].endMs)

        assertEquals(SkipSegmentType.INTRO, parsed[1].type)
        assertEquals(10_000L, parsed[1].startMs)
        assertEquals(95_000L, parsed[1].endMs)

        assertEquals(SkipSegmentType.OUTRO, parsed[2].type)
        assertEquals(1_290_000L, parsed[2].startMs)
        assertEquals(1_380_000L, parsed[2].endMs)

        assertEquals(SkipSegmentType.CREDITS, parsed[3].type)
        assertEquals(1_410_000L, parsed[3].startMs)
        assertEquals(Long.MAX_VALUE, parsed[3].endMs)
    }

    @Test
    fun `parses skipTimings array with AniSkip interval and flat scalar keys`() {
        val raw = """
            {
              "skipTimings": [
                { "skipType": "op", "interval": { "startTime": 12.5, "endTime": 102.5 } },
                { "type": "ed", "startMs": 1290000, "endMs": 1380000 }
              ],
              "recapStart": 0,
              "recapEnd": 12
            }
        """.trimIndent()

        val parsed = SkipSegmentParser.parseFromJsonString(raw, json)
        assertEquals(3, parsed.size)
        assertEquals(SkipSegmentType.RECAP, parsed[0].type)
        assertEquals(0L to 12_000L, parsed[0].startMs to parsed[0].endMs)

        assertEquals(SkipSegmentType.INTRO, parsed[1].type)
        assertEquals(12_500L to 102_500L, parsed[1].startMs to parsed[1].endMs)

        assertEquals(SkipSegmentType.OUTRO, parsed[2].type)
        assertEquals(1_290_000L to 1_380_000L, parsed[2].startMs to parsed[2].endMs)
    }

    @Test
    fun `parses IntroDB API segments response format and ignores primitive synopsis intro strings`() {
        val introDbResponse = """
            {
              "imdb_id": "tt0944947",
              "season": 1,
              "episode": 1,
              "intro": { "start_sec": 32.5, "end_sec": 138.0, "start_ms": 32500, "end_ms": 138000 },
              "recap": null,
              "outro": { "start_sec": 3420, "end_sec": 3510, "start_ms": 3420000, "end_ms": 3510000 },
              "post_credits": { "start_ms": 3515000, "end_ms": 3550000 }
            }
        """.trimIndent()

        val parsed = SkipSegmentParser.parseFromJsonString(introDbResponse, json)
        assertEquals(3, parsed.size)
        assertEquals(SkipSegmentType.INTRO, parsed[0].type)
        assertEquals(32_500L to 138_000L, parsed[0].startMs to parsed[0].endMs)
        assertEquals(SkipSegmentType.OUTRO, parsed[1].type)
        assertEquals(3_420_000L to 3_510_000L, parsed[1].startMs to parsed[1].endMs)
        assertEquals(SkipSegmentType.CREDITS, parsed[2].type)
        assertEquals(3_515_000L to 3_550_000L, parsed[2].startMs to parsed[2].endMs)

        val synopsisJson = """{ "intro": "In a dark realm long ago...", "title": "Movie" }"""
        assertTrue(SkipSegmentParser.parseFromJsonString(synopsisJson, json).isEmpty())
    }

    @Test
    fun `mergePreferringPrimary keeps stream timings and supplements missing types`() {
        val streamPrimary = listOf(
            SkipSegment(SkipSegmentType.INTRO, startMs = 15_000L, endMs = 105_000L, label = "Skip Intro"),
        )
        val crossProviderFallback = listOf(
            SkipSegment(SkipSegmentType.INTRO, startMs = 5_000L, endMs = 90_000L, label = "Skip Intro"),
            SkipSegment(SkipSegmentType.OUTRO, startMs = 1_260_000L, endMs = 1_350_000L, label = "Skip Outro"),
        )

        val merged = SkipSegmentParser.mergePreferringPrimary(streamPrimary, crossProviderFallback)
        assertEquals(2, merged.size)
        assertEquals(15_000L to 105_000L, merged[0].startMs to merged[0].endMs)
        assertEquals(SkipSegmentType.OUTRO, merged[1].type)
        assertEquals(1_260_000L to 1_350_000L, merged[1].startMs to merged[1].endMs)
    }

    @Test
    fun `StremioHttpClient parseStreams and parseMetaDetail extract skipTimings for movie and series`() {
        val manifest = AddonManifest(
            id = "org.demo.stremio",
            name = "Demo Stremio",
            ecosystem = "stremio",
            baseUrl = "https://addon.example.com",
        )
        val streamPayload = """
            {
              "skipTimings": {
                "outro": { "start": 5400, "end": 5700 }
              },
              "streams": [
                {
                  "name": "1080p",
                  "url": "https://cdn.example.com/movie.m3u8",
                  "behaviorHints": {
                    "skipTimings": {
                      "intro": { "start": 0, "end": 65 }
                    }
                  }
                }
              ]
            }
        """.trimIndent()

        val streamRes = StremioHttpClient.parseStreams(streamPayload, manifest, json)
        assertEquals(1, streamRes.streams.size)
        assertEquals(2, streamRes.streams[0].skipSegments.size)
        assertEquals(2, streamRes.skipSegments.size)
        assertEquals(SkipSegmentType.INTRO, streamRes.skipSegments[0].type)
        assertEquals(SkipSegmentType.OUTRO, streamRes.skipSegments[1].type)

        val metaPayload = """
            {
              "meta": {
                "id": "tt1234567",
                "type": "series",
                "name": "Example Show",
                "videos": [
                  {
                    "id": "tt1234567:1:2",
                    "title": "Episode 2",
                    "season": 1,
                    "episode": 2,
                    "skipTimings": {
                      "intro": { "start": 20, "end": 110 }
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        val meta = StremioHttpClient.parseMetaDetail(metaPayload, "series", "tt1234567", true, json)!!
        val ep2Skips = meta.seasons[1]?.first { it.episode == 2 }?.skipSegments.orEmpty()
        assertEquals(1, ep2Skips.size)
        assertEquals(20_000L to 110_000L, ep2Skips[0].startMs to ep2Skips[0].endMs)
    }

    @Test
    fun `RestEmbedAddonClient and NuvioJsRunner parse skipTimings from streams`() {
        val manifest = AddonManifest(
            id = "org.demo.nuvio",
            name = "Demo Nuvio",
            ecosystem = "nuvio",
            baseUrl = "https://bridge.example.com",
        )
        val bridgeJson = """
            {
              "data": {
                "skipTimings": {
                  "recap": { "start": 0, "end": 30 }
                },
                "streams": [
                  {
                    "url": "https://cdn.example.com/anime.mp4",
                    "quality": "1080p",
                    "skipTimings": [
                      { "type": "intro", "start": 85, "end": 175 }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        val bridgeRes = RestEmbedAddonClient.parseBridgeStreams(bridgeJson, manifest, "Nuvio • Demo", json)
        assertEquals(1, bridgeRes.streams.size)
        assertEquals(2, bridgeRes.skipSegments.size)
        assertEquals(SkipSegmentType.RECAP, bridgeRes.skipSegments[0].type)
        assertEquals(SkipSegmentType.INTRO, bridgeRes.skipSegments[1].type)

        val jsJson = """
            {
              "skipTimings": {
                "outro": { "start": 1300, "end": 1390 }
              },
              "streams": [
                {
                  "url": "https://cdn.example.com/ep1.m3u8",
                  "quality": "1080p",
                  "skipTimings": {
                    "intro": { "start": 45, "end": 135 }
                  }
                }
              ]
            }
        """.trimIndent()

        val (jsStreams, err) = NuvioJsRunner.parseJsResult(jsJson, "js:demo", "Demo JS", json)
        val jsSkips = NuvioJsRunner.parseJsSkipSegments(jsJson, jsStreams, json)
        assertNull(err)
        assertEquals(1, jsStreams.size)
        assertEquals(2, jsSkips.size)
        assertEquals(45_000L to 135_000L, jsSkips[0].startMs to jsSkips[0].endMs)
        assertEquals(1_300_000L to 1_390_000L, jsSkips[1].startMs to jsSkips[1].endMs)
    }

    @Test
    fun `IntroDbClient extractImdbId finds tt ids across compound Stremio IDs`() {
        assertEquals("tt0944947", IntroDbClient.extractImdbId("tt0944947:1:3"))
        assertEquals("tt0111161", IntroDbClient.extractImdbId("", "TT0111161"))
        assertNull(IntroDbClient.extractImdbId("anilist:21", "mal:21"))
    }
}
