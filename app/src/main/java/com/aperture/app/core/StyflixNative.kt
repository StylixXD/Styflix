package com.aperture.app.core

import com.aperture.app.ui.screens.player.SubtitleCue

/**
 * Bridge to the native Rust core (`libstyflix_core.so`).
 * Falls back safely to null/Kotlin when the library is unavailable (e.g., JVM unit tests).
 */
object StyflixNative {

    val isLoaded: Boolean = runCatching {
        System.loadLibrary("styflix_core")
        true
    }.getOrDefault(false)

    private external fun nativeParseSubtitlesTsv(rawContent: String): String

    private external fun nativeFuzzyScore(query: String, candidate: String): Int

    fun parseSubtitlesOrNull(rawContent: String): List<SubtitleCue>? {
        if (!isLoaded || rawContent.isBlank()) return null
        return runCatching {
            val tsv = nativeParseSubtitlesTsv(rawContent)
            if (tsv.isEmpty()) return emptyList()
            val lines = tsv.split('\n')
            val cues = ArrayList<SubtitleCue>(lines.size)
            for (line in lines) {
                if (line.isEmpty()) continue
                val firstTab = line.indexOf('\t')
                if (firstTab <= 0) continue
                val secondTab = line.indexOf('\t', firstTab + 1)
                if (secondTab <= firstTab) continue
                val startMs = line.substring(0, firstTab).toLongOrNull() ?: continue
                val endMs = line.substring(firstTab + 1, secondTab).toLongOrNull() ?: continue
                val text = line.substring(secondTab + 1)
                    .replace("\\n", "\n")
                    .replace("\\\\", "\\")
                cues.add(SubtitleCue(startMs = startMs, endMs = endMs, text = text))
            }
            cues
        }.getOrNull()
    }

    fun fuzzyScoreOrNull(query: String, candidate: String): Int? {
        if (!isLoaded || query.isBlank() || candidate.isBlank()) return null
        return runCatching { nativeFuzzyScore(query, candidate) }.getOrNull()
    }
}
