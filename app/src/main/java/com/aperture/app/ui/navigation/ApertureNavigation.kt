package com.aperture.app.ui.navigation

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.aperture.app.data.cloud.AccountSessionState
import com.aperture.app.data.remote.MediaApiConfig
import com.aperture.app.domain.model.ApertureUiStyle
import com.aperture.app.domain.model.PlayerTarget
import com.aperture.app.ui.components.ApertureBrandMark
import com.aperture.app.ui.components.GlassPanel
import com.aperture.app.ui.components.LocalIsTv
import com.aperture.app.ui.components.LocalUiStyle
import com.aperture.app.ui.components.LocalUseGlassUi
import com.aperture.app.ui.components.ProfileAvatar
import com.aperture.app.ui.components.apertureFocusRing
import com.aperture.app.ui.components.aperturePressScale
import com.aperture.app.ui.screens.addon.AddonBrowserScreen
import com.aperture.app.ui.screens.details.DetailsScreen
import com.aperture.app.ui.screens.details.PlaybackLaunchPayload
import com.aperture.app.ui.screens.home.HomeScreen
import com.aperture.app.ui.screens.library.LibraryScreen
import com.aperture.app.ui.screens.player.EmbedPlayerScreen
import com.aperture.app.ui.screens.player.ExternalQualityPickerDialog
import com.aperture.app.ui.screens.player.PlayerScreen
import com.aperture.app.ui.screens.player.launchExternalPlayer
import com.aperture.app.ui.screens.reader.MangaReaderScreen
import com.aperture.app.ui.screens.reader.NovelReaderScreen
import com.aperture.app.ui.screens.search.SearchScreen
import com.aperture.app.ui.screens.settings.SettingsScreen
import com.aperture.app.ui.theme.ApertureColors
import com.aperture.app.ui.theme.ApertureMotion
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val ROUTE_MAIN_TABS = "main_tabs"

enum class TopDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    HOME("home", "Home", Icons.Rounded.Home),
    SEARCH("search", "Search", Icons.Rounded.Search),
    LIBRARY("library", "Saved", Icons.Rounded.Bookmark),
    DOWNLOADS("downloads", "Downloads", Icons.Rounded.Download),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings),
}

@Composable
fun ApertureNavHost(
    playbackSessionHolder: PlaybackSessionHolder,
    accountSession: AccountSessionState = AccountSessionState(),
    playerTarget: String = PlayerTarget.APERTURE,
    playerTargetName: String = "Styflix Player",
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute == ROUTE_MAIN_TABS || currentRoute == null

    val pagerState = rememberPagerState(
        initialPage = TopDestination.HOME.ordinal,
        pageCount = { TopDestination.entries.size },
    )
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var pendingSearchQuery by remember { mutableStateOf<String?>(null) }
    var isSettingsSubMenuOpen by remember { mutableStateOf(false) }
    var pendingExternalPayload by remember { mutableStateOf<PlaybackLaunchPayload?>(null) }

    val context = LocalContext.current
    val isTv = remember(context) { isTelevisionDevice(context) }
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE

    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != TopDestination.SEARCH.ordinal) {
            focusManager.clearFocus(force = true)
        }
    }

    fun navigateToTopDestination(dest: TopDestination) {
        val targetIndex = dest.ordinal
        if (navController.currentDestination?.route != ROUTE_MAIN_TABS) {
            navController.popBackStack(ROUTE_MAIN_TABS, inclusive = false)
        }
        coroutineScope.launch {
            if (isTv) {
                pagerState.scrollToPage(targetIndex)
            } else {
                pagerState.animateScrollToPage(
                    page = targetIndex,
                    animationSpec = if (isExpressive) {
                        ApertureMotion.spatialDefault()
                    } else {
                        spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        )
                    },
                )
            }
        }
    }

    fun navigateToDetails(id: String, detailPath: String, title: String = "") {
        val safeId = id.ifBlank { "unknown" }
        val encodedSlug = android.net.Uri.encode(detailPath)
        val encodedTitle = android.net.Uri.encode(title)
        navController.navigate("details/$safeId?slug=$encodedSlug&title=$encodedTitle")
    }

    fun launchNativeInAperture(payload: PlaybackLaunchPayload) {
        playbackSessionHolder.currentPayload = payload
        navController.navigate("player")
    }

    fun launchVideoPayload(payload: PlaybackLaunchPayload) {
        val allExternalOnly = payload.streams.isNotEmpty() &&
            payload.streams.all {
                it.format.equals("MAGNET", ignoreCase = true) ||
                    it.format.equals("EXTERNAL", ignoreCase = true) ||
                    it.url.startsWith("magnet:", ignoreCase = true)
            }
        if ((PlayerTarget.isExternal(playerTarget) || allExternalOnly) && payload.streams.isNotEmpty()) {
            pendingExternalPayload = payload
        } else {
            launchNativeInAperture(payload)
        }
    }

    BackHandler(
        enabled = showBottomBar &&
            pagerState.currentPage != TopDestination.HOME.ordinal &&
            !(pagerState.currentPage == TopDestination.SETTINGS.ordinal && isSettingsSubMenuOpen),
    ) {
        navigateToTopDestination(TopDestination.HOME)
    }

    CompositionLocalProvider(LocalIsTv provides isTv) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ApertureColors.PureBlack),
        ) {
            val useSideRail = isTv

            val navHostContent: @Composable (Modifier) -> Unit = { hostModifier ->
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_MAIN_TABS,
                    enterTransition = {
                        when {
                            isTv -> fadeIn(animationSpec = tween(150))
                            isExpressive -> slideInHorizontally(
                                animationSpec = ApertureMotion.spatialDefault(),
                                initialOffsetX = { fullWidth -> fullWidth / 5 },
                            ) + scaleIn(
                                initialScale = 0.96f,
                                animationSpec = ApertureMotion.spatialDefault(),
                            ) + fadeIn(animationSpec = tween(220))
                            else -> slideInHorizontally(
                                animationSpec = tween(240, easing = FastOutSlowInEasing),
                                initialOffsetX = { fullWidth -> fullWidth / 6 },
                            ) + fadeIn(animationSpec = tween(210))
                        }
                    },
                    exitTransition = {
                        when {
                            isTv -> fadeOut(animationSpec = tween(150))
                            isExpressive -> slideOutHorizontally(
                                animationSpec = ApertureMotion.spatialDefault(),
                                targetOffsetX = { fullWidth -> -fullWidth / 10 },
                            ) + scaleOut(
                                targetScale = 0.97f,
                                animationSpec = ApertureMotion.spatialDefault(),
                            ) + fadeOut(animationSpec = tween(180))
                            else -> slideOutHorizontally(
                                animationSpec = tween(220, easing = FastOutSlowInEasing),
                                targetOffsetX = { fullWidth -> -fullWidth / 10 },
                            ) + fadeOut(animationSpec = tween(180))
                        }
                    },
                    popEnterTransition = {
                        when {
                            isTv -> fadeIn(animationSpec = tween(150))
                            isExpressive -> slideInHorizontally(
                                animationSpec = ApertureMotion.spatialDefault(),
                                initialOffsetX = { fullWidth -> -fullWidth / 8 },
                            ) + scaleIn(
                                initialScale = 0.97f,
                                animationSpec = ApertureMotion.spatialDefault(),
                            ) + fadeIn(animationSpec = tween(200))
                            else -> slideInHorizontally(
                                animationSpec = tween(220, easing = FastOutSlowInEasing),
                                initialOffsetX = { fullWidth -> -fullWidth / 8 },
                            ) + fadeIn(animationSpec = tween(200))
                        }
                    },
                    popExitTransition = {
                        when {
                            isTv -> fadeOut(animationSpec = tween(150))
                            isExpressive -> slideOutHorizontally(
                                animationSpec = ApertureMotion.spatialDefault(),
                                targetOffsetX = { fullWidth -> fullWidth / 5 },
                            ) + scaleOut(
                                targetScale = 0.96f,
                                animationSpec = ApertureMotion.spatialDefault(),
                            ) + fadeOut(animationSpec = tween(190))
                            else -> slideOutHorizontally(
                                animationSpec = tween(220, easing = FastOutSlowInEasing),
                                targetOffsetX = { fullWidth -> fullWidth / 5 },
                            ) + fadeOut(animationSpec = tween(190))
                        }
                    },
                    modifier = hostModifier.background(ApertureColors.PureBlack),
                ) {
                    composable(ROUTE_MAIN_TABS) {
                        val pagerScrollEnabled = !isTv &&
                            !(pagerState.currentPage == TopDestination.SETTINGS.ordinal && isSettingsSubMenuOpen)

                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = pagerScrollEnabled,
                            beyondViewportPageCount = 1,
                            modifier = Modifier.fillMaxSize(),
                        ) { page ->
                            when (TopDestination.entries[page]) {
                                TopDestination.HOME -> {
                                    HomeScreen(
                                        tabId = MediaApiConfig.TabId.ALL,
                                        sectionTitle = "Home",
                                        onMediaClick = { item -> navigateToDetails(item.id, item.detailPath, item.title) },
                                        onResumeClick = { entry -> navigateToDetails(entry.subjectId, entry.detailPath, entry.title) },
                                        onSearchClick = { navigateToTopDestination(TopDestination.SEARCH) },
                                        onAddonClick = { addonId ->
                                            val encoded = android.net.Uri.encode(addonId)
                                            navController.navigate("addon_browser/$encoded")
                                        },
                                        onOpenSettings = { navigateToTopDestination(TopDestination.SETTINGS) },
                                        onLaunchPlayer = ::launchVideoPayload,
                                        onLaunchEmbedPlayer = { payload ->
                                            playbackSessionHolder.currentEmbedPayload = payload
                                            navController.navigate("embed_player")
                                        },
                                        onLaunchMangaReader = { payload ->
                                            playbackSessionHolder.currentMangaPayload = payload
                                            navController.navigate("manga_reader")
                                        },
                                        onLaunchNovelReader = { payload ->
                                            playbackSessionHolder.currentNovelPayload = payload
                                            navController.navigate("novel_reader")
                                        },
                                    )
                                }

                                TopDestination.SEARCH -> {
                                    SearchScreen(
                                        onMediaClick = { item -> navigateToDetails(item.id, item.detailPath, item.title) },
                                        externalQuery = pendingSearchQuery,
                                        onExternalQueryConsumed = { pendingSearchQuery = null },
                                    )
                                }

                                TopDestination.LIBRARY -> {
                                    LibraryScreen(
                                        onMediaClick = { item -> navigateToDetails(item.id, item.detailPath, item.title) },
                                        onResumeClick = { entry -> navigateToDetails(entry.subjectId, entry.detailPath, entry.title) },
                                        onPlayDownload = ::launchVideoPayload,
                                    )
                                }

                                TopDestination.DOWNLOADS -> {
                                    LibraryScreen(
                                        onMediaClick = { item -> navigateToDetails(item.id, item.detailPath, item.title) },
                                        onResumeClick = { entry -> navigateToDetails(entry.subjectId, entry.detailPath, entry.title) },
                                        onPlayDownload = ::launchVideoPayload,
                                        downloadsOnly = true,
                                    )
                                }

                                TopDestination.SETTINGS -> {
                                    SettingsScreen(
                                        onSubMenuOpenChanged = { open -> isSettingsSubMenuOpen = open },
                                    )
                                }
                            }
                        }
                    }

                    composable(
                        route = "details/{subjectId}?slug={slug}&title={title}",
                        arguments = listOf(
                            navArgument("subjectId") { type = NavType.StringType },
                            navArgument("slug") {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                            navArgument("title") {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                        ),
                    ) {
                        DetailsScreen(
                            onBack = { navController.popBackStack() },
                            onLaunchPlayer = ::launchVideoPayload,
                            onFallbackToSearch = { query ->
                                pendingSearchQuery = query
                                if (navController.currentDestination?.route?.startsWith("details/") == true) {
                                    navController.popBackStack()
                                }
                                navigateToTopDestination(TopDestination.SEARCH)
                            },
                        )
                    }

                    composable("player") {
                        val payload = playbackSessionHolder.currentPayload
                        if (payload != null) {
                            PlayerScreen(
                                payload = payload,
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }

                    composable("embed_player") {
                        val embedPayload = playbackSessionHolder.currentEmbedPayload
                        if (embedPayload != null) {
                            EmbedPlayerScreen(
                                payload = embedPayload,
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }

                    composable("manga_reader") {
                        val mangaPayload = playbackSessionHolder.currentMangaPayload
                        if (mangaPayload != null) {
                            MangaReaderScreen(
                                payload = mangaPayload,
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }

                    composable("novel_reader") {
                        val novelPayload = playbackSessionHolder.currentNovelPayload
                        if (novelPayload != null) {
                            NovelReaderScreen(
                                payload = novelPayload,
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }

                    composable(
                        route = "addon_browser/{addonId}",
                        arguments = listOf(
                            navArgument("addonId") { type = NavType.StringType },
                        ),
                    ) {
                        AddonBrowserScreen(
                            onBack = { navController.popBackStack() },
                            onOpenAddonsSettings = { navigateToTopDestination(TopDestination.SETTINGS) },
                            onLaunchPlayer = ::launchVideoPayload,
                            onLaunchEmbedPlayer = { payload ->
                                playbackSessionHolder.currentEmbedPayload = payload
                                navController.navigate("embed_player")
                            },
                            onLaunchMangaReader = { payload ->
                                playbackSessionHolder.currentMangaPayload = payload
                                navController.navigate("manga_reader")
                            },
                            onLaunchNovelReader = { payload ->
                                playbackSessionHolder.currentNovelPayload = payload
                                navController.navigate("novel_reader")
                            },
                        )
                    }
                }
            }

            if (useSideRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (showBottomBar) {
                        ApertureGlassNavigationRail(
                            selectedIndex = pagerState.currentPage,
                            accountSession = accountSession,
                            onSelect = ::navigateToTopDestination,
                        )
                    }
                    navHostContent(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            } else {
                Scaffold(
                    containerColor = ApertureColors.PureBlack,
                    bottomBar = {
                        if (showBottomBar) {
                            ApertureGlassNavigationBar(
                                pagerState = pagerState,
                                accountSession = accountSession,
                                onSelect = ::navigateToTopDestination,
                            )
                        }
                    },
                ) { _ ->
                    navHostContent(Modifier.fillMaxSize())
                }
            }

            pendingExternalPayload?.let { externalPayload ->
                ExternalQualityPickerDialog(
                    payload = externalPayload,
                    playerTargetName = playerTargetName,
                    onSelectStream = { stream ->
                        pendingExternalPayload = null
                        val launched = launchExternalPlayer(
                            context = context,
                            payload = externalPayload,
                            stream = stream,
                            targetPackage = playerTarget,
                        )
                        if (!launched) {
                            val idx = externalPayload.streams.indexOf(stream).coerceAtLeast(0)
                            launchNativeInAperture(externalPayload.copy(initialStreamIndex = idx))
                        }
                    },
                    onSelectStreamWithOptions = { stream, subtitle, pkgOverride ->
                        pendingExternalPayload = null
                        val launched = launchExternalPlayer(
                            context = context,
                            payload = externalPayload,
                            stream = stream,
                            targetPackage = pkgOverride ?: playerTarget,
                            selectedSubtitle = subtitle,
                        )
                        if (!launched) {
                            val idx = externalPayload.streams.indexOf(stream).coerceAtLeast(0)
                            launchNativeInAperture(externalPayload.copy(initialStreamIndex = idx))
                        }
                    },
                    onFallbackToAperture = {
                        pendingExternalPayload = null
                        launchNativeInAperture(externalPayload)
                    },
                    onDismiss = { pendingExternalPayload = null },
                )
            }
        }
    }
}

private fun isTelevisionDevice(context: Context): Boolean {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    val isUiTv = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    val hasLeanback = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    return isUiTv || hasLeanback
}

@Composable
private fun ApertureGlassNavigationRail(
    selectedIndex: Int,
    accountSession: AccountSessionState,
    onSelect: (TopDestination) -> Unit,
) {
    val useGlassUi = LocalUseGlassUi.current
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val railShape = RoundedCornerShape(30.dp)
    val glassHighlight = if (isExpressive) lerp(Color.White, ApertureColors.AccentWhite, 0.28f) else Color.White

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(96.dp)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 8.dp),
    ) {
        val railBaseBg = if (useGlassUi) {
            if (isExpressive) ApertureColors.DockSurface.copy(alpha = 0.72f) else Color(0xA614151B)
        } else {
            Color(0xE00C0C0E)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(
                    elevation = if (useGlassUi) 14.dp else 0.dp,
                    shape = railShape,
                    ambientColor = Color.Black.copy(alpha = 0.65f),
                    spotColor = Color.Black.copy(alpha = 0.8f),
                )
                .clip(railShape)
                .background(railBaseBg, railShape)
                .then(
                    if (useGlassUi) {
                        Modifier.background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    glassHighlight.copy(alpha = 0.14f),
                                    Color.White.copy(alpha = 0.02f),
                                    glassHighlight.copy(alpha = 0.05f),
                                ),
                            ),
                            shape = railShape,
                        )
                    } else {
                        Modifier
                    },
                )
                .border(
                    width = if (useGlassUi) 1.dp else 0.75.dp,
                    brush = if (useGlassUi) {
                        Brush.verticalGradient(
                            colors = listOf(
                                glassHighlight.copy(alpha = 0.44f),
                                Color.White.copy(alpha = 0.10f),
                                glassHighlight.copy(alpha = 0.22f),
                            ),
                        )
                    } else {
                        Brush.verticalGradient(listOf(ApertureColors.GlassBorder, ApertureColors.GlassBorderSubtle))
                    },
                    shape = railShape,
                )
                .testTag("tv_nav_rail"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ApertureBrandMark(iconSize = 28.dp, showText = false)
                Spacer(modifier = Modifier.height(8.dp))

                TopDestination.entries.forEachIndexed { index, dest ->
                    val selected = selectedIndex == index
                    val itemShape = RoundedCornerShape(20.dp)
                    val itemTint = when {
                        selected -> Color.White
                        else -> ApertureColors.TextSecondary.copy(alpha = 0.82f)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .apertureFocusRing(shape = itemShape, focusedScale = 1.06f)
                            .clip(itemShape)
                            .then(
                                if (selected && useGlassUi) {
                                    Modifier
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    glassHighlight.copy(alpha = 0.24f),
                                                    glassHighlight.copy(alpha = 0.11f),
                                                    glassHighlight.copy(alpha = 0.17f),
                                                ),
                                            ),
                                            itemShape,
                                        )
                                        .border(
                                            width = 1.dp,
                                            brush = Brush.verticalGradient(
                                                colors = listOf(
                                                    glassHighlight.copy(alpha = 0.60f),
                                                    Color.White.copy(alpha = 0.16f),
                                                ),
                                            ),
                                            shape = itemShape,
                                        )
                                } else if (selected) {
                                    Modifier
                                        .background(ApertureColors.CharcoalElevated, itemShape)
                                        .border(0.75.dp, ApertureColors.GlassBorderSubtle, itemShape)
                                } else {
                                    Modifier
                                },
                            )
                            .clickable(onClick = { onSelect(dest) })
                            .testTag("tv_nav_${dest.route}")
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        if (dest == TopDestination.SETTINGS && accountSession.signedIn) {
                            ProfileAvatar(
                                avatarData = accountSession.effectiveAvatar,
                                name = accountSession.effectiveDisplayName,
                                accentColorHex = accountSession.effectiveAccentHex,
                                size = 24.dp,
                                showBorder = selected,
                                contentDescriptionText = "Profile and Settings",
                            )
                        } else {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.label,
                                tint = itemTint,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = if (dest == TopDestination.SETTINGS && accountSession.signedIn) {
                                accountSession.effectiveDisplayName.substringBefore(' ').take(8)
                            } else {
                                dest.label
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = itemTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ApertureGlassNavigationBar(
    pagerState: PagerState,
    accountSession: AccountSessionState,
    onSelect: (TopDestination) -> Unit,
) {
    val useGlassUi = LocalUseGlassUi.current
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val dockTabs = remember { listOf(TopDestination.HOME, TopDestination.LIBRARY, TopDestination.DOWNLOADS, TopDestination.SETTINGS) }
    val currentPage by remember(pagerState) { derivedStateOf { pagerState.currentPage } }
    val currentDest = TopDestination.entries.getOrNull(currentPage) ?: TopDestination.HOME
    val isSearchSelected = currentDest == TopDestination.SEARCH
    val dockSelectedIndex = dockTabs.indexOf(currentDest).let { if (it >= 0) it else 0 }
    val barHeight = 64.dp
    val accentColor = ApertureColors.AccentWhite
    val pureBlackColor = ApertureColors.PureBlack
    val glassBorderColor = ApertureColors.GlassBorder
    val glassBorderSubtleColor = ApertureColors.GlassBorderSubtle
    val glassHighlight = remember(isExpressive, accentColor) {
        if (isExpressive) lerp(Color.White, accentColor, 0.28f) else Color.White
    }

    // Cache all static glass brushes so page swipes allocate zero gradients
    val scrimBrush = remember(useGlassUi, pureBlackColor) {
        Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                pureBlackColor.copy(alpha = if (useGlassUi) 0.56f else 0.72f),
                pureBlackColor.copy(alpha = if (useGlassUi) 0.84f else 0.90f),
            ),
        )
    }
    val dockGlassFill = remember(glassHighlight) {
        Brush.verticalGradient(
            colors = listOf(
                glassHighlight.copy(alpha = 0.14f),
                Color.White.copy(alpha = 0.03f),
                glassHighlight.copy(alpha = 0.06f),
            ),
        )
    }
    val dockGlassBorder = remember(glassHighlight) {
        Brush.verticalGradient(
            colors = listOf(
                glassHighlight.copy(alpha = 0.44f),
                Color.White.copy(alpha = 0.10f),
                glassHighlight.copy(alpha = 0.22f),
            ),
        )
    }
    val searchSelectedFill = remember(glassHighlight) {
        Brush.verticalGradient(
            colors = listOf(
                glassHighlight.copy(alpha = 0.28f),
                glassHighlight.copy(alpha = 0.14f),
                glassHighlight.copy(alpha = 0.20f),
            ),
        )
    }
    val searchSelectedBorder = remember(glassHighlight) {
        Brush.verticalGradient(
            colors = listOf(
                glassHighlight.copy(alpha = 0.66f),
                Color.White.copy(alpha = 0.18f),
                glassHighlight.copy(alpha = 0.34f),
            ),
        )
    }
    val fallbackBorder = remember(glassBorderColor, glassBorderSubtleColor) {
        Brush.verticalGradient(
            colors = listOf(glassBorderColor, glassBorderSubtleColor),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(scrimBrush)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 396.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val dockModifier = if (useGlassUi) {
                Modifier
                    .weight(1f)
                    .height(barHeight)
                    .shadow(
                        elevation = 6.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.55f),
                        spotColor = Color.Black.copy(alpha = 0.72f),
                    )
                    .clip(CircleShape)
                    .background(Color(0x940D0E12), CircleShape)
                    .background(dockGlassFill, shape = CircleShape)
                    .border(width = 1.dp, brush = dockGlassBorder, shape = CircleShape)
            } else {
                Modifier
                    .weight(1f)
                    .height(barHeight)
                    .clip(CircleShape)
                    .background(Color(0xEB0E0E12), CircleShape)
                    .border(0.75.dp, ApertureColors.GlassBorder, CircleShape)
            }

            Box(modifier = dockModifier) {
                SlidingNavigationBarContent(
                    dockTabs = dockTabs,
                    pagerState = pagerState,
                    selectedDockIndex = dockSelectedIndex,
                    isSearchSelected = isSearchSelected,
                    accountSession = accountSession,
                    useGlassUi = useGlassUi,
                    isExpressive = isExpressive,
                    glassHighlight = glassHighlight,
                    onSelect = onSelect,
                )
            }

            // Detached frosted-glass circular Search pill matching the dock's refractive rim
            val searchInteraction = remember { MutableInteractionSource() }
            val searchActiveScale by animateFloatAsState(
                targetValue = if (isSearchSelected) 1.05f else 1f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 380f),
                label = "search_circle_scale",
            )
            val searchShape = CircleShape
            Box(
                modifier = Modifier
                    .size(barHeight)
                    .graphicsLayer {
                        scaleX = searchActiveScale
                        scaleY = searchActiveScale
                    }
                    .then(
                        if (useGlassUi) {
                            Modifier.shadow(
                                elevation = 6.dp,
                                shape = searchShape,
                                ambientColor = Color.Black.copy(alpha = 0.55f),
                                spotColor = Color.Black.copy(alpha = 0.72f),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .aperturePressScale(interactionSource = searchInteraction, pressedScale = 0.90f)
                    .apertureFocusRing(shape = searchShape, focusedScale = 1.04f)
                    .clip(searchShape)
                    .background(
                        color = if (useGlassUi) Color(0x940D0E12) else Color(0xEB0E0E12),
                        shape = searchShape,
                    )
                    .then(
                        if (useGlassUi) {
                            Modifier.background(
                                brush = if (isSearchSelected) searchSelectedFill else dockGlassFill,
                                shape = searchShape,
                            )
                        } else if (isSearchSelected) {
                            Modifier.background(ApertureColors.CharcoalElevated, searchShape)
                        } else {
                            Modifier
                        },
                    )
                    .border(
                        width = if (isSearchSelected && useGlassUi) 1.15.dp else if (useGlassUi) 1.dp else 0.75.dp,
                        brush = when {
                            useGlassUi && isSearchSelected -> searchSelectedBorder
                            useGlassUi -> dockGlassBorder
                            else -> fallbackBorder
                        },
                        shape = searchShape,
                    )
                    .clickable(
                        interactionSource = searchInteraction,
                        indication = null,
                        onClick = { onSelect(TopDestination.SEARCH) },
                    )
                    .testTag("nav_${TopDestination.SEARCH.route}"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = TopDestination.SEARCH.icon,
                    contentDescription = TopDestination.SEARCH.label,
                    tint = if (isSearchSelected) {
                        Color.White
                    } else {
                        ApertureColors.TextSecondary.copy(alpha = 0.86f)
                    },
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

private fun pagerPositionToDockFraction(page: Int, offset: Float, maxDockIndex: Float): Float {
    val p = (page + offset).coerceIn(0f, TopDestination.SETTINGS.ordinal.toFloat())
    return when {
        // HOME (0) -> SEARCH (1) -> LIBRARY (2): glide continuously from 0f to 1f
        p <= 2f -> (p * 0.5f).coerceIn(0f, 1f)
        // LIBRARY (2) -> DOWNLOADS (3) -> SETTINGS (4): glide continuously from 1f to 3f
        else -> (p - 1f).coerceIn(1f, maxDockIndex)
    }
}

@Composable
private fun SlidingNavigationBarContent(
    dockTabs: List<TopDestination>,
    pagerState: PagerState,
    selectedDockIndex: Int,
    isSearchSelected: Boolean,
    accountSession: AccountSessionState,
    useGlassUi: Boolean,
    isExpressive: Boolean,
    glassHighlight: Color,
    onSelect: (TopDestination) -> Unit,
) {
    val tabCount = dockTabs.size
    val maxDockIndex = (tabCount - 1).toFloat()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var isScrubbingBar by remember { mutableStateOf(false) }
    var scrubIndicatorFraction by remember { mutableFloatStateOf(selectedDockIndex.toFloat()) }
    var lastHapticTab by remember { mutableIntStateOf(selectedDockIndex) }
    val dragLift = remember { Animatable(0f) }

    LaunchedEffect(isScrubbingBar) {
        dragLift.animateTo(
            targetValue = if (isScrubbingBar) 1f else 0f,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        )
    }

    val pillVisibleAlpha by animateFloatAsState(
        targetValue = if (isSearchSelected && !isScrubbingBar) 0f else 1f,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "nav_pill_alpha",
    )
    val pillVisibleScale by animateFloatAsState(
        targetValue = if (isSearchSelected && !isScrubbingBar) 0.86f else 1f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
        label = "nav_pill_visible_scale",
    )

    val charcoalElevated = ApertureColors.CharcoalElevated
    val glassBorderSubtle = ApertureColors.GlassBorderSubtle

    // Cache sliding lens brushes so dragging never allocates Gradient objects
    val pillFillBrush = remember(useGlassUi, glassHighlight, charcoalElevated) {
        if (useGlassUi) {
            Brush.verticalGradient(
                colors = listOf(
                    glassHighlight.copy(alpha = 0.27f),
                    glassHighlight.copy(alpha = 0.12f),
                    glassHighlight.copy(alpha = 0.19f),
                ),
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(charcoalElevated, charcoalElevated),
            )
        }
    }
    val pillSheenBrush = remember(useGlassUi, glassHighlight) {
        if (useGlassUi) {
            Brush.radialGradient(
                colors = listOf(glassHighlight.copy(alpha = 0.15f), Color.Transparent),
            )
        } else {
            null
        }
    }
    val pillBorderBrush = remember(useGlassUi, glassHighlight, glassBorderSubtle) {
        if (useGlassUi) {
            Brush.verticalGradient(
                colors = listOf(
                    glassHighlight.copy(alpha = 0.62f),
                    Color.White.copy(alpha = 0.14f),
                    glassHighlight.copy(alpha = 0.28f),
                ),
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(glassBorderSubtle, glassBorderSubtle),
            )
        }
    }

    // Read only inside layout / draw lambdas so page swipes never recompose the bar
    val readActivePosition: () -> Float = {
        if (isScrubbingBar) {
            scrubIndicatorFraction
        } else {
            pagerPositionToDockFraction(
                page = pagerState.currentPage,
                offset = pagerState.currentPageOffsetFraction,
                maxDockIndex = maxDockIndex,
            )
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(4.dp),
    ) {
        val totalWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val tabWidthDp = maxWidth / tabCount
        val tabWidthPx = totalWidthPx / tabCount
        val pillShape = CircleShape
        val pillHeight = 56.dp

        // Refractive frosted-glass sliding lens behind the tabs (layout + draw phase only)
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (readActivePosition() * tabWidthPx).roundToInt(),
                        y = 0,
                    )
                }
                .width(tabWidthDp)
                .height(pillHeight)
                .graphicsLayer {
                    val lift = dragLift.value
                    val offsetMag = if (isScrubbingBar) 0.18f else abs(pagerState.currentPageOffsetFraction).coerceIn(0f, 0.5f) * 2f
                    val stretchX = 1f + (0.06f * offsetMag) + (0.06f * lift)
                    val stretchY = 1f + (0.04f * lift)
                    scaleX = pillVisibleScale * stretchX
                    scaleY = pillVisibleScale * stretchY
                    alpha = pillVisibleAlpha
                }
                .clip(pillShape)
                .background(brush = pillFillBrush, shape = pillShape)
                .then(
                    if (pillSheenBrush != null) {
                        Modifier.background(brush = pillSheenBrush, shape = pillShape)
                    } else {
                        Modifier
                    },
                )
                .border(
                    width = if (useGlassUi) 1.05.dp else 0.5.dp,
                    brush = pillBorderBrush,
                    shape = pillShape,
                ),
        )

        // Interactive row supporting taps and buttery-smooth horizontal finger scrubbing
        Row(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(tabWidthPx, selectedDockIndex) {
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            isScrubbingBar = true
                            val rawPos = ((startOffset.x / tabWidthPx) - 0.5f).coerceIn(0f, maxDockIndex)
                            scrubIndicatorFraction = rawPos
                            lastHapticTab = rawPos.roundToInt().coerceIn(0, tabCount - 1)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val rawPos = ((change.position.x / tabWidthPx) - 0.5f).coerceIn(0f, maxDockIndex)
                            scrubIndicatorFraction = rawPos
                            val nearestTab = rawPos.roundToInt().coerceIn(0, tabCount - 1)
                            if (nearestTab != lastHapticTab) {
                                lastHapticTab = nearestTab
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onDragEnd = {
                            val finalTab = scrubIndicatorFraction.roundToInt().coerceIn(0, tabCount - 1)
                            isScrubbingBar = false
                            // Commit navigation once on release so competing pager animations never stall dragging
                            onSelect(dockTabs[finalTab])
                        },
                        onDragCancel = {
                            isScrubbingBar = false
                        },
                    )
                },
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            dockTabs.forEachIndexed { index, dest ->
                val isHighlighted by remember(index, isSearchSelected, isScrubbingBar, selectedDockIndex) {
                    derivedStateOf {
                        if (isSearchSelected && !isScrubbingBar) {
                            false
                        } else if (isScrubbingBar) {
                            abs(scrubIndicatorFraction - index) < 0.5f
                        } else {
                            selectedDockIndex == index
                        }
                    }
                }
                val interactionSource = remember { MutableInteractionSource() }
                val liftPx = with(density) { 1.dp.toPx() }
                val itemTint = if (isHighlighted) {
                    Color.White
                } else {
                    ApertureColors.TextSecondary.copy(alpha = 0.82f)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(pillHeight)
                        .aperturePressScale(interactionSource = interactionSource, pressedScale = 0.94f)
                        .apertureFocusRing(shape = pillShape, focusedScale = 1.03f)
                        .clip(pillShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onSelect(dest) },
                        )
                        .testTag("nav_${dest.route}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier.graphicsLayer {
                            val proximity = if (isSearchSelected && !isScrubbingBar) {
                                0f
                            } else {
                                (1f - abs(readActivePosition() - index)).coerceIn(0f, 1f)
                            }
                            val s = 1f + (0.08f * proximity)
                            scaleX = s
                            scaleY = s
                            translationY = -liftPx * proximity
                        },
                    ) {
                        if (dest == TopDestination.SETTINGS && accountSession.signedIn) {
                            ProfileAvatar(
                                avatarData = accountSession.effectiveAvatar,
                                name = accountSession.effectiveDisplayName,
                                accentColorHex = accountSession.effectiveAccentHex,
                                size = 23.dp,
                                showBorder = isHighlighted,
                                contentDescriptionText = "Profile and Settings",
                            )
                        } else {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.label,
                                tint = itemTint,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                    Text(
                        text = if (dest == TopDestination.SETTINGS && accountSession.signedIn) {
                            accountSession.effectiveDisplayName.substringBefore(' ').take(10)
                        } else {
                            dest.label
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isHighlighted) FontWeight.SemiBold else FontWeight.Medium,
                        color = itemTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
