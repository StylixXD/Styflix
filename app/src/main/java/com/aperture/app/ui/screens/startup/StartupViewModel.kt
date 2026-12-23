package com.aperture.app.ui.screens.startup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aperture.app.data.addon.AddonRepository
import com.aperture.app.data.preferences.UserPreferencesRepository
import com.aperture.app.data.provider.PlaybackProviderManager
import com.aperture.app.data.repository.MediaRepository
import com.aperture.app.data.update.AppUpdateChecker
import com.aperture.app.data.update.AppUpdateInfo
import com.aperture.app.domain.model.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StartupUiState(
    val isInitialized: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class StartupViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val providerManager: PlaybackProviderManager,
    private val addonRepository: AddonRepository,
    private val mediaRepository: MediaRepository,
    private val appUpdateChecker: AppUpdateChecker,
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val updatePopupInfo: StateFlow<AppUpdateInfo?> = appUpdateChecker.popupInfo

    private val _startupState = MutableStateFlow(StartupUiState())
    val startupState: StateFlow<StartupUiState> = _startupState.asStateFlow()

    init {
        initializeApp()
    }

    fun initializeApp() {
        viewModelScope.launch {
            _startupState.value = StartupUiState(isInitialized = false, error = null)
            // Read initial preferences and ensure default providers and preinstalled addons exist locally
            preferencesRepository.preferences.first()
            providerManager.ensureDefaultProviders()
            addonRepository.ensureDefaultRepository()

            // Enter app immediately so HomeViewModel drives a single uncontested /home + token load
            _startupState.value = StartupUiState(isInitialized = true, error = null)
        }
    }

    fun checkUpdatesOnStartupIfNeeded(isTv: Boolean) {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            appUpdateChecker.checkOnStartupIfNeeded(
                autoCheckEnabled = prefs.autoCheckUpdates,
                skippedVersion = prefs.skippedUpdateVersion,
                isTv = isTv,
            )
        }
    }

    fun dismissUpdateDialog() {
        appUpdateChecker.dismissPopup()
    }

    fun skipUpdateVersion(version: String) {
        appUpdateChecker.dismissPopup()
        viewModelScope.launch {
            preferencesRepository.updateSkippedUpdateVersion(version)
        }
    }
}
