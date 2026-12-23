package com.aperture.app.ui.screens.addon

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.aperture.app.R
import com.aperture.app.data.addon.AddonHubConfig
import com.aperture.app.data.addon.AddonProviderEntry
import com.aperture.app.data.addon.InstalledAddon
import com.aperture.app.data.local.WatchProgressEntity
import com.aperture.app.domain.model.ApertureUiStyle
import com.aperture.app.domain.model.MediaCategory
import com.aperture.app.domain.model.MediaItem
import com.aperture.app.ui.navigation.MangaReaderPayload
import com.aperture.app.ui.navigation.NovelReaderPayload
import com.aperture.app.ui.components.ApertureBrandMark
import com.aperture.app.ui.components.ApertureExpressivePullToRefreshIndicator
import com.aperture.app.ui.components.ApertureLoadingIndicator
import com.aperture.app.ui.components.AperturePosterCard
import com.aperture.app.ui.components.ApertureSearchResultCard
import com.aperture.app.ui.components.ContinueWatchingCard
import com.aperture.app.ui.components.GlassPanel
import com.aperture.app.ui.components.InlineErrorRetryCard
import com.aperture.app.ui.components.LocalUiStyle
import com.aperture.app.ui.components.LocalUseGlassUi
import com.aperture.app.ui.components.MediaHorizontalRow
import com.aperture.app.ui.components.SkeletonStructuredRow
import com.aperture.app.ui.components.adaptivePosterColumns
import com.aperture.app.ui.components.apertureFocusRing
import com.aperture.app.ui.components.aperturePressScale
import com.aperture.app.ui.screens.details.PlaybackLaunchPayload
import com.aperture.app.ui.screens.home.ActiveAddonPill
import com.aperture.app.ui.screens.home.AddonProvidersBar
import com.aperture.app.ui.screens.player.EmbedPlaybackPayload
import com.aperture.app.ui.theme.ApertureColors
import com.aperture.app.ui.theme.ApertureMotion
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddonBrowserScreen(
    onBack: () -> Unit,
    onOpenAddonsSettings: () -> Unit,
    onLaunchPlayer: (PlaybackLaunchPayload) -> Unit,
    onLaunchEmbedPlayer: (EmbedPlaybackPayload) -> Unit,
    onLaunchMangaReader: (MangaReaderPayload) -> Unit = {},
    onLaunchNovelReader: (NovelReaderPayload) -> Unit = {},
    addonIdOverride: String? = null,
    isHostedInHome: Boolean = false,
    onActiveAddonClick: (() -> Unit)? = null,
    viewModel: AddonBrowserViewModel = hiltViewModel(),
) {
    LaunchedEffect(addonIdOverride) {
        if (!addonIdOverride.isNullOrBlank()) {
            viewModel.setTargetAddonId(addonIdOverride)
        }
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val installedAddons by viewModel.installedAddons.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val recentlyWatched by viewModel.recentlyWatched.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val activeAddonLogoRes = state.addon?.manifest?.let { manifest ->
        when {
            AddonHubConfig.isMovieBoxAddon(manifest.id, manifest.name) -> R.drawable.ic_aperture_logo
            AddonHubConfig.isAniPmAddon(manifest.id, manifest.name) -> R.drawable.ic_anipm_logo
            else -> null
        }
    }
    val activeAddonLogoUrl = state.addon?.manifest?.let { manifest ->
        manifest.logoUrl.ifBlank {
            manifest.resolvedProviders.firstOrNull { it.isEnabled && it.logoUrl.isNotBlank() }?.logoUrl
                ?: manifest.resolvedProviders.firstOrNull { it.logoUrl.isNotBlank() }?.logoUrl.orEmpty()
        }
    }.orEmpty()
    val addonDisplayName = when {
        state.addon != null -> {
            val manifest = state.addon!!.manifest
            val baseName = AddonHubConfig.displayNameFor(manifest)
            val providers = manifest.resolvedProviders
            if (providers.size > 1) {
                "$baseName • ${providers.count { it.isEnabled }}/${providers.size}"
            } else {
                baseName
            }
        }
        state.isVirtualAniListCatalog && state.isMangaCatalog -> "AniList • Manga"
        state.isVirtualAniListCatalog -> "AniList • Anime"
        else -> ""
    }
    val loadedAddonBarProviders = remember(state.addon, installedAddons) {
        buildList {
            val active = state.addon
            if (active != null && active.manifest.resolvedProviders.isNotEmpty()) {
                active.manifest.resolvedProviders.forEach { add(active to it) }
            }
            installedAddons.forEach { addon ->
                if (addon.isEnabled && addon.manifest.id != active?.manifest?.id && addon.manifest.resolvedProviders.isNotEmpty()) {
                    addon.manifest.resolvedProviders.forEach { add(addon to it) }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ApertureColors.PureBlack)
            .then(if (isHostedInHome) Modifier else Modifier.navigationBarsPadding()),
    ) {
        when {
            !state.hasLoadedAddons -> {
                ApertureLoadingIndicator(
                    size = 44.dp,
                    contained = true,
                    color = ApertureColors.AccentWhite,
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            !state.isVirtualAniListCatalog && state.addon == null -> {
                if (!isHostedInHome) {
                    BackHandler(onBack = onBack)
                }
                AddonGateScreen(
                    title = "Add an addon first",
                    message = "Install a declarative JSON addon or open the Catalog Loader to browse AniList Anime & Manga or connected addons.",
                    primaryLabel = "Open Extensions",
                    onPrimaryClick = onOpenAddonsSettings,
                    onBack = onBack,
                )
            }

            !state.isVirtualAniListCatalog && state.addon?.isEnabled == false -> {
                if (!isHostedInHome) {
                    BackHandler(onBack = onBack)
                }
                AddonGateScreen(
                    title = "${state.addon!!.manifest.name} is turned off",
                    message = "Enable this source to load its catalog, episodes, and streams inside Styflix.",
                    primaryLabel = "Enable Addon",
                    onPrimaryClick = viewModel::enableAddon,
                    secondaryLabel = "Open Extensions",
                    onSecondaryClick = onOpenAddonsSettings,
                    onBack = onBack,
                )
            }

            state.selectedItem != null -> {
                val item = state.selectedItem!!
                val activeManifest = state.addon?.manifest
                AddonDetailView(
                    addonName = activeManifest?.name ?: if (state.isMangaCatalog) "AniList Manga" else "AniList Anime",
                    ecosystemLabel = activeManifest?.resolvedEcosystem?.displayName ?: "AniList",
                    item = item,
                    aniListMeta = state.selectedAniListMeta,
                    detail = state.selectedDetail,
                    stremioMeta = state.stremioMeta,
                    jsDetail = state.jsDetail,
                    selectedSeason = state.stremioSelectedSeason,
                    onSelectSeason = viewModel::selectStremioSeason,
                    isStremioAddon = state.isStremioAddon,
                    isLoadingDetail = state.isLoadingDetail,
                    matchStatus = state.matchStatus,
                    preferredLanguage = state.preferredLanguage,
                    preferredQuality = state.preferredQuality,
                    episodeMetadataByEp = state.episodeMetadataByEp,
                    isLoadingEpisodeMeta = state.isLoadingEpisodeMeta,
                    isResolvingSources = state.isResolvingSources,
                    showSourcesSheet = state.showSourcesSheet,
                    sourcesSheetEpisode = state.sourcesSheetEpisode,
                    availableSourceResults = state.availableSourceResults,
                    sourcesError = state.sourcesError,
                    onOpenSourcesForEpisode = { epNum ->
                        viewModel.openSourcesForEpisode(item, state.selectedDetail, epNum)
                    },
                    onDismissSourcesSheet = viewModel::dismissSourcesSheet,
                    onPlaySourceStream = { stream ->
                        viewModel.playStreamFromSources(
                            item = item,
                            detail = state.selectedDetail,
                            episode = state.sourcesSheetEpisode,
                            stream = stream,
                            onLaunchNativePlayer = onLaunchPlayer,
                        )
                    },
                    onSelectLanguage = viewModel::setPreferredLanguage,
                    onSelectQuality = viewModel::setPreferredQuality,
                    isResolvingPlayback = state.isResolvingPlayback,
                    resolvingEpisode = state.resolvingEpisode,
                    retryEpisode = state.fallbackEmbedPayload?.episode ?: 1,
                    playbackError = state.playbackError,
                    hasFallbackEmbed = state.fallbackEmbedPayload != null,
                    onDismissPlaybackError = viewModel::clearPlaybackError,
                    onLaunchFallbackEmbed = {
                        state.fallbackEmbedPayload?.let {
                            viewModel.clearPlaybackError()
                            onLaunchEmbedPlayer(it)
                        }
                    },
                    downloadingEpisode = state.downloadingEpisode,
                    downloadStatusMessage = state.downloadStatusMessage,
                    downloadedEpisodes = state.downloadedEpisodes,
                    onDismissDownloadStatus = viewModel::clearDownloadStatus,
                    onDownloadEpisode = { epNum ->
                        viewModel.downloadEpisode(
                            item = item,
                            detail = state.selectedDetail,
                            episode = epNum,
                            meta = state.selectedAniListMeta,
                        )
                    },
                    onPlayEpisode = { epNum ->
                        val isReadingJs = state.jsDetail != null &&
                            (item.category == MediaCategory.MANGA || item.category == MediaCategory.NOVEL)
                        if (isReadingJs) {
                            viewModel.openChapterInReader(
                                item = item,
                                chapterNumber = epNum,
                                onLaunchMangaReader = onLaunchMangaReader,
                                onLaunchNovelReader = onLaunchNovelReader,
                            )
                        } else {
                            viewModel.playEpisodeInNativePlayer(
                                item = item,
                                detail = state.selectedDetail,
                                episode = epNum,
                                meta = state.selectedAniListMeta,
                                onLaunchNativePlayer = onLaunchPlayer,
                            )
                        }
                    },
                    onBack = viewModel::closeItemDetail,
                    bottomContentPadding = if (isHostedInHome) 110.dp else 44.dp,
                )
            }

            else -> {
                BackHandler(enabled = !isHostedInHome || state.isSearchActive) {
                    if (state.isSearchActive) viewModel.toggleSearch(false)
                    else onBack()
                }
                NativeAddonHomeContent(
                    addonName = addonDisplayName.ifBlank { state.addon?.manifest?.name ?: "Catalog" },
                    activeAddonLogoRes = activeAddonLogoRes,
                    activeAddonLogoUrl = activeAddonLogoUrl,
                    isHostedInHome = isHostedInHome,
                    onActiveAddonClick = onActiveAddonClick,
                    loadedProviders = loadedAddonBarProviders,
                    onToggleProvider = { aid, provider ->
                        val currentManifest = state.addon?.manifest
                        val isJsRepoProvider = currentManifest != null &&
                            currentManifest.id == aid &&
                            currentManifest.isProviderRepo &&
                            (provider.format.equals("js", true) || provider.scriptFormat in setOf("zangetsu", "sora", "seanime", "lnreader"))
                        if (isJsRepoProvider && provider.isEnabled && state.activeJsProviderId != provider.id) {
                            viewModel.selectJsProvider(provider.id)
                        } else {
                            viewModel.setProviderEnabled(aid, provider.id, !provider.isEnabled)
                        }
                    },
                    onOpenAddonBar = {
                        onActiveAddonClick?.invoke() ?: onOpenAddonsSettings()
                    },
                    state = state,
                    continueWatching = continueWatching,
                    recentlyWatched = recentlyWatched,
                    filterChips = viewModel.filterChipsFor(state),
                    sortOptions = viewModel.sortOptionsFor(state.isMangaCatalog),
                    onBack = onBack,
                    onRefresh = viewModel::refreshFeed,
                    onSelectFilter = viewModel::selectFilter,
                    onSelectSort = viewModel::selectSort,
                    onLoadMoreFilter = viewModel::loadMoreFilterItems,
                    onToggleSearch = viewModel::toggleSearch,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onSearchSubmit = viewModel::submitSearch,
                    onLoadMoreSearch = viewModel::loadMoreSearchResults,
                    onOpenItem = viewModel::openItemDetail,
                    onResumeItem = viewModel::openProgressEntry,
                    onRemoveContinueWatching = { entry ->
                        viewModel.removeContinueWatchingItem(entry) { removed ->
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
                    onRemoveRecentlyWatched = { item ->
                        viewModel.removeRecentlyWatchedItem(item) { removedEntries ->
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                val res = snackbarHostState.showSnackbar(
                                    message = "Removed ${item.title}",
                                    actionLabel = if (removedEntries.isNotEmpty()) "Undo" else null,
                                    duration = SnackbarDuration.Short,
                                )
                                if (res == SnackbarResult.ActionPerformed && removedEntries.isNotEmpty()) {
                                    viewModel.restoreProgressEntries(removedEntries)
                                }
                            }
                        }
                    },
                    onQuickPlay = { item ->
                        viewModel.playEpisodeInNativePlayer(
                            item = item,
                            detail = null,
                            episode = 1,
                            onLaunchNativePlayer = onLaunchPlayer,
                        )
                    },
                )
            }
        }

        // Resolving overlay when launching from hero banner on browse screen
        if (state.selectedItem == null && state.isResolvingPlayback) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.62f)),
                contentAlignment = Alignment.Center,
            ) {
                GlassPanel(shape = RoundedCornerShape(if (LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE) 24.dp else 18.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ApertureLoadingIndicator(
                            size = 24.dp,
                            color = ApertureColors.AccentWhite,
                            strokeWidth = 2.5.dp,
                        )
                        Text(
                            text = "Opening in Styflix Player...",
                            style = MaterialTheme.typography.labelLarge,
                            color = ApertureColors.TextPrimary,
                        )
                    }
                }
            }
        }

        // Clean fallback notice if a hero banner quick-play title isn't in direct streams
        if (state.selectedItem == null && state.playbackError != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = if (isHostedInHome) 96.dp else 24.dp),
            ) {
                GlassPanel(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = state.playbackError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = ApertureColors.TextPrimary,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            state.fallbackEmbedPayload?.let { fallback ->
                                TextButton(
                                    onClick = {
                                        viewModel.clearPlaybackError()
                                        onLaunchEmbedPlayer(fallback)
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Try Embed", color = ApertureColors.AccentWhite)
                                }
                            }
                            TextButton(
                                onClick = viewModel::clearPlaybackError,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Dismiss", color = ApertureColors.TextSecondary)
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
                .padding(horizontal = 16.dp, vertical = if (isHostedInHome) 92.dp else 20.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NativeAddonHomeContent(
    addonName: String,
    activeAddonLogoRes: Int?,
    activeAddonLogoUrl: String = "",
    isHostedInHome: Boolean,
    onActiveAddonClick: (() -> Unit)?,
    loadedProviders: List<Pair<InstalledAddon, AddonProviderEntry>>,
    onToggleProvider: (String, AddonProviderEntry) -> Unit,
    onOpenAddonBar: () -> Unit,
    state: AddonBrowserUiState,
    continueWatching: List<WatchProgressEntity>,
    recentlyWatched: List<MediaItem>,
    filterChips: List<String>,
    sortOptions: List<Pair<String, String>>,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSelectFilter: (String) -> Unit,
    onSelectSort: (String) -> Unit,
    onLoadMoreFilter: () -> Unit,
    onToggleSearch: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onLoadMoreSearch: () -> Unit,
    onOpenItem: (MediaItem) -> Unit,
    onResumeItem: (WatchProgressEntity) -> Unit,
    onRemoveContinueWatching: (WatchProgressEntity) -> Unit,
    onRemoveRecentlyWatched: (MediaItem) -> Unit,
    onQuickPlay: (MediaItem) -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val useGlassUi = LocalUseGlassUi.current
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val pullRefreshState = rememberPullToRefreshState()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val gridColumns = adaptivePosterColumns(maxWidth)
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            state = pullRefreshState,
            indicator = {
                ApertureExpressivePullToRefreshIndicator(
                    state = pullRefreshState,
                    isRefreshing = state.isRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = if (isHostedInHome) 114.dp else 36.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
            // Hero Banner (matches Aperture HomeScreen) when browsing Home feed
            if (!state.isSearchActive && state.featuredBanners.isNotEmpty()) {
                item(key = "addon_hero_banners") {
                    AddonHeroBannerPager(
                        addonName = addonName,
                        activeAddonLogoRes = activeAddonLogoRes,
                        activeAddonLogoUrl = activeAddonLogoUrl,
                        isHostedInHome = isHostedInHome,
                        isMangaCatalog = state.isMangaCatalog,
                        onActiveAddonClick = onActiveAddonClick,
                        banners = state.featuredBanners,
                        onBack = onBack,
                        onSearchClick = { onToggleSearch(true) },
                        onWatchClick = onQuickPlay,
                        onDetailsClick = onOpenItem,
                    )
                }
            } else {
                // Clean native top header when searching or before hero loads
                item(key = "addon_top_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(
                                horizontal = if (isHostedInHome && !state.isSearchActive) 16.dp else 8.dp,
                                vertical = 10.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (isHostedInHome && !state.isSearchActive) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                ApertureBrandMark()
                                ActiveAddonPill(
                                    addonName = addonName,
                                    logoRes = activeAddonLogoRes,
                                    logoUrl = activeAddonLogoUrl,
                                    onClick = { onActiveAddonClick?.invoke() },
                                )
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                IconButton(
                                    onClick = {
                                        if (state.isSearchActive) onToggleSearch(false) else onBack()
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("addon_browser_back_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = ApertureColors.AccentWhite,
                                    )
                                }
                                Text(
                                    text = addonName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = ApertureColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (!state.isSearchActive) {
                            if (isHostedInHome) {
                                Surface(
                                    onClick = { onToggleSearch(true) },
                                    shape = RoundedCornerShape(50),
                                    color = Color.Black.copy(alpha = 0.58f),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .apertureFocusRing(shape = RoundedCornerShape(50), borderWidth = 2.dp)
                                        .border(0.75.dp, ApertureColors.GlassBorder, RoundedCornerShape(50))
                                        .testTag("addon_search_open_button"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = "Search $addonName",
                                            tint = ApertureColors.AccentWhite,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "Search",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = ApertureColors.TextPrimary,
                                        )
                                    }
                                }
                            } else {
                                IconButton(
                                    onClick = { onToggleSearch(true) },
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .apertureFocusRing(shape = CircleShape, borderWidth = 2.dp)
                                        .testTag("addon_search_open_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = "Search $addonName",
                                        tint = ApertureColors.AccentWhite,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Native Search bar (shown when toggled active)
            if (state.isSearchActive) {
                item(key = "addon_search_bar") {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("Search $addonName...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = ApertureColors.TextSecondary,
                            )
                        },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = "Clear search",
                                        tint = ApertureColors.TextSecondary,
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboard?.hide()
                                onSearchSubmit()
                            },
                        ),
                        shape = if (isExpressive) CircleShape else RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("addon_catalog_search_input"),
                    )
                }

                when {
                    state.isSearching -> {
                        item(key = "addon_search_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                ApertureLoadingIndicator(
                                    size = 42.dp,
                                    contained = true,
                                    color = ApertureColors.AccentWhite,
                                )
                            }
                        }
                    }

                    state.searchResults.isNotEmpty() -> {
                        itemsIndexed(
                            items = state.searchResults,
                            key = { idx, item -> "search_${idx}_${item.id}" },
                        ) { _, item ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                ApertureSearchResultCard(
                                    item = item,
                                    onClick = { onOpenItem(item) },
                                )
                            }
                        }
                        if (state.useAniListCatalog && state.searchHasNextPage) {
                            item(key = "addon_search_load_more") {
                                LoadMoreButton(
                                    isLoading = state.isLoadingMoreSearch,
                                    isManga = state.isMangaCatalog,
                                    onClick = onLoadMoreSearch,
                                    testTag = "addon_search_load_more_button",
                                )
                            }
                        }
                    }

                    state.hasSearched -> {
                        item(key = "addon_search_empty") {
                            Text(
                                text = state.searchError ?: "No titles found.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ApertureColors.TextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 32.dp),
                            )
                        }
                    }
                }
            } else {
                // Genre Filter Chip Bar (identical to HomeScreen)
                item(key = "addon_filter_bar") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filterChips, key = { "addon_chip_$it" }) { chip ->
                            val selected = state.selectedFilter == chip
                            val chipCorner by animateDpAsState(
                                targetValue = if (isExpressive && selected) 14.dp else 24.dp,
                                animationSpec = ApertureMotion.spatialExpressiveBounce(),
                                label = "addon_filter_corner",
                            )
                            val chipShape = if (isExpressive) RoundedCornerShape(chipCorner) else RoundedCornerShape(if (useGlassUi) 24.dp else 8.dp)
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectFilter(chip) },
                                label = { Text(chip) },
                                shape = chipShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = if (isExpressive) ApertureColors.AccentContainer else ApertureColors.AccentWhite,
                                    selectedLabelColor = if (isExpressive) ApertureColors.OnAccentContainer else ApertureColors.OnAccent,
                                    containerColor = if (isExpressive) ApertureColors.ExpressiveSurface else if (useGlassUi) ApertureColors.CardSurfaceTranslucent else ApertureColors.Charcoal,
                                    labelColor = ApertureColors.TextSecondary,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = if (isExpressive) ApertureColors.GlassBorderSubtle else if (useGlassUi) Color.White.copy(alpha = 0.16f) else ApertureColors.GlassBorderSubtle,
                                    selectedBorderColor = if (isExpressive) ApertureColors.AccentWhite.copy(alpha = 0.55f) else Color.Transparent,
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .apertureFocusRing(shape = chipShape, borderWidth = 2.dp)
                                    .testTag("addon_filter_chip_${chip.lowercase()}"),
                            )
                        }
                    }
                }

                if (loadedProviders.isNotEmpty()) {
                    item(key = "addon_providers_bar") {
                        AddonProvidersBar(
                            entries = loadedProviders,
                            onToggleProvider = onToggleProvider,
                            onOpenAddonBar = onOpenAddonBar,
                        )
                    }
                }

                if (state.useAniListCatalog) {
                    item(key = "addon_sort_bar") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            items(sortOptions, key = { "sort_${it.first}" }) { (sortKey, label) ->
                                val selected = state.selectedFilter != "All" && state.selectedSort == sortKey
                                val sortCorner by animateDpAsState(
                                    targetValue = if (isExpressive && selected) 12.dp else 24.dp,
                                    animationSpec = ApertureMotion.spatialExpressiveBounce(),
                                    label = "addon_sort_corner",
                                )
                                val sortChipShape = if (isExpressive) RoundedCornerShape(sortCorner) else RoundedCornerShape(8.dp)
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectSort(sortKey) },
                                    label = { Text(label) },
                                    shape = sortChipShape,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = if (isExpressive) ApertureColors.SecondaryContainer else ApertureColors.CharcoalElevated,
                                        selectedLabelColor = if (isExpressive) ApertureColors.OnSecondaryContainer else ApertureColors.AccentWhite,
                                        containerColor = if (isExpressive) ApertureColors.ExpressiveSurface.copy(alpha = 0.55f) else Color.Transparent,
                                        labelColor = ApertureColors.TextTertiary,
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = ApertureColors.GlassBorderSubtle,
                                        selectedBorderColor = ApertureColors.GlassBorder,
                                    ),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .apertureFocusRing(shape = sortChipShape, borderWidth = 2.dp)
                                        .testTag("addon_sort_chip_${sortKey.lowercase()}"),
                                )
                            }
                        }
                    }
                }

                if (state.selectedFilter != "All") {
                    item(key = "addon_filter_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = when {
                                    state.isStremioAddon -> state.selectedFilter
                                    state.selectedFilter == "All Anime" || state.selectedFilter == "All Manga" -> state.selectedFilter
                                    state.isMangaCatalog -> "${state.selectedFilter} Manga"
                                    else -> "${state.selectedFilter} Anime"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = ApertureColors.TextPrimary,
                            )
                            if (state.isLoadingFilter) {
                                ApertureLoadingIndicator(
                                    size = 20.dp,
                                    color = ApertureColors.AccentWhite,
                                    strokeWidth = 2.dp,
                                )
                            }
                        }
                    }

                    if (!state.isLoadingFilter && state.filteredItems.isEmpty()) {
                        item(key = "addon_filter_empty") {
                            Text(
                                text = state.filterError ?: "No titles found for ${state.selectedFilter}.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ApertureColors.TextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 32.dp),
                            )
                        }
                    } else {
                        val rows = state.filteredItems.chunked(gridColumns)
                        itemsIndexed(
                            items = rows,
                            key = { idx, row -> "filter_row_${state.selectedFilter}_${idx}_${row.firstOrNull()?.id.orEmpty()}" },
                        ) { _, rowItems ->
                            PosterGridRow(rowItems, columns = gridColumns, onItemClick = onOpenItem)
                        }
                        if (state.useAniListCatalog && state.filterHasNextPage) {
                            item(key = "addon_filter_load_more") {
                                LoadMoreButton(
                                    isLoading = state.isLoadingMoreFilter,
                                    isManga = state.isMangaCatalog,
                                    onClick = onLoadMoreFilter,
                                    testTag = "addon_filter_load_more_button",
                                )
                            }
                        }
                    }
                } else {
                    if (continueWatching.isNotEmpty()) {
                        item(key = "addon_continue_watching") {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Continue Watching",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = ApertureColors.TextPrimary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items(continueWatching, key = { "addon_cw_${it.key}" }) { entry ->
                                        ContinueWatchingCard(
                                            entry = entry,
                                            onClick = { onResumeItem(entry) },
                                            onRemove = { onRemoveContinueWatching(entry) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (recentlyWatched.isNotEmpty()) {
                        item(key = "addon_recently_watched") {
                            MediaHorizontalRow(
                                title = "Recently Watched",
                                items = recentlyWatched,
                                onItemClick = onOpenItem,
                                onRemoveItem = onRemoveRecentlyWatched,
                            )
                        }
                    }

                    when {
                        state.isLoadingFeed && state.sections.isEmpty() -> {
                            items(
                                items = if (state.isMangaCatalog) {
                                    listOf("Trending Now", "Recently Published", "Popular Manga")
                                } else {
                                    listOf("Trending Now", "New Releases", "Popular Anime")
                                },
                                key = { "addon_skeleton_$it" },
                            ) { title ->
                                SkeletonStructuredRow(title = title)
                            }
                        }

                        state.sections.isNotEmpty() -> {
                            itemsIndexed(
                                items = state.sections,
                                key = { idx, sec -> "addon_sec_${idx}_${sec.title}" },
                            ) { _, section ->
                                MediaHorizontalRow(
                                    title = section.title,
                                    items = section.items,
                                    onItemClick = onOpenItem,
                                )
                            }
                        }

                        state.feedError != null -> {
                            item(key = "addon_feed_error") {
                                InlineErrorRetryCard(
                                    message = state.feedError,
                                    onRetry = onRefresh,
                                )
                            }
                            val activeAddon = state.addon
                            if (activeAddon != null && activeAddon.manifest.isProviderRepo) {
                                val packProviders = activeAddon.manifest.resolvedProviders
                                if (packProviders.isNotEmpty()) {
                                    item(key = "addon_provider_pack_overview") {
                                        ProviderPackOverview(
                                            addon = activeAddon,
                                            providers = packProviders,
                                            activeJsProviderId = state.activeJsProviderId,
                                            onSelectOrToggle = { prov ->
                                                onToggleProvider(activeAddon.manifest.id, prov)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
}

@Composable
private fun ProviderPackOverview(
    addon: InstalledAddon,
    providers: List<AddonProviderEntry>,
    activeJsProviderId: String,
    onSelectOrToggle: (AddonProviderEntry) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "Providers (${providers.count { it.isEnabled }}/${providers.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = ApertureColors.TextPrimary,
        )
        providers.take(40).forEach { prov ->
            val isActiveJs = prov.id == activeJsProviderId && prov.isEnabled
            val cardShape = RoundedCornerShape(14.dp)
            GlassPanel(
                shape = cardShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isActiveJs) {
                            Modifier.border(1.dp, Color(0xFF4ADE80).copy(alpha = 0.65f), cardShape)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .apertureFocusRing(shape = cardShape, borderWidth = 2.dp)
                        .clickable { onSelectOrToggle(prov) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (prov.logoUrl.isNotBlank()) {
                        AsyncImage(
                            model = prov.logoUrl,
                            contentDescription = prov.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .border(0.5.dp, ApertureColors.GlassBorderSubtle, RoundedCornerShape(9.dp)),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(ApertureColors.CharcoalElevated),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = prov.name.take(2).uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = ApertureColors.TextPrimary,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = prov.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (prov.isEnabled) ApertureColors.TextPrimary else ApertureColors.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val metaLine = buildList {
                            if (prov.format.isNotBlank()) add(prov.format.uppercase())
                            if (prov.types.isNotEmpty()) add(prov.types.joinToString(" • ") { it.replaceFirstChar { c -> c.uppercase() } })
                            if (prov.languages.isNotEmpty()) add(prov.languages.joinToString(", ").uppercase())
                        }.joinToString(" · ")
                        if (metaLine.isNotBlank()) {
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = ApertureColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (prov.isEnabled) Color(0xFF4ADE80).copy(alpha = 0.16f) else ApertureColors.CharcoalElevated,
                    ) {
                        Text(
                            text = when {
                                isActiveJs -> "Active"
                                prov.isEnabled -> "Ready"
                                else -> "Off"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (prov.isEnabled) Color(0xFF4ADE80) else ApertureColors.TextTertiary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadMoreButton(
    isLoading: Boolean,
    isManga: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
) {
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val btnShape = if (isExpressive) CircleShape else RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        OutlinedButton(
            onClick = onClick,
            enabled = !isLoading,
            shape = btnShape,
            border = BorderStroke(1.dp, ApertureColors.GlassBorder),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (isExpressive) ApertureColors.SecondaryContainer else ApertureColors.Charcoal,
                contentColor = if (isExpressive) ApertureColors.OnSecondaryContainer else ApertureColors.TextPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag(testTag),
        ) {
            if (isLoading) {
                ApertureLoadingIndicator(
                    size = 18.dp,
                    color = ApertureColors.AccentWhite,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text("Loading more...")
            } else {
                Text(if (isManga) "Load more manga" else "Load more anime")
            }
        }
    }
}

@Composable
private fun PosterGridRow(
    rowItems: List<MediaItem>,
    columns: Int,
    onItemClick: (MediaItem) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        rowItems.forEach { item ->
            AperturePosterCard(
                item = item,
                onClick = { onItemClick(item) },
                modifier = Modifier.weight(1f),
            )
        }
        repeat((columns - rowItems.size).coerceAtLeast(0)) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun AddonHeroBannerPager(
    addonName: String,
    activeAddonLogoRes: Int?,
    activeAddonLogoUrl: String = "",
    isHostedInHome: Boolean,
    isMangaCatalog: Boolean = false,
    onActiveAddonClick: (() -> Unit)?,
    banners: List<MediaItem>,
    onBack: () -> Unit,
    onSearchClick: () -> Unit,
    onWatchClick: (MediaItem) -> Unit,
    onDetailsClick: (MediaItem) -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { banners.size })
    val isExpressiveHero = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val heroShape = if (isExpressiveHero) {
        RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
    } else {
        RoundedCornerShape(0.dp)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(440.dp)
            .clip(heroShape),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val item = banners[page]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onDetailsClick(item) },
            ) {
                AsyncImage(
                    model = item.backdropUrl.ifBlank { item.posterUrl },
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.55f),
                                0.4f to Color.Transparent,
                                0.72f to Color.Black.copy(alpha = 0.72f),
                                1.0f to ApertureColors.PureBlack,
                            ),
                        ),
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val heroSubtitle = if (item.genres.isNotEmpty()) {
                        item.genres.take(3).joinToString(" • ")
                    } else {
                        listOfNotNull(
                            item.releaseYear.takeIf { it.isNotBlank() },
                            item.rating.takeIf { it.isNotBlank() }?.let { "★ $it" },
                            addonName,
                        ).joinToString(" • ")
                    }
                    if (heroSubtitle.isNotBlank()) {
                        Text(
                            text = heroSubtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = ApertureColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = ApertureColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    val heroCtaShape = if (isExpressiveHero) CircleShape else RoundedCornerShape(12.dp)
                    val watchInteraction = remember { MutableInteractionSource() }
                    val detailsInteraction = remember { MutableInteractionSource() }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = { if (isMangaCatalog) onDetailsClick(item) else onWatchClick(item) },
                            interactionSource = watchInteraction,
                            shape = heroCtaShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ApertureColors.AccentWhite,
                                contentColor = ApertureColors.OnAccent,
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .aperturePressScale(watchInteraction)
                                .apertureFocusRing(shape = heroCtaShape),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isMangaCatalog) "Chapters" else "Watch Now", fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedButton(
                            onClick = { onDetailsClick(item) },
                            interactionSource = detailsInteraction,
                            shape = heroCtaShape,
                            border = BorderStroke(1.dp, ApertureColors.GlassBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (isExpressiveHero) ApertureColors.SecondaryContainer.copy(alpha = 0.88f) else Color.Black.copy(alpha = 0.45f),
                                contentColor = if (isExpressiveHero) ApertureColors.OnSecondaryContainer else ApertureColors.TextPrimary,
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .aperturePressScale(detailsInteraction)
                                .apertureFocusRing(shape = heroCtaShape),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Details")
                        }
                    }
                }
            }
        }

        // Top overlay bar matching HomeScreen style
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(
                    horizontal = if (isHostedInHome) 16.dp else 8.dp,
                    vertical = 12.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (isHostedInHome) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    ApertureBrandMark()
                    ActiveAddonPill(
                        addonName = addonName,
                        logoRes = activeAddonLogoRes,
                        logoUrl = activeAddonLogoUrl,
                        onClick = { onActiveAddonClick?.invoke() },
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("addon_browser_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = ApertureColors.AccentWhite,
                        )
                    }
                    Surface(
                        shape = if (isExpressiveHero) RoundedCornerShape(18.dp) else RoundedCornerShape(50),
                        color = if (isExpressiveHero) ApertureColors.SecondaryContainer.copy(alpha = 0.90f) else Color.Black.copy(alpha = 0.58f),
                        border = BorderStroke(0.75.dp, ApertureColors.GlassBorder),
                    ) {
                        Text(
                            text = addonName,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isExpressiveHero) ApertureColors.OnSecondaryContainer else ApertureColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            val searchPillShape = if (isExpressiveHero) RoundedCornerShape(18.dp) else RoundedCornerShape(50)
            Surface(
                onClick = onSearchClick,
                shape = searchPillShape,
                color = if (isExpressiveHero) ApertureColors.DockSurface else Color.Black.copy(alpha = 0.58f),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .padding(end = if (isHostedInHome) 0.dp else 8.dp)
                    .apertureFocusRing(shape = searchPillShape, borderWidth = 2.dp)
                    .border(0.75.dp, ApertureColors.GlassBorder, searchPillShape)
                    .testTag("addon_search_open_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search $addonName",
                        tint = ApertureColors.AccentWhite,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Search",
                        style = MaterialTheme.typography.labelLarge,
                        color = ApertureColors.TextPrimary,
                    )
                }
            }
        }

        if (banners.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 34.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                repeat(banners.size.coerceAtMost(8)) { idx ->
                    val selected = pagerState.currentPage == idx
                    val dotWidth by animateDpAsState(
                        targetValue = if (selected) {
                            if (isExpressiveHero) 24.dp else 16.dp
                        } else {
                            if (isExpressiveHero) 8.dp else 6.dp
                        },
                        animationSpec = ApertureMotion.spatialExpressiveBounce(),
                        label = "addon_hero_dot_width",
                    )
                    Box(
                        modifier = Modifier
                            .size(width = dotWidth, height = if (isExpressiveHero) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    selected -> ApertureColors.AccentWhite
                                    isExpressiveHero -> ApertureColors.SecondaryContainer.copy(alpha = 0.85f)
                                    else -> Color.White.copy(alpha = 0.3f)
                                },
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun AddonGateScreen(
    title: String,
    message: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    onBack: () -> Unit,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("addon_gate_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = ApertureColors.AccentWhite,
                )
            }
            Text(
                text = "Addons",
                style = MaterialTheme.typography.titleMedium,
                color = ApertureColors.TextPrimary,
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            GlassPanel(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .testTag("addon_gate_panel"),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(ApertureColors.AccentWhite),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Extension,
                            contentDescription = null,
                            tint = ApertureColors.OnAccent,
                            modifier = Modifier.size(28.dp),
                        )
                    }

                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = ApertureColors.TextPrimary,
                        textAlign = TextAlign.Center,
                    )

                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ApertureColors.TextSecondary,
                        textAlign = TextAlign.Center,
                    )

                    Button(
                        onClick = onPrimaryClick,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApertureColors.AccentWhite,
                            contentColor = ApertureColors.OnAccent,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("addon_open_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(primaryLabel, fontWeight = FontWeight.SemiBold)
                    }

                    if (secondaryLabel != null && onSecondaryClick != null) {
                        OutlinedButton(
                            onClick = onSecondaryClick,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ApertureColors.GlassBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = ApertureColors.TextPrimary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(secondaryLabel)
                        }
                    }
                }
            }
        }
    }
}
