package com.aperture.app.domain.model

data class EpisodeSearchMatch(
    val targetSeason: Int? = null,
    val exactEpisode: Int? = null,
    val filteredEpisodes: List<Int> = emptyList(),
)

object EpisodeQueryParser {

    private val seasonEpisodeRegex = Regex(
        """(?i)(?:s|season\s*)(\d{1,3})\s*[:x\s.-]*\s*(?:ep|episode|e)\s*#?(\d{1,4})|(\d{1,3})x(\d{1,4})"""
    )
    private val episodeOnlyRegex = Regex(
        """(?i)^(?:ep|episode|e|#)?\s*(\d{1,4})$"""
    )

    fun filterEpisodes(
        query: String,
        availableSeasons: List<Int>,
        currentSeason: Int,
        totalEpisodes: Int,
        episodeTitles: Map<Int, String> = emptyMap(),
    ): EpisodeSearchMatch {
        val safeTotal = totalEpisodes.coerceAtLeast(1)
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return EpisodeSearchMatch(
                filteredEpisodes = (1..safeTotal).toList(),
            )
        }

        val seMatch = seasonEpisodeRegex.find(trimmed)
        if (seMatch != null) {
            val sStr = seMatch.groupValues[1].ifEmpty { seMatch.groupValues[3] }
            val eStr = seMatch.groupValues[2].ifEmpty { seMatch.groupValues[4] }
            val parsedSeason = sStr.toIntOrNull()
            val parsedEp = eStr.toIntOrNull()
            val validSeason = parsedSeason?.takeIf { it in availableSeasons }
            val exact = parsedEp?.takeIf { it in 1..safeTotal }
            val matches = if (parsedEp != null) {
                buildEpisodeList(parsedEp.toString(), safeTotal, exact)
            } else {
                (1..safeTotal).toList()
            }
            return EpisodeSearchMatch(
                targetSeason = validSeason,
                exactEpisode = exact,
                filteredEpisodes = matches,
            )
        }

        val titleMatches = if (episodeTitles.isNotEmpty()) {
            val qLower = trimmed.lowercase()
            (1..safeTotal).filter { ep ->
                episodeTitles[ep]?.lowercase()?.contains(qLower) == true
            }
        } else {
            emptyList()
        }

        val epMatch = episodeOnlyRegex.find(trimmed)
        if (epMatch != null) {
            val digits = epMatch.groupValues.getOrNull(1).orEmpty()
            val num = digits.toIntOrNull()
            val exact = num?.takeIf { it in 1..safeTotal }
            val numMatches = if (digits.isNotEmpty()) buildEpisodeList(digits, safeTotal, exact) else emptyList()
            return EpisodeSearchMatch(
                targetSeason = null,
                exactEpisode = exact,
                filteredEpisodes = (numMatches + titleMatches).distinct(),
            )
        }

        // Non-numeric text query: match episode names directly (or fallback to embedded digits).
        if (titleMatches.isNotEmpty()) {
            val exactTitleEp = titleMatches.firstOrNull { ep ->
                episodeTitles[ep]?.trim()?.equals(trimmed, ignoreCase = true) == true
            } ?: titleMatches.firstOrNull()
            return EpisodeSearchMatch(
                targetSeason = null,
                exactEpisode = exactTitleEp,
                filteredEpisodes = titleMatches,
            )
        }

        val digits = trimmed.filter { it.isDigit() }
        if (digits.isEmpty()) {
            return EpisodeSearchMatch(filteredEpisodes = emptyList())
        }

        val num = digits.toIntOrNull()
        val exact = num?.takeIf { it in 1..safeTotal }
        return EpisodeSearchMatch(
            targetSeason = null,
            exactEpisode = exact,
            filteredEpisodes = buildEpisodeList(digits, safeTotal, exact),
        )
    }

    private fun buildEpisodeList(digits: String, total: Int, exact: Int?): List<Int> {
        val substringMatches = (1..total).filter { ep ->
            ep.toString().contains(digits)
        }
        return if (exact != null && exact in substringMatches) {
            listOf(exact) + substringMatches.filter { it != exact }
        } else {
            substringMatches
        }
    }
}
