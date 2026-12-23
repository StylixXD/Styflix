package com.aperture.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aperture.app.BuildConfig
import com.aperture.app.domain.model.ApertureUiStyle
import com.aperture.app.domain.model.ExpressiveColorTheme
import com.aperture.app.domain.model.PlayerTarget
import com.aperture.app.domain.model.PlayerUiScale
import com.aperture.app.domain.model.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "aperture_prefs")

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val PREFERRED_QUALITY = stringPreferencesKey("preferred_quality")
        val PREFERRED_AUDIO_LANGUAGE = stringPreferencesKey("preferred_audio_language")
        val DEFAULT_ASPECT_MODE = stringPreferencesKey("default_aspect_mode")
        val SEEK_STEP_SECONDS = intPreferencesKey("seek_step_seconds")
        val AUTO_ENTER_PIP = booleanPreferencesKey("auto_enter_pip")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val CONTROLS_AUTO_HIDE_MS = longPreferencesKey("controls_auto_hide_ms")
        val VOLUME_GESTURE_ENABLED = booleanPreferencesKey("volume_gesture_enabled")
        val BRIGHTNESS_GESTURE_ENABLED = booleanPreferencesKey("brightness_gesture_enabled")
        val HOLD_TO_2X_ENABLED = booleanPreferencesKey("hold_to_2x_enabled")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val RESUME_PLAYBACK = booleanPreferencesKey("resume_playback")
        val SUBTITLE_ENABLED = booleanPreferencesKey("subtitle_enabled")
        val SUBTITLE_LANGUAGE = stringPreferencesKey("subtitle_language")
        val SUBTITLE_FONT_SIZE = floatPreferencesKey("subtitle_font_size")
        val AMOLED_BLACK = booleanPreferencesKey("amoled_black")
        val SUBTLE_BLUR = booleanPreferencesKey("subtle_blur")
        val ALLOW_NSFW_CONTENT = booleanPreferencesKey("allow_nsfw_content")
        val UI_STYLE = stringPreferencesKey("ui_style")
        val EXPRESSIVE_COLOR_THEME = stringPreferencesKey("expressive_color_theme")
        val PLAYER_UI_SCALE = stringPreferencesKey("player_ui_scale")
        val PLAYER_TARGET = stringPreferencesKey("player_target")
        val PLAYER_TARGET_NAME = stringPreferencesKey("player_target_name")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val SKIPPED_UPDATE_VERSION = stringPreferencesKey("skipped_update_version")
        val SHOW_REPO_CREATOR_BADGE = booleanPreferencesKey("show_repo_creator_badge")
        val HOME_CATALOG_MODE = stringPreferencesKey("home_catalog_mode")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val resolvedTarget = prefs[Keys.PLAYER_TARGET]?.takeIf { it.isNotBlank() } ?: PlayerTarget.APERTURE
        val defaultName = when (resolvedTarget) {
            PlayerTarget.APERTURE -> "Styflix Player"
            PlayerTarget.EXTERNAL_ASK -> "Ask Every Time"
            else -> "External Player"
        }
        UserPreferences(
            defaultPlaybackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            preferredQuality = prefs[Keys.PREFERRED_QUALITY] ?: "1080p",
            preferredAudioLanguage = prefs[Keys.PREFERRED_AUDIO_LANGUAGE] ?: "en",
            defaultAspectMode = prefs[Keys.DEFAULT_ASPECT_MODE] ?: "Fit",
            seekStepSeconds = prefs[Keys.SEEK_STEP_SECONDS] ?: 10,
            autoEnterPip = prefs[Keys.AUTO_ENTER_PIP] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            controlsAutoHideMs = prefs[Keys.CONTROLS_AUTO_HIDE_MS] ?: 3500L,
            volumeGestureEnabled = prefs[Keys.VOLUME_GESTURE_ENABLED] ?: true,
            brightnessGestureEnabled = prefs[Keys.BRIGHTNESS_GESTURE_ENABLED] ?: true,
            holdTo2xEnabled = prefs[Keys.HOLD_TO_2X_ENABLED] ?: true,
            autoPlayNextEpisode = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            resumePlayback = prefs[Keys.RESUME_PLAYBACK] ?: true,
            subtitleEnabled = prefs[Keys.SUBTITLE_ENABLED] ?: true,
            subtitleLanguage = prefs[Keys.SUBTITLE_LANGUAGE] ?: "en",
            subtitleFontSizeSp = prefs[Keys.SUBTITLE_FONT_SIZE] ?: 18f,
            amoledBlackMode = prefs[Keys.AMOLED_BLACK] ?: true,
            subtleBlurEnabled = prefs[Keys.SUBTLE_BLUR] ?: true,
            allowNsfwContent = if (BuildConfig.SAFE_ONLY) false else (prefs[Keys.ALLOW_NSFW_CONTENT] ?: false),
            uiStyle = ApertureUiStyle.fromKey(prefs[Keys.UI_STYLE]).key,
            expressiveColorTheme = ExpressiveColorTheme.fromKey(prefs[Keys.EXPRESSIVE_COLOR_THEME]).key,
            playerUiScale = PlayerUiScale.fromKey(prefs[Keys.PLAYER_UI_SCALE]).key,
            playerTarget = resolvedTarget,
            playerTargetName = prefs[Keys.PLAYER_TARGET_NAME]?.takeIf { it.isNotBlank() } ?: defaultName,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            skippedUpdateVersion = prefs[Keys.SKIPPED_UPDATE_VERSION] ?: "",
            showRepoCreatorBadge = prefs[Keys.SHOW_REPO_CREATOR_BADGE] ?: true,
            homeCatalogMode = prefs[Keys.HOME_CATALOG_MODE] ?: "",
        )
    }

    suspend fun updatePlaybackSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.PLAYBACK_SPEED] = speed }
    }

    suspend fun updatePreferredQuality(quality: String) {
        context.dataStore.edit { it[Keys.PREFERRED_QUALITY] = quality }
    }

    suspend fun updatePreferredAudioLanguage(language: String) {
        context.dataStore.edit { it[Keys.PREFERRED_AUDIO_LANGUAGE] = language }
    }

    suspend fun updateDefaultAspectMode(mode: String) {
        context.dataStore.edit { it[Keys.DEFAULT_ASPECT_MODE] = mode }
    }

    suspend fun updateSeekStepSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.SEEK_STEP_SECONDS] = seconds }
    }

    suspend fun updateAutoEnterPip(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_ENTER_PIP] = enabled }
    }

    suspend fun updateKeepScreenOn(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun updateControlsAutoHideMs(delayMs: Long) {
        context.dataStore.edit { it[Keys.CONTROLS_AUTO_HIDE_MS] = delayMs }
    }

    suspend fun updateVolumeGestureEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VOLUME_GESTURE_ENABLED] = enabled }
    }

    suspend fun updateBrightnessGestureEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BRIGHTNESS_GESTURE_ENABLED] = enabled }
    }

    suspend fun updateHoldTo2xEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HOLD_TO_2X_ENABLED] = enabled }
    }

    suspend fun updateAutoPlayNext(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_PLAY_NEXT] = enabled }
    }

    suspend fun updateResumePlayback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.RESUME_PLAYBACK] = enabled }
    }

    suspend fun updateSubtitleEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SUBTITLE_ENABLED] = enabled }
    }

    suspend fun updateSubtitleLanguage(language: String) {
        context.dataStore.edit { it[Keys.SUBTITLE_LANGUAGE] = language }
    }

    suspend fun updateSubtitleFontSize(sizeSp: Float) {
        context.dataStore.edit { it[Keys.SUBTITLE_FONT_SIZE] = sizeSp }
    }

    suspend fun updateAmoledBlack(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AMOLED_BLACK] = enabled }
    }

    suspend fun updateSubtleBlur(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SUBTLE_BLUR] = enabled }
    }

    suspend fun updateAllowNsfwContent(enabled: Boolean) {
        val effectiveValue = if (BuildConfig.SAFE_ONLY) false else enabled
        context.dataStore.edit { it[Keys.ALLOW_NSFW_CONTENT] = effectiveValue }
    }

    suspend fun updateUiStyle(style: String) {
        context.dataStore.edit { it[Keys.UI_STYLE] = ApertureUiStyle.fromKey(style).key }
    }

    suspend fun updateExpressiveColorTheme(theme: String) {
        context.dataStore.edit {
            it[Keys.EXPRESSIVE_COLOR_THEME] = ExpressiveColorTheme.fromKey(theme).key
        }
    }

    suspend fun updatePlayerUiScale(scale: String) {
        context.dataStore.edit {
            it[Keys.PLAYER_UI_SCALE] = PlayerUiScale.fromKey(scale).key
        }
    }

    suspend fun updatePlayerTarget(target: String, label: String) {
        val cleanTarget = target.trim().ifBlank { PlayerTarget.APERTURE }
        val cleanLabel = label.trim().ifBlank { "Styflix Player" }
        context.dataStore.edit {
            it[Keys.PLAYER_TARGET] = cleanTarget
            it[Keys.PLAYER_TARGET_NAME] = cleanLabel
        }
    }

    suspend fun updateAutoCheckUpdates(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun updateSkippedUpdateVersion(version: String) {
        context.dataStore.edit { it[Keys.SKIPPED_UPDATE_VERSION] = version.trim() }
    }

    suspend fun updateShowRepoCreatorBadge(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_REPO_CREATOR_BADGE] = enabled }
    }

    suspend fun updateHomeCatalogMode(mode: String) {
        context.dataStore.edit { it[Keys.HOME_CATALOG_MODE] = mode.trim() }
    }
}
