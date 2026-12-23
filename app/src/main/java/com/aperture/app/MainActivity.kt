package com.aperture.app

import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aperture.app.data.cloud.AccountRepository
import com.aperture.app.data.tracker.TraktAuthRepository
import com.aperture.app.data.update.AppUpdateChecker
import com.aperture.app.domain.model.ApertureUiStyle
import com.aperture.app.domain.model.ExpressiveColorTheme
import com.aperture.app.ui.components.ApertureBrandMark
import com.aperture.app.ui.components.ApertureLoadingIndicator
import com.aperture.app.ui.components.AppOpenRefreshHintPopup
import com.aperture.app.ui.components.LocalAllowNsfw
import com.aperture.app.ui.components.LocalExpressiveColorTheme
import com.aperture.app.ui.components.LocalSubtleBlur
import com.aperture.app.ui.components.LocalUiStyle
import com.aperture.app.ui.components.LocalUseGlassUi
import com.aperture.app.ui.components.UpdateAvailableDialog
import com.aperture.app.ui.navigation.ApertureNavHost
import com.aperture.app.ui.navigation.AppLifecycleCoordinator
import com.aperture.app.ui.navigation.PlaybackSessionHolder
import com.aperture.app.ui.screens.startup.StartupViewModel
import com.aperture.app.ui.theme.ApertureColors
import com.aperture.app.ui.theme.ApertureTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val startupViewModel: StartupViewModel by viewModels()

    @Inject
    lateinit var playbackSessionHolder: PlaybackSessionHolder

    @Inject
    lateinit var appLifecycleCoordinator: AppLifecycleCoordinator

    @Inject
    lateinit var accountRepository: AccountRepository

    @Inject
    lateinit var traktAuthRepository: TraktAuthRepository

    private var wasStopped = false
    private val openPopupTrigger = mutableLongStateOf(1L)

    override fun onStart() {
        super.onStart()
        if (wasStopped) {
            wasStopped = false
            openPopupTrigger.longValue = System.currentTimeMillis()
            appLifecycleCoordinator.notifyAppReopened()
        }
    }

    override fun onStop() {
        wasStopped = true
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        traktAuthRepository.handleAuthRedirect(intent.data)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        traktAuthRepository.handleAuthRedirect(intent?.data)

        setContent {
            val prefs by startupViewModel.preferences.collectAsStateWithLifecycle()
            val startupState by startupViewModel.startupState.collectAsStateWithLifecycle()
            val accountSession by accountRepository.sessionState.collectAsStateWithLifecycle()
            val pendingUpdate by startupViewModel.updatePopupInfo.collectAsStateWithLifecycle()
            val context = LocalContext.current
            val isTv = remember(context) {
                val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
                uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
                    context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
            }

            LaunchedEffect(startupState.isInitialized) {
                if (startupState.isInitialized) {
                    startupViewModel.checkUpdatesOnStartupIfNeeded(isTv)
                }
            }

            val uiStyle = ApertureUiStyle.fromKey(prefs.uiStyle)
            val expressiveColorTheme = ExpressiveColorTheme.fromKey(prefs.expressiveColorTheme)
            ApertureTheme(
                amoledBlack = prefs.amoledBlackMode,
                uiStyle = uiStyle,
                expressiveColorTheme = expressiveColorTheme,
            ) {
                CompositionLocalProvider(
                    LocalAllowNsfw provides prefs.allowNsfwContent,
                    LocalUiStyle provides uiStyle,
                    LocalExpressiveColorTheme provides expressiveColorTheme,
                    LocalUseGlassUi provides (uiStyle == ApertureUiStyle.EXPRESSIVE || uiStyle == ApertureUiStyle.GLASS),
                    LocalSubtleBlur provides prefs.subtleBlurEnabled,
                ) {
                    if (!startupState.isInitialized) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(ApertureColors.PureBlack),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(20.dp),
                            ) {
                                ApertureBrandMark(iconSize = 44.dp)
                                Text(
                                    text = "Android Media Platform",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ApertureColors.TextTertiary,
                                )
                                ApertureLoadingIndicator(
                                    size = 44.dp,
                                    contained = true,
                                    color = ApertureColors.AccentWhite,
                                )
                            }
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                            ApertureNavHost(
                                playbackSessionHolder = playbackSessionHolder,
                                accountSession = accountSession,
                                playerTarget = prefs.playerTarget,
                                playerTargetName = prefs.playerTargetName,
                            )
                            AppOpenRefreshHintPopup(
                                triggerId = openPopupTrigger.longValue,
                                modifier = Modifier.align(Alignment.TopCenter),
                            )

                            pendingUpdate?.let { updateInfo ->
                                UpdateAvailableDialog(
                                    info = updateInfo,
                                    onDownloadHere = {
                                        AppUpdateChecker.openExternalUrl(
                                            context = context,
                                            url = updateInfo.apkDownloadUrl ?: updateInfo.releaseUrl,
                                        )
                                        startupViewModel.dismissUpdateDialog()
                                    },
                                    onOpenGitHub = {
                                        AppUpdateChecker.openExternalUrl(
                                            context = context,
                                            url = updateInfo.releaseUrl,
                                        )
                                    },
                                    onSkipVersion = {
                                        startupViewModel.skipUpdateVersion(updateInfo.latestVersion)
                                    },
                                    onDismiss = {
                                        startupViewModel.dismissUpdateDialog()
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
