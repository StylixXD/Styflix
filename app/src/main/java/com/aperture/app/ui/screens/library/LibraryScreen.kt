package com.aperture.app.ui.screens.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed as lazyRowItemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.Context
import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.aperture.app.data.download.DownloadItemUi
import com.aperture.app.data.download.DownloadStatus
import com.aperture.app.data.download.MediaDownloadManager
import com.aperture.app.data.local.WatchProgressEntity
import com.aperture.app.domain.model.ApertureUiStyle
import com.aperture.app.domain.model.ContentSafetyFilter
import com.aperture.app.domain.model.MediaItem
import com.aperture.app.ui.components.AperturePosterCard
import com.aperture.app.ui.components.ApertureWavyProgressBar
import com.aperture.app.ui.components.ContinueWatchingCard
import com.aperture.app.ui.components.GlassPanel
import com.aperture.app.ui.components.LocalAllowNsfw
import com.aperture.app.ui.components.LocalUiStyle
import com.aperture.app.ui.components.LocalUseGlassUi
import com.aperture.app.ui.components.apertureFocusRing
import com.aperture.app.ui.components.aperturePressScale
import com.aperture.app.ui.screens.details.PlaybackLaunchPayload
import com.aperture.app.ui.theme.ApertureColors
import com.aperture.app.ui.theme.ApertureMotion

@Composable
fun LibraryScreen(
    onMediaClick: (MediaItem) -> Unit,
    onResumeClick: (WatchProgressEntity) -> Unit,
    onPlayDownload: (PlaybackLaunchPayload) -> Unit = {},
    downloadsOnly: Boolean = false,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val watchlist by viewModel.watchlist.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val downloadNotice by viewModel.downloadNotice.collectAsStateWithLifecycle()
    val activeProfileLabel by viewModel.activeProfileLabel.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(downloadNotice) {
        val msg = downloadNotice
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearDownloadNotice()
        }
    }

    val tabs = listOf("Continue", "Watchlist", "Favorites", "History")
    var selectedTab by remember { mutableIntStateOf(0) }
    val activeSection = if (downloadsOnly) 4 else selectedTab

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ApertureColors.PureBlack)
            .statusBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = if (downloadsOnly) "Downloads" else "Saved",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = ApertureColors.TextPrimary,
                )
                val isExpressiveHeader = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
                if (!activeProfileLabel.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(if (isExpressiveHeader) 14.dp else 999.dp),
                        color = if (isExpressiveHeader) ApertureColors.SecondaryContainer else ApertureColors.CharcoalElevated,
                    ) {
                        Text(
                            text = activeProfileLabel.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isExpressiveHeader) ApertureColors.OnSecondaryContainer else ApertureColors.AccentWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            if (!downloadsOnly && selectedTab == 3 && history.isNotEmpty()) {
                TextButton(
                    onClick = viewModel::clearHistory,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("saved_clear_history_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = ApertureColors.TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Clear", color = ApertureColors.TextSecondary)
                }
            }
        }

        val useGlassUi = LocalUseGlassUi.current
        val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
        if (!downloadsOnly) {
        if (useGlassUi) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                lazyRowItemsIndexed(tabs, key = { _, title -> "saved_tab_$title" }) { index, title ->
                    val selected = selectedTab == index
                    val tabCorner by animateDpAsState(
                        targetValue = when {
                            isExpressive && selected -> 16.dp
                            isExpressive -> 24.dp
                            else -> 22.dp
                        },
                        animationSpec = ApertureMotion.spatialExpressiveBounce(),
                        label = "saved_tab_corner",
                    )
                    val chipShape = RoundedCornerShape(tabCorner)
                    val tabBg by animateColorAsState(
                        targetValue = when {
                            selected && isExpressive -> ApertureColors.AccentContainer
                            selected -> ApertureColors.AccentWhite
                            isExpressive -> ApertureColors.ExpressiveSurface
                            else -> ApertureColors.CardSurfaceTranslucent
                        },
                        animationSpec = ApertureMotion.effectsDefault(),
                        label = "saved_tab_bg",
                    )
                    val tabContentColor = when {
                        selected && isExpressive -> ApertureColors.OnAccentContainer
                        selected -> ApertureColors.OnAccent
                        else -> ApertureColors.TextSecondary
                    }
                    val interaction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = { selectedTab = index },
                        interactionSource = interaction,
                        shape = chipShape,
                        color = tabBg,
                        border = if (selected) {
                            if (isExpressive) BorderStroke(1.dp, ApertureColors.AccentWhite.copy(alpha = 0.5f)) else null
                        } else {
                            BorderStroke(
                                if (isExpressive) 0.9.dp else 0.75.dp,
                                if (isExpressive) ApertureColors.GlassBorderSubtle else Color.White.copy(alpha = 0.16f),
                            )
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .aperturePressScale(interaction)
                            .apertureFocusRing(shape = chipShape, borderWidth = 2.dp)
                            .testTag("saved_tab_${title.lowercase()}"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = tabContentColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        } else {
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = ApertureColors.PureBlack,
                contentColor = ApertureColors.TextPrimary,
                edgePadding = 16.dp,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = ApertureColors.AccentWhite,
                    )
                },
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        modifier = Modifier.testTag("saved_tab_${title.lowercase()}"),
                        text = {
                            Text(
                                text = title,
                                color = if (selectedTab == index) ApertureColors.TextPrimary else ApertureColors.TextTertiary,
                            )
                        },
                    )
                }
            }
        }
        }

        when (activeSection) {
            0 -> {
                if (continueWatching.isEmpty()) {
                    EmptyLibraryMessage(
                        icon = Icons.Rounded.PlayCircleOutline,
                        message = "Nothing in progress yet. Start watching any title to resume here.",
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 168.dp),
                        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 110.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        itemsIndexed(
                            items = continueWatching,
                            key = { idx, entry -> "continue_${idx}_${entry.key}" },
                        ) { _, entry ->
                            ContinueWatchingCard(
                                entry = entry,
                                onClick = { onResumeClick(entry) },
                                onRemove = {
                                    viewModel.removeProgressEntry(entry) { removed ->
                                        scope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            val res = snackbarHostState.showSnackbar(
                                                message = "Removed ${removed.title}",
                                                actionLabel = "Undo",
                                                duration = SnackbarDuration.Short,
                                            )
                                            if (res == SnackbarResult.ActionPerformed) {
                                                viewModel.restoreProgressEntries(listOf(removed))
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("saved_continue_card_${entry.subjectId}"),
                            )
                        }
                    }
                }
            }
            1 -> {
                if (watchlist.isEmpty()) {
                    EmptyLibraryMessage(
                        icon = Icons.Rounded.BookmarkBorder,
                        message = "Your watchlist is empty. Save movies, shows, or anime to watch later.",
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 110.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        itemsIndexed(
                            items = watchlist,
                            key = { idx, item -> "watchlist_${idx}_${item.id}" },
                        ) { _, item ->
                            AperturePosterCard(
                                item = item,
                                onClick = { onMediaClick(item) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("saved_watchlist_card_${item.id}"),
                            )
                        }
                    }
                }
            }
            2 -> {
                if (favorites.isEmpty()) {
                    EmptyLibraryMessage(
                        icon = Icons.Rounded.FavoriteBorder,
                        message = "No favorites yet. Tap Favorite on any title to add it here.",
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 110.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        itemsIndexed(
                            items = favorites,
                            key = { idx, item -> "favorite_${idx}_${item.id}" },
                        ) { _, item ->
                            AperturePosterCard(
                                item = item,
                                onClick = { onMediaClick(item) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("saved_favorite_card_${item.id}"),
                            )
                        }
                    }
                }
            }
            3 -> {
                if (history.isEmpty()) {
                    EmptyLibraryMessage(
                        icon = Icons.Rounded.History,
                        message = "Your watch history is empty.",
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 196.dp),
                        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 110.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        itemsIndexed(
                            items = history,
                            key = { idx, entry -> "history_${idx}_${entry.key}" },
                        ) { _, entry ->
                            HistoryCompactBox(
                                entry = entry,
                                onClick = { onResumeClick(entry) },
                                onRemove = {
                                    viewModel.removeProgressEntry(entry) { removed ->
                                        scope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            val res = snackbarHostState.showSnackbar(
                                                message = "Removed ${removed.title}",
                                                actionLabel = "Undo",
                                                duration = SnackbarDuration.Short,
                                            )
                                            if (res == SnackbarResult.ActionPerformed) {
                                                viewModel.restoreProgressEntries(listOf(removed))
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
            4 -> {
                val context = LocalContext.current
                val dlPrefs = remember(context) {
                    context.getSharedPreferences("styflix_download_prefs", Context.MODE_PRIVATE)
                }
                var queuePaused by remember { mutableStateOf(dlPrefs.getBoolean("queue_paused", false)) }
                var wifiOnly by remember { mutableStateOf(dlPrefs.getBoolean("wifi_only", true)) }
                var parallelLimit by remember { mutableIntStateOf(dlPrefs.getInt("parallel_limit", 2).coerceIn(1, 3)) }
                val usedByStyflixBytes = remember(downloads) {
                    downloads.sumOf { it.totalBytes.coerceAtLeast(0L) }
                }
                val (totalDeviceBytes, freeDeviceBytes) = remember {
                    runCatching {
                        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                        val stat = StatFs(dir.absolutePath)
                        stat.totalBytes to stat.availableBytes
                    }.getOrDefault(1L to 0L)
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 260.dp),
                    contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 110.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "download_manager_header") {
                        SmartDownloadManagerPanel(
                            totalItems = downloads.size,
                            usedByStyflixBytes = usedByStyflixBytes,
                            totalDeviceBytes = totalDeviceBytes,
                            freeDeviceBytes = freeDeviceBytes,
                            queuePaused = queuePaused,
                            wifiOnly = wifiOnly,
                            parallelLimit = parallelLimit,
                            onToggleQueuePaused = {
                                queuePaused = !queuePaused
                                dlPrefs.edit().putBoolean("queue_paused", queuePaused).apply()
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (queuePaused) "Download queue paused" else "Download queue resumed",
                                        duration = SnackbarDuration.Short,
                                    )
                                }
                            },
                            onToggleWifiOnly = { enabled ->
                                wifiOnly = enabled
                                dlPrefs.edit().putBoolean("wifi_only", enabled).apply()
                            },
                            onSelectParallelLimit = { limit ->
                                parallelLimit = limit
                                dlPrefs.edit().putInt("parallel_limit", limit).apply()
                            },
                        )
                    }
                    if (downloads.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "downloads_empty") {
                            EmptyLibraryMessage(
                                icon = Icons.Rounded.Download,
                                message = "No downloads yet. Tap the download icon beside Play on any movie, series, or anime to save it to Downloads/Styflix/.",
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = downloads,
                            key = { idx, item -> "download_${idx}_${item.entity.downloadId}" },
                        ) { _, item ->
                            DownloadCompactCard(
                                item = item,
                                onPlayInApp = { viewModel.playDownloadInApp(item, onPlayDownload) },
                                onPlayExternally = { viewModel.playDownloadExternally(item) },
                                onDelete = { viewModel.deleteDownload(item) },
                            )
                        }
                    }
                }
            }
        }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 92.dp),
        )
    }
}

@Composable
private fun SmartDownloadManagerPanel(
    totalItems: Int,
    usedByStyflixBytes: Long,
    totalDeviceBytes: Long,
    freeDeviceBytes: Long,
    queuePaused: Boolean,
    wifiOnly: Boolean,
    parallelLimit: Int,
    onToggleQueuePaused: () -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onSelectParallelLimit: (Int) -> Unit,
) {
    val usedDeviceBytes = (totalDeviceBytes - freeDeviceBytes).coerceAtLeast(0L)
    val storageRatio = if (totalDeviceBytes > 0L) {
        (usedDeviceBytes.toFloat() / totalDeviceBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val styflixLabel = MediaDownloadManager.formatBytes(usedByStyflixBytes).ifBlank { "0 MB" }
    val freeLabel = MediaDownloadManager.formatBytes(freeDeviceBytes).ifBlank { "—" }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ApertureColors.Charcoal,
        border = BorderStroke(0.75.dp, ApertureColors.GlassBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = ApertureColors.TextPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(
                            text = "Downloads & Storage",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ApertureColors.TextPrimary,
                        )
                        Text(
                            text = "$totalItems saved • $styflixLabel used • $freeLabel free",
                            style = MaterialTheme.typography.labelSmall,
                            color = ApertureColors.TextSecondary,
                        )
                    }
                }
                Surface(
                    onClick = onToggleQueuePaused,
                    shape = RoundedCornerShape(10.dp),
                    color = if (queuePaused) ApertureColors.AccentWhite else ApertureColors.CharcoalElevated,
                    border = if (queuePaused) null else BorderStroke(0.75.dp, ApertureColors.GlassBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = if (queuePaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = null,
                            tint = if (queuePaused) ApertureColors.OnAccent else ApertureColors.TextPrimary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = if (queuePaused) "Resume" else "Pause",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (queuePaused) ApertureColors.OnAccent else ApertureColors.TextPrimary,
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(ApertureColors.CharcoalElevated),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(storageRatio)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(ApertureColors.AccentWhite),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = ApertureColors.TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Wi-Fi only",
                        style = MaterialTheme.typography.bodySmall,
                        color = ApertureColors.TextPrimary,
                    )
                }
                Switch(
                    checked = wifiOnly,
                    onCheckedChange = onToggleWifiOnly,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ApertureColors.OnAccent,
                        checkedTrackColor = ApertureColors.AccentWhite,
                        uncheckedThumbColor = ApertureColors.TextSecondary,
                        uncheckedTrackColor = ApertureColors.CharcoalElevated,
                    ),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Parallel episodes",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApertureColors.TextPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 2, 3).forEach { limit ->
                        val selected = parallelLimit == limit
                        Surface(
                            onClick = { onSelectParallelLimit(limit) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) ApertureColors.AccentWhite else ApertureColors.CharcoalElevated,
                            border = if (selected) null else BorderStroke(0.75.dp, ApertureColors.GlassBorder),
                        ) {
                            Text(
                                text = "$limit",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) ApertureColors.OnAccent else ApertureColors.TextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DownloadCompactCard(
    item: DownloadItemUi,
    onPlayInApp: () -> Unit,
    onPlayExternally: () -> Unit,
    onDelete: () -> Unit,
) {
    val allowNsfw = LocalAllowNsfw.current
    val entity = item.entity
    if (!allowNsfw && !ContentSafetyFilter.isSafeMetadata(entity.title, entity.detailPath)) return

    val statusText = when (item.status) {
        DownloadStatus.PENDING -> "Queued…"
        DownloadStatus.RUNNING -> {
            val down = MediaDownloadManager.formatBytes(item.bytesDownloaded)
            val total = MediaDownloadManager.formatBytes(item.totalBytes)
            when {
                down.isNotBlank() && total.isNotBlank() -> "${item.progressPercent}% • $down / $total"
                item.progressPercent > 0 -> "Downloading ${item.progressPercent}%"
                else -> "Downloading…"
            }
        }
        DownloadStatus.PAUSED -> "Paused • ${item.progressPercent}%"
        DownloadStatus.SUCCESSFUL -> {
            val size = MediaDownloadManager.formatBytes(item.totalBytes)
            if (size.isNotBlank()) "Ready • $size • Downloads/Styflix" else "Ready • Downloads/Styflix"
        }
        DownloadStatus.FAILED -> if (item.reason == -1) "File removed from Downloads" else "Download failed"
    }

    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val cardShape = RoundedCornerShape(if (isExpressive) 20.dp else 14.dp)

    GlassPanel(
        shape = cardShape,
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .then(
                if (item.status == DownloadStatus.SUCCESSFUL) {
                    Modifier.clickable(onClick = onPlayInApp)
                } else {
                    Modifier
                },
            )
            .testTag("saved_download_card_${entity.downloadId}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AsyncImage(
                    model = entity.posterUrl,
                    contentDescription = entity.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 50.dp, height = 72.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ApertureColors.Charcoal),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = entity.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ApertureColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (entity.season > 0 && entity.episode > 0) {
                            DownloadBadge("S${entity.season} E${entity.episode}")
                        }
                        if (entity.qualityLabel.isNotBlank()) {
                            DownloadBadge(entity.qualityLabel)
                        }
                        if (entity.audioLabel.isNotBlank() && !entity.audioLabel.equals("Original", ignoreCase = true)) {
                            DownloadBadge(entity.audioLabel)
                        }
                        if (entity.subtitleLabel.isNotBlank()) {
                            DownloadBadge("CC: ${entity.subtitleLabel}")
                        }
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = when (item.status) {
                            DownloadStatus.FAILED -> ApertureColors.ErrorRed
                            DownloadStatus.SUCCESSFUL -> ApertureColors.TextSecondary
                            else -> ApertureColors.TextTertiary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (item.isActive) {
                val trackBg = if (isExpressive) ApertureColors.AccentContainer.copy(alpha = 0.55f) else ApertureColors.CharcoalElevated
                if (item.totalBytes > 0L) {
                    ApertureWavyProgressBar(
                        progress = (item.progressPercent / 100f).coerceIn(0f, 1f),
                        color = ApertureColors.AccentWhite,
                        trackColor = trackBg,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    ApertureWavyProgressBar(
                        progress = null,
                        color = ApertureColors.AccentWhite,
                        trackColor = trackBg,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (item.status == DownloadStatus.SUCCESSFUL) {
                    TextButton(
                        onClick = onPlayInApp,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("saved_download_play_${entity.downloadId}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = ApertureColors.AccentWhite,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Play",
                            color = ApertureColors.AccentWhite,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    IconButton(
                        onClick = onPlayExternally,
                        modifier = Modifier.testTag("saved_download_external_${entity.downloadId}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = "Open in external player",
                            tint = ApertureColors.TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("saved_download_delete_${entity.downloadId}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = if (item.isActive) "Cancel download" else "Delete download",
                        tint = ApertureColors.TextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadBadge(text: String) {
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    Surface(
        shape = if (isExpressive) RoundedCornerShape(10.dp) else RoundedCornerShape(6.dp),
        color = if (isExpressive) ApertureColors.TertiaryContainer else ApertureColors.CharcoalElevated,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (isExpressive) ApertureColors.OnTertiaryContainer else ApertureColors.TextSecondary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = if (isExpressive) 8.dp else 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun HistoryCompactBox(
    entry: WatchProgressEntity,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val allowNsfw = LocalAllowNsfw.current
    if (!allowNsfw && !ContentSafetyFilter.isSafeMetadata(entry.title, entry.detailPath)) return
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val boxShape = RoundedCornerShape(if (isExpressive) 18.dp else 12.dp)

    GlassPanel(
        shape = boxShape,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 76.dp)
            .clip(boxShape)
            .clickable(onClick = onClick)
            .testTag("saved_history_card_${entry.subjectId}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AsyncImage(
                model = entry.posterUrl,
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 46.dp, height = 64.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(ApertureColors.Charcoal),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = ApertureColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (entry.season > 0 && entry.episode > 0) {
                    Text(
                        text = "S${entry.season} • E${entry.episode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApertureColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = if (entry.completed) "Completed" else "In Progress",
                    style = MaterialTheme.typography.labelSmall,
                    color = ApertureColors.TextTertiary,
                    maxLines = 1,
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("saved_history_remove_${entry.subjectId}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove ${entry.title} from history",
                    tint = ApertureColors.TextTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryMessage(
    icon: ImageVector,
    message: String,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ApertureColors.TextTertiary,
                modifier = Modifier.size(40.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = ApertureColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}
