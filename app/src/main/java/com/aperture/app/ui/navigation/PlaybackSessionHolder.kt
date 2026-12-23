package com.aperture.app.ui.navigation

import com.aperture.app.data.provider.NovelChapterContent
import com.aperture.app.data.provider.ReadingPage
import com.aperture.app.ui.screens.details.PlaybackLaunchPayload
import com.aperture.app.ui.screens.player.EmbedPlaybackPayload
import javax.inject.Inject
import javax.inject.Singleton

data class MangaReaderPayload(
    val title: String,
    val chapterTitle: String,
    val pages: List<ReadingPage>,
    val initialPage: Int = 0,
    val onSaveProgress: ((pageIndex: Int, totalPages: Int) -> Unit)? = null,
    val onPreviousChapter: (() -> Unit)? = null,
    val onNextChapter: (() -> Unit)? = null,
)

data class NovelReaderPayload(
    val title: String,
    val chapterTitle: String,
    val content: NovelChapterContent? = null,
    val error: String? = null,
    val initialScrollIndex: Int = 0,
    val onSaveProgress: ((scrollIndex: Int) -> Unit)? = null,
    val onPreviousChapter: (() -> Unit)? = null,
    val onNextChapter: (() -> Unit)? = null,
    val onRetry: (() -> Unit)? = null,
)

@Singleton
class PlaybackSessionHolder @Inject constructor() {
    @Volatile
    var currentPayload: PlaybackLaunchPayload? = null

    @Volatile
    var currentEmbedPayload: EmbedPlaybackPayload? = null

    @Volatile
    var currentMangaPayload: MangaReaderPayload? = null

    @Volatile
    var currentNovelPayload: NovelReaderPayload? = null
}
