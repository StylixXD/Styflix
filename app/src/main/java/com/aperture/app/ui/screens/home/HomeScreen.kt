package com.aperture.app.ui.screens.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.aperture.app.R
import kotlinx.coroutines.launch
import com.aperture.app.data.addon.AddonContentCategory
import com.aperture.app.data.addon.AddonEcosystem
import com.aperture.app.data.addon.AddonHubConfig
import com.aperture.app.data.addon.AddonProviderEntry
import com.aperture.app.data.addon.InstalledAddon
import com.aperture.app.data.addon.supportedCategories
import com.aperture.app.data.local.WatchProgressEntity
import com.aperture.app.data.preferences.HiddenCategoriesRepository
import com.aperture.app.data.remote.MediaApiConfig
import com.aperture.app.domain.model.ApertureUiStyle
import com.aperture.app.domain.model.ContentSafetyFilter
import com.aperture.app.domain.model.LocalGenreCatalog
import com.aperture.app.domain.model.MediaItem
import com.aperture.app.ui.components.ApertureBrandMark
import com.aperture.app.ui.components.ApertureExpressivePullToRefreshIndicator
import com.aperture.app.ui.components.ApertureLoadingIndicator
import com.aperture.app.ui.components.AperturePosterCard
import com.aperture.app.ui.components.ContinueWatchingCard
import com.aperture.app.ui.components.ErrorStateView
import com.aperture.app.ui.components.GlassPanel
import com.aperture.app.ui.components.HomeRefreshingBanner
import com.aperture.app.ui.components.InlineErrorRetryCard
import com.aperture.app.ui.components.LocalAllowNsfw
import com.aperture.app.ui.components.LocalIsTv
import com.aperture.app.ui.components.LocalUiStyle
import com.aperture.app.ui.components.LocalUseGlassUi
import com.aperture.app.ui.components.MediaHorizontalRow
import com.aperture.app.ui.components.SkeletonStructuredRow
import com.aperture.app.ui.components.adaptivePosterColumns
import com.aperture.app.ui.components.apertureFocusRing
import com.aperture.app.ui.components.aperturePressScale
import com.aperture.app.ui.navigation.MangaReaderPayload
import com.aperture.app.ui.navigation.NovelReaderPayload
import com.aperture.app.ui.screens.addon.AddonBrowserScreen
import com.aperture.app.ui.screens.details.PlaybackLaunchPayload
import com.aperture.app.ui.screens.player.EmbedPlaybackPayload
import com.aperture.app.ui.screens.settings.ecosystemAccentColor
import com.aperture.app.ui.theme.ApertureColors
import com.aperture.app.ui.theme.ApertureMotion

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    tabId: MediaApiConfig.TabId,
    sectionTitle: String,
    onMediaClick: (MediaItem) -> Unit,
    onResumeClick: (WatchProgressEntity) -> Unit,
    onSearchClick: () -> Unit = {},
    onAddonClick: (String) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onLaunchPlayer: (PlaybackLaunchPayload) -> Unit = {},
    onLaunchEmbedPlayer: (EmbedPlaybackPayload) -> Unit = {},
    onLaunchMangaReader: (MangaReaderPayload) -> Unit = {},
    onLaunchNovelReader: (NovelReaderPayload) -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.stateForTab(tabId).collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val recentlyWatched by viewModel.recentlyWatched.collectAsStateWithLifecycle()
    val watchlist by viewModel.watchlistItems.collectAsStateWithLifecycle()
    val installedAddons by viewModel.installedAddons.collectAsStateWithLifecycle()
    val activeHomeAddon by viewModel.activeHomeAddon.collectAsStateWithLifecycle()
    val homeCatalogMode by viewModel.homeCatalogMode.collectAsStateWithLifecycle()
    val hasLoadedAddons by viewModel.hasLoadedAddons.collectAsStateWithLifecycle()
    val hiddenCategories by viewModel.hiddenCategories.collectAsStateWithLifecycle()
    val hiddenCategoryKeys by viewModel.hiddenCategoryKeys.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showAddonSwitcher by remember { mutableStateOf(false) }
    var showQuickAddAddonDialog by remember { mutableStateOf(false) }
    var pendingHideCategory by remember { mutableStateOf<String?>(null) }
    var showHiddenCategoriesDialog by remember { mutableStateOf(false) }
    var installAddonError by remember { mutableStateOf<String?>(null) }

    val addonFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            installAddonError = null
            viewModel.installAddonFromUri(uri) { res ->
                res.onSuccess { installed ->
                    showAddonSwitcher = false
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(
                            message = "Installed ${AddonHubConfig.displayNameFor(installed.manifest)}",
                            duration = SnackbarDuration.Short,
                        )
                    }
                }.onFailure { err ->
                    installAddonError = err.message ?: "Failed to import addon file."
                    if (!showAddonSwitcher && activeHomeAddon != null) {
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                message = err.message ?: "Failed to import addon file.",
                                duration = SnackbarDuration.Short,
                            )
                        }
                    }
                }
            }
        }
    }

    val launchAddonFilePicker: () -> Unit = {
        runCatching {
            addonFileLauncher.launch(arrayOf("*/*"))
        }.onFailure {
            installAddonError = "No file picker available on this device. Open Settings to paste URL or JSON."
        }
    }

    val filterChips = remember(tabId) { viewModel.filterChipsForTab(tabId) }
    val visibleFilterChips = remember(filterChips, hiddenCategoryKeys) {
        filterChips.filter { it == "All" || HiddenCategoriesRepository.normalize(it) !in hiddenCategoryKeys }
    }
    val activeAddonName = activeHomeAddon?.manifest?.let { manifest ->
        val baseName = AddonHubConfig.displayNameFor(manifest)
        val providers = manifest.resolvedProviders
        if (providers.size > 1) {
            "$baseName • ${providers.count { it.isEnabled }}/${providers.size}"
        } else {
            baseName
        }
    }.orEmpty()
    val loadedAddonBarProviders = remember(activeHomeAddon, installedAddons) {
        buildList {
            val active = activeHomeAddon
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
    val activeAddonLogoRes = activeHomeAddon?.manifest?.let { manifest ->
        when {
            AddonHubConfig.isMovieBoxAddon(manifest.id, manifest.name) -> R.drawable.ic_aperture_logo
            AddonHubConfig.isAniPmAddon(manifest.id, manifest.name) -> R.drawable.ic_anipm_logo
            else -> null
        }
    }
    val hasLocalHomeContent = tabId == MediaApiConfig.TabId.ALL &&
        activeHomeAddon?.manifest?.isDirectRestCatalog == true &&
        (continueWatching.isNotEmpty() || recentlyWatched.isNotEmpty() || watchlist.isNotEmpty() || hiddenCategories.isNotEmpty())

    val remainingStructureTitles = remember(uiState.feed, uiState.isRefreshing, uiState.isLoading, tabId) {
        if (tabId == MediaApiConfig.TabId.ALL && (uiState.isLoading || uiState.isRefreshing)) {
            val loadedTitles = uiState.feed?.sections?.map { it.title.lowercase() }?.toSet().orEmpty()
            LocalGenreCatalog.homeStructureTitles.filter { it.lowercase() !in loadedTitles }
        } else {
            emptyList()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ApertureColors.PureBlack),
    ) {
        when {
            !hasLoadedAddons -> {
                ApertureLoadingIndicator(
                    size = 44.dp,
                    contained = true,
                    color = ApertureColors.AccentWhite,
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            homeCatalogMode == AddonHubConfig.ANILIST_ANIME_CATALOG_ID ||
                homeCatalogMode == AddonHubConfig.ANILIST_MANGA_CATALOG_ID -> {
                AddonBrowserScreen(
                    addonIdOverride = homeCatalogMode,
                    isHostedInHome = true,
                    onActiveAddonClick = { showAddonSwitcher = true },
                    onBack = { showAddonSwitcher = true },
                    onOpenAddonsSettings = onOpenSettings,
                    onLaunchPlayer = onLaunchPlayer,
                    onLaunchEmbedPlayer = onLaunchEmbedPlayer,
                    onLaunchMangaReader = onLaunchMangaReader,
                    onLaunchNovelReader = onLaunchNovelReader,
                )
            }

            activeHomeAddon == null -> {
                NoAddonHomeEmptyState(
                    installedAddons = installedAddons,
                    installError = installAddonError,
                    onOpenCatalogLoader = { showAddonSwitcher = true },
                    onAddAddonUrl = {
                        installAddonError = null
                        showQuickAddAddonDialog = true
                    },
                    onUploadAddonFile = launchAddonFilePicker,
                    onOpenSettings = onOpenSettings,
                )
            }

            !activeHomeAddon!!.manifest.isDirectRestCatalog -> {
                AddonBrowserScreen(
                    addonIdOverride = activeHomeAddon!!.manifest.id,
                    isHostedInHome = true,
                    onActiveAddonClick = { showAddonSwitcher = true },
                    onBack = { showAddonSwitcher = true },
                    onOpenAddonsSettings = onOpenSettings,
                    onLaunchPlayer = onLaunchPlayer,
                    onLaunchEmbedPlayer = onLaunchEmbedPlayer,
                    onLaunchMangaReader = onLaunchMangaReader,
                    onLaunchNovelReader = onLaunchNovelReader,
                )
            }

            uiState.error != null && uiState.feed == null && !hasLocalHomeContent && !uiState.isLoading && !uiState.isRefreshing -> {
                ErrorStateView(
                    message = uiState.error ?: "Failed to load feed",
                    onRetry = { viewModel.loadTab(tabId, forceRefresh = true) },
                )
            }

            uiState.feed != null &&
                uiState.feed!!.featuredBanners.isEmpty() &&
                uiState.feed!!.sections.isEmpty() &&
                !hasLocalHomeContent &&
                !uiState.isLoading &&
                !uiState.isRefreshing -> {
                ErrorStateView(
                    message = "No titles returned for $sectionTitle. Check connection or retry.",
                    onRetry = { viewModel.loadTab(tabId, forceRefresh = true) },
                )
            }

            else -> {
                val feed = uiState.feed
                val useGlassUi = LocalUseGlassUi.current
                val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
                val pullRefreshState = rememberPullToRefreshState()
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val gridColumns = adaptivePosterColumns(maxWidth)
                    PullToRefreshBox(
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = { viewModel.loadTab(tabId, forceRefresh = true) },
                        state = pullRefreshState,
                        indicator = {
                            ApertureExpressivePullToRefreshIndicator(
                                state = pullRefreshState,
                                isRefreshing = uiState.isRefreshing,
                                modifier = Modifier.align(Alignment.TopCenter),
                            )
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 114.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                        if (feed != null && feed.featuredBanners.isNotEmpty()) {
                            item(key = "hero_banners") {
                                FeaturedBannerPager(
                                    banners = feed.featuredBanners,
                                    sectionTitle = sectionTitle,
                                    activeAddonName = activeAddonName,
                                    activeAddonLogoRes = activeAddonLogoRes,
                                    onActiveAddonClick = { showAddonSwitcher = true },
                                    onItemClick = onMediaClick,
                                    onSearchClick = onSearchClick,
                                )
                            }
                        } else if (uiState.isLoading || uiState.isRefreshing) {
                            item(key = "hero_structure_skeleton") {
                                HeroBannerSkeleton(
                                    activeAddonName = activeAddonName,
                                    activeAddonLogoRes = activeAddonLogoRes,
                                    onActiveAddonClick = { showAddonSwitcher = true },
                                    onSearchClick = onSearchClick,
                                )
                            }
                        } else {
                            item(key = "top_header") {
                                HomeTopOverlayRow(
                                    sectionTitle = sectionTitle,
                                    activeAddonName = activeAddonName,
                                    activeAddonLogoRes = activeAddonLogoRes,
                                    onActiveAddonClick = { showAddonSwitcher = true },
                                    onSearchClick = onSearchClick,
                                )
                            }
                        }

                        if (uiState.isLoading || uiState.isRefreshing) {
                            item(key = "home_refresh_banner") {
                                HomeRefreshingBanner(
                                    onRefreshClick = { viewModel.loadTab(tabId, forceRefresh = true) },
                                )
                            }
                        }

                        // Specific Content / Genre Filter Strip (long-press any chip except All to hide)
                        item(key = "category_filter_bar") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                items(visibleFilterChips, key = { "${tabId.value}_chip_$it" }) { chip ->
                                    val selected = uiState.selectedFilter == chip
                                    val canHide = chip != "All"
                                    val chipCorner by animateDpAsState(
                                        targetValue = when {
                                            isExpressive && selected -> 14.dp
                                            isExpressive -> 24.dp
                                            useGlassUi -> 24.dp
                                            else -> 10.dp
                                        },
                                        animationSpec = ApertureMotion.spatialExpressiveBounce(),
                                        label = "home_chip_corner",
                                    )
                                    val chipShape = RoundedCornerShape(chipCorner)
                                    val chipBg by animateColorAsState(
                                        targetValue = when {
                                            selected && isExpressive -> ApertureColors.AccentContainer
                                            selected -> ApertureColors.AccentWhite
                                            isExpressive -> ApertureColors.ExpressiveSurface
                                            useGlassUi -> ApertureColors.CardSurfaceTranslucent
                                            else -> ApertureColors.Charcoal
                                        },
                                        animationSpec = ApertureMotion.effectsDefault(),
                                        label = "home_chip_bg",
                                    )
                                    val chipContentColor = when {
                                        selected && isExpressive -> ApertureColors.OnAccentContainer
                                        selected -> ApertureColors.OnAccent
                                        else -> ApertureColors.TextSecondary
                                    }
                                    val chipInteraction = remember { MutableInteractionSource() }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .aperturePressScale(chipInteraction)
                                            .apertureFocusRing(shape = chipShape, borderWidth = 2.dp)
                                            .clip(chipShape)
                                            .combinedClickable(
                                                interactionSource = chipInteraction,
                                                indication = null,
                                                onClick = { viewModel.selectFilter(tabId, chip) },
                                                onLongClick = if (canHide) {
                                                    {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        pendingHideCategory = chip
                                                    }
                                                } else {
                                                    null
                                                },
                                                onLongClickLabel = if (canHide) "Hide $chip" else null,
                                            )
                                            .testTag("home_filter_chip_${chip.lowercase()}"),
                                    ) {
                                        Surface(
                                            shape = chipShape,
                                            color = chipBg,
                                            border = if (selected) {
                                                if (isExpressive) BorderStroke(1.dp, ApertureColors.AccentWhite.copy(alpha = 0.55f)) else null
                                            } else {
                                                BorderStroke(
                                                    if (isExpressive) 0.9.dp else 0.75.dp,
                                                    if (isExpressive) ApertureColors.GlassBorderSubtle else if (useGlassUi) Color.White.copy(alpha = 0.16f) else ApertureColors.GlassBorderSubtle,
                                                )
                                            },
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                            ) {
                                                if (isExpressive && selected) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = chipContentColor,
                                                        modifier = Modifier.size(15.dp),
                                                    )
                                                }
                                                Text(
                                                    text = chip,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    color = chipContentColor,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                                if (hiddenCategories.isNotEmpty()) {
                                    item(key = "${tabId.value}_chip_manage_hidden") {
                                        val chipShape = if (isExpressive) RoundedCornerShape(16.dp) else RoundedCornerShape(10.dp)
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                .apertureFocusRing(shape = chipShape, borderWidth = 2.dp)
                                                .clip(chipShape)
                                                .clickable { showHiddenCategoriesDialog = true }
                                                .testTag("home_filter_manage_hidden_chip"),
                                        ) {
                                            Surface(
                                                shape = chipShape,
                                                color = if (isExpressive) ApertureColors.SecondaryContainer else ApertureColors.CharcoalElevated,
                                                border = BorderStroke(0.75.dp, ApertureColors.GlassBorder),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Restore,
                                                        contentDescription = "Manage hidden categories",
                                                        tint = if (isExpressive) ApertureColors.OnSecondaryContainer else ApertureColors.TextSecondary,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    Text(
                                                        text = "Hidden (${hiddenCategories.size})",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (isExpressive) ApertureColors.OnSecondaryContainer else ApertureColors.TextSecondary,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Built-in providers run seamlessly under the hood; strip hidden from Home UI.

                        if (uiState.selectedFilter != "All") {
                            item(key = "filtered_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${uiState.selectedFilter} • $sectionTitle",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = ApertureColors.TextPrimary,
                                    )
                                    if (uiState.isLoadingFilter) {
                                        ApertureLoadingIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = ApertureColors.AccentWhite,
                                            strokeWidth = 2.dp,
                                        )
                                    }
                                }
                            }

                            if (!uiState.isLoadingFilter && uiState.filteredItems.isEmpty()) {
                                item(key = "filtered_empty") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 24.dp, vertical = 32.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "No titles found for ${uiState.selectedFilter} right now.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = ApertureColors.TextSecondary,
                                        )
                                    }
                                }
                            } else {
                                val rows = uiState.filteredItems.chunked(gridColumns)
                                itemsIndexed(
                                    items = rows,
                                    key = { rowIdx, row -> "${tabId.value}_${uiState.selectedFilter}_row_${rowIdx}_${row.firstOrNull()?.id.orEmpty()}" },
                                ) { _, rowItems ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        rowItems.forEach { item ->
                                            AperturePosterCard(
                                                item = item,
                                                onClick = { onMediaClick(item) },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        repeat(gridColumns - rowItems.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        } else {
                            if (tabId == MediaApiConfig.TabId.ALL && continueWatching.isNotEmpty()) {
                                item(key = "continue_watching") {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                        ) {
                                            if (isExpressive) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(width = 4.dp, height = 18.dp)
                                                        .clip(CircleShape)
                                                        .background(ApertureColors.AccentWhite),
                                                )
                                            }
                                            Text(
                                                text = "Continue Watching",
                                                style = MaterialTheme.typography.titleLarge,
                                                color = ApertureColors.TextPrimary,
                                            )
                                        }
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            items(continueWatching, key = { it.key }) { entry ->
                                                ContinueWatchingCard(
                                                    entry = entry,
                                                    onClick = { onResumeClick(entry) },
                                                    onRemove = {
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
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (tabId == MediaApiConfig.TabId.ALL && recentlyWatched.isNotEmpty()) {
                                item(key = "recently_watched") {
                                    MediaHorizontalRow(
                                        title = "Recently Watched",
                                        items = recentlyWatched,
                                        onItemClick = onMediaClick,
                                        onRemoveItem = { item ->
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
                                    )
                                }
                            }

                            if (tabId == MediaApiConfig.TabId.ALL && watchlist.isNotEmpty()) {
                                item(key = "watchlist_row") {
                                    MediaHorizontalRow(
                                        title = "From Your Watchlist",
                                        items = watchlist,
                                        onItemClick = onMediaClick,
                                    )
                                }
                            }

                            if (feed != null) {
                                itemsIndexed(
                                    items = feed.sections,
                                    key = { idx, sec -> "${tabId.value}_${idx}_${sec.title}" },
                                ) { _, section ->
                                    MediaHorizontalRow(
                                        title = section.title,
                                        items = section.items,
                                        onItemClick = onMediaClick,
                                        onHideSection = { pendingHideCategory = section.title },
                                    )
                                }
                            }

                            if (remainingStructureTitles.isNotEmpty()) {
                                items(
                                    items = remainingStructureTitles,
                                    key = { title -> "${tabId.value}_structure_$title" },
                                ) { structureTitle ->
                                    SkeletonStructuredRow(title = structureTitle)
                                }
                            } else if (feed == null && uiState.error != null) {
                                item(key = "inline_catalog_error") {
                                    InlineErrorRetryCard(
                                        message = uiState.error ?: "Failed to load catalog",
                                        onRetry = { viewModel.loadTab(tabId, forceRefresh = true) },
                                    )
                                }
                            }

                            if (hiddenCategories.isNotEmpty()) {
                                item(key = "manage_hidden_categories_button") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        OutlinedButton(
                                            onClick = { showHiddenCategoriesDialog = true },
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(0.75.dp, ApertureColors.GlassBorderSubtle),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .apertureFocusRing(shape = RoundedCornerShape(50), borderWidth = 2.dp)
                                                .testTag("home_manage_hidden_categories_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.VisibilityOff,
                                                contentDescription = null,
                                                tint = ApertureColors.TextSecondary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Manage hidden (${hiddenCategories.size})",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ApertureColors.TextSecondary,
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

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 92.dp),
        )
    }

    pendingHideCategory?.let { categoryTitle ->
        val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
        AlertDialog(
            onDismissRequest = { pendingHideCategory = null },
            shape = RoundedCornerShape(if (isExpressive) 30.dp else 24.dp),
            containerColor = if (isExpressive) ApertureColors.ExpressiveContainer else ApertureColors.CharcoalElevated,
            title = {
                Text("Hide category?", color = ApertureColors.TextPrimary)
            },
            text = {
                Text(
                    text = "\"$categoryTitle\" will be removed from Home and won't load again for this profile. You can restore it anytime in Settings or from Hidden on Home.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ApertureColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingHideCategory = null
                        viewModel.hideCategory(categoryTitle)
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val res = snackbarHostState.showSnackbar(
                                message = "Hidden \"$categoryTitle\"",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Short,
                            )
                            if (res == SnackbarResult.ActionPerformed) {
                                viewModel.restoreCategory(categoryTitle)
                            }
                        }
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("confirm_hide_category_button"),
                ) {
                    Text("Hide", color = ApertureColors.AccentWhite, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingHideCategory = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Cancel", color = ApertureColors.TextSecondary)
                }
            },
        )
    }

    if (showHiddenCategoriesDialog) {
        val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
        AlertDialog(
            onDismissRequest = { showHiddenCategoriesDialog = false },
            shape = RoundedCornerShape(if (isExpressive) 30.dp else 24.dp),
            containerColor = if (isExpressive) ApertureColors.ExpressiveContainer else ApertureColors.CharcoalElevated,
            title = {
                Text("Hidden Categories", color = ApertureColors.TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (hiddenCategories.isEmpty()) {
                        Text(
                            text = "No categories are hidden.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ApertureColors.TextSecondary,
                        )
                    } else {
                        hiddenCategories.forEach { cat ->
                            GlassPanel(shape = RoundedCornerShape(12.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = cat,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ApertureColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = { viewModel.restoreCategory(cat) },
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("restore_hidden_category_${cat.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Restore,
                                            contentDescription = "Restore $cat",
                                            tint = ApertureColors.AccentWhite,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (hiddenCategories.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            viewModel.restoreAllHiddenCategories()
                            showHiddenCategoriesDialog = false
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("restore_all_hidden_categories_button"),
                    ) {
                        Text("Restore all", color = ApertureColors.AccentWhite, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showHiddenCategoriesDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Close", color = ApertureColors.TextSecondary)
                }
            },
        )
    }

    if (showAddonSwitcher) {
        ActiveAddonSwitcherDialog(
            installedAddons = installedAddons,
            activeHomeAddonId = activeHomeAddon?.manifest?.id.orEmpty(),
            homeCatalogMode = homeCatalogMode,
            installError = installAddonError,
            onSelectCatalogMode = { mode ->
                viewModel.selectHomeCatalogMode(mode)
                showAddonSwitcher = false
            },
            onSelectAddon = { addonId ->
                viewModel.selectActiveHomeAddon(addonId)
                showAddonSwitcher = false
            },
            onToggleProvider = { addonId, providerId, enabled ->
                viewModel.setProviderEnabled(addonId, providerId, enabled)
            },
            onToggleAllProviders = { addonId, enabled ->
                viewModel.setAllProvidersEnabled(addonId, enabled)
            },
            onAddAddonClick = {
                installAddonError = null
                showAddonSwitcher = false
                showQuickAddAddonDialog = true
            },
            onUploadAddonFile = launchAddonFilePicker,
            onOpenSettings = {
                showAddonSwitcher = false
                onOpenSettings()
            },
            onDismiss = {
                installAddonError = null
                showAddonSwitcher = false
            },
        )
    }

    if (showQuickAddAddonDialog) {
        HomeQuickAddAddonDialog(
            onDismiss = { showQuickAddAddonDialog = false },
            onInstallUrl = { url, ecoHint ->
                showQuickAddAddonDialog = false
                installAddonError = null
                viewModel.installAddonFromUrl(url, ecoHint) { res ->
                    res.onSuccess {
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                message = "Installed ${AddonHubConfig.displayNameFor(it.manifest)} (${it.manifest.resolvedEcosystem.displayName})",
                                duration = SnackbarDuration.Short,
                            )
                        }
                    }.onFailure { err ->
                        installAddonError = err.message ?: "Failed to install addon."
                    }
                }
            },
            onInstallJson = { rawJson, ecoHint ->
                showQuickAddAddonDialog = false
                installAddonError = null
                viewModel.installAddonFromJson(rawJson, ecoHint) { res ->
                    res.onSuccess {
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                message = "Installed ${AddonHubConfig.displayNameFor(it.manifest)} (${it.manifest.resolvedEcosystem.displayName})",
                                duration = SnackbarDuration.Short,
                            )
                        }
                    }.onFailure { err ->
                        installAddonError = err.message ?: "Invalid addon JSON."
                    }
                }
            },
            onUploadFile = {
                showQuickAddAddonDialog = false
                launchAddonFilePicker()
            },
        )
    }
}

@Composable
private fun NoAddonHomeEmptyState(
    installedAddons: List<InstalledAddon>,
    installError: String?,
    onOpenCatalogLoader: () -> Unit,
    onAddAddonUrl: () -> Unit,
    onUploadAddonFile: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ApertureColors.PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
            .testTag("home_no_addon_empty_state"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(ApertureColors.CharcoalElevated)
                    .border(0.75.dp, ApertureColors.GlassBorder, RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Extension,
                    contentDescription = null,
                    tint = ApertureColors.AccentWhite,
                    modifier = Modifier.size(30.dp),
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Choose a Catalog or Addon",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = ApertureColors.TextPrimary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Open the Catalog Loader to browse Anime & Manga on AniList, or connect addons for Movies & Series, Anime, Manga, and Novels.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ApertureColors.TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }

            if (!installError.isNullOrBlank()) {
                Text(
                    text = installError,
                    style = MaterialTheme.typography.bodySmall,
                    color = ApertureColors.ErrorRed,
                    textAlign = TextAlign.Center,
                )
            }

            val isExpressiveEmpty = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
            val emptyActionShape = if (isExpressiveEmpty) CircleShape else RoundedCornerShape(14.dp)

            Button(
                onClick = onOpenCatalogLoader,
                shape = emptyActionShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ApertureColors.AccentWhite,
                    contentColor = ApertureColors.OnAccent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .apertureFocusRing(shape = emptyActionShape)
                    .testTag("home_catalog_loader_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Extension,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (installedAddons.isNotEmpty()) {
                        "Open Catalog Loader (${installedAddons.size})"
                    } else {
                        "Open Catalog Loader"
                    },
                    fontWeight = FontWeight.SemiBold,
                )
            }

            OutlinedButton(
                onClick = onAddAddonUrl,
                shape = emptyActionShape,
                border = BorderStroke(0.75.dp, ApertureColors.GlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .apertureFocusRing(shape = emptyActionShape)
                    .testTag("home_add_addon_url_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = ApertureColors.TextPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Connect Addon (URL / JSON / .js)",
                    color = ApertureColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onUploadAddonFile,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.75.dp, ApertureColors.GlassBorder),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .apertureFocusRing(shape = RoundedCornerShape(12.dp))
                        .testTag("home_upload_addon_file_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = null,
                        tint = ApertureColors.TextPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Upload File", color = ApertureColors.TextPrimary)
                }
                TextButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .apertureFocusRing(shape = RoundedCornerShape(12.dp))
                        .testTag("home_open_settings_empty_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = ApertureColors.TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Extensions", color = ApertureColors.TextSecondary)
                }
            }
        }
    }
}

@Composable
internal fun ActiveAddonPill(
    addonName: String,
    logoRes: Int?,
    logoUrl: String = "",
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val useGlassUi = LocalUseGlassUi.current
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val pillShape = if (isExpressive) RoundedCornerShape(18.dp) else RoundedCornerShape(50)
    val hasLogo = logoUrl.isNotBlank() || logoRes != null
    Surface(
        onClick = onClick,
        shape = pillShape,
        color = when {
            isExpressive -> ApertureColors.SecondaryContainer.copy(alpha = 0.90f)
            useGlassUi -> Color(0x9416161C)
            else -> Color.Black.copy(alpha = 0.62f)
        },
        border = BorderStroke(
            width = if (useGlassUi) 0.9.dp else 0.75.dp,
            color = if (isExpressive) ApertureColors.GlassBorder else if (useGlassUi) Color.White.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.26f),
        ),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .apertureFocusRing(shape = pillShape, borderWidth = 2.dp)
            .testTag("home_active_addon_pill"),
    ) {
        Row(
            modifier = Modifier.padding(start = if (hasLogo) 7.dp else 11.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when {
                logoUrl.isNotBlank() -> {
                    AsyncImage(
                        model = logoUrl,
                        contentDescription = addonName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .border(0.5.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                    )
                }
                logoRes != null -> {
                    Image(
                        painter = painterResource(id = logoRes),
                        contentDescription = addonName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .border(0.5.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                    )
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF4ADE80)),
                    )
                }
            }
            Text(
                text = "$addonName running",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = ApertureColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 204.dp),
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Switch active addon",
                tint = ApertureColors.TextSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun HomeTopOverlayRow(
    sectionTitle: String,
    activeAddonName: String,
    activeAddonLogoRes: Int?,
    onActiveAddonClick: () -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            ApertureBrandMark()
            if (activeAddonName.isNotBlank()) {
                val cleanSourceLabel = activeAddonName
                    .replace("Aperture", "", ignoreCase = true)
                    .replace("Official", "", ignoreCase = true)
                    .replace("(Anime API)", "", ignoreCase = true)
                    .trim()
                    .ifBlank { "Catalog" }
                Surface(
                    onClick = onActiveAddonClick,
                    shape = RoundedCornerShape(50),
                    color = ApertureColors.Charcoal.copy(alpha = 0.88f),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, ApertureColors.GlassBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = cleanSourceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = ApertureColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Switch catalog",
                            tint = ApertureColors.TextSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (sectionTitle != "Home") {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier.border(0.75.dp, ApertureColors.GlassBorder, RoundedCornerShape(50)),
                ) {
                    Text(
                        text = sectionTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = ApertureColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
            HomeSearchPillButton(onClick = onSearchClick)
        }
    }
}

@Composable
internal fun AddonProvidersBar(
    entries: List<Pair<InstalledAddon, AddonProviderEntry>>,
    onToggleProvider: (String, AddonProviderEntry) -> Unit,
    onOpenAddonBar: () -> Unit,
) {
    val activeCount = entries.count { it.second.isEnabled }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item(key = "providers_bar_header") {
                val isExpressiveBar = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
                val shape = if (isExpressiveBar) RoundedCornerShape(16.dp) else RoundedCornerShape(50)
                Surface(
                    onClick = onOpenAddonBar,
                    shape = shape,
                    color = if (isExpressiveBar) ApertureColors.SecondaryContainer else ApertureColors.AccentWhite.copy(alpha = 0.14f),
                    border = BorderStroke(0.75.dp, ApertureColors.GlassBorder),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .apertureFocusRing(shape = shape, borderWidth = 2.dp)
                        .testTag("addon_providers_bar_manage"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Extension,
                            contentDescription = "Manage providers",
                            tint = if (isExpressiveBar) ApertureColors.OnSecondaryContainer else ApertureColors.AccentWhite,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Providers ($activeCount/${entries.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isExpressiveBar) ApertureColors.OnSecondaryContainer else ApertureColors.TextPrimary,
                        )
                    }
                }
            }
            items(
                items = entries.take(36),
                key = { (addon, prov) -> "provider_bar_${addon.manifest.id}_${prov.id}" },
            ) { (addon, provider) ->
                val accent = ecosystemAccentColor(addon.manifest.resolvedEcosystem)
                val shape = RoundedCornerShape(50)
                Surface(
                    onClick = { onToggleProvider(addon.manifest.id, provider) },
                    shape = shape,
                    color = if (provider.isEnabled) {
                        accent.copy(alpha = 0.16f)
                    } else {
                        ApertureColors.Charcoal.copy(alpha = 0.65f)
                    },
                    border = BorderStroke(
                        width = 0.75.dp,
                        color = if (provider.isEnabled) accent.copy(alpha = 0.55f) else ApertureColors.GlassBorderSubtle,
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .apertureFocusRing(shape = shape, borderWidth = 2.dp)
                        .testTag("addon_bar_provider_${provider.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (provider.logoUrl.isNotBlank()) {
                            AsyncImage(
                                model = provider.logoUrl,
                                contentDescription = provider.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .border(0.5.dp, Color.White.copy(alpha = if (provider.isEnabled) 0.3f else 0.1f), RoundedCornerShape(5.dp)),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (provider.isEnabled) Color(0xFF4ADE80) else ApertureColors.TextTertiary.copy(alpha = 0.45f),
                                    ),
                            )
                        }
                        Text(
                            text = provider.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (provider.isEnabled) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (provider.isEnabled) ApertureColors.TextPrimary else ApertureColors.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 150.dp),
                        )
                        if (provider.format.isNotBlank()) {
                            Text(
                                text = provider.format.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (provider.isEnabled) accent else ApertureColors.TextTertiary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveAddonSwitcherDialog(
    installedAddons: List<InstalledAddon>,
    activeHomeAddonId: String,
    homeCatalogMode: String,
    installError: String?,
    onSelectCatalogMode: (String) -> Unit,
    onSelectAddon: (String) -> Unit,
    onToggleProvider: (String, String, Boolean) -> Unit,
    onToggleAllProviders: (String, Boolean) -> Unit,
    onAddAddonClick: () -> Unit,
    onUploadAddonFile: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val initialCategory = remember(homeCatalogMode, activeHomeAddonId, installedAddons) {
        when (homeCatalogMode) {
            AddonHubConfig.ANILIST_ANIME_CATALOG_ID -> AddonContentCategory.ANIME
            AddonHubConfig.ANILIST_MANGA_CATALOG_ID -> AddonContentCategory.MANGA
            else -> installedAddons.firstOrNull { it.manifest.id == activeHomeAddonId }
                ?.manifest
                ?.supportedCategories()
                ?.firstOrNull()
                ?: AddonContentCategory.MOVIES_TV
        }
    }
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var expandedAddonIds by remember(activeHomeAddonId) { mutableStateOf(emptySet<String>()) }
    var providerSearchQuery by remember { mutableStateOf("") }

    val categoryAddons = remember(installedAddons, selectedCategory) {
        installedAddons.filter { selectedCategory in it.manifest.supportedCategories() }
    }

    val isExpressiveDialog = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(if (isExpressiveDialog) 30.dp else 24.dp),
        containerColor = if (isExpressiveDialog) ApertureColors.ExpressiveContainer else ApertureColors.CharcoalElevated,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Extension,
                        contentDescription = null,
                        tint = ApertureColors.AccentWhite,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = "Catalog Loader",
                        color = ApertureColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = "Pick a built-in catalog or switch connected addons",
                    style = MaterialTheme.typography.labelSmall,
                    color = ApertureColors.TextSecondary,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 4-category clean switcher: Movies & TV | Anime | Manga | Novels
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(AddonContentCategory.entries, key = { "loader_cat_${it.key}" }) { category ->
                        val isSelected = selectedCategory == category
                        val icon = when (category) {
                            AddonContentCategory.MOVIES_TV -> Icons.Rounded.Movie
                            AddonContentCategory.ANIME -> Icons.Rounded.LiveTv
                            AddonContentCategory.MANGA -> Icons.AutoMirrored.Rounded.MenuBook
                            AddonContentCategory.NOVELS -> Icons.Rounded.Book
                        }
                        val catShape = when {
                            isExpressiveDialog && isSelected -> RoundedCornerShape(14.dp)
                            isExpressiveDialog -> CircleShape
                            else -> RoundedCornerShape(50)
                        }
                        Surface(
                            onClick = { selectedCategory = category },
                            shape = catShape,
                            color = when {
                                isSelected && isExpressiveDialog -> ApertureColors.AccentContainer
                                isSelected -> ApertureColors.AccentWhite
                                isExpressiveDialog -> ApertureColors.ExpressiveSurface
                                else -> ApertureColors.Charcoal
                            },
                            border = BorderStroke(
                                0.75.dp,
                                if (isSelected) ApertureColors.AccentWhite.copy(alpha = 0.65f) else ApertureColors.GlassBorderSubtle,
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .apertureFocusRing(shape = catShape, borderWidth = 2.dp)
                                .testTag("catalog_loader_tab_${category.key}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                val catTint = when {
                                    isSelected && isExpressiveDialog -> ApertureColors.OnAccentContainer
                                    isSelected -> ApertureColors.OnAccent
                                    else -> ApertureColors.TextSecondary
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = catTint,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = category.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = catTint,
                                )
                            }
                        }
                    }
                }

                // Instant built-in AniList Catalog card for Anime & Manga
                if (selectedCategory == AddonContentCategory.ANIME || selectedCategory == AddonContentCategory.MANGA) {
                    val isAnime = selectedCategory == AddonContentCategory.ANIME
                    val catalogId = if (isAnime) AddonHubConfig.ANILIST_ANIME_CATALOG_ID else AddonHubConfig.ANILIST_MANGA_CATALOG_ID
                    val isActiveCatalog = homeCatalogMode == catalogId
                    val cardShape = RoundedCornerShape(14.dp)

                    GlassPanel(
                        shape = cardShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isActiveCatalog) {
                                    Modifier.border(1.dp, ApertureColors.AccentWhite.copy(alpha = 0.75f), cardShape)
                                } else {
                                    Modifier
                                },
                            )
                            .testTag("catalog_loader_anilist_${selectedCategory.key}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 58.dp)
                                .apertureFocusRing(shape = cardShape, borderWidth = 2.dp)
                                .clickable { onSelectCatalogMode(catalogId) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ApertureColors.AccentWhite.copy(alpha = 0.14f))
                                    .border(0.75.dp, ApertureColors.GlassBorder, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isAnime) Icons.Rounded.LiveTv else Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = null,
                                    tint = ApertureColors.AccentWhite,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isAnime) "AniList • Anime Catalog" else "AniList • Manga Catalog",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ApertureColors.TextPrimary,
                                )
                                Text(
                                    text = if (isActiveCatalog) {
                                        "Active on Home • Trending, Genres & Search"
                                    } else if (isAnime) {
                                        "Instant AniList discovery • Plays via connected addons"
                                    } else {
                                        "Instant AniList Manga discovery & chapter details"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isActiveCatalog) ApertureColors.TextPrimary else ApertureColors.TextSecondary,
                                    maxLines = 2,
                                )
                            }
                            if (isActiveCatalog) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Active",
                                    tint = Color(0xFF4ADE80),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                val totalProviderCount = remember(categoryAddons) {
                    categoryAddons.sumOf { it.manifest.resolvedProviders.size }
                }
                if (totalProviderCount > 6) {
                    OutlinedTextField(
                        value = providerSearchQuery,
                        onValueChange = { providerSearchQuery = it },
                        placeholder = { Text("Filter loaded providers...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (categoryAddons.isEmpty()) {
                    GlassPanel(shape = RoundedCornerShape(14.dp)) {
                        Text(
                            text = when (selectedCategory) {
                                AddonContentCategory.MOVIES_TV -> "No Movies & TV addons connected yet. Connect a Stremio, Nuvio, CloudStream, or Aperture addon below."
                                AddonContentCategory.ANIME -> "No Anime addons connected yet. Tap AniList above to browse, or connect your anime addon below."
                                AddonContentCategory.MANGA -> "No Manga extensions connected yet. Tap AniList above to browse Manga, or install a Keiyoushi / Aniyomi extension."
                                AddonContentCategory.NOVELS -> "No Novel extensions connected yet. Connect a novel addon via URL or file below."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ApertureColors.TextSecondary,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                } else {
                    Text(
                        text = "Connected ${selectedCategory.label} Addons (${categoryAddons.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ApertureColors.TextSecondary,
                    )

                    categoryAddons.forEach { addon ->
                        val manifest = addon.manifest
                        val ecoColor = ecosystemAccentColor(manifest.resolvedEcosystem)
                        val isRunning = homeCatalogMode.isBlank() && addon.isEnabled && manifest.id == activeHomeAddonId
                        val shape = RoundedCornerShape(14.dp)
                        val providers = manifest.resolvedProviders
                        val activeProviderCount = providers.count { it.isEnabled }
                        val isExpanded = manifest.id in expandedAddonIds
                        val filteredProviders = if (providerSearchQuery.isBlank()) {
                            providers
                        } else {
                            providers.filter {
                                it.name.contains(providerSearchQuery, ignoreCase = true) ||
                                    it.types.any { t -> t.contains(providerSearchQuery, ignoreCase = true) }
                            }
                        }

                        GlassPanel(
                            shape = shape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (isRunning) {
                                        Modifier.border(1.dp, Color(0xFF4ADE80).copy(alpha = 0.65f), shape)
                                    } else {
                                        Modifier
                                    },
                                )
                                .testTag("addon_switcher_item_${manifest.id}"),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 56.dp)
                                        .apertureFocusRing(shape = shape, borderWidth = 2.dp)
                                        .clickable { onSelectAddon(manifest.id) }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    val displayName = AddonHubConfig.displayNameFor(manifest)
                                    val logoRes = when {
                                        AddonHubConfig.isMovieBoxAddon(manifest.id, manifest.name) -> R.drawable.ic_aperture_logo
                                        AddonHubConfig.isAniPmAddon(manifest.id, manifest.name) -> R.drawable.ic_anipm_logo
                                        else -> null
                                    }
                                    when {
                                        manifest.logoUrl.isNotBlank() -> {
                                            AsyncImage(
                                                model = manifest.logoUrl,
                                                contentDescription = displayName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .border(0.5.dp, ApertureColors.GlassBorderSubtle, RoundedCornerShape(8.dp)),
                                            )
                                        }
                                        logoRes != null -> {
                                            Image(
                                                painter = painterResource(id = logoRes),
                                                contentDescription = displayName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .border(0.5.dp, ApertureColors.GlassBorderSubtle, RoundedCornerShape(8.dp)),
                                            )
                                        }
                                        else -> {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            isRunning -> Color(0xFF4ADE80)
                                                            addon.isEnabled -> ecoColor
                                                            else -> ApertureColors.TextTertiary.copy(alpha = 0.5f)
                                                        },
                                                    ),
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ApertureColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = buildString {
                                                append(manifest.resolvedEcosystem.displayName)
                                                append(" • ")
                                                append(
                                                    when {
                                                        isRunning -> "Running on Home"
                                                        !addon.isEnabled -> "Disabled • Tap to enable"
                                                        else -> "Tap to load"
                                                    },
                                                )
                                                if (providers.isNotEmpty()) {
                                                    append(" • $activeProviderCount/${providers.size} providers")
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isRunning) Color(0xFFD1FAE5) else ApertureColors.TextTertiary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (isRunning) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Active",
                                            tint = Color(0xFF4ADE80),
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    if (providers.size > 1) {
                                        IconButton(
                                            onClick = {
                                                expandedAddonIds = if (isExpanded) {
                                                    expandedAddonIds - manifest.id
                                                } else {
                                                    expandedAddonIds + manifest.id
                                                }
                                            },
                                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                                contentDescription = if (isExpanded) "Hide providers" else "Show providers",
                                                tint = ApertureColors.TextSecondary,
                                            )
                                        }
                                    }
                                }

                                AnimatedVisibility(visible = providers.size > 1 && isExpanded) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(ApertureColors.PureBlack.copy(alpha = 0.4f))
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "Providers ($activeProviderCount/${providers.size})",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ApertureColors.TextSecondary,
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                TextButton(
                                                    onClick = { onToggleAllProviders(manifest.id, true) },
                                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                ) {
                                                    Text("All On", style = MaterialTheme.typography.labelSmall, color = ApertureColors.AccentWhite)
                                                }
                                                TextButton(
                                                    onClick = { onToggleAllProviders(manifest.id, false) },
                                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                ) {
                                                    Text("All Off", style = MaterialTheme.typography.labelSmall, color = ApertureColors.TextTertiary)
                                                }
                                            }
                                        }
                                        filteredProviders.forEach { provider ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(ApertureColors.Charcoal.copy(alpha = 0.55f))
                                                    .clickable {
                                                        onToggleProvider(manifest.id, provider.id, !provider.isEnabled)
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        Text(
                                                            text = provider.name,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = if (provider.isEnabled) ApertureColors.TextPrimary else ApertureColors.TextTertiary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false),
                                                        )
                                                        if (provider.format.isNotBlank()) {
                                                            Text(
                                                                text = provider.format.uppercase(),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = ecoColor,
                                                            )
                                                        }
                                                    }
                                                    val subtitle = buildList {
                                                        if (provider.types.isNotEmpty()) add(provider.types.joinToString(" • "))
                                                        if (provider.languages.isNotEmpty()) add(provider.languages.joinToString(", ").uppercase())
                                                    }.joinToString(" • ")
                                                    if (subtitle.isNotBlank()) {
                                                        Text(
                                                            text = subtitle,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = ApertureColors.TextTertiary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                                Switch(
                                                    checked = provider.isEnabled,
                                                    onCheckedChange = { checked ->
                                                        onToggleProvider(manifest.id, provider.id, checked)
                                                    },
                                                    colors = SwitchDefaults.colors(
                                                        checkedThumbColor = ApertureColors.OnAccent,
                                                        checkedTrackColor = ApertureColors.AccentWhite,
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onAddAddonClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApertureColors.AccentWhite,
                        contentColor = ApertureColors.OnAccent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .apertureFocusRing(shape = RoundedCornerShape(12.dp), borderWidth = 2.dp)
                        .testTag("addon_switcher_add_url_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Connect Addon (URL / JSON / .js)",
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                OutlinedButton(
                    onClick = onUploadAddonFile,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.75.dp, ApertureColors.GlassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .apertureFocusRing(shape = RoundedCornerShape(12.dp), borderWidth = 2.dp)
                        .testTag("addon_switcher_upload_file_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = null,
                        tint = ApertureColors.TextPrimary,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Upload .json / .js / .cs3 / .apk File",
                        color = ApertureColors.TextPrimary,
                        fontWeight = FontWeight.Medium,
                    )
                }

                if (!installError.isNullOrBlank()) {
                    Text(
                        text = installError,
                        style = MaterialTheme.typography.bodySmall,
                        color = ApertureColors.ErrorRed,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .apertureFocusRing(shape = RoundedCornerShape(10.dp), borderWidth = 2.dp)
                    .testTag("addon_switcher_manage_button"),
            ) {
                Text("Extensions", color = ApertureColors.AccentWhite, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .apertureFocusRing(shape = RoundedCornerShape(10.dp), borderWidth = 2.dp),
            ) {
                Text("Close", color = ApertureColors.TextTertiary)
            }
        },
    )
}

@Composable
private fun HomeQuickAddAddonDialog(
    onDismiss: () -> Unit,
    onInstallUrl: (String, String) -> Unit,
    onInstallJson: (String, String) -> Unit,
    onUploadFile: () -> Unit,
) {
    var mode by remember { mutableStateOf("URL") }
    var selectedEcosystem by remember { mutableStateOf<AddonEcosystem?>(null) }
    var urlInput by remember { mutableStateOf("") }
    var jsonInput by remember { mutableStateOf("") }

    val canSubmit = when (mode) {
        "URL" -> urlInput.isNotBlank()
        else -> jsonInput.isNotBlank()
    }

    val isExpressiveDialog = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(if (isExpressiveDialog) 30.dp else 24.dp),
        containerColor = if (isExpressiveDialog) ApertureColors.ExpressiveContainer else ApertureColors.CharcoalElevated,
        title = { Text("Add Addon", color = ApertureColors.TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Install Stremio, Nuvio (.json / .js), CloudStream (repo / .cs3), Zangetsu, or Aperture addons.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApertureColors.TextSecondary,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item(key = "home_add_eco_auto") {
                        val isAutoSelected = selectedEcosystem == null
                        FilterChip(
                            selected = isAutoSelected,
                            onClick = { selectedEcosystem = null },
                            label = { Text("Auto") },
                            shape = if (isExpressiveDialog) RoundedCornerShape(if (isAutoSelected) 14.dp else 24.dp) else FilterChipDefaults.shape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (isExpressiveDialog) ApertureColors.AccentContainer else ApertureColors.AccentWhite,
                                selectedLabelColor = if (isExpressiveDialog) ApertureColors.OnAccentContainer else ApertureColors.OnAccent,
                            ),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        )
                    }
                    items(AddonEcosystem.entries, key = { "home_add_eco_${it.key}" }) { eco ->
                        val isEcoSelected = selectedEcosystem == eco
                        FilterChip(
                            selected = isEcoSelected,
                            onClick = { selectedEcosystem = eco },
                            label = { Text(eco.displayName) },
                            shape = if (isExpressiveDialog) RoundedCornerShape(if (isEcoSelected) 14.dp else 24.dp) else FilterChipDefaults.shape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (isExpressiveDialog) ApertureColors.AccentContainer else ApertureColors.AccentWhite,
                                selectedLabelColor = if (isExpressiveDialog) ApertureColors.OnAccentContainer else ApertureColors.OnAccent,
                            ),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("URL", "JSON").forEach { option ->
                        val isModeSelected = mode == option
                        FilterChip(
                            selected = isModeSelected,
                            onClick = { mode = option },
                            label = { Text(option) },
                            shape = if (isExpressiveDialog) RoundedCornerShape(if (isModeSelected) 14.dp else 24.dp) else FilterChipDefaults.shape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (isExpressiveDialog) ApertureColors.AccentContainer else ApertureColors.AccentWhite,
                                selectedLabelColor = if (isExpressiveDialog) ApertureColors.OnAccentContainer else ApertureColors.OnAccent,
                            ),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        )
                    }
                }
                if (mode == "URL") {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Manifest / Repo / Extension URL") },
                        placeholder = { Text("https://.../manifest.json or index.min.json") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it },
                        label = { Text("Manifest JSON or JS Provider") },
                        placeholder = { Text("{\"id\":\"example.addon\",...}") },
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 200.dp),
                    )
                }
                OutlinedButton(
                    onClick = onUploadFile,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.75.dp, ApertureColors.GlassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = null,
                        tint = ApertureColors.AccentWhite,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Upload .json, .js, .cs3, or .apk File", color = ApertureColors.TextPrimary)
                }
            }
        },
        confirmButton = {
            val hint = selectedEcosystem?.key.orEmpty()
            TextButton(
                onClick = {
                    if (mode == "URL") {
                        onInstallUrl(urlInput.trim(), hint)
                    } else {
                        onInstallJson(jsonInput.trim(), hint)
                    }
                },
                enabled = canSubmit,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(
                    "Install",
                    color = if (canSubmit) ApertureColors.AccentWhite else ApertureColors.TextTertiary,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Cancel", color = ApertureColors.TextSecondary)
            }
        },
    )
}

@Composable
private fun FeaturedBannerPager(
    banners: List<MediaItem>,
    sectionTitle: String,
    activeAddonName: String,
    activeAddonLogoRes: Int?,
    onActiveAddonClick: () -> Unit,
    onItemClick: (MediaItem) -> Unit,
    onSearchClick: () -> Unit,
) {
    val allowNsfw = LocalAllowNsfw.current
    val safeBanners = remember(banners, allowNsfw) {
        if (allowNsfw) banners else banners.filter { ContentSafetyFilter.isSafe(it) }
    }
    if (safeBanners.isEmpty()) return
    val pagerState = rememberPagerState(pageCount = { safeBanners.size })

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
            val item = safeBanners[page]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onItemClick(item) },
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
                            )
                        ),
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (item.genres.isNotEmpty()) {
                        Text(
                            text = item.genres.take(3).joinToString(" • "),
                            style = MaterialTheme.typography.labelMedium,
                            color = ApertureColors.TextSecondary,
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
                            onClick = { onItemClick(item) },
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
                            Text("Watch Now", fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedButton(
                            onClick = { onItemClick(item) },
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

        // Top overlay bar with brand mark, active addon switcher pill, and search button
        HomeTopOverlayRow(
            sectionTitle = sectionTitle,
            activeAddonName = activeAddonName,
            activeAddonLogoRes = activeAddonLogoRes,
            onActiveAddonClick = onActiveAddonClick,
            onSearchClick = onSearchClick,
        )

        // Pager indicator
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
                        label = "hero_dot_width",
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
private fun HeroBannerSkeleton(
    activeAddonName: String,
    activeAddonLogoRes: Int?,
    onActiveAddonClick: () -> Unit,
    onSearchClick: () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "hero_skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(850),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hero_skeleton_alpha",
    )
    val shimmer = ApertureColors.CharcoalElevated.copy(alpha = alpha)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(440.dp)
            .background(shimmer),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.55f),
                        0.4f to Color.Transparent,
                        0.72f to Color.Black.copy(alpha = 0.72f),
                        1.0f to ApertureColors.PureBlack,
                    )
                ),
        )

        HomeTopOverlayRow(
            sectionTitle = "Home",
            activeAddonName = activeAddonName,
            activeAddonLogoRes = activeAddonLogoRes,
            onActiveAddonClick = onActiveAddonClick,
            onSearchClick = onSearchClick,
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(140.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = 0.16f)),
            )
            Box(
                modifier = Modifier
                    .width(230.dp)
                    .height(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.22f)),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 132.dp, height = 42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.24f)),
                )
                Box(
                    modifier = Modifier
                        .size(width = 112.dp, height = 42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .border(1.dp, ApertureColors.GlassBorder, RoundedCornerShape(12.dp)),
                )
            }
        }
    }
}

@Composable
private fun HomeSearchPillButton(
    onClick: () -> Unit,
) {
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val pillShape = if (isExpressive) RoundedCornerShape(18.dp) else RoundedCornerShape(50)
    Surface(
        onClick = onClick,
        shape = pillShape,
        color = if (isExpressive) ApertureColors.DockSurface else Color.Black.copy(alpha = 0.58f),
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .apertureFocusRing(shape = pillShape, borderWidth = 2.dp)
            .border(0.75.dp, ApertureColors.GlassBorder, pillShape)
            .testTag("home_search_button"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search movies, series, and anime",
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
