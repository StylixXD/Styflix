package com.aperture.app.ui.screens.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.aperture.app.data.provider.ReadingPage
import com.aperture.app.ui.components.LocalIsTv
import com.aperture.app.ui.components.apertureFocusRing
import com.aperture.app.ui.navigation.MangaReaderPayload
import com.aperture.app.ui.theme.ApertureColors
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class MangaReadingMode(val label: String) {
    VERTICAL("Webtoon"),
    HORIZONTAL_LTR("LTR"),
    HORIZONTAL_RTL("RTL"),
}

@Composable
fun MangaReaderScreen(
    payload: MangaReaderPayload,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pages = payload.pages
    val safeInitialPage = if (pages.isEmpty()) 0 else payload.initialPage.coerceIn(0, pages.lastIndex)
    val isTv = LocalIsTv.current
    val scope = rememberCoroutineScope()

    var readingMode by remember { mutableStateOf(MangaReadingMode.VERTICAL) }
    var previousMode by remember { mutableStateOf(readingMode) }
    var showHud by remember { mutableStateOf(true) }
    var currentPage by remember(payload) { mutableIntStateOf(safeInitialPage) }
    var globalRetryTick by remember(payload) { mutableIntStateOf(0) }
    var isCurrentPageZoomed by remember { mutableStateOf(false) }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(safeInitialPage.toFloat()) }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = safeInitialPage)
    val pagerState = rememberPagerState(
        initialPage = safeInitialPage,
        pageCount = { pages.size.coerceAtLeast(1) },
    )

    // Keep list and pager positions synchronized when switching modes.
    LaunchedEffect(readingMode) {
        if (previousMode != readingMode && pages.isNotEmpty()) {
            val target = currentPage.coerceIn(0, pages.lastIndex)
            if (readingMode == MangaReadingMode.VERTICAL) {
                isCurrentPageZoomed = false
                listState.scrollToItem(target)
            } else {
                pagerState.scrollToPage(target)
            }
        }
        previousMode = readingMode
    }

    // Track visible page in vertical webtoon mode.
    LaunchedEffect(readingMode, listState, pages.size) {
        if (readingMode == MangaReadingMode.VERTICAL && pages.isNotEmpty()) {
            snapshotFlow { listState.firstVisibleItemIndex }
                .distinctUntilChanged()
                .collect { index ->
                    currentPage = index.coerceIn(0, pages.lastIndex)
                }
        }
    }

    // Track visible page in horizontal paged modes.
    LaunchedEffect(readingMode, pagerState, pages.size) {
        if (readingMode != MangaReadingMode.VERTICAL && pages.isNotEmpty()) {
            snapshotFlow { pagerState.currentPage }
                .distinctUntilChanged()
                .collect { index ->
                    currentPage = index.coerceIn(0, pages.lastIndex)
                }
        }
    }

    // Keep slider synced when not actively dragging.
    LaunchedEffect(currentPage, isScrubbing) {
        if (!isScrubbing) {
            scrubValue = currentPage.toFloat()
        }
    }

    // Report reading progress.
    LaunchedEffect(currentPage, pages.size, payload) {
        if (pages.isNotEmpty()) {
            payload.onSaveProgress?.invoke(currentPage, pages.size)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ApertureColors.PureBlack),
    ) {
        if (pages.isEmpty()) {
            MangaEmptyState(
                onRetry = { globalRetryTick += 1 },
                onBack = onBack,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            when (readingMode) {
                MangaReadingMode.VERTICAL -> {
                    val tapInteraction = remember { MutableInteractionSource() }
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = tapInteraction,
                                indication = null,
                            ) { showHud = !showHud },
                    ) {
                        itemsIndexed(
                            items = pages,
                            key = { index, page -> "${index}_${page.url}" },
                        ) { index, page ->
                            VerticalMangaPageItem(
                                page = page,
                                pageNumber = index + 1,
                                globalRetryTick = globalRetryTick,
                            )
                        }
                    }
                }

                MangaReadingMode.HORIZONTAL_LTR,
                MangaReadingMode.HORIZONTAL_RTL,
                -> {
                    HorizontalPager(
                        state = pagerState,
                        reverseLayout = readingMode == MangaReadingMode.HORIZONTAL_RTL,
                        userScrollEnabled = !isCurrentPageZoomed,
                        key = { index -> "${index}_${pages[index].url}" },
                        modifier = Modifier.fillMaxSize(),
                    ) { pageIndex ->
                        ZoomableMangaPageItem(
                            page = pages[pageIndex],
                            pageNumber = pageIndex + 1,
                            isActivePage = pagerState.currentPage == pageIndex,
                            globalRetryTick = globalRetryTick,
                            onTap = { showHud = !showHud },
                            onZoomChanged = { zoomed ->
                                if (pagerState.currentPage == pageIndex) {
                                    isCurrentPageZoomed = zoomed
                                }
                            },
                        )
                    }
                }
            }
        }

        // Top HUD bar
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            MangaTopBar(
                title = payload.title,
                chapterTitle = payload.chapterTitle,
                readingMode = readingMode,
                isTv = isTv,
                onBack = onBack,
                onSelectMode = { mode -> readingMode = mode },
            )
        }

        // Bottom HUD bar
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            MangaBottomBar(
                currentPage = if (isScrubbing) scrubValue.toInt().coerceIn(0, (pages.size - 1).coerceAtLeast(0)) else currentPage,
                totalPages = pages.size,
                sliderValue = scrubValue,
                canPreviousChapter = payload.onPreviousChapter != null,
                canNextChapter = payload.onNextChapter != null,
                onSliderChange = { value ->
                    isScrubbing = true
                    scrubValue = value
                },
                onSliderChangeFinished = {
                    val target = scrubValue.toInt().coerceIn(0, (pages.size - 1).coerceAtLeast(0))
                    isScrubbing = false
                    currentPage = target
                    scope.launch {
                        if (readingMode == MangaReadingMode.VERTICAL) {
                            listState.scrollToItem(target)
                        } else {
                            pagerState.scrollToPage(target)
                        }
                    }
                },
                onPreviousChapter = { payload.onPreviousChapter?.invoke() },
                onNextChapter = { payload.onNextChapter?.invoke() },
            )
        }
    }
}

@Composable
private fun VerticalMangaPageItem(
    page: ReadingPage,
    pageNumber: Int,
    globalRetryTick: Int,
) {
    val context = LocalContext.current
    var localRetryTick by remember(page.url) { mutableIntStateOf(0) }
    var isLoading by remember(page.url, globalRetryTick, localRetryTick) { mutableStateOf(true) }
    var isError by remember(page.url, globalRetryTick, localRetryTick) { mutableStateOf(false) }

    val request = remember(page.url, page.headers, globalRetryTick, localRetryTick, context) {
        buildPageImageRequest(
            context = context,
            page = page,
            retryToken = "${globalRetryTick}_$localRetryTick",
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isLoading || isError) Modifier.aspectRatio(0.72f) else Modifier),
    ) {
        AsyncImage(
            model = request,
            contentDescription = "Page $pageNumber",
            contentScale = ContentScale.FillWidth,
            onLoading = {
                isLoading = true
                isError = false
            },
            onSuccess = {
                isLoading = false
                isError = false
            },
            onError = {
                isLoading = false
                isError = true
            },
            modifier = Modifier.fillMaxWidth(),
        )

        if (isLoading) {
            PageLoadingPlaceholder(pageNumber = pageNumber)
        } else if (isError) {
            PageErrorPlaceholder(
                pageNumber = pageNumber,
                onRetry = { localRetryTick += 1 },
            )
        }
    }
}

@Composable
private fun ZoomableMangaPageItem(
    page: ReadingPage,
    pageNumber: Int,
    isActivePage: Boolean,
    globalRetryTick: Int,
    onTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    var localRetryTick by remember(page.url) { mutableIntStateOf(0) }
    var isLoading by remember(page.url, globalRetryTick, localRetryTick) { mutableStateOf(true) }
    var isError by remember(page.url, globalRetryTick, localRetryTick) { mutableStateOf(false) }

    var scale by remember(page.url) { mutableFloatStateOf(1f) }
    var offset by remember(page.url) { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(isActivePage) {
        if (!isActivePage && (scale != 1f || offset != Offset.Zero)) {
            scale = 1f
            offset = Offset.Zero
            onZoomChanged(false)
        }
    }

    val request = remember(page.url, page.headers, globalRetryTick, localRetryTick, context) {
        buildPageImageRequest(
            context = context,
            page = page,
            retryToken = "${globalRetryTick}_$localRetryTick",
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(page.url) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                            onZoomChanged(false)
                        } else {
                            scale = 2.5f
                            onZoomChanged(true)
                        }
                    },
                )
            }
            .pointerInput(page.url) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        // Only intercept multi-touch pinch or pan while zoomed so HorizontalPager scrolls smoothly at 1x.
                        if (pointerCount >= 2 || scale > 1.01f) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroidSize = event.calculateCentroidSize(useCurrent = false)
                            if (pointerCount >= 2 && (abs(1f - zoomChange) > 0.005f || centroidSize > 0f)) {
                                val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
                                val nextOffset = if (nextScale <= 1.01f) {
                                    Offset.Zero
                                } else {
                                    clampOffset(offset + panChange, containerSize, nextScale)
                                }
                                scale = nextScale
                                offset = nextOffset
                                onZoomChanged(nextScale > 1.01f)
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            } else if (scale > 1.01f && panChange != Offset.Zero) {
                                offset = clampOffset(offset + panChange, containerSize, scale)
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        AsyncImage(
            model = request,
            contentDescription = "Page $pageNumber",
            contentScale = ContentScale.Fit,
            onLoading = {
                isLoading = true
                isError = false
            },
            onSuccess = {
                isLoading = false
                isError = false
            },
            onError = {
                isLoading = false
                isError = true
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )

        if (isLoading) {
            PageLoadingPlaceholder(pageNumber = pageNumber)
        } else if (isError) {
            PageErrorPlaceholder(
                pageNumber = pageNumber,
                onRetry = { localRetryTick += 1 },
            )
        }
    }
}

private fun clampOffset(offset: Offset, size: IntSize, scale: Float): Offset {
    if (size.width <= 0 || size.height <= 0 || scale <= 1f) return Offset.Zero
    val maxX = (size.width * (scale - 1f)) / 2f
    val maxY = (size.height * (scale - 1f)) / 2f
    return Offset(
        x = offset.x.coerceIn(-maxX, maxX),
        y = offset.y.coerceIn(-maxY, maxY),
    )
}

private fun buildPageImageRequest(
    context: android.content.Context,
    page: ReadingPage,
    retryToken: String,
): ImageRequest = ImageRequest.Builder(context)
    .data(page.url)
    .memoryCacheKey("${page.url}#$retryToken")
    .apply {
        page.headers.forEach { (key, value) ->
            if (key.isNotBlank() && value.isNotBlank()) {
                addHeader(key, value)
            }
        }
    }
    .crossfade(true)
    .build()

@Composable
private fun PageLoadingPlaceholder(pageNumber: Int) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(24.dp),
    ) {
        CircularProgressIndicator(
            color = ApertureColors.AccentWhite,
            strokeWidth = 2.5.dp,
            modifier = Modifier.size(30.dp),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Page $pageNumber",
            style = MaterialTheme.typography.labelMedium,
            color = ApertureColors.TextSecondary,
        )
    }
}

@Composable
private fun PageErrorPlaceholder(
    pageNumber: Int,
    onRetry: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(ApertureColors.Charcoal)
            .border(1.dp, ApertureColors.GlassBorderSubtle, RoundedCornerShape(14.dp))
            .padding(20.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.BrokenImage,
            contentDescription = null,
            tint = ApertureColors.ErrorRed,
            modifier = Modifier.size(32.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Failed to load page $pageNumber",
            style = MaterialTheme.typography.bodyMedium,
            color = ApertureColors.TextPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(
                containerColor = ApertureColors.AccentWhite,
                contentColor = ApertureColors.OnAccent,
            ),
            modifier = Modifier.apertureFocusRing(RoundedCornerShape(50)),
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "Retry")
        }
    }
}

@Composable
private fun MangaEmptyState(
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.padding(32.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.BrokenImage,
            contentDescription = null,
            tint = ApertureColors.TextSecondary,
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "No pages available",
            style = MaterialTheme.typography.titleMedium,
            color = ApertureColors.TextPrimary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "The source did not return any readable pages for this chapter.",
            style = MaterialTheme.typography.bodyMedium,
            color = ApertureColors.TextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ApertureColors.AccentWhite,
                    contentColor = ApertureColors.OnAccent,
                ),
                modifier = Modifier.apertureFocusRing(RoundedCornerShape(50)),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Retry")
            }
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ApertureColors.CharcoalElevated,
                    contentColor = ApertureColors.TextPrimary,
                ),
                modifier = Modifier.apertureFocusRing(RoundedCornerShape(50)),
            ) {
                Text(text = "Back")
            }
        }
    }
}

@Composable
private fun MangaTopBar(
    title: String,
    chapterTitle: String,
    readingMode: MangaReadingMode,
    isTv: Boolean,
    onBack: () -> Unit,
    onSelectMode: (MangaReadingMode) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ApertureColors.PureBlack.copy(alpha = 0.90f))
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.apertureFocusRing(CircleShape),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = ApertureColors.TextPrimary,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp),
            ) {
                Text(
                    text = chapterTitle.ifBlank { title },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ApertureColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (chapterTitle.isNotBlank() && title.isNotBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = ApertureColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!isTv) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(ApertureColors.Charcoal)
                        .border(1.dp, ApertureColors.GlassBorderSubtle, RoundedCornerShape(50))
                        .padding(3.dp),
                ) {
                    MangaReadingMode.entries.forEach { mode ->
                        ModeChip(
                            label = mode.label,
                            selected = mode == readingMode,
                            onClick = { onSelectMode(mode) },
                        )
                    }
                }
            } else {
                IconButton(
                    onClick = {
                        val modes = MangaReadingMode.entries
                        val next = modes[(readingMode.ordinal + 1) % modes.size]
                        onSelectMode(next)
                    },
                    modifier = Modifier.apertureFocusRing(CircleShape),
                ) {
                    Icon(
                        imageVector = if (readingMode == MangaReadingMode.VERTICAL) {
                            Icons.Rounded.SwapVert
                        } else {
                            Icons.Rounded.SwapHoriz
                        },
                        contentDescription = "Switch reading mode",
                        tint = ApertureColors.TextPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bgColor = if (selected) ApertureColors.AccentWhite else Color.Transparent
    val fgColor = if (selected) ApertureColors.OnAccent else ApertureColors.TextSecondary
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .apertureFocusRing(RoundedCornerShape(50))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fgColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun MangaBottomBar(
    currentPage: Int,
    totalPages: Int,
    sliderValue: Float,
    canPreviousChapter: Boolean,
    canNextChapter: Boolean,
    onSliderChange: (Float) -> Unit,
    onSliderChangeFinished: () -> Unit,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ApertureColors.PureBlack.copy(alpha = 0.90f))
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            IconButton(
                onClick = onPreviousChapter,
                enabled = canPreviousChapter,
                modifier = Modifier.apertureFocusRing(CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = "Previous chapter",
                    tint = if (canPreviousChapter) ApertureColors.TextPrimary else ApertureColors.TextTertiary,
                )
            }

            if (totalPages > 1) {
                Slider(
                    value = sliderValue.coerceIn(0f, (totalPages - 1).toFloat()),
                    onValueChange = onSliderChange,
                    onValueChangeFinished = onSliderChangeFinished,
                    valueRange = 0f..(totalPages - 1).toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = ApertureColors.AccentWhite,
                        activeTrackColor = ApertureColors.AccentWhite,
                        inactiveTrackColor = ApertureColors.GlassBorder,
                    ),
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            Text(
                text = if (totalPages > 0) "${currentPage + 1} / $totalPages" else "0 / 0",
                style = MaterialTheme.typography.labelLarge,
                color = ApertureColors.TextPrimary,
                maxLines = 1,
            )

            IconButton(
                onClick = onNextChapter,
                enabled = canNextChapter,
                modifier = Modifier.apertureFocusRing(CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Next chapter",
                    tint = if (canNextChapter) ApertureColors.TextPrimary else ApertureColors.TextTertiary,
                )
            }
        }
    }
}
