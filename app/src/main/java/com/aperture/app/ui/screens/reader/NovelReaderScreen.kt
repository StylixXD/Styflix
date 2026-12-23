package com.aperture.app.ui.screens.reader

import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FormatLineSpacing
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.aperture.app.ui.components.apertureFocusRing
import com.aperture.app.ui.navigation.NovelReaderPayload
import com.aperture.app.ui.theme.ApertureColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import java.io.File
import java.util.Locale

private enum class NovelTheme(
    val label: String,
    val background: Color,
    val surface: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
) {
    AMOLED(
        label = "AMOLED",
        background = Color(0xFF000000),
        surface = Color(0xFF101012),
        textPrimary = Color(0xFFECECF1),
        textSecondary = Color(0xFFA0A2AD),
        border = Color(0x26FFFFFF),
    ),
    DARK_SLATE(
        label = "Slate",
        background = Color(0xFF16181D),
        surface = Color(0xFF20232B),
        textPrimary = Color(0xFFE4E7EE),
        textSecondary = Color(0xFF9EA5B5),
        border = Color(0x26FFFFFF),
    ),
    SEPIA(
        label = "Sepia",
        background = Color(0xFFF4ECD8),
        surface = Color(0xFFE9DEC2),
        textPrimary = Color(0xFF33291E),
        textSecondary = Color(0xFF6B5A45),
        border = Color(0x2933291E),
    ),
}

private enum class NovelLineSpacing(val label: String, val multiplier: Float) {
    COMPACT("Compact", 1.4f),
    RELAXED("Relaxed", 1.65f),
    SPACIOUS("Spacious", 1.9f),
}

private sealed interface NovelBlock {
    data class Heading(val text: String, val level: Int) : NovelBlock
    data class Paragraph(val text: String) : NovelBlock
    data object Divider : NovelBlock
    data class Image(val url: String, val alt: String = "") : NovelBlock
}

@Composable
fun NovelReaderScreen(
    payload: NovelReaderPayload,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var theme by remember { mutableStateOf(NovelTheme.AMOLED) }
    var fontSizeSp by remember { mutableFloatStateOf(18f) }
    var lineSpacing by remember { mutableStateOf(NovelLineSpacing.RELAXED) }
    var showHud by remember { mutableStateOf(true) }
    var showSettings by remember { mutableStateOf(false) }

    var blocks by remember(payload.content) { mutableStateOf<List<NovelBlock>>(emptyList()) }
    var isParsing by remember(payload.content, payload.error) {
        mutableStateOf(payload.error == null && payload.content != null)
    }
    var restoredForPayload by remember(payload) { mutableStateOf(false) }

    val hasContentError = payload.error != null || payload.content == null
    val listState = rememberLazyListState()

    // Parse HTML into structured blocks off the main thread.
    LaunchedEffect(payload.content, payload.error) {
        val content = payload.content
        if (payload.error != null || content == null) {
            blocks = emptyList()
            isParsing = false
            return@LaunchedEffect
        }
        isParsing = true
        val parsed = withContext(Dispatchers.Default) {
            parseNovelHtml(content.html, content.localBaseDir)
        }
        blocks = parsed
        isParsing = false
    }

    // Restore initial scroll position once blocks are ready.
    LaunchedEffect(payload, blocks.size, isParsing) {
        if (!isParsing && !restoredForPayload && blocks.isNotEmpty() && !hasContentError) {
            val target = payload.initialScrollIndex.coerceIn(0, blocks.lastIndex)
            if (target > 0) {
                listState.scrollToItem(target)
            }
            restoredForPayload = true
        }
    }

    // Save scroll progress only when the chapter loaded cleanly with readable content.
    val canSaveProgress = !hasContentError && !isParsing && blocks.isNotEmpty() && restoredForPayload
    val latestOnSaveProgress by rememberUpdatedState(payload.onSaveProgress)
    LaunchedEffect(canSaveProgress, listState, payload) {
        if (canSaveProgress) {
            snapshotFlow { listState.firstVisibleItemIndex }
                .distinctUntilChanged()
                .collect { firstVisible ->
                    latestOnSaveProgress?.invoke(firstVisible)
                }
        }
    }

    // Optional Android TextToSpeech controller, disposed cleanly on exit.
    val scope = rememberCoroutineScope()
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var ttsChunks by remember { mutableStateOf<List<String>>(emptyList()) }
    var ttsIndex by remember { mutableIntStateOf(0) }

    fun stopSpeaking() {
        runCatching { ttsEngine?.stop() }
        isSpeaking = false
        ttsChunks = emptyList()
        ttsIndex = 0
    }

    val speakNextRef = rememberUpdatedState<(Int) -> Unit> { index ->
        val engine = ttsEngine
        val chunks = ttsChunks
        if (engine == null || !ttsReady || index >= chunks.size) {
            isSpeaking = false
            return@rememberUpdatedState
        }
        ttsIndex = index
        engine.speak(chunks[index], TextToSpeech.QUEUE_FLUSH, null, "aperture_novel_$index")
    }

    fun startSpeaking() {
        if (hasContentError || blocks.isEmpty()) return
        val startBlock = listState.firstVisibleItemIndex.coerceIn(0, blocks.lastIndex)
        val chunks = buildTtsChunks(blocks.drop(startBlock))
        if (chunks.isEmpty()) return
        ttsChunks = chunks
        ttsIndex = 0
        isSpeaking = true

        val existing = ttsEngine
        if (existing != null && ttsReady) {
            speakNextRef.value(0)
        } else if (existing == null) {
            var created: TextToSpeech? = null
            created = TextToSpeech(context.applicationContext) { status ->
                scope.launch {
                    val ok = status == TextToSpeech.SUCCESS
                    ttsReady = ok
                    if (ok) {
                        val activeEngine = created ?: ttsEngine
                        runCatching { activeEngine?.language = Locale.getDefault() }
                        activeEngine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) = Unit
                            override fun onDone(utteranceId: String?) {
                                scope.launch {
                                    val currentIdx = utteranceId
                                        ?.removePrefix("aperture_novel_")
                                        ?.toIntOrNull()
                                        ?: ttsIndex
                                    val nextIdx = currentIdx + 1
                                    if (isSpeaking && nextIdx < ttsChunks.size) {
                                        speakNextRef.value(nextIdx)
                                    } else {
                                        isSpeaking = false
                                    }
                                }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                scope.launch { isSpeaking = false }
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                scope.launch { isSpeaking = false }
                            }
                        })
                        if (isSpeaking) {
                            speakNextRef.value(0)
                        }
                    } else {
                        isSpeaking = false
                    }
                }
            }
            ttsEngine = created
        }
    }

    LaunchedEffect(payload) {
        stopSpeaking()
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                ttsEngine?.stop()
                ttsEngine?.shutdown()
            }
            ttsEngine = null
            ttsReady = false
            isSpeaking = false
        }
    }

    val backgroundColor = if (theme == NovelTheme.AMOLED) ApertureColors.PureBlack else theme.background
    val firstVisibleIndex = listState.firstVisibleItemIndex

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor),
    ) {
        when {
            hasContentError -> {
                NovelErrorState(
                    message = payload.error?.takeIf { it.isNotBlank() }
                        ?: "Chapter content could not be loaded.",
                    textColor = theme.textPrimary,
                    secondaryColor = theme.textSecondary,
                    onRetry = payload.onRetry,
                    onBack = onBack,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            isParsing -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            color = theme.textPrimary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(32.dp),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Preparing chapter…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = theme.textSecondary,
                        )
                    }
                }
            }

            blocks.isEmpty() -> {
                NovelErrorState(
                    message = "This chapter appears to be empty.",
                    textColor = theme.textPrimary,
                    secondaryColor = theme.textSecondary,
                    onRetry = payload.onRetry,
                    onBack = onBack,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            else -> {
                val tapInteraction = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = tapInteraction,
                            indication = null,
                        ) {
                            showHud = !showHud
                            if (!showHud) showSettings = false
                        },
                ) {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            start = 22.dp,
                            end = 22.dp,
                            top = 92.dp,
                            bottom = 112.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp),
                    ) {
                        item(key = "chapter_header") {
                            Column(modifier = Modifier.padding(bottom = 10.dp)) {
                                Text(
                                    text = payload.chapterTitle.ifBlank { payload.title },
                                    fontSize = (fontSizeSp + 6f).sp,
                                    lineHeight = ((fontSizeSp + 6f) * 1.25f).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = theme.textPrimary,
                                )
                                if (payload.chapterTitle.isNotBlank() && payload.title.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = payload.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = theme.textSecondary,
                                    )
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                HorizontalDivider(color = theme.border)
                            }
                        }

                        itemsIndexed(
                            items = blocks,
                            key = { index, _ -> "block_$index" },
                        ) { _, block ->
                            NovelBlockItem(
                                block = block,
                                theme = theme,
                                fontSizeSp = fontSizeSp,
                                lineSpacing = lineSpacing,
                            )
                        }
                    }
                }
            }
        }

        // Top HUD + collapsible settings sheet
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.surface.copy(alpha = 0.94f))
                    .statusBarsPadding(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.apertureFocusRing(CircleShape),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = theme.textPrimary,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp),
                    ) {
                        Text(
                            text = payload.chapterTitle.ifBlank { payload.title },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = theme.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (payload.chapterTitle.isNotBlank() && payload.title.isNotBlank()) {
                            Text(
                                text = payload.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = theme.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = { showSettings = !showSettings },
                        modifier = Modifier.apertureFocusRing(CircleShape),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Reader settings",
                            tint = theme.textPrimary,
                        )
                    }
                }

                AnimatedVisibility(visible = showSettings) {
                    NovelSettingsPanel(
                        theme = theme,
                        fontSizeSp = fontSizeSp,
                        lineSpacing = lineSpacing,
                        onSelectTheme = { theme = it },
                        onFontSizeChange = { fontSizeSp = it },
                        onCycleLineSpacing = {
                            val values = NovelLineSpacing.entries
                            lineSpacing = values[(lineSpacing.ordinal + 1) % values.size]
                        },
                    )
                }

                HorizontalDivider(color = theme.border)
            }
        }

        // Bottom HUD bar
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.surface.copy(alpha = 0.94f))
                    .navigationBarsPadding(),
            ) {
                HorizontalDivider(color = theme.border)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    IconButton(
                        onClick = { payload.onPreviousChapter?.invoke() },
                        enabled = payload.onPreviousChapter != null,
                        modifier = Modifier.apertureFocusRing(CircleShape),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Previous chapter",
                            tint = if (payload.onPreviousChapter != null) {
                                theme.textPrimary
                            } else {
                                theme.textSecondary.copy(alpha = 0.4f)
                            },
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val canTts = !hasContentError && !isParsing && blocks.isNotEmpty()
                        IconButton(
                            onClick = {
                                if (isSpeaking) stopSpeaking() else startSpeaking()
                            },
                            enabled = canTts,
                            modifier = Modifier.apertureFocusRing(CircleShape),
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = if (isSpeaking) "Stop read aloud" else "Read aloud",
                                tint = if (canTts) theme.textPrimary else theme.textSecondary.copy(alpha = 0.4f),
                            )
                        }

                        if (!hasContentError && blocks.isNotEmpty()) {
                            val clamped = firstVisibleIndex.coerceIn(0, blocks.lastIndex)
                            val percent = ((clamped + 1).toFloat() / blocks.size.toFloat() * 100f).toInt()
                            Text(
                                text = "$percent%",
                                style = MaterialTheme.typography.labelLarge,
                                color = theme.textSecondary,
                            )
                        }
                    }

                    IconButton(
                        onClick = { payload.onNextChapter?.invoke() },
                        enabled = payload.onNextChapter != null,
                        modifier = Modifier.apertureFocusRing(CircleShape),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Next chapter",
                            tint = if (payload.onNextChapter != null) {
                                theme.textPrimary
                            } else {
                                theme.textSecondary.copy(alpha = 0.4f)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NovelSettingsPanel(
    theme: NovelTheme,
    fontSizeSp: Float,
    lineSpacing: NovelLineSpacing,
    onSelectTheme: (NovelTheme) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onCycleLineSpacing: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        // Theme switcher
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Theme",
                style = MaterialTheme.typography.labelLarge,
                color = theme.textSecondary,
                modifier = Modifier.width(68.dp),
            )
            NovelTheme.entries.forEach { candidate ->
                val selected = candidate == theme
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .apertureFocusRing(RoundedCornerShape(10.dp))
                        .background(candidate.background)
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) theme.textPrimary else theme.border,
                            shape = RoundedCornerShape(10.dp),
                        )
                        .clickable { onSelectTheme(candidate) }
                        .padding(vertical = 8.dp),
                ) {
                    Text(
                        text = candidate.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = candidate.textPrimary,
                    )
                }
            }
        }

        // Font size slider (14sp - 26sp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "${fontSizeSp.toInt()}sp",
                style = MaterialTheme.typography.labelLarge,
                color = theme.textSecondary,
                modifier = Modifier.width(68.dp),
            )
            Slider(
                value = fontSizeSp,
                onValueChange = { value -> onFontSizeChange(value.coerceIn(14f, 26f)) },
                valueRange = 14f..26f,
                colors = SliderDefaults.colors(
                    thumbColor = theme.textPrimary,
                    activeTrackColor = theme.textPrimary,
                    inactiveTrackColor = theme.border,
                ),
                modifier = Modifier.weight(1f),
            )
        }

        // Line height toggle
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Spacing",
                style = MaterialTheme.typography.labelLarge,
                color = theme.textSecondary,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .apertureFocusRing(RoundedCornerShape(50))
                    .background(theme.background)
                    .border(1.dp, theme.border, RoundedCornerShape(50))
                    .clickable(onClick = onCycleLineSpacing)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FormatLineSpacing,
                    contentDescription = null,
                    tint = theme.textPrimary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = lineSpacing.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = theme.textPrimary,
                )
            }
        }
    }
}

@Composable
private fun NovelBlockItem(
    block: NovelBlock,
    theme: NovelTheme,
    fontSizeSp: Float,
    lineSpacing: NovelLineSpacing,
) {
    when (block) {
        is NovelBlock.Heading -> {
            val headingBoost = when (block.level) {
                1 -> 6f
                2 -> 4f
                3 -> 2.5f
                else -> 1.5f
            }
            Text(
                text = block.text,
                fontSize = (fontSizeSp + headingBoost).sp,
                lineHeight = ((fontSizeSp + headingBoost) * 1.3f).sp,
                fontWeight = FontWeight.Bold,
                color = theme.textPrimary,
                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
            )
        }

        is NovelBlock.Paragraph -> {
            Text(
                text = block.text,
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp * lineSpacing.multiplier).sp,
                color = theme.textPrimary,
            )
        }

        is NovelBlock.Divider -> {
            HorizontalDivider(
                color = theme.border,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }

        is NovelBlock.Image -> {
            val context = LocalContext.current
            val request = remember(block.url, context) {
                ImageRequest.Builder(context)
                    .data(block.url)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = block.alt.ifBlank { "Chapter illustration" },
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp)),
            )
        }
    }
}

@Composable
private fun NovelErrorState(
    message: String,
    textColor: Color,
    secondaryColor: Color,
    onRetry: (() -> Unit)?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.padding(32.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = ApertureColors.ErrorRed,
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Could not load chapter",
            style = MaterialTheme.typography.titleMedium,
            color = textColor,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = secondaryColor,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (onRetry != null) {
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

private fun parseNovelHtml(
    html: String,
    localBaseDir: String?,
): List<NovelBlock> {
    if (html.isBlank()) return emptyList()
    val doc = runCatching { Jsoup.parse(html) }.getOrNull() ?: return emptyList()
    val body = doc.body() ?: return emptyList()

    val result = mutableListOf<NovelBlock>()
    val inlineBuffer = StringBuilder()

    fun flushInline() {
        val text = inlineBuffer.toString()
            .lines()
            .joinToString("\n") { it.trim() }
            .trim()
        inlineBuffer.clear()
        if (text.isNotEmpty()) {
            result.add(NovelBlock.Paragraph(text))
        }
    }

    fun resolveImageUrl(src: String): String {
        val trimmed = src.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("file://", ignoreCase = true) ||
            trimmed.startsWith("content://", ignoreCase = true) ||
            trimmed.startsWith("data:", ignoreCase = true)
        ) {
            return trimmed
        }
        return if (!localBaseDir.isNullOrBlank()) {
            runCatching { File(localBaseDir, trimmed).toURI().toString() }.getOrDefault(trimmed)
        } else {
            trimmed
        }
    }

    fun extractTextWithBreaks(node: Node, out: StringBuilder) {
        when (node) {
            is TextNode -> out.append(node.text())
            is Element -> {
                val tag = node.tagName().lowercase()
                when (tag) {
                    "script", "style", "noscript", "head" -> return
                    "br" -> out.append('\n')
                    else -> node.childNodes().forEach { extractTextWithBreaks(it, out) }
                }
            }
        }
    }

    fun walk(nodes: List<Node>) {
        for (node in nodes) {
            when (node) {
                is TextNode -> {
                    val t = node.text()
                    if (t.isNotBlank() || inlineBuffer.isNotEmpty()) {
                        inlineBuffer.append(t)
                    }
                }

                is Element -> {
                    val tag = node.tagName().lowercase()
                    when (tag) {
                        "script", "style", "noscript", "head" -> continue
                        "br" -> inlineBuffer.append('\n')
                        "hr" -> {
                            flushInline()
                            result.add(NovelBlock.Divider)
                        }
                        "img" -> {
                            flushInline()
                            val rawSrc = node.attr("src")
                                .ifBlank { node.attr("data-src") }
                                .ifBlank { node.attr("data-lazy-src") }
                            val resolved = resolveImageUrl(rawSrc)
                            if (resolved.isNotEmpty()) {
                                result.add(NovelBlock.Image(url = resolved, alt = node.attr("alt")))
                            }
                        }
                        "h1", "h2", "h3", "h4", "h5", "h6" -> {
                            flushInline()
                            val level = tag.removePrefix("h").toIntOrNull() ?: 2
                            val headingText = node.text().trim()
                            if (headingText.isNotEmpty()) {
                                result.add(NovelBlock.Heading(headingText, level))
                            }
                        }
                        "p", "blockquote", "li" -> {
                            flushInline()
                            if (node.select("img").isNotEmpty()) {
                                walk(node.childNodes())
                                flushInline()
                            } else {
                                val sb = StringBuilder()
                                extractTextWithBreaks(node, sb)
                                val text = sb.toString()
                                    .lines()
                                    .joinToString("\n") { it.trim() }
                                    .trim()
                                if (text.isNotEmpty()) {
                                    result.add(NovelBlock.Paragraph(text))
                                }
                            }
                        }
                        "div", "section", "article", "main", "ul", "ol", "header", "footer" -> {
                            flushInline()
                            walk(node.childNodes())
                            flushInline()
                        }
                        else -> {
                            if (node.select("img, p, div, h1, h2, h3, h4, h5, h6, hr").isNotEmpty()) {
                                flushInline()
                                walk(node.childNodes())
                                flushInline()
                            } else {
                                val sb = StringBuilder()
                                extractTextWithBreaks(node, sb)
                                inlineBuffer.append(sb)
                            }
                        }
                    }
                }
            }
        }
    }

    walk(body.childNodes())
    flushInline()

    if (result.isEmpty()) {
        val fallback = body.text().trim()
        if (fallback.isNotEmpty()) {
            fallback.split(Regex("\\n\\s*\\n"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach { result.add(NovelBlock.Paragraph(it)) }
        }
    }

    return result
}

private fun buildTtsChunks(blocks: List<NovelBlock>, maxChunkLen: Int = 3500): List<String> {
    val chunks = mutableListOf<String>()
    for (block in blocks) {
        val text = when (block) {
            is NovelBlock.Heading -> block.text.trim()
            is NovelBlock.Paragraph -> block.text.trim()
            else -> ""
        }
        if (text.isEmpty()) continue
        if (text.length <= maxChunkLen) {
            chunks.add(text)
        } else {
            var start = 0
            while (start < text.length) {
                var end = (start + maxChunkLen).coerceAtMost(text.length)
                if (end < text.length) {
                    val lastSpace = text.lastIndexOf(' ', end)
                    if (lastSpace > start) end = lastSpace
                }
                val part = text.substring(start, end).trim()
                if (part.isNotEmpty()) chunks.add(part)
                start = end.coerceAtLeast(start + 1)
            }
        }
    }
    return chunks
}
