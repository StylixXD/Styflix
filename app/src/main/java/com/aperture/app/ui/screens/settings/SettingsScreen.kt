package com.aperture.app.ui.screens.settings

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aperture.app.BuildConfig
import com.aperture.app.data.logging.DiagnosticsLogFilter
import com.aperture.app.data.update.UpdateCheckState
import com.aperture.app.domain.model.ApertureUiStyle
import com.aperture.app.domain.model.ExpressiveColorTheme
import com.aperture.app.ui.components.GlassPanel
import com.aperture.app.ui.components.LocalExpressiveColorTheme
import com.aperture.app.ui.components.LocalIsTv
import com.aperture.app.ui.components.LocalUiStyle
import com.aperture.app.ui.components.LocalUseGlassUi
import com.aperture.app.ui.components.ProfileAvatar
import com.aperture.app.ui.components.apertureFocusRing
import com.aperture.app.ui.components.aperturePressScale
import com.aperture.app.ui.theme.ApertureColors
import com.aperture.app.ui.theme.ApertureMotion
import java.io.File

private enum class SettingsSubMenu(
    val title: String,
    val subtitle: String,
) {
    HUB("Settings", "Everything organized cleanly in one place"),
    ACCOUNT("Account & Profiles", "Cloud sync, Google Sign-In, and watch profiles"),
    APPEARANCE("Appearance & UI", "Switch between M3 Expressive, Glass, and Classic"),
    PLAYBACK("Playback & Subtitles", "Quality, audio, speed, aspect ratio, and captions"),
    GESTURES("Gestures & Controls", "Touch swipes, hold for 2x, seek step, and timer"),
    ADDONS("Addons", "Movies & TV, Anime, Repositories & more"),
    SAFETY("Content & Safety", "NSFW / 18+ content filtering"),
    STORAGE("Storage & Diagnostics", "Cache, watch history, hidden categories, and logs"),
    ABOUT("About & Developer", "App version, links, and creator channels"),
}

@Composable
fun SettingsScreen(
    onSubMenuOpenChanged: (Boolean) -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val installedAddons by viewModel.installedAddons.collectAsStateWithLifecycle()
    val addonRepositories by viewModel.addonRepositories.collectAsStateWithLifecycle()
    val addonTestResults by viewModel.addonTestResults.collectAsStateWithLifecycle()
    val testingAddonIds by viewModel.testingAddonIds.collectAsStateWithLifecycle()
    val tvTransferState by viewModel.tvTransferState.collectAsStateWithLifecycle()
    val hiddenCategories by viewModel.hiddenCategories.collectAsStateWithLifecycle()
    val accountSession by viewModel.accountSession.collectAsStateWithLifecycle()
    val traktSession by viewModel.traktSession.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val cacheSize by viewModel.cacheSizeLabel.collectAsStateWithLifecycle()
    val logSize by viewModel.logSizeLabel.collectAsStateWithLifecycle()
    val logContent by viewModel.logContent.collectAsStateWithLifecycle()
    val logFilter by viewModel.logFilter.collectAsStateWithLifecycle()
    val logSummary by viewModel.logSummary.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val useGlassUi = LocalUseGlassUi.current
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val isTv = LocalIsTv.current

    var activeMenu by rememberSaveable { mutableStateOf(SettingsSubMenu.HUB) }
    var showLogsDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showClearSearchesDialog by remember { mutableStateOf(false) }
    var showHiddenCategoriesDialog by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportUserDataToUri(uri) { result ->
                statusBanner = result.fold(
                    onSuccess = { summary ->
                        "Saved JSON (${summary.watchlistCount} watchlist, ${summary.favoritesCount} favorites, ${summary.watchHistoryCount} history)"
                    },
                    onFailure = { err -> err.message ?: "Failed to export data" },
                )
            }
        }
    }

    val density = LocalDensity.current
    val swipeBackThresholdPx = remember(density) { with(density) { 80.dp.toPx() } }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    val animatedDragOffset by animateFloatAsState(
        targetValue = dragOffsetPx,
        animationSpec = tween(120),
        label = "submenu_swipe_back",
    )

    val rootBackgroundModifier = if (useGlassUi) {
        Modifier.background(
            Brush.verticalGradient(
                colors = listOf(
                    ApertureColors.HeroTopScrim,
                    ApertureColors.HeroBottomScrim,
                    ApertureColors.PureBlack,
                ),
            ),
        )
    } else {
        Modifier.background(ApertureColors.PureBlack)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .then(rootBackgroundModifier)
            .statusBarsPadding(),
    ) {
        val isTablet = maxWidth >= 600.dp
        val horizontalPadding = if (isTablet) 20.dp else 16.dp
        val currentUiStyle = ApertureUiStyle.fromKey(prefs.uiStyle)

        LaunchedEffect(activeMenu) {
            onSubMenuOpenChanged(activeMenu != SettingsSubMenu.HUB)
        }

        BackHandler(enabled = activeMenu != SettingsSubMenu.HUB) {
            activeMenu = SettingsSubMenu.HUB
        }

        data class HubBoxSpec(
            val menu: SettingsSubMenu,
            val title: String,
            val summary: String,
            val icon: ImageVector,
            val badge: String?,
            val accentSlot: Int,
            val testTag: String,
            val leadingSlot: (@Composable () -> Unit)? = null,
        )

        val activeColorTheme = ExpressiveColorTheme.fromKey(prefs.expressiveColorTheme)
        val surfaceSummary = when {
            currentUiStyle == ApertureUiStyle.EXPRESSIVE -> "${activeColorTheme.label} palette"
            prefs.amoledBlackMode -> "AMOLED Black"
            else -> "Dark Surface"
        }
        val activeGestureCount = listOf(
            prefs.volumeGestureEnabled,
            prefs.brightnessGestureEnabled,
            prefs.holdTo2xEnabled,
        ).count { it }
        val enabledAddonsCount = installedAddons.count { it.isEnabled }
        val addonsEcoCount = installedAddons.map { it.manifest.resolvedEcosystem }.distinct().size

        val hubBoxes = buildList {
            add(
                HubBoxSpec(
                    menu = SettingsSubMenu.ACCOUNT,
                    title = "Account & Profiles",
                    summary = if (accountSession.signedIn) {
                        "${accountSession.effectiveDisplayName} • ${accountSession.profiles.size} profile(s)"
                    } else {
                        "Guest • Sign in with Google for cloud sync & profiles"
                    },
                    icon = Icons.Rounded.AccountCircle,
                    badge = if (accountSession.signedIn) "Synced" else "Guest",
                    accentSlot = 0,
                    testTag = "settings_box_account",
                    leadingSlot = if (accountSession.signedIn) {
                        {
                            ProfileAvatar(
                                avatarData = accountSession.effectiveAvatar,
                                name = accountSession.effectiveDisplayName,
                                accentColorHex = accountSession.effectiveAccentHex,
                                size = 44.dp,
                                showBorder = true,
                                contentDescriptionText = "Active profile avatar",
                            )
                        }
                    } else {
                        null
                    },
                ),
            )
            add(
                HubBoxSpec(
                    menu = SettingsSubMenu.APPEARANCE,
                    title = "Appearance & UI",
                    summary = "${currentUiStyle.label} interface • $surfaceSummary",
                    icon = if (currentUiStyle == ApertureUiStyle.CLASSIC) Icons.Rounded.Layers else Icons.Rounded.AutoAwesome,
                    badge = if (currentUiStyle == ApertureUiStyle.EXPRESSIVE) activeColorTheme.label else currentUiStyle.label,
                    accentSlot = 1,
                    testTag = "settings_box_appearance",
                ),
            )
            add(
                HubBoxSpec(
                    menu = SettingsSubMenu.PLAYBACK,
                    title = "Playback & Subtitles",
                    summary = "${prefs.playerTargetName} • ${prefs.preferredQuality} • ${prefs.defaultPlaybackSpeed}x",
                    icon = Icons.Rounded.PlayCircleOutline,
                    badge = prefs.preferredQuality,
                    accentSlot = 2,
                    testTag = "settings_box_playback",
                ),
            )
            add(
                HubBoxSpec(
                    menu = SettingsSubMenu.GESTURES,
                    title = "Gestures & Controls",
                    summary = "$activeGestureCount touch gestures active • ${prefs.seekStepSeconds}s skip step",
                    icon = Icons.Rounded.TouchApp,
                    badge = "${prefs.seekStepSeconds}s",
                    accentSlot = 0,
                    testTag = "settings_box_gestures",
                ),
            )
            // Built-in addons are preinstalled and managed internally; hidden from Settings UI.
            if (!BuildConfig.SAFE_ONLY) {
                add(
                    HubBoxSpec(
                        menu = SettingsSubMenu.SAFETY,
                        title = "Content & Safety",
                        summary = if (prefs.allowNsfwContent) {
                            "18+ / NSFW posters and playback enabled"
                        } else {
                            "Strict safety active — NSFW blocked everywhere"
                        },
                        icon = Icons.Rounded.Shield,
                        badge = if (prefs.allowNsfwContent) "18+" else "Safe",
                        accentSlot = 2,
                        testTag = "settings_box_safety",
                    ),
                )
            }
            add(
                HubBoxSpec(
                    menu = SettingsSubMenu.STORAGE,
                    title = "Storage & Diagnostics",
                    summary = "$cacheSize cache • ${hiddenCategories.size} hidden • Logs $logSize",
                    icon = Icons.Rounded.Storage,
                    badge = cacheSize,
                    accentSlot = 0,
                    testTag = "settings_box_storage",
                ),
            )
            add(
                HubBoxSpec(
                    menu = SettingsSubMenu.ABOUT,
                    title = "About & Developer",
                    summary = if (updateState is UpdateCheckState.UpdateAvailable) {
                        "Update v${(updateState as UpdateCheckState.UpdateAvailable).info.latestVersion} available on GitHub"
                    } else {
                        "Styflix v${BuildConfig.VERSION_NAME} • Updates & Developer"
                    },
                    icon = Icons.Rounded.Info,
                    badge = if (updateState is UpdateCheckState.UpdateAvailable) "Update" else "v${BuildConfig.VERSION_NAME}",
                    accentSlot = 1,
                    testTag = "settings_box_about",
                ),
            )
        }

        val renderSubMenuBody: @Composable (SettingsSubMenu, Boolean) -> Unit = { targetMenu, showBackButtonInBody ->
            when (targetMenu) {
                SettingsSubMenu.ACCOUNT -> {
                    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        AccountSection(
                            session = accountSession,
                            onSignInClick = { viewModel.signInWithGoogle(context) },
                            onSignOutClick = { viewModel.signOut(context) },
                            onDeleteAccount = { onResult ->
                                viewModel.deleteAccount(context) { result ->
                                    if (result.isSuccess) {
                                        statusBanner = "Google account and cloud data deleted"
                                    }
                                    onResult(result)
                                }
                            },
                            onSyncNow = viewModel::syncNow,
                            onSelectProfile = viewModel::selectProfile,
                            onCreateProfile = viewModel::createProfile,
                            onUpdateProfile = viewModel::updateProfile,
                            onDeleteProfile = viewModel::deleteProfile,
                        )
                        SettingsSection(title = "Trackers (Beta)") {
                            val traktSubtitle = when {
                                traktSession.errorMessage != null -> traktSession.errorMessage!!
                                traktSession.isSigningIn -> "Waiting for browser authorization…"
                                traktSession.isConnected && traktSession.username.isNotBlank() ->
                                    "Connected as @${traktSession.username}"
                                traktSession.isConnected -> "Connected to Trakt"
                                !traktSession.isConfigured ->
                                    "Not configured in this build (TRAKT_CLIENT_ID missing)"
                                else -> "Sign in with Trakt.tv via PKCE (no secret embedded)"
                            }
                            val traktValue = when {
                                traktSession.isSigningIn -> "Signing in…"
                                traktSession.isConnected -> "Disconnect"
                                traktSession.isConfigured -> "Connect"
                                else -> "Unavailable"
                            }
                            SettingsValueRow(
                                icon = Icons.Rounded.AccountCircle,
                                title = "Trakt.tv",
                                subtitle = traktSubtitle,
                                value = traktValue,
                                valueColor = if (traktSession.isConnected) {
                                    ApertureColors.ErrorRed
                                } else {
                                    ApertureColors.AccentWhite
                                },
                                onClick = {
                                    when {
                                        traktSession.isConnected -> {
                                            viewModel.disconnectTrakt()
                                            statusBanner = "Disconnected Trakt"
                                        }
                                        traktSession.isConfigured && !traktSession.isSigningIn -> {
                                            viewModel.connectTrakt(context)
                                        }
                                        !traktSession.isConfigured -> {
                                            statusBanner = "Trakt Client ID is not configured in this build"
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("settings_trakt_connect"),
                            )
                        }
                    }
                }

                SettingsSubMenu.APPEARANCE -> {
                    AppearanceSubMenu(
                        prefs = prefs,
                        onSelectUiStyle = { style ->
                            viewModel.setUiStyle(style.key)
                            statusBanner = "${style.label} UI enabled"
                        },
                        onSelectExpressiveColor = { colorTheme ->
                            viewModel.setExpressiveColorTheme(colorTheme.key)
                            if (ApertureUiStyle.fromKey(prefs.uiStyle) != ApertureUiStyle.EXPRESSIVE) {
                                viewModel.setUiStyle(ApertureUiStyle.EXPRESSIVE.key)
                            }
                            statusBanner = "M3 Expressive • ${colorTheme.label} colors applied"
                        },
                        onSetAmoledBlack = viewModel::setAmoledBlack,
                        onSetSubtleBlur = viewModel::setSubtleBlur,
                    )
                }

                SettingsSubMenu.PLAYBACK -> {
                    PlaybackSubMenu(
                        prefs = prefs,
                        viewModel = viewModel,
                    )
                }

                SettingsSubMenu.GESTURES -> {
                    GesturesSubMenu(
                        prefs = prefs,
                        viewModel = viewModel,
                    )
                }

                SettingsSubMenu.ADDONS -> {
                    AddonsSection(
                        addons = installedAddons,
                        repositories = addonRepositories,
                        testResults = addonTestResults,
                        testingAddonIds = testingAddonIds,
                        showRepoCreatorBadge = prefs.showRepoCreatorBadge,
                        statusMessage = statusBanner,
                        showBackButton = showBackButtonInBody,
                        onNavigateBack = { activeMenu = SettingsSubMenu.HUB },
                        onSetShowRepoCreatorBadge = viewModel::setShowRepoCreatorBadge,
                        onInstallUrl = { url, eco, cb -> viewModel.installAddonFromUrl(url, eco, cb) },
                        onInstallJson = { json, eco, cb -> viewModel.installAddonFromJson(json, eco, cb) },
                        onInstallUri = { uri, eco, cb -> viewModel.installAddonFromUri(uri, eco, cb) },
                        onFetchRepoUrl = { url, eco, cb -> viewModel.fetchRepositoryFromUrl(url, eco, cb) },
                        onFetchRepoJson = { json, eco, cb -> viewModel.fetchRepositoryFromJson(json, eco, cb) },
                        onFetchRepoUri = { uri, eco, cb -> viewModel.fetchRepositoryFromUri(uri, eco, cb) },
                        onRefreshRepo = viewModel::refreshRepository,
                        onRemoveRepo = viewModel::removeRepository,
                        onInstallSelectedProviders = viewModel::installSelectedProvidersFromRepository,
                        onRefresh = viewModel::refreshAddon,
                        onCheckUpdates = viewModel::checkForAddonUpdates,
                        onUpdateAll = viewModel::updateAllPendingAddons,
                        onToggle = viewModel::setAddonEnabled,
                        onToggleProvider = viewModel::setAddonProviderEnabled,
                        onToggleAllProviders = viewModel::setAllAddonProvidersEnabled,
                        onSetPreferredLanguage = viewModel::setAddonPreferredLanguage,
                        onReorderAddons = viewModel::reorderAddons,
                        onMoveAddon = viewModel::moveAddon,
                        onRemove = viewModel::removeAddon,
                        onTestAddon = viewModel::testAddon,
                        onTestAllAddons = viewModel::testAllAddons,
                        onStatusMessage = { msg -> statusBanner = msg },
                        tvTransferState = tvTransferState,
                        onStartQrTransfer = viewModel::startQrTransferServer,
                        onStopQrTransfer = viewModel::stopQrTransferServer,
                    )
                }

                SettingsSubMenu.SAFETY -> {
                    SafetySubMenu(
                        prefs = prefs,
                        onToggleNsfw = { enabled ->
                            viewModel.setAllowNsfwContent(enabled)
                            statusBanner = if (enabled) {
                                "NSFW / 18+ content enabled"
                            } else {
                                "Strict safety active — NSFW posters & playback blocked"
                            }
                        },
                    )
                }

                SettingsSubMenu.STORAGE -> {
                    StorageSubMenu(
                        cacheSize = cacheSize,
                        logSize = logSize,
                        hiddenCount = hiddenCategories.size,
                        onRefreshCache = viewModel::refreshCacheSize,
                        onClearCache = {
                            viewModel.clearAllCaches()
                            statusBanner = "Cache cleared"
                        },
                        onOpenClearHistory = { showClearHistoryDialog = true },
                        onOpenClearSearches = { showClearSearchesDialog = true },
                        onOpenHiddenCategories = { showHiddenCategoriesDialog = true },
                        onSaveDataJson = {
                            runCatching {
                                exportJsonLauncher.launch(viewModel.suggestedExportFileName())
                            }.onFailure {
                                statusBanner = "File picker unavailable on this device — use Share Data JSON"
                            }
                        },
                        onShareDataJson = {
                            viewModel.exportUserDataForSharing { result ->
                                result.onSuccess { (file, summary) ->
                                    val launched = shareCacheFile(
                                        context = context,
                                        file = file,
                                        mimeType = "application/json",
                                        subject = "Styflix Data Export v${BuildConfig.VERSION_NAME}",
                                        chooserTitle = "Share Aperture Data JSON",
                                    )
                                    statusBanner = if (launched) {
                                        "Exported ${summary.watchHistoryCount} history, ${summary.watchlistCount} watchlist items"
                                    } else {
                                        "Unable to open share sheet"
                                    }
                                }.onFailure { err ->
                                    statusBanner = err.message ?: "Failed to export data"
                                }
                            }
                        },
                        onOpenLogs = {
                            viewModel.refreshLogs()
                            showLogsDialog = true
                        },
                    )
                }

                SettingsSubMenu.ABOUT -> {
                    AboutDeveloperSubMenu(
                        autoCheckUpdates = prefs.autoCheckUpdates,
                        updateState = updateState,
                        onCheckUpdates = {
                            viewModel.checkForUpdates(isTv = isTv) { res ->
                                statusBanner = when (res) {
                                    is UpdateCheckState.UpdateAvailable ->
                                        "Update v${res.info.latestVersion} available"
                                    is UpdateCheckState.UpToDate ->
                                        "You are on the latest version (v${res.currentVersion})"
                                    is UpdateCheckState.Error -> res.message
                                    else -> null
                                }
                            }
                        },
                        onToggleAutoCheckUpdates = viewModel::setAutoCheckUpdates,
                    )
                }

                SettingsSubMenu.HUB -> Unit
            }
        }

        // Phone & Tablet: full-screen mobile-style Hub stretched edge-to-edge -> full-screen submenus
        AnimatedContent(
            targetState = activeMenu,
            transitionSpec = {
                when {
                    isTv -> fadeIn(tween(150)) togetherWith fadeOut(tween(150))
                    isExpressive && targetState != SettingsSubMenu.HUB ->
                        (slideInHorizontally(ApertureMotion.spatialDefault()) { it / 5 } +
                            scaleIn(initialScale = 0.96f, animationSpec = ApertureMotion.spatialDefault()) +
                            fadeIn(tween(210))) togetherWith
                            (slideOutHorizontally(ApertureMotion.spatialDefault()) { -it / 8 } +
                                scaleOut(targetScale = 0.97f, animationSpec = ApertureMotion.spatialDefault()) +
                                fadeOut(tween(170)))
                    isExpressive ->
                        (slideInHorizontally(ApertureMotion.spatialDefault()) { -it / 8 } +
                            scaleIn(initialScale = 0.97f, animationSpec = ApertureMotion.spatialDefault()) +
                            fadeIn(tween(210))) togetherWith
                            (slideOutHorizontally(ApertureMotion.spatialDefault()) { it / 5 } +
                                scaleOut(targetScale = 0.96f, animationSpec = ApertureMotion.spatialDefault()) +
                                fadeOut(tween(170)))
                    targetState != SettingsSubMenu.HUB ->
                        (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 5 } + fadeIn(tween(210))) togetherWith
                            (slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { -it / 8 } + fadeOut(tween(170)))
                    else ->
                        (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 8 } + fadeIn(tween(210))) togetherWith
                            (slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { it / 5 } + fadeOut(tween(170)))
                }
            },
            label = "settings_submenu_transition",
            modifier = Modifier.fillMaxSize(),
        ) { menu ->
            if (menu == SettingsSubMenu.HUB) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = horizontalPadding,
                        top = 14.dp,
                        end = horizontalPadding,
                        bottom = 118.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "settings_header") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(bottom = 6.dp),
                        ) {
                            Text(
                                text = "Settings",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = ApertureColors.TextPrimary,
                            )
                            Text(
                                text = statusBanner ?: "Open any category box below to customize Styflix",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (statusBanner != null) ApertureColors.AccentWhite else ApertureColors.TextTertiary,
                            )
                        }
                    }

                    if (isTablet) {
                        val boxRows = hubBoxes.chunked(2)
                        boxRows.forEachIndexed { rowIdx, pair ->
                                item(key = "hub_row_$rowIdx") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        pair.forEach { box ->
                                            SettingsHubBoxCard(
                                                title = box.title,
                                                summary = box.summary,
                                                icon = box.icon,
                                                badge = box.badge,
                                                accentSlot = box.accentSlot,
                                                onClick = { activeMenu = box.menu },
                                                leadingSlot = box.leadingSlot,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag(box.testTag),
                                            )
                                        }
                                        if (pair.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        } else {
                            hubBoxes.forEach { box ->
                                item(key = box.testTag) {
                                    SettingsHubBoxCard(
                                        title = box.title,
                                        summary = box.summary,
                                        icon = box.icon,
                                        badge = box.badge,
                                        accentSlot = box.accentSlot,
                                        onClick = { activeMenu = box.menu },
                                        leadingSlot = box.leadingSlot,
                                        modifier = Modifier.testTag(box.testTag),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val swipeBackModifier = if (!isTv) {
                        Modifier.pointerInput(menu) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (dragOffsetPx >= swipeBackThresholdPx) {
                                        activeMenu = SettingsSubMenu.HUB
                                    }
                                    dragOffsetPx = 0f
                                },
                                onDragCancel = { dragOffsetPx = 0f },
                                onHorizontalDrag = { _, dragAmount ->
                                    val next = dragOffsetPx + dragAmount
                                    if (next >= 0f) {
                                        dragOffsetPx = next.coerceAtMost(swipeBackThresholdPx * 1.4f)
                                    }
                                },
                            )
                        }
                    } else {
                        Modifier
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(swipeBackModifier)
                            .graphicsLayer { translationX = animatedDragOffset },
                        contentPadding = PaddingValues(
                            start = horizontalPadding,
                            top = 12.dp,
                            end = horizontalPadding,
                            bottom = 118.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (menu != SettingsSubMenu.ADDONS) {
                            item(key = "submenu_header") {
                                SettingsSubMenuHeader(
                                    title = menu.title,
                                    subtitle = statusBanner ?: menu.subtitle,
                                    onBack = { activeMenu = SettingsSubMenu.HUB },
                                )
                            }
                        }

                        item(key = "submenu_body") {
                            renderSubMenuBody(menu, true)
                        }
                    }
                }
            }
        }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            containerColor = if (useGlassUi) Color(0xD9101116) else ApertureColors.CharcoalElevated,
            title = { Text("Clear watch history?", color = ApertureColors.TextPrimary) },
            text = {
                Text(
                    "This removes all saved timestamps and Continue Watching items from this device.",
                    color = ApertureColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showClearHistoryDialog = false
                    viewModel.clearWatchHistory()
                    statusBanner = "Watch history cleared"
                }) {
                    Text("Clear", color = ApertureColors.ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel", color = ApertureColors.TextSecondary)
                }
            },
        )
    }

    if (showClearSearchesDialog) {
        AlertDialog(
            onDismissRequest = { showClearSearchesDialog = false },
            containerColor = if (useGlassUi) Color(0xD9101116) else ApertureColors.CharcoalElevated,
            title = { Text("Clear recent searches?", color = ApertureColors.TextPrimary) },
            text = {
                Text(
                    "This removes all saved search suggestions from the Search tab.",
                    color = ApertureColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showClearSearchesDialog = false
                    viewModel.clearSearchHistory()
                    statusBanner = "Recent searches cleared"
                }) {
                    Text("Clear", color = ApertureColors.ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearSearchesDialog = false }) {
                    Text("Cancel", color = ApertureColors.TextSecondary)
                }
            },
        )
    }

    if (showHiddenCategoriesDialog) {
        AlertDialog(
            onDismissRequest = { showHiddenCategoriesDialog = false },
            containerColor = if (useGlassUi) Color(0xD9101116) else ApertureColors.CharcoalElevated,
            title = { Text("Hidden Categories", color = ApertureColors.TextPrimary) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (hiddenCategories.isEmpty()) {
                        Text(
                            text = "No categories are hidden right now. Tap the × button on any Home category row to hide it.",
                            style = MaterialTheme.typography.bodySmall,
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
                                        onClick = {
                                            viewModel.restoreHiddenCategory(cat)
                                            statusBanner = "Restored \"$cat\""
                                        },
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("settings_restore_hidden_${cat.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"),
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
                            statusBanner = "All hidden categories restored"
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_restore_all_hidden_button"),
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

    if (showLogsDialog) {
        AlertDialog(
            onDismissRequest = { showLogsDialog = false },
            containerColor = ApertureColors.CharcoalElevated,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("App & Crash Logs ($logSize)", color = ApertureColors.TextPrimary)
                    Text(
                        text = "Crashes ${logSummary.crashes} • Errors ${logSummary.errors} • Warn ${logSummary.warnings} • JS ${logSummary.jsEvents}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (logSummary.crashes > 0 || logSummary.errors > 0) ApertureColors.ErrorRed else ApertureColors.TextSecondary,
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(DiagnosticsLogFilter.entries) { f ->
                            val selected = logFilter == f
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.setLogFilter(f) },
                                label = { Text(f.label, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Share File exports full history.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ApertureColors.TextTertiary,
                        )
                        TextButton(
                            onClick = { viewModel.refreshLogs() },
                            modifier = Modifier.defaultMinSize(minHeight = 36.dp),
                        ) {
                            Text("Refresh", color = ApertureColors.AccentWhite, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .background(ApertureColors.PureBlack, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        Text(
                            text = logContent,
                            color = ApertureColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                        )
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(logContent))
                            statusBanner = "Recent logs copied to clipboard"
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_copy_logs_button"),
                    ) {
                        Text("Copy", color = ApertureColors.TextSecondary)
                    }
                    TextButton(
                        onClick = {
                            viewModel.exportLogsForSharing { result ->
                                result.onSuccess { file ->
                                    val launched = shareLogFile(context, file)
                                    statusBanner = if (launched) {
                                        "Sharing full logs file (${file.name})"
                                    } else {
                                        "No app available to share log file"
                                    }
                                }.onFailure { err ->
                                    statusBanner = err.message ?: "Could not export log file"
                                }
                            }
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_share_logs_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = ApertureColors.AccentWhite,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.size(6.dp))
                        Text("Share File", color = ApertureColors.AccentWhite)
                    }
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = { viewModel.clearLogs() },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Clear", color = ApertureColors.ErrorRed)
                    }
                    TextButton(
                        onClick = { showLogsDialog = false },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Close", color = ApertureColors.TextSecondary)
                    }
                }
            },
        )
    }
}

@Composable
private fun SettingsHubBoxCard(
    title: String,
    summary: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    accentSlot: Int = 0,
    selected: Boolean = false,
    leadingSlot: (@Composable () -> Unit)? = null,
) {
    val useGlass = LocalUseGlassUi.current
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val shape = RoundedCornerShape(
        when {
            isExpressive -> 24.dp
            useGlass -> 22.dp
            else -> 18.dp
        },
    )
    val interactionSource = remember { MutableInteractionSource() }
    val (containerTone, contentTone) = when {
        !isExpressive -> ApertureColors.CharcoalElevated to ApertureColors.AccentWhite
        accentSlot % 3 == 0 -> ApertureColors.AccentContainer to ApertureColors.OnAccentContainer
        accentSlot % 3 == 1 -> ApertureColors.SecondaryContainer to ApertureColors.OnSecondaryContainer
        else -> ApertureColors.TertiaryContainer to ApertureColors.OnTertiaryContainer
    }
    val cardBackground = when {
        selected && isExpressive -> ApertureColors.AccentContainer.copy(alpha = 0.72f)
        selected -> ApertureColors.CharcoalElevated
        else -> Color.Unspecified
    }
    val cardBorder = when {
        selected && isExpressive -> ApertureColors.AccentWhite.copy(alpha = 0.65f)
        selected -> ApertureColors.GlassBorder
        else -> Color.Unspecified
    }

    GlassPanel(
        shape = shape,
        backgroundColor = cardBackground,
        borderColor = cardBorder,
        modifier = modifier
            .fillMaxWidth()
            .aperturePressScale(interactionSource = interactionSource)
            .apertureFocusRing(shape = shape)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 72.dp)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (leadingSlot != null) {
                leadingSlot()
            } else {
                val iconShape = RoundedCornerShape(if (isExpressive) 16.dp else 14.dp)
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(iconShape)
                        .background(
                            when {
                                isExpressive -> containerTone
                                useGlass -> Color.White.copy(alpha = 0.09f)
                                else -> ApertureColors.CharcoalElevated
                            },
                        )
                        .border(0.65.dp, ApertureColors.GlassBorderSubtle, iconShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentTone,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ApertureColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) ApertureColors.TextSecondary else ApertureColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (!badge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            when {
                                isExpressive -> containerTone
                                useGlass -> Color.White.copy(alpha = 0.10f)
                                else -> ApertureColors.CharcoalElevated
                            },
                        )
                        .border(0.5.dp, ApertureColors.GlassBorderSubtle, RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = contentTone,
                        maxLines = 1,
                    )
                }
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Open $title",
                tint = if (selected) ApertureColors.AccentWhite else ApertureColors.TextSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun shareLogFile(context: Context, file: File): Boolean = shareCacheFile(
    context = context,
    file = file,
    mimeType = "text/plain",
    subject = "Styflix Diagnostic Logs v${BuildConfig.VERSION_NAME}",
    chooserTitle = "Share Logs File",
)

private fun shareCacheFile(
    context: Context,
    file: File,
    mimeType: String,
    subject: String,
    chooserTitle: String,
): Boolean = runCatching {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file,
    )
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, subject)
        clipData = ClipData.newRawUri(subject, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(chooser)
    true
}.getOrDefault(false)
