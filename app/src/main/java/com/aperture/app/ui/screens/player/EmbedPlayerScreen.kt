package com.aperture.app.ui.screens.player

import android.annotation.SuppressLint
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.util.Rational
import android.view.KeyEvent as AndroidKeyEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import com.aperture.app.domain.model.ApertureUiStyle
import com.aperture.app.ui.components.ApertureLoadingIndicator
import com.aperture.app.ui.components.ApertureWavyProgressBar
import com.aperture.app.ui.components.LocalIsTv
import com.aperture.app.ui.components.LocalUiStyle
import com.aperture.app.ui.components.apertureFocusRing
import com.aperture.app.ui.theme.ApertureMotion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aperture.app.data.addon.AddonValidator
import com.aperture.app.data.network.TrackerBlocker
import com.aperture.app.ui.theme.ApertureColors
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.io.ByteArrayInputStream
import kotlin.math.abs
import kotlin.math.roundToInt

data class EmbedPlaybackPayload(
    val addonId: String,
    val addonName: String,
    val animeId: String,
    val title: String,
    val episode: Int = 1,
    val totalEpisodes: Int = 1,
    val embedSdkUrl: String = "",
    val embedPageTemplate: String = "",
    val allowedEmbedHosts: List<String> = emptyList(),
    val preferredLanguage: String = "sub",
    val preferredQuality: String = "auto",
    val availableLanguages: List<String> = listOf("sub", "dub"),
    val availableQualities: List<String> = DEFAULT_EMBED_QUALITIES,
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val sourceItemId: String = "",
)

val DEFAULT_EMBED_QUALITIES: List<String> = listOf("auto", "1080p", "720p", "480p", "360p")

fun formatQualityLabel(raw: String): String =
    if (raw.equals("auto", ignoreCase = true)) "Auto" else raw.lowercase()

fun formatLanguageLabel(raw: String): String = when (raw.lowercase()) {
    "dub" -> "Dub"
    "raw" -> "Raw"
    else -> "Sub"
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EmbedPlayerScreen(
    payload: EmbedPlaybackPayload,
    onBack: () -> Unit,
    viewModel: EmbedPlayerViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val viewConfig = LocalViewConfiguration.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val maxVolume = remember(audioManager) {
        (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
    }
    val pipSupported = remember(context) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    var currentEpisode by remember(payload.animeId, payload.episode) {
        mutableIntStateOf(payload.episode.coerceAtLeast(1))
    }
    val languages = remember(payload.availableLanguages) {
        payload.availableLanguages.ifEmpty { listOf("sub", "dub") }.distinct()
    }
    val qualities = remember(payload.availableQualities) {
        payload.availableQualities.ifEmpty { DEFAULT_EMBED_QUALITIES }.distinct()
    }
    var selectedLanguage by remember(payload.preferredLanguage, languages) {
        val candidate = payload.preferredLanguage.lowercase()
        mutableStateOf(if (candidate in languages) candidate else languages.first())
    }
    var selectedQuality by remember(payload.preferredQuality, qualities) {
        val candidate = payload.preferredQuality.lowercase()
        mutableStateOf(if (candidate in qualities) candidate else qualities.first())
    }

    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var aspectMode by remember { mutableStateOf(PlayerAspectMode.FIT) }
    var sleepTimer by remember { mutableStateOf(SleepTimerOption.OFF) }
    var sleepRemainingSeconds by remember { mutableIntStateOf(0) }
    var isLandscape by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showUnlockControls by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionNonce by remember { mutableIntStateOf(0) }
    var passThroughTouches by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showRemainingTime by remember { mutableStateOf(false) }

    // Playback state synced from WebView JS bridge
    var isPlaying by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isUserSeeking by remember { mutableStateOf(false) }
    var seekSliderMs by remember { mutableLongStateOf(0L) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    // Gestures & HUD
    var containerWidthPx by remember { mutableFloatStateOf(1f) }
    var containerHeightPx by remember { mutableFloatStateOf(1f) }
    var brightnessLevel by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it in 0f..1f } ?: 0.55f,
        )
    }
    var gestureHudLabel by remember { mutableStateOf<String?>(null) }
    var gestureHudFraction by remember { mutableFloatStateOf(0f) }
    var gestureHudIsBrightness by remember { mutableStateOf(false) }
    var doubleTapState by remember { mutableStateOf<Pair<Boolean, Int>?>(null) }
    var toastMessage by remember { mutableStateOf<String?>(null) }

    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val isTv = LocalIsTv.current
    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }

    val bumpControls: () -> Unit = {
        controlsVisible = true
        interactionNonce += 1
    }

    val showToast: (String) -> Unit = { msg ->
        toastMessage = msg
    }

    val enterPip: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null && pipSupported) {
            resetWindowBrightness(activity)
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                activity.enterPictureInPictureMode(params)
            }
        }
    }

    BackHandler {
        when {
            showSettingsSheet -> showSettingsSheet = false
            isLocked -> showUnlockControls = true
            else -> {
                viewModel.saveProgress(payload, currentEpisode, currentPosMs, durationMs)
                onBack()
            }
        }
    }

    // Immersive fullscreen, screen-on, and orientation management (restores on dispose)
    DisposableEffect(Unit) {
        val window = activity?.window
        val previousOrientation = activity?.requestedOrientation
            ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val insetsController = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        insetsController?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            resetWindowBrightness(activity)
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = previousOrientation
            webViewRef?.apply {
                stopLoading()
                loadUrl("about:blank")
                clearHistory()
                destroy()
            }
            webViewRef = null
        }
    }

    DisposableEffect(lifecycleOwner, activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                resetWindowBrightness(activity)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(isLandscape) {
        activity?.requestedOrientation = if (isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    // Auto-hide controls after 4s while playing
    LaunchedEffect(controlsVisible, isPlaying, interactionNonce, showSettingsSheet, isLocked, isUserSeeking) {
        if (controlsVisible && isPlaying && !showSettingsSheet && !isLocked && !isUserSeeking) {
            delay(4000L)
            controlsVisible = false
        }
    }

    LaunchedEffect(isTv, controlsVisible, showSettingsSheet, isLocked) {
        if (!isTv) return@LaunchedEffect
        if (controlsVisible && !showSettingsSheet && !isLocked) {
            delay(40L)
            runCatching { playPauseFocusRequester.requestFocus() }
        } else if (!controlsVisible && !showSettingsSheet) {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(showUnlockControls, isLocked) {
        if (isLocked && showUnlockControls) {
            delay(3000L)
            showUnlockControls = false
        }
    }

    LaunchedEffect(doubleTapState) {
        if (doubleTapState != null) {
            delay(750L)
            doubleTapState = null
        }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(1400L)
            toastMessage = null
        }
    }

    // Sleep timer countdown
    LaunchedEffect(sleepTimer) {
        if (sleepTimer.minutes <= 0) {
            sleepRemainingSeconds = 0
            return@LaunchedEffect
        }
        var remaining = sleepTimer.minutes * 60
        sleepRemainingSeconds = remaining
        while (remaining > 0) {
            delay(1000L)
            remaining -= 1
            sleepRemainingSeconds = remaining
        }
        isPlaying = false
        webViewRef?.evaluateJavascript("window.__apPause && window.__apPause();", null)
        sleepTimer = SleepTimerOption.OFF
        showToast("Sleep timer paused playback")
    }

    val safeSdkUrl = remember(payload.embedSdkUrl, payload.allowedEmbedHosts) {
        val candidate = AddonValidator.validateAddonEndpointUrl(payload.embedSdkUrl)
        if (candidate != null && AddonValidator.isPermissiveEmbedAllowed(candidate, payload.allowedEmbedHosts)) {
            candidate
        } else {
            null
        }
    }

    val safePageUrl = remember(
        payload.embedPageTemplate,
        payload.animeId,
        currentEpisode,
        selectedLanguage,
        selectedQuality,
        payload.allowedEmbedHosts,
    ) {
        if (payload.embedPageTemplate.isBlank()) return@remember null
        val resolved = AddonValidator.resolveTemplate(
            template = payload.embedPageTemplate,
            params = mapOf(
                "id" to payload.animeId,
                "anime" to payload.animeId,
                "episode" to currentEpisode.toString(),
                "lang" to selectedLanguage,
                "quality" to selectedQuality,
            ),
        )
        if (AddonValidator.isPermissiveEmbedAllowed(resolved, payload.allowedEmbedHosts)) {
            resolved
        } else {
            null
        }
    }

    val embedHtml = remember(safeSdkUrl, payload.animeId, currentEpisode, selectedLanguage, selectedQuality) {
        if (safeSdkUrl != null) {
            buildSdkEmbedHtml(
                sdkUrl = safeSdkUrl,
                animeId = payload.animeId,
                episode = currentEpisode,
                language = selectedLanguage,
                quality = selectedQuality,
            )
        } else {
            null
        }
    }

    // Load or reload when source/episode/reloadNonce changes
    LaunchedEffect(embedHtml, safePageUrl, reloadNonce) {
        val wv = webViewRef ?: return@LaunchedEffect
        loadError = null
        isLoading = true
        currentPosMs = 0L
        durationMs = 0L
        when {
            embedHtml != null -> {
                val origin = safeSdkUrl?.let { extractHttpsOrigin(it) }
                    ?: payload.allowedEmbedHosts.firstOrNull()?.let { "https://$it" }
                    ?: "about:blank"
                wv.loadDataWithBaseURL(origin, embedHtml, "text/html", "UTF-8", null)
            }
            safePageUrl != null -> {
                wv.loadUrl(safePageUrl)
            }
            else -> {
                isLoading = false
                loadError = "No allowed HTTPS embed endpoint is configured for ${payload.addonName}."
            }
        }
    }

    // Record Recently Watched immediately and keep Continue Watching updated every 5 seconds
    LaunchedEffect(payload.addonId, payload.animeId, currentEpisode) {
        viewModel.saveProgress(payload, currentEpisode, currentPosMs, durationMs)
    }

    LaunchedEffect(isPlaying, payload.addonId, payload.animeId, currentEpisode) {
        while (isPlaying) {
            delay(5000L)
            viewModel.saveProgress(payload, currentEpisode, currentPosMs, durationMs)
        }
    }

    // Sync playback time/duration/playing state from JS bridge
    LaunchedEffect(webViewRef, isLoading, loadError) {
        val wv = webViewRef ?: return@LaunchedEffect
        while (loadError == null) {
            if (!isLoading && !isUserSeeking) {
                wv.evaluateJavascript("window.__apGetState && window.__apGetState()") { raw ->
                    val cleaned = raw?.trim().orEmpty()
                    if (cleaned.isNotEmpty() && cleaned != "null") {
                        runCatching {
                            val unquoted = if (cleaned.startsWith("\"") && cleaned.endsWith("\"")) {
                                org.json.JSONTokener(cleaned).nextValue().toString()
                            } else {
                                cleaned
                            }
                            val obj = JSONObject(unquoted)
                            val posSec = obj.optDouble("t", -1.0)
                            val durSec = obj.optDouble("d", -1.0)
                            val paused = obj.optBoolean("p", false)
                            if (posSec >= 0.0) currentPosMs = (posSec * 1000.0).toLong()
                            if (durSec > 0.0) durationMs = (durSec * 1000.0).toLong()
                            if (obj.has("ok") && obj.optBoolean("ok")) {
                                isPlaying = !paused
                            }
                        }
                    }
                }
            }
            delay(750L)
        }
    }

    val applyAspectMode: (PlayerAspectMode) -> Unit = { mode ->
        aspectMode = mode
        val jsMode = JSONObject.quote(mode.name.lowercase())
        webViewRef?.evaluateJavascript("window.__apSetAspect && window.__apSetAspect($jsMode);", null)
        showToast("Aspect: ${mode.label}")
    }

    val applySpeed: (Float) -> Unit = { spd ->
        playbackSpeed = spd
        webViewRef?.evaluateJavascript("window.__apSetRate && window.__apSetRate($spd);", null)
        showToast("Speed: ${formatSpeedLabel(spd)}")
    }

    val seekRelative: (Int) -> Unit = { deltaSec ->
        webViewRef?.evaluateJavascript("window.__apSeek && window.__apSeek($deltaSec);", null)
        if (durationMs > 0L) {
            currentPosMs = (currentPosMs + deltaSec * 1000L).coerceIn(0L, durationMs)
        }
    }

    val triggerSeekBy: (Boolean) -> Unit = { isBackward ->
        val delta = if (isBackward) -10 else 10
        seekRelative(delta)
        val prev = doubleTapState
        val newSec = if (prev != null && prev.first == isBackward) prev.second + 10 else 10
        doubleTapState = isBackward to newSec
    }

    val hasValidSource = embedHtml != null || safePageUrl != null
    val canPrev = currentEpisode > 1
    val canNext = payload.totalEpisodes <= 1 || currentEpisode < payload.totalEpisodes
    val displayPosMs = if (isUserSeeking) seekSliderMs else currentPosMs

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ApertureColors.PureBlack)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = ev.nativeKeyEvent.keyCode
                if (code == AndroidKeyEvent.KEYCODE_BACK ||
                    code == AndroidKeyEvent.KEYCODE_VOLUME_UP ||
                    code == AndroidKeyEvent.KEYCODE_VOLUME_DOWN ||
                    code == AndroidKeyEvent.KEYCODE_VOLUME_MUTE ||
                    code == AndroidKeyEvent.KEYCODE_HOME ||
                    code == AndroidKeyEvent.KEYCODE_POWER
                ) {
                    return@onPreviewKeyEvent false
                }
                if (code == AndroidKeyEvent.KEYCODE_MENU ||
                    code == AndroidKeyEvent.KEYCODE_SETTINGS ||
                    code == AndroidKeyEvent.KEYCODE_BOOKMARK ||
                    code == AndroidKeyEvent.KEYCODE_INFO
                ) {
                    if (!isLocked && !showSettingsSheet) {
                        bumpControls()
                        showSettingsSheet = true
                    }
                    return@onPreviewKeyEvent true
                }
                if (code == AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
                    code == AndroidKeyEvent.KEYCODE_MEDIA_PLAY ||
                    code == AndroidKeyEvent.KEYCODE_MEDIA_PAUSE
                ) {
                    isPlaying = when (code) {
                        AndroidKeyEvent.KEYCODE_MEDIA_PLAY -> true
                        AndroidKeyEvent.KEYCODE_MEDIA_PAUSE -> false
                        else -> !isPlaying
                    }
                    val cmd = if (isPlaying) "window.__apPlay && window.__apPlay();" else "window.__apPause && window.__apPause();"
                    webViewRef?.evaluateJavascript(cmd, null)
                    bumpControls()
                    return@onPreviewKeyEvent true
                }
                val isSeekBackKey = code == AndroidKeyEvent.KEYCODE_MEDIA_REWIND ||
                    code == AndroidKeyEvent.KEYCODE_MEDIA_SKIP_BACKWARD ||
                    code == AndroidKeyEvent.KEYCODE_MEDIA_STEP_BACKWARD
                val isSeekForwardKey = code == AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD ||
                    code == AndroidKeyEvent.KEYCODE_MEDIA_SKIP_FORWARD ||
                    code == AndroidKeyEvent.KEYCODE_MEDIA_STEP_FORWARD
                if (isSeekBackKey || isSeekForwardKey) {
                    if (!isLocked && !showSettingsSheet) {
                        triggerSeekBy(isSeekBackKey)
                        if (controlsVisible) interactionNonce += 1
                    }
                    return@onPreviewKeyEvent true
                }
                if ((code == AndroidKeyEvent.KEYCODE_DPAD_LEFT || code == AndroidKeyEvent.KEYCODE_DPAD_RIGHT) &&
                    !controlsVisible && !isLocked && !showSettingsSheet
                ) {
                    triggerSeekBy(code == AndroidKeyEvent.KEYCODE_DPAD_LEFT)
                    return@onPreviewKeyEvent true
                }
                if (!controlsVisible && !isLocked && !showSettingsSheet) {
                    bumpControls()
                    return@onPreviewKeyEvent true
                }
                if (controlsVisible) {
                    interactionNonce += 1
                }
                false
            }
            .onSizeChanged {
                containerWidthPx = it.width.toFloat().coerceAtLeast(1f)
                containerHeightPx = it.height.toFloat().coerceAtLeast(1f)
            },
    ) {
        // Sandboxed WebView (edge-to-edge fullscreen)
        if (hasValidSource) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("embed_player_webview"),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        setBackgroundColor(android.graphics.Color.BLACK)
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                            allowFileAccess = false
                            allowContentAccess = false
                            javaScriptCanOpenWindowsAutomatically = false
                            setSupportMultipleWindows(false)
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            databaseEnabled = false
                            cacheMode = WebSettings.LOAD_DEFAULT
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onCreateWindow(
                                view: WebView?,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: android.os.Message?,
                            ): Boolean = false
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val url = request?.url?.toString().orEmpty()
                                if (url.isBlank() || url == "about:blank") return false
                                return !AddonValidator.isPermissiveEmbedAllowed(url, payload.allowedEmbedHosts)
                            }

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): WebResourceResponse? {
                                val url = request?.url?.toString().orEmpty()
                                if (url.isNotEmpty() && TrackerBlocker.isBlockedUrl(url)) {
                                    return WebResourceResponse(
                                        "text/plain",
                                        "utf-8",
                                        403,
                                        "Blocked",
                                        emptyMap(),
                                        ByteArrayInputStream(ByteArray(0)),
                                    )
                                }
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isLoading = false
                                val modeArg = JSONObject.quote(aspectMode.name.lowercase())
                                view?.evaluateJavascript(
                                    "window.__apSetAspect && window.__apSetAspect($modeArg);" +
                                        "window.__apSetRate && window.__apSetRate($playbackSpeed);",
                                    null,
                                )
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?,
                            ) {
                                if (request?.isForMainFrame == true) {
                                    isLoading = false
                                    loadError = error?.description?.toString()
                                        ?.ifBlank { "Unable to load embed player." }
                                        ?: "Unable to load embed player."
                                }
                            }
                        }
                        webViewRef = this
                        if (embedHtml != null) {
                            val origin = safeSdkUrl?.let { extractHttpsOrigin(it) }
                                ?: payload.allowedEmbedHosts.firstOrNull()?.let { "https://$it" }
                                ?: "about:blank"
                            loadDataWithBaseURL(origin, embedHtml, "text/html", "UTF-8", null)
                        } else if (safePageUrl != null) {
                            loadUrl(safePageUrl)
                        }
                    }
                },
            )
        }

        // Gesture layer (active when unlocked & direct-embed touch is off)
        if (!isLocked && !passThroughTouches && hasValidSource && loadError == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                if (controlsVisible) {
                                    controlsVisible = false
                                } else {
                                    bumpControls()
                                }
                            },
                            onDoubleTap = { offset ->
                                val isLeft = offset.x < containerWidthPx * 0.5f
                                val delta = if (isLeft) -10 else 10
                                seekRelative(delta)
                                val prev = doubleTapState
                                val newSec = if (prev != null && prev.first == isLeft) prev.second + 10 else 10
                                doubleTapState = isLeft to newSec
                            },
                        )
                    }
                    .pointerInput(maxVolume, viewConfig.touchSlop) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startX = down.position.x
                            val isLeftEdge = startX < containerWidthPx * 0.28f
                            val isRightEdge = startX > containerWidthPx * 0.72f
                            if (!isLeftEdge && !isRightEdge) return@awaitEachGesture

                            var totalDy = 0f
                            var dragged = false
                            val startBrightness = brightnessLevel
                            val startVolume = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                val dy = change.positionChange().y
                                totalDy += dy
                                if (!dragged && abs(totalDy) > viewConfig.touchSlop) {
                                    dragged = true
                                }
                                if (dragged) {
                                    change.consume()
                                    val deltaFraction = -totalDy / (containerHeightPx * 0.65f)
                                    if (isLeftEdge) {
                                        val nextB = (startBrightness + deltaFraction).coerceIn(0.02f, 1f)
                                        brightnessLevel = nextB
                                        activity?.window?.let { win ->
                                            win.attributes = win.attributes.apply { screenBrightness = nextB }
                                        }
                                        gestureHudIsBrightness = true
                                        gestureHudFraction = nextB
                                        gestureHudLabel = "${(nextB * 100f).roundToInt()}%"
                                    } else {
                                        val nextVol = (startVolume + deltaFraction * maxVolume)
                                            .roundToInt()
                                            .coerceIn(0, maxVolume)
                                        audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                        val frac = nextVol.toFloat() / maxVolume.toFloat()
                                        gestureHudIsBrightness = false
                                        gestureHudFraction = frac
                                        gestureHudLabel = "${(frac * 100f).roundToInt()}%"
                                    }
                                }
                            }
                            if (dragged) {
                                gestureHudLabel = null
                            }
                        }
                    },
            )
        } else if (isLocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { showUnlockControls = true })
                    },
            )
        }

        // Loading spinner
        if (isLoading && loadError == null) {
            ApertureLoadingIndicator(
                size = 54.dp,
                contained = true,
                color = ApertureColors.AccentWhite,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // Error overlay
        if (loadError != null || !hasValidSource) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 28.dp)
                    .testTag("embed_player_error_panel"),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Embed Unavailable",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    Text(
                        text = loadError ?: "No allowed HTTPS embed endpoint is configured for ${payload.addonName}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                    Button(
                        onClick = { reloadNonce += 1 },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black,
                        ),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text("Retry", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
        }

        // Gesture & status toast HUD (exact Aperture overlay component)
        GestureFeedbackOverlays(
            doubleTapState = doubleTapState,
            isHorizontalSeeking = false,
            scrubPosMs = displayPosMs,
            horizontalSeekOffsetMs = 0L,
            durationMs = durationMs,
            gestureHudLabel = gestureHudLabel,
            gestureHudFraction = gestureHudFraction,
            gestureHudIsBrightness = gestureHudIsBrightness,
            toastMessage = toastMessage,
        )

        // Small corner button to re-open Aperture controls while Direct Embed Touch mode is active
        if (!isLocked && passThroughTouches && !controlsVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(14.dp),
            ) {
                ExpressiveGlassPill(
                    label = "Controls",
                    icon = Icons.Rounded.TouchApp,
                    onClick = {
                        passThroughTouches = false
                        bumpControls()
                    },
                    modifier = Modifier.testTag("embed_player_restore_controls"),
                )
            }
        }

        // Top overlay bar
        AnimatedVisibility(
            visible = controlsVisible && !isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.86f),
                                Color.Black.copy(alpha = 0.42f),
                                Color.Transparent,
                            ),
                        ),
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    ExpressivePlayerIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = {
                            viewModel.saveProgress(payload, currentEpisode, currentPosMs, durationMs)
                            onBack()
                        },
                        iconSize = 24.dp,
                        visualSize = 40.dp,
                        modifier = Modifier.testTag("embed_player_back_button"),
                    )
                    Column(modifier = Modifier.padding(end = 8.dp)) {
                        Text(
                            text = payload.title.ifBlank { "Anime #${payload.animeId}" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = buildString {
                                append("Ep ")
                                append(currentEpisode)
                                if (payload.totalEpisodes > 1) {
                                    append(" / ")
                                    append(payload.totalEpisodes)
                                }
                                append(" • ")
                                append(formatLanguageLabel(selectedLanguage).uppercase())
                                append(" • ")
                                append(formatQualityLabel(selectedQuality))
                                append(" • ")
                                append(payload.addonName.substringBefore(' ').take(14))
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ExpressiveGlassPill(
                        label = formatLanguageLabel(selectedLanguage),
                        active = true,
                        onClick = {
                            bumpControls()
                            showSettingsSheet = true
                        },
                        modifier = Modifier.testTag("embed_player_lang_pill"),
                    )
                    ExpressiveGlassPill(
                        label = formatQualityLabel(selectedQuality),
                        icon = Icons.Rounded.HighQuality,
                        active = !selectedQuality.equals("auto", ignoreCase = true),
                        onClick = {
                            bumpControls()
                            showSettingsSheet = true
                        },
                        modifier = Modifier.testTag("embed_player_quality_button"),
                    )
                    ExpressivePlayerIconButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = "Player settings",
                        onClick = {
                            bumpControls()
                            showSettingsSheet = true
                        },
                        iconSize = 22.dp,
                        visualSize = 40.dp,
                        modifier = Modifier.testTag("embed_player_more_button"),
                    )
                }
            }
        }

        // Center playback controls (matches Aperture PlayerScreen glass circles)
        AnimatedVisibility(
            visible = controlsVisible && !isLocked && !isLoading && loadError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                ExpressivePlayerIconButton(
                    icon = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous episode",
                    enabled = canPrev,
                    onClick = {
                        if (canPrev) {
                            currentEpisode -= 1
                            bumpControls()
                        }
                    },
                    iconSize = 28.dp,
                    visualSize = 48.dp,
                    showGlassCircle = true,
                    modifier = Modifier.testTag("embed_player_prev_episode"),
                )
                ExpressivePlayerIconButton(
                    icon = Icons.Rounded.Replay10,
                    contentDescription = "Seek back 10 seconds",
                    onClick = {
                        seekRelative(-10)
                        bumpControls()
                    },
                    iconSize = 28.dp,
                    visualSize = 52.dp,
                    showGlassCircle = true,
                    modifier = Modifier.testTag("embed_player_seek_back"),
                )
                val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
                val embedPlayCornerPercent by animateIntAsState(
                    targetValue = if (isExpressive && isPlaying) 28 else 50,
                    animationSpec = ApertureMotion.spatialExpressiveBounce(),
                    label = "embed_play_shape_morph",
                )
                val embedPlayShape = RoundedCornerShape(percent = embedPlayCornerPercent)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(if (isExpressive) 74.dp else 70.dp)
                        .focusRequester(playPauseFocusRequester)
                        .apertureFocusRing(shape = embedPlayShape, borderWidth = 3.dp)
                        .clip(embedPlayShape)
                        .background(Color.White.copy(alpha = if (isExpressive) 0.24f else 0.22f))
                        .border(
                            1.dp,
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.48f), Color.White.copy(alpha = 0.14f)),
                            ),
                            embedPlayShape,
                        )
                        .clickable {
                            isPlaying = !isPlaying
                            val cmd = if (isPlaying) "window.__apPlay && window.__apPlay();" else "window.__apPause && window.__apPause();"
                            webViewRef?.evaluateJavascript(cmd, null)
                            bumpControls()
                        }
                        .testTag("embed_player_play_pause"),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp),
                    )
                }
                ExpressivePlayerIconButton(
                    icon = Icons.Rounded.Forward10,
                    contentDescription = "Seek forward 10 seconds",
                    onClick = {
                        seekRelative(10)
                        bumpControls()
                    },
                    iconSize = 28.dp,
                    visualSize = 52.dp,
                    showGlassCircle = true,
                    modifier = Modifier.testTag("embed_player_seek_forward"),
                )
                ExpressivePlayerIconButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = "Next episode",
                    enabled = canNext,
                    onClick = {
                        if (canNext) {
                            currentEpisode += 1
                            bumpControls()
                        }
                    },
                    iconSize = 28.dp,
                    visualSize = 48.dp,
                    showGlassCircle = true,
                    modifier = Modifier.testTag("embed_player_next_episode"),
                )
            }
        }

        // Bottom overlay bar (slider + speed + lock + aspect + orientation + PiP + more)
        AnimatedVisibility(
            visible = controlsVisible && !isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.62f),
                                Color.Black.copy(alpha = 0.90f),
                            ),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = formatPlayerTime(displayPosMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Medium,
                    )
                    val isExpressiveBar = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
                    val embedProgress = if (durationMs > 0L) (displayPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(30.dp),
                    ) {
                        if (isExpressiveBar) {
                            ApertureWavyProgressBar(
                                progress = embedProgress,
                                animateWave = isPlaying && !isUserSeeking,
                                height = 14.dp,
                                strokeWidth = 3.2.dp,
                                waveAmplitude = if (isUserSeeking) 1.4.dp else 2.4.dp,
                                wavelength = 24.dp,
                                color = Color.White,
                                trackColor = Color.White.copy(alpha = 0.24f),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Slider(
                            value = embedProgress,
                            onValueChange = { frac ->
                                if (durationMs > 0L) {
                                    isUserSeeking = true
                                    seekSliderMs = (frac * durationMs).toLong()
                                    bumpControls()
                                }
                            },
                            onValueChangeFinished = {
                                if (durationMs > 0L) {
                                    val targetSec = seekSliderMs / 1000.0
                                    currentPosMs = seekSliderMs
                                    webViewRef?.evaluateJavascript(
                                        "window.__apSeekTo && window.__apSeekTo($targetSec);",
                                        null,
                                    )
                                }
                                isUserSeeking = false
                            },
                            enabled = durationMs > 0L,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = if (isExpressiveBar) Color.Transparent else Color.White,
                                inactiveTrackColor = if (isExpressiveBar) Color.Transparent else Color.White.copy(alpha = 0.24f),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp)
                                .testTag("embed_player_seek_slider"),
                        )
                    }
                    Text(
                        text = if (durationMs > 0L && showRemainingTime) {
                            "-${formatPlayerTime((durationMs - displayPosMs).coerceAtLeast(0L))}"
                        } else {
                            formatPlayerTime(durationMs)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.clickable { showRemainingTime = !showRemainingTime },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExpressiveGlassPill(
                            label = formatSpeedLabel(playbackSpeed),
                            active = abs(playbackSpeed - 1.0f) > 0.01f,
                            onClick = {
                                val idx = EMBED_SPEED_OPTIONS.indexOfFirst { abs(it - playbackSpeed) < 0.01f }
                                val next = EMBED_SPEED_OPTIONS[(idx + 1) % EMBED_SPEED_OPTIONS.size]
                                applySpeed(next)
                                bumpControls()
                            },
                            modifier = Modifier.testTag("embed_player_speed_pill"),
                        )
                        ExpressivePlayerIconButton(
                            icon = Icons.Rounded.Lock,
                            contentDescription = "Lock screen",
                            onClick = {
                                isLocked = true
                                controlsVisible = false
                                showUnlockControls = true
                            },
                            iconSize = 20.dp,
                            visualSize = 36.dp,
                            modifier = Modifier.testTag("embed_player_lock_button"),
                        )
                        ExpressivePlayerIconButton(
                            icon = Icons.Rounded.AspectRatio,
                            contentDescription = "Cycle aspect ratio",
                            onClick = {
                                val next = PlayerAspectMode.entries[(aspectMode.ordinal + 1) % PlayerAspectMode.entries.size]
                                applyAspectMode(next)
                                bumpControls()
                            },
                            iconSize = 20.dp,
                            visualSize = 36.dp,
                            modifier = Modifier.testTag("embed_player_aspect_button"),
                        )
                        ExpressivePlayerIconButton(
                            icon = Icons.Rounded.ScreenRotation,
                            contentDescription = "Toggle orientation",
                            onClick = {
                                isLandscape = !isLandscape
                                bumpControls()
                            },
                            iconSize = 20.dp,
                            visualSize = 36.dp,
                            modifier = Modifier.testTag("embed_player_orientation_button"),
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (pipSupported) {
                            ExpressivePlayerIconButton(
                                icon = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = "Picture-in-Picture",
                                onClick = enterPip,
                                iconSize = 20.dp,
                                visualSize = 36.dp,
                                modifier = Modifier.testTag("embed_player_pip_button"),
                            )
                        }
                        ExpressiveGlassPill(
                            label = aspectMode.label,
                            onClick = {
                                bumpControls()
                                showSettingsSheet = true
                            },
                            modifier = Modifier.testTag("embed_player_bottom_more_pill"),
                        )
                    }
                }
            }
        }

        // Screen Lock overlay (reused verbatim from Aperture PlayerUiComponents)
        ScreenLockOverlay(
            isLocked = isLocked,
            showUnlockControls = showUnlockControls,
            onUnlock = {
                isLocked = false
                showUnlockControls = false
                bumpControls()
            },
            onTapLockBadge = { showUnlockControls = !showUnlockControls },
        )
    }

    if (showSettingsSheet) {
        EmbedPlayerSettingsSheet(
            qualities = qualities,
            selectedQuality = selectedQuality,
            languages = languages,
            selectedLanguage = selectedLanguage,
            playbackSpeed = playbackSpeed,
            aspectMode = aspectMode,
            sleepTimer = sleepTimer,
            sleepRemainingSeconds = sleepRemainingSeconds,
            isLandscape = isLandscape,
            pipSupported = pipSupported,
            passThroughTouches = passThroughTouches,
            onSelectQuality = { q ->
                selectedQuality = q
                val quotedQ = JSONObject.quote(q)
                webViewRef?.evaluateJavascript("window.__apSetQuality && window.__apSetQuality($quotedQ);", null)
                showToast("Quality: ${formatQualityLabel(q)}")
            },
            onSelectLanguage = { lang ->
                selectedLanguage = lang
                val quotedLang = JSONObject.quote(lang)
                webViewRef?.evaluateJavascript("window.__apSetLang && window.__apSetLang($quotedLang);", null)
                showToast("Audio: ${formatLanguageLabel(lang)}")
            },
            onSelectSpeed = applySpeed,
            onSelectAspectMode = applyAspectMode,
            onSelectSleepTimer = { opt ->
                sleepTimer = opt
                showToast(if (opt == SleepTimerOption.OFF) "Sleep timer off" else "Sleep timer: ${opt.label}")
            },
            onToggleOrientation = { isLandscape = !isLandscape },
            onEnterPip = enterPip,
            onTogglePassThroughTouches = { enabled ->
                passThroughTouches = enabled
                if (enabled) {
                    controlsVisible = false
                    showSettingsSheet = false
                }
            },
            onReloadEmbed = { reloadNonce += 1 },
            onDismiss = { showSettingsSheet = false },
        )
    }
}

private fun extractHttpsOrigin(url: String): String {
    val schemeEnd = url.indexOf("://")
    if (schemeEnd < 0) return "about:blank"
    val hostStart = schemeEnd + 3
    val pathStart = url.indexOf('/', hostStart)
    return if (pathStart < 0) url else url.substring(0, pathStart)
}

internal fun buildSdkEmbedHtml(
    sdkUrl: String,
    animeId: String,
    episode: Int,
    language: String,
    quality: String = "auto",
): String {
    val safeSdkAttr = sdkUrl
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
    val animeArg = JSONObject.quote(animeId)
    val langArg = JSONObject.quote(language.lowercase().let { if (it == "dub" || it == "raw") it else "sub" })
    val qualityArg = JSONObject.quote(quality.lowercase().ifBlank { "auto" })
    val epArg = episode.coerceAtLeast(1)

    return """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0,user-scalable=no" />
          <style>
            html, body {
              margin: 0;
              padding: 0;
              width: 100%;
              height: 100%;
              background: #000;
              overflow: hidden;
            }
            #player, #player iframe, #player video {
              width: 100%;
              height: 100%;
              border: 0;
              display: block;
              background: #000;
              transform-origin: center center;
            }
          </style>
        </head>
        <body>
          <div id="player"></div>
          <script src="$safeSdkAttr"></script>
          <script>
            (function () {
              var player = null;
              function getVideo() {
                try { return document.querySelector('video'); } catch (e) { return null; }
              }
              window.__apPlay = function () {
                try {
                  if (player && typeof player.play === 'function') { player.play(); return; }
                  var v = getVideo(); if (v) v.play();
                } catch (e) {}
              };
              window.__apPause = function () {
                try {
                  if (player && typeof player.pause === 'function') { player.pause(); return; }
                  var v = getVideo(); if (v) v.pause();
                } catch (e) {}
              };
              window.__apSeek = function (delta) {
                try {
                  var d = Number(delta) || 0;
                  if (player && typeof player.seekBy === 'function') { player.seekBy(d); return; }
                  var v = getVideo();
                  if (v && isFinite(v.duration)) {
                    v.currentTime = Math.max(0, Math.min(v.duration, (v.currentTime || 0) + d));
                  }
                } catch (e) {}
              };
              window.__apSeekTo = function (sec) {
                try {
                  var s = Math.max(0, Number(sec) || 0);
                  if (player && typeof player.seek === 'function') { player.seek(s); return; }
                  var v = getVideo(); if (v) v.currentTime = s;
                } catch (e) {}
              };
              window.__apSetRate = function (rate) {
                try {
                  var r = Number(rate) || 1;
                  if (player && typeof player.setPlaybackRate === 'function') { player.setPlaybackRate(r); }
                  var v = getVideo(); if (v) v.playbackRate = r;
                } catch (e) {}
              };
              window.__apSetAspect = function (mode) {
                try {
                  var m = String(mode || 'fit').toLowerCase();
                  var el = document.getElementById('player');
                  var v = getVideo();
                  var fit = m === 'fill' || m === 'zoom' ? 'cover' : (m === 'stretch' ? 'fill' : 'contain');
                  var scale = m === 'zoom' ? 'scale(1.18)' : 'scale(1)';
                  if (v) { v.style.objectFit = fit; v.style.transform = scale; }
                  if (el) { el.style.transform = v ? 'scale(1)' : scale; }
                } catch (e) {}
              };
              window.__apGetState = function () {
                try {
                  var v = getVideo();
                  if (v) {
                    return JSON.stringify({
                      ok: true,
                      t: isFinite(v.currentTime) ? v.currentTime : 0,
                      d: isFinite(v.duration) ? v.duration : 0,
                      p: !!v.paused
                    });
                  }
                } catch (e) {}
                return JSON.stringify({ ok: false, t: 0, d: 0, p: false });
              };
              window.__apSetLang = function (lang) {
                try {
                  if (player && typeof player.setLanguage === 'function') {
                    player.setLanguage(lang === 'dub' ? 'dub' : (lang === 'raw' ? 'raw' : 'sub'));
                  }
                } catch (e) {}
              };
              window.__apSetQuality = function (quality) {
                try {
                  if (player && typeof player.setQuality === 'function') {
                    player.setQuality(String(quality || 'auto'));
                  } else if (player && typeof player.setResolution === 'function') {
                    player.setResolution(String(quality || 'auto'));
                  }
                } catch (e) {}
              };
              try {
                if (window.AniPM && typeof window.AniPM.Player === 'function') {
                  player = new window.AniPM.Player('#player', {
                    anime: $animeArg,
                    episode: $epArg,
                    language: $langArg,
                    quality: $qualityArg
                  });
                  if (player && typeof player.setLanguage === 'function') {
                    player.setLanguage($langArg);
                  }
                  if ($qualityArg !== 'auto') {
                    window.__apSetQuality($qualityArg);
                  }
                }
              } catch (e) {}
            })();
          </script>
        </body>
        </html>
    """.trimIndent()
}
