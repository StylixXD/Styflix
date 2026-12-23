package com.aperture.app.domain.model

import com.aperture.app.data.addon.ProviderFailureReason
import kotlinx.serialization.Serializable

@Serializable
enum class MediaCategory(val label: String, val subjectTypeValue: Int, val tabIdValue: Int) {
    ALL("All", 0, 0),
    MOVIE("Movies", 1, 2),
    TV_SERIES("TV Shows", 2, 5),
    ANIME("Anime", 10, 8),
    MANGA("Manga", 11, 9),
    NOVEL("Novels", 12, 10);

    companion object {
        fun fromSubjectType(value: Int): MediaCategory = when (value) {
            1 -> MOVIE
            2 -> TV_SERIES
            10, 5 -> ANIME
            11 -> MANGA
            12 -> NOVEL
            else -> ALL
        }
    }
}

@Serializable
data class MediaItem(
    val id: String,
    val detailPath: String = "",
    val title: String,
    val posterUrl: String,
    val backdropUrl: String = "",
    val releaseYear: String = "",
    val releaseDate: String = "",
    val rating: String = "",
    val genres: List<String> = emptyList(),
    val category: MediaCategory = MediaCategory.MOVIE,
    val description: String = "",
    val durationSeconds: Int = 0,
    val country: String = "",
    val cornerBadge: String = "",
    val hasResource: Boolean = true,
    val contentRating: String = "",
    val restrictLevel: String = "",
    val tags: String = "",
)

@Serializable
data class HomeSection(
    val title: String,
    val items: List<MediaItem>,
    val styleTemplate: String? = null,
)

@Serializable
data class HomeFeed(
    val featuredBanners: List<MediaItem>,
    val sections: List<HomeSection>,
    val trendingTitle: String = "",
)

data class CastMember(
    val id: String,
    val name: String,
    val character: String,
    val avatarUrl: String?,
)

fun List<CastMember>.deduplicatedByName(): List<CastMember> {
    val merged = LinkedHashMap<String, CastMember>()
    for (member in this) {
        val normalizedName = member.name.trim().lowercase().replace(Regex("\\s+"), " ")
        if (normalizedName.isEmpty()) continue
        val existing = merged[normalizedName]
        if (existing == null) {
            merged[normalizedName] = member.copy(
                name = member.name.trim().replace(Regex("\\s+"), " "),
                character = member.character.trim(),
                avatarUrl = member.avatarUrl?.takeIf { it.isNotBlank() },
            )
        } else {
            merged[normalizedName] = existing.copy(
                id = existing.id.ifBlank { member.id },
                character = existing.character.ifBlank { member.character.trim() },
                avatarUrl = existing.avatarUrl?.takeIf { it.isNotBlank() }
                    ?: member.avatarUrl?.takeIf { it.isNotBlank() },
            )
        }
    }
    return merged.values.toList()
}

data class SeasonInfo(
    val seasonNumber: Int,
    val totalEpisodes: Int,
    val resolutions: List<Int>,
)

data class EpisodeMetadata(
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val overview: String = "",
    val airDate: String = "",
    val durationMinutes: Int = 0,
    val thumbnailUrl: String = "",
    val rating: String = "",
    val isFiller: Boolean = false,
    val isRecap: Boolean = false,
)

data class DubTrack(
    val subjectId: String,
    val languageName: String,
    val languageCode: String,
    val isOriginal: Boolean,
    val detailPath: String = "",
)

data class MediaDetail(
    val item: MediaItem,
    val originalTitle: String = "",
    val contentRating: String = "",
    val totalSeasons: Int = 0,
    val seasons: List<SeasonInfo> = emptyList(),
    val cast: List<CastMember> = emptyList(),
    val dubs: List<DubTrack> = emptyList(),
    val trailerUrl: String? = null,
)

data class StreamSource(
    val id: String,
    val url: String,
    val qualityLabel: String,
    val resolution: Int,
    val format: String,
    val sizeBytes: Long = 0L,
    val codec: String = "",
    val providerId: String,
    val providerName: String,
    val headers: Map<String, String> = emptyMap(),
    val skipSegments: List<SkipSegment> = emptyList(),
)

data class SubtitleTrack(
    val id: String,
    val languageCode: String,
    val languageName: String,
    val url: String,
    val delayMs: Int = 0,
)

enum class SkipSegmentType(val defaultLabel: String) {
    INTRO("Skip Intro"),
    RECAP("Skip Recap"),
    OUTRO("Skip Outro"),
    CREDITS("Skip Credits"),
}

data class SkipSegment(
    val type: SkipSegmentType,
    val startMs: Long,
    val endMs: Long,
    val label: String = type.defaultLabel,
)

data class ProviderResolutionResult(
    val providerId: String,
    val providerName: String,
    val streams: List<StreamSource>,
    val subtitles: List<SubtitleTrack>,
    val skipSegments: List<SkipSegment> = emptyList(),
    val error: String? = null,
    val failureReason: ProviderFailureReason = ProviderFailureReason.NONE,
)

data class SearchPage(
    val items: List<MediaItem>,
    val page: Int,
    val hasMore: Boolean,
    val totalCount: Int,
)

enum class ApertureUiStyle(
    val key: String,
    val label: String,
    val description: String,
) {
    CLASSIC(
        key = "classic",
        label = "Classic",
        description = "Crisp near-black editorial cards & hairline borders",
    ),
    GLASS(
        key = "glass",
        label = "Glass",
        description = "Smoked translucent panels with subtle edge sheen",
    ),
    EXPRESSIVE(
        key = "expressive",
        label = "M3 Expressive",
        description = "Layered tonal depth, rounded geometry & fluid springs",
    );

    companion object {
        fun fromKey(key: String?): ApertureUiStyle =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CLASSIC
    }
}

enum class ExpressiveColorTheme(
    val key: String,
    val label: String,
    val description: String,
) {
    DYNAMIC(
        key = "dynamic",
        label = "Dynamic",
        description = "Material You wallpaper colors on Android 12+ with M3 Expressive surfaces",
    ),
    GOOGLE_DEFAULT(
        key = "google_default",
        label = "Google Default",
        description = "Official Material 3 baseline lavender & plum tonal palette",
    ),
    GRAY(
        key = "gray",
        label = "Gray",
        description = "Neutral smoky graphite surfaces & platinum accents",
    ),
    BLACK(
        key = "black",
        label = "Black",
        description = "Pure monochromatic near-black canvas (#08090B) with charcoal cards & crisp white accents",
    );

    companion object {
        fun fromKey(key: String?): ExpressiveColorTheme =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: BLACK
    }
}

object PlayerTarget {
    const val APERTURE = "aperture"
    const val EXTERNAL_ASK = "external_ask"

    fun isExternal(target: String): Boolean =
        target.isNotBlank() && target != APERTURE
}

enum class PlayerUiScale(
    val key: String,
    val label: String,
    val factor: Float,
    val description: String,
) {
    SMALL(
        key = "small",
        label = "Small",
        factor = 0.82f,
        description = "Compact controls for more unobstructed video",
    ),
    NORMAL(
        key = "normal",
        label = "Normal",
        factor = 1.0f,
        description = "Balanced default size for phones and tablets",
    ),
    ZOOMED(
        key = "zoomed",
        label = "Zoomed",
        factor = 1.24f,
        description = "Larger controls for tablets, TVs, and easy tapping",
    );

    companion object {
        fun fromKey(key: String?): PlayerUiScale =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: NORMAL
    }
}

data class UserPreferences(
    val defaultPlaybackSpeed: Float = 1.0f,
    val preferredQuality: String = "1080p",
    val preferredAudioLanguage: String = "en",
    val defaultAspectMode: String = "Fit",
    val seekStepSeconds: Int = 10,
    val autoEnterPip: Boolean = true,
    val keepScreenOn: Boolean = true,
    val controlsAutoHideMs: Long = 3500L,
    val volumeGestureEnabled: Boolean = true,
    val brightnessGestureEnabled: Boolean = true,
    val holdTo2xEnabled: Boolean = true,
    val autoPlayNextEpisode: Boolean = true,
    val resumePlayback: Boolean = true,
    val subtitleEnabled: Boolean = true,
    val subtitleLanguage: String = "en",
    val subtitleFontSizeSp: Float = 18f,
    val amoledBlackMode: Boolean = true,
    val subtleBlurEnabled: Boolean = true,
    val allowNsfwContent: Boolean = false,
    val uiStyle: String = ApertureUiStyle.CLASSIC.key,
    val expressiveColorTheme: String = ExpressiveColorTheme.BLACK.key,
    val playerUiScale: String = PlayerUiScale.NORMAL.key,
    val playerTarget: String = PlayerTarget.APERTURE,
    val playerTargetName: String = "Styflix Player",
    val autoCheckUpdates: Boolean = true,
    val skippedUpdateVersion: String = "",
    val showRepoCreatorBadge: Boolean = true,
    val homeCatalogMode: String = "",
)
