package com.aperture.app.ui.screens.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.Coil
import com.aperture.app.data.addon.AddonRepository
import com.aperture.app.data.addon.AddonTestMode
import com.aperture.app.data.addon.AddonTestResult
import com.aperture.app.data.addon.InstalledAddon
import com.aperture.app.data.addon.SavedAddonRepository
import com.aperture.app.data.addon.TvAddonTransferServer
import com.aperture.app.data.addon.TvTransferState
import com.aperture.app.data.cloud.AccountRepository
import com.aperture.app.data.cloud.AccountSessionState
import com.aperture.app.data.cloud.WatchProfile
import com.aperture.app.data.local.ProviderEntity
import com.aperture.app.data.logging.AppLogger
import com.aperture.app.data.logging.DiagnosticsLogFilter
import com.aperture.app.data.logging.DiagnosticsLogSummary
import com.aperture.app.data.preferences.HiddenCategoriesRepository
import com.aperture.app.data.preferences.UserPreferencesRepository
import com.aperture.app.data.provider.PlaybackProviderManager
import com.aperture.app.data.repository.ExportSummary
import com.aperture.app.data.repository.LibraryRepository
import com.aperture.app.data.repository.MediaRepository
import com.aperture.app.data.repository.UserDataExportRepository
import com.aperture.app.data.tracker.TraktAuthRepository
import com.aperture.app.data.tracker.TraktSessionState
import com.aperture.app.data.update.AppUpdateChecker
import com.aperture.app.data.update.UpdateCheckState
import com.aperture.app.domain.model.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: UserPreferencesRepository,
    private val hiddenCategoriesRepository: HiddenCategoriesRepository,
    private val providerManager: PlaybackProviderManager,
    private val mediaRepository: MediaRepository,
    private val libraryRepository: LibraryRepository,
    private val accountRepository: AccountRepository,
    private val addonRepository: AddonRepository,
    private val appUpdateChecker: AppUpdateChecker,
    private val appLogger: AppLogger,
    private val userDataExportRepository: UserDataExportRepository,
    private val traktAuthRepository: TraktAuthRepository,
) : ViewModel() {

    val accountSession: StateFlow<AccountSessionState> = accountRepository.sessionState

    val traktSession: StateFlow<TraktSessionState> = traktAuthRepository.sessionState

    val updateState: StateFlow<UpdateCheckState> = appUpdateChecker.state

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val hiddenCategories: StateFlow<List<String>> = hiddenCategoriesRepository.hiddenCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val providers: StateFlow<List<ProviderEntity>> = providerManager.observeProviders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val installedAddons: StateFlow<List<InstalledAddon>> = addonRepository.addons
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val addonRepositories: StateFlow<List<SavedAddonRepository>> = addonRepository.repositories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val tvAddonTransferServer = TvAddonTransferServer(
        addonRepository = addonRepository,
        appLogger = appLogger,
    )
    val tvTransferState: StateFlow<TvTransferState> = tvAddonTransferServer.state

    private val _addonTestResults = MutableStateFlow<Map<String, AddonTestResult>>(emptyMap())
    val addonTestResults: StateFlow<Map<String, AddonTestResult>> = _addonTestResults.asStateFlow()

    private val _testingAddonIds = MutableStateFlow<Set<String>>(emptySet())
    val testingAddonIds: StateFlow<Set<String>> = _testingAddonIds.asStateFlow()

    private val _cacheSizeLabel = MutableStateFlow("Calculating...")
    val cacheSizeLabel: StateFlow<String> = _cacheSizeLabel.asStateFlow()

    private val _logSizeLabel = MutableStateFlow("0.00 MB / 4.0 MB")
    val logSizeLabel: StateFlow<String> = _logSizeLabel.asStateFlow()

    private val _logContent = MutableStateFlow("")
    val logContent: StateFlow<String> = _logContent.asStateFlow()

    private val _logFilter = MutableStateFlow(DiagnosticsLogFilter.ALL)
    val logFilter: StateFlow<DiagnosticsLogFilter> = _logFilter.asStateFlow()

    private val _logSummary = MutableStateFlow(DiagnosticsLogSummary())
    val logSummary: StateFlow<DiagnosticsLogSummary> = _logSummary.asStateFlow()

    init {
        viewModelScope.launch {
            providerManager.ensureDefaultProviders()
            refreshCacheSize()
            refreshLogs()
        }
    }

    fun setLogFilter(filter: DiagnosticsLogFilter) {
        _logFilter.value = filter
        refreshLogs()
    }

    fun refreshLogs() {
        viewModelScope.launch(Dispatchers.IO) {
            val mb = appLogger.getTotalLogBytes() / (1024.0 * 1024.0)
            val activeFilter = _logFilter.value
            _logSizeLabel.value = "%.2f MB / 4.0 MB".format(mb)
            _logSummary.value = appLogger.getLogSummary()
            val text = appLogger.readFilteredLogs(activeFilter)
            _logContent.value = text.ifBlank {
                if (activeFilter == DiagnosticsLogFilter.ALL) "No logs recorded yet."
                else "No ${activeFilter.label.lowercase()} logs recorded."
            }
        }
    }

    fun clearLogs() {
        viewModelScope.launch(Dispatchers.IO) {
            appLogger.clearLogs()
            refreshLogs()
        }
    }

    fun exportLogsForSharing(onResult: (Result<File>) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching { appLogger.exportFullLogFile() }
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                onResult(result)
            }
        }
    }

    fun suggestedExportFileName(): String = userDataExportRepository.suggestedFileName()

    fun exportUserDataToUri(uri: Uri, onResult: (Result<ExportSummary>) -> Unit) {
        viewModelScope.launch {
            onResult(userDataExportRepository.exportToUri(uri))
        }
    }

    fun exportUserDataForSharing(onResult: (Result<Pair<File, ExportSummary>>) -> Unit) {
        viewModelScope.launch {
            onResult(userDataExportRepository.exportToCacheFile())
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch(Dispatchers.IO) {
            val diskBytes = dirSize(context.cacheDir)
            val memBytes = mediaRepository.getApiCacheBytes()
            val totalMb = (diskBytes + memBytes) / (1024.0 * 1024.0)
            _cacheSizeLabel.value = "%.1f MB".format(totalMb)
        }
    }

    fun clearAllCaches() {
        viewModelScope.launch(Dispatchers.IO) {
            mediaRepository.clearApiCache()
            runCatching {
                Coil.imageLoader(context).memoryCache?.clear()
                Coil.imageLoader(context).diskCache?.clear()
            }
            context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            refreshCacheSize()
        }
    }

    fun setAmoledBlack(enabled: Boolean) = viewModelScope.launch {
        preferencesRepository.updateAmoledBlack(enabled)
    }

    fun setSubtleBlur(enabled: Boolean) = viewModelScope.launch {
        preferencesRepository.updateSubtleBlur(enabled)
    }

    fun setUiStyle(style: String) = viewModelScope.launch {
        preferencesRepository.updateUiStyle(style)
    }

    fun setExpressiveColorTheme(theme: String) = viewModelScope.launch {
        preferencesRepository.updateExpressiveColorTheme(theme)
    }

    fun setPlayerUiScale(scale: String) = viewModelScope.launch {
        preferencesRepository.updatePlayerUiScale(scale)
    }

    fun startQrTransferServer() {
        tvAddonTransferServer.start()
    }

    fun stopQrTransferServer() {
        tvAddonTransferServer.stop()
    }

    fun setPlayerTarget(target: String, label: String) = viewModelScope.launch {
        preferencesRepository.updatePlayerTarget(target, label)
    }

    fun setShowRepoCreatorBadge(enabled: Boolean) = viewModelScope.launch {
        preferencesRepository.updateShowRepoCreatorBadge(enabled)
    }

    fun setAutoCheckUpdates(enabled: Boolean) = viewModelScope.launch {
        preferencesRepository.updateAutoCheckUpdates(enabled)
    }

    fun checkForUpdates(isTv: Boolean, onResult: (UpdateCheckState) -> Unit = {}) = viewModelScope.launch {
        onResult(appUpdateChecker.checkManually(isTv = isTv))
    }

    fun setAllowNsfwContent(enabled: Boolean) = viewModelScope.launch {
        preferencesRepository.updateAllowNsfwContent(enabled)
        mediaRepository.clearFeedCacheOnly()
    }

    fun setPlaybackSpeed(speed: Float) = viewModelScope.launch {
        preferencesRepository.updatePlaybackSpeed(speed)
    }

    fun setPreferredQuality(quality: String) = viewModelScope.launch {
        preferencesRepository.updatePreferredQuality(quality)
    }

    fun setPreferredAudioLanguage(language: String) = viewModelScope.launch {
        preferencesRepository.updatePreferredAudioLanguage(language)
    }

    fun setDefaultAspectMode(mode: String) = viewModelScope.launch {
        preferencesRepository.updateDefaultAspectMode(mode)
    }

    fun setSeekStepSeconds(seconds: Int) = viewModelScope.launch {
        preferencesRepository.updateSeekStepSeconds(seconds)
    }

    fun setAutoEnterPip(enabled: Boolean) = viewModelScope.launch {
        preferencesRepository.updateAutoEnterPip(enabled)
    }

    fun setKeepScreenOn(enabled: Boolean) = viewModelScope.launch {
        preferencesRepository.updateKeepScreenOn(enabled)
    }

    fun setControlsAutoHideMs(delayMs: Long) = viewModelScope.launch {
        preferencesRepository.updateControlsAutoHideMs(delayMs)
    }

    fun setVolumeGestureEnabled(enabled: Boolean) = viewModelScope.launch {
        preferencesRepository.updateVolumeGestureEnabled(enabled)
    }

    fun setBrightnessGestureEnabled(enabled: Boolean) = viewModelScope.launch {
        preferencesRepository.updateBrightnessGestureEnabled(enabled)
    }

    fun setHoldTo2xEnabled(enabled: Boolean) = viewModelScope.launch {
        preferencesRepository.updateHoldTo2xEnabled(enabled)
    }

    fun setAutoPlayNext(enabled: Boolean) = viewModelScope.launch {
        preferencesRepository.updateAutoPlayNext(enabled)
    }

    fun setResumePlayback(enabled: Boolean) = viewModelScope.launch {
        preferencesRepository.updateResumePlayback(enabled)
    }

    fun setSubtitleEnabled(enabled: Boolean) = viewModelScope.launch {
        preferencesRepository.updateSubtitleEnabled(enabled)
    }

    fun setSubtitleLanguage(lang: String) = viewModelScope.launch {
        preferencesRepository.updateSubtitleLanguage(lang)
    }

    fun setSubtitleFontSize(sizeSp: Float) = viewModelScope.launch {
        preferencesRepository.updateSubtitleFontSize(sizeSp)
    }

    fun clearWatchHistory() = viewModelScope.launch {
        libraryRepository.clearHistory()
    }

    fun clearSearchHistory() = viewModelScope.launch {
        libraryRepository.clearSearchHistory()
    }

    fun restoreHiddenCategory(title: String) = viewModelScope.launch {
        hiddenCategoriesRepository.restoreCategory(title)
        mediaRepository.clearFeedCacheOnly()
    }

    fun restoreAllHiddenCategories() = viewModelScope.launch {
        hiddenCategoriesRepository.restoreAll()
        mediaRepository.clearFeedCacheOnly()
    }

    fun setProviderEnabled(id: String, enabled: Boolean) = viewModelScope.launch {
        providerManager.setProviderEnabled(id, enabled)
    }

    fun addProvider(name: String, url: String, type: String) = viewModelScope.launch {
        if (name.isNotBlank() && url.isNotBlank()) {
            providerManager.addProvider(name, url, type)
        }
    }

    fun removeProvider(id: String) = viewModelScope.launch {
        providerManager.removeProvider(id)
    }

    fun installAddonFromUrl(
        url: String,
        ecosystemHint: String = "",
        onResult: (Result<InstalledAddon>) -> Unit = {},
    ) = viewModelScope.launch {
        onResult(addonRepository.installFromUrl(url, ecosystemHint = ecosystemHint))
    }

    fun installAddonFromJson(
        rawJson: String,
        ecosystemHint: String = "",
        onResult: (Result<InstalledAddon>) -> Unit = {},
    ) = viewModelScope.launch {
        onResult(addonRepository.installFromJson(rawJson, ecosystemHint = ecosystemHint))
    }

    fun installAddonFromUri(
        uri: Uri,
        ecosystemHint: String = "",
        onResult: (Result<InstalledAddon>) -> Unit = {},
    ) = viewModelScope.launch {
        onResult(addonRepository.installFromUri(uri, ecosystemHint = ecosystemHint))
    }

    fun refreshAddon(addonId: String, onResult: (Result<InstalledAddon>) -> Unit = {}) = viewModelScope.launch {
        onResult(addonRepository.refreshAddon(addonId))
    }

    fun setAddonEnabled(addonId: String, enabled: Boolean) = viewModelScope.launch {
        addonRepository.setAddonEnabled(addonId, enabled)
    }

    fun setAddonProviderEnabled(addonId: String, providerId: String, enabled: Boolean) = viewModelScope.launch {
        addonRepository.setProviderEnabled(addonId, providerId, enabled)
    }

    fun setAllAddonProvidersEnabled(addonId: String, enabled: Boolean) = viewModelScope.launch {
        addonRepository.setAllProvidersEnabled(addonId, enabled)
    }

    fun removeAddon(addonId: String) = viewModelScope.launch {
        addonRepository.removeAddon(addonId)
    }

    fun fetchRepositoryFromUrl(
        url: String,
        ecosystemHint: String = "",
        onResult: (Result<SavedAddonRepository>) -> Unit = {},
    ) = viewModelScope.launch {
        onResult(addonRepository.fetchRepositoryFromUrl(url, ecosystemHint = ecosystemHint))
    }

    fun fetchRepositoryFromJson(
        rawJson: String,
        ecosystemHint: String = "",
        onResult: (Result<SavedAddonRepository>) -> Unit = {},
    ) = viewModelScope.launch {
        onResult(addonRepository.fetchRepositoryFromJson(rawJson, ecosystemHint = ecosystemHint))
    }

    fun fetchRepositoryFromUri(
        uri: Uri,
        ecosystemHint: String = "",
        onResult: (Result<SavedAddonRepository>) -> Unit = {},
    ) = viewModelScope.launch {
        onResult(addonRepository.fetchRepositoryFromUri(uri, ecosystemHint = ecosystemHint))
    }

    fun refreshRepository(
        repoId: String,
        onResult: (Result<SavedAddonRepository>) -> Unit = {},
    ) = viewModelScope.launch {
        onResult(addonRepository.refreshRepository(repoId))
    }

    fun removeRepository(repoId: String) = viewModelScope.launch {
        addonRepository.removeRepository(repoId)
    }

    fun installSelectedProvidersFromRepository(
        repoId: String,
        selectedProviderIds: Set<String>,
        preferredLanguage: String = "",
        onResult: (Result<InstalledAddon>) -> Unit = {},
    ) = viewModelScope.launch {
        onResult(
            addonRepository.installSelectedProvidersFromRepository(
                repoId = repoId,
                selectedProviderIds = selectedProviderIds,
                preferredLanguage = preferredLanguage,
            ),
        )
    }

    fun setAddonPreferredLanguage(addonId: String, language: String) = viewModelScope.launch {
        addonRepository.setAddonPreferredLanguage(addonId, language)
    }

    fun reorderAddons(orderedIds: List<String>) = viewModelScope.launch {
        addonRepository.reorderAddons(orderedIds)
    }

    fun moveAddon(addonId: String, direction: Int) = viewModelScope.launch {
        addonRepository.moveAddon(addonId, direction)
    }

    fun checkForAddonUpdates(onResult: (Result<Int>) -> Unit = {}) = viewModelScope.launch {
        onResult(addonRepository.checkForAddonUpdates())
    }

    fun updateAllPendingAddons(onResult: (Result<Int>) -> Unit = {}) = viewModelScope.launch {
        onResult(addonRepository.updateAllPendingAddons())
    }

    fun testAddon(
        addonId: String,
        mode: AddonTestMode = AddonTestMode.BASIC,
        query: String = "Chainsaw Man",
    ) = viewModelScope.launch {
        _testingAddonIds.value = _testingAddonIds.value + addonId
        val result = addonRepository.testAddon(addonId = addonId, mode = mode, query = query)
        _addonTestResults.value = _addonTestResults.value + (addonId to result)
        _testingAddonIds.value = _testingAddonIds.value - addonId
    }

    fun testAllAddons(
        addonIds: List<String> = emptyList(),
        mode: AddonTestMode = AddonTestMode.BASIC,
        query: String = "Chainsaw Man",
    ) = viewModelScope.launch {
        val addons = if (addonIds.isNotEmpty()) {
            installedAddons.value.filter { it.manifest.id in addonIds }
        } else {
            installedAddons.value
        }
        if (addons.isEmpty()) return@launch
        val ids = addons.map { it.manifest.id }.toSet()
        _testingAddonIds.value = _testingAddonIds.value + ids
        addons.forEach { addon ->
            val result = addonRepository.testAddon(addonId = addon.manifest.id, mode = mode, query = query)
            _addonTestResults.value = _addonTestResults.value + (addon.manifest.id to result)
            _testingAddonIds.value = _testingAddonIds.value - addon.manifest.id
        }
    }

    fun signInWithGoogle(activityContext: Context) = viewModelScope.launch {
        accountRepository.signInWithGoogle(activityContext)
    }

    fun connectTrakt(activityContext: Context) {
        traktAuthRepository.startSignIn(activityContext)
    }

    fun disconnectTrakt() {
        traktAuthRepository.disconnect()
    }

    fun signOut(activityContext: Context) = viewModelScope.launch {
        accountRepository.signOut(activityContext)
    }

    fun deleteAccount(
        activityContext: Context,
        onResult: (Result<Unit>) -> Unit = {},
    ) = viewModelScope.launch {
        onResult(accountRepository.deleteAccount(activityContext))
    }

    fun syncNow() = viewModelScope.launch {
        accountRepository.syncNow()
    }

    fun selectProfile(profileId: String) = viewModelScope.launch {
        accountRepository.selectActiveProfile(profileId)
    }

    fun createProfile(
        name: String,
        avatarData: String,
        accentColorHex: String,
        kidsProfile: Boolean,
        onResult: (Result<WatchProfile>) -> Unit = {},
    ) = viewModelScope.launch {
        onResult(accountRepository.createProfile(name, avatarData, accentColorHex, kidsProfile))
    }

    fun updateProfile(
        profile: WatchProfile,
        name: String,
        avatarData: String,
        accentColorHex: String,
        kidsProfile: Boolean,
        onResult: (Result<Unit>) -> Unit = {},
    ) = viewModelScope.launch {
        onResult(accountRepository.updateProfile(profile, name, avatarData, accentColorHex, kidsProfile))
    }

    fun deleteProfile(
        profileId: String,
        onResult: (Result<Unit>) -> Unit = {},
    ) = viewModelScope.launch {
        onResult(accountRepository.deleteProfile(profileId))
    }

    override fun onCleared() {
        tvAddonTransferServer.stop()
        super.onCleared()
    }

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }
}
