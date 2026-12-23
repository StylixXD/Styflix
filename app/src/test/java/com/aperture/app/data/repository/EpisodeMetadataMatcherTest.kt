package com.aperture.app.data.repository

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeMetadataMatcherTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun `cleans language tags, ordinal season tags, and unicode dashes`() {
        assertEquals(
            "Attack on Titan Season 2",
            EpisodeMetadataMatcher.cleanShowTitle("Attack on Titan Season 2 [Hindi] (Dub)"),
        )
        assertEquals(
            "Attack on Titan",
            EpisodeMetadataMatcher.stripSeasonSuffix("Attack on Titan Season 2"),
        )
        assertEquals(
            2,
            EpisodeMetadataMatcher.extractSeasonNumber("Attack on Titan Season 2"),
        )
        assertEquals(
            "Mob Psycho 100",
            EpisodeMetadataMatcher.stripSeasonSuffix("Mob Psycho 100 2nd Season"),
        )
        assertEquals(
            2,
            EpisodeMetadataMatcher.extractSeasonNumber("Mob Psycho 100 2nd Season"),
        )
        assertEquals(
            "re zero starting life tv",
            EpisodeMetadataMatcher.normalize("Re:ZERO – Starting Life (TV)"),
        )
        assertEquals(
            "Re:ZERO - Starting Life",
            EpisodeMetadataMatcher.cleanShowTitle("Re:ZERO – Starting Life (TV)"),
        )
    }

    @Test
    fun `scores exact title and matching year highest`() {
        val exactMatch = EpisodeMetadataMatcher.scoreCandidate(
            query = "Breaking Bad",
            candidateTitles = listOf("Breaking Bad"),
            targetYear = 2008,
            candidateYear = 2008,
        )
        val wrongShow = EpisodeMetadataMatcher.scoreCandidate(
            query = "Breaking Bad",
            candidateTitles = listOf("Breaking In"),
            targetYear = 2008,
            candidateYear = 2011,
        )
        assertTrue(exactMatch >= EpisodeMetadataMatcher.MIN_MATCH_SCORE)
        assertTrue(wrongShow < EpisodeMetadataMatcher.MIN_MATCH_SCORE)
        assertTrue(exactMatch > wrongShow)
    }

    @Test
    fun `parseTvMazeEpisodes extracts picture, runtime, release date, rating, and cleaned overview`() {
        val payload = """
            [
              {
                "season": 1,
                "number": 3,
                "name": "White Room",
                "airdate": "2024-01-21",
                "runtime": 24,
                "rating": { "average": 8.7 },
                "image": {
                  "medium": "http://static.tvmaze.com/uploads/images/medium_landscape/1/3.jpg",
                  "original": "http://static.tvmaze.com/uploads/images/original_untouched/1/3.jpg"
                },
                "summary": "<p>An intense battle unfolds&rsquo; indoors.</p>"
              }
            ]
        """.trimIndent()

        val parsed = EpisodeMetadataRepository.parseTvMazeEpisodes(payload, json)
        val ep = parsed[1]?.get(3)
        assertEquals("White Room", ep?.title)
        assertEquals("2024-01-21", ep?.airDate)
        assertEquals(24, ep?.durationMinutes)
        assertEquals("8.7", ep?.rating)
        assertEquals("https://static.tvmaze.com/uploads/images/original_untouched/1/3.jpg", ep?.thumbnailUrl)
        assertEquals("An intense battle unfolds' indoors.", ep?.overview)
    }
}
