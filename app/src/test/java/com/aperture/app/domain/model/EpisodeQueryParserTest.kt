package com.aperture.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EpisodeQueryParserTest {

    @Test
    fun `matches exact episode first and filters matching numbers in long anime`() {
        val result = EpisodeQueryParser.filterEpisodes(
            query = "21",
            availableSeasons = listOf(1),
            currentSeason = 1,
            totalEpisodes = 220,
        )
        assertNull(result.targetSeason)
        assertEquals(21, result.exactEpisode)
        assertEquals(21, result.filteredEpisodes.first())
        assertEquals(true, 121 in result.filteredEpisodes)
        assertEquals(true, 218 in result.filteredEpisodes)
        assertEquals(false, 15 in result.filteredEpisodes)
    }

    @Test
    fun `parses season and episode prefixes like ep 145 and s2e5`() {
        val epPrefix = EpisodeQueryParser.filterEpisodes(
            query = "ep 145",
            availableSeasons = listOf(1),
            currentSeason = 1,
            totalEpisodes = 220,
        )
        assertEquals(145, epPrefix.exactEpisode)
        assertEquals(listOf(145), epPrefix.filteredEpisodes)

        val seQuery = EpisodeQueryParser.filterEpisodes(
            query = "s2e5",
            availableSeasons = listOf(1, 2, 3),
            currentSeason = 1,
            totalEpisodes = 24,
        )
        assertEquals(2, seQuery.targetSeason)
        assertEquals(5, seQuery.exactEpisode)
        assertEquals(listOf(5, 15), seQuery.filteredEpisodes)
    }

    @Test
    fun `matches episodes by title case-insensitively`() {
        val titles = mapOf(
            1 to "Pilot",
            2 to "Cat's in the Bag...",
            3 to "...And the Bag's in the River",
            4 to "Cancer Man",
        )
        val result = EpisodeQueryParser.filterEpisodes(
            query = "bag",
            availableSeasons = listOf(1),
            currentSeason = 1,
            totalEpisodes = 4,
            episodeTitles = titles,
        )
        assertNull(result.targetSeason)
        assertEquals(2, result.exactEpisode)
        assertEquals(listOf(2, 3), result.filteredEpisodes)
    }
}
