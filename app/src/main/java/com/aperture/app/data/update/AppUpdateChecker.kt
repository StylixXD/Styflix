package com.aperture.app.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.aperture.app.BuildConfig
import com.aperture.app.data.logging.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class GitHubReleaseAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0L,
    @SerialName("content_type") val contentType: String = "",
)

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubReleaseAssetDto> = emptyList(),
)

data class AppUpdateInfo(
    val latestVersion: String,
    val releaseTag: String,
    val releaseTitle: String,
    val changelog: String,
    val releaseUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
)

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data class UpToDate(val currentVersion: String) : UpdateCheckState
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckState
    data class Error(val message: String) : UpdateCheckState
}

@Singleton
class AppUpdateChecker @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val appLogger: AppLogger,
) {
    private val _state = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val state: StateFlow<UpdateCheckState> = _state.asStateFlow()

    private val _popupInfo = MutableStateFlow<AppUpdateInfo?>(null)
    val popupInfo: StateFlow<AppUpdateInfo?> = _popupInfo.asStateFlow()

    @Volatile
    private var hasRunStartupCheck: Boolean = false

    suspend fun checkOnStartupIfNeeded(
        autoCheckEnabled: Boolean,
        skippedVersion: String,
        isTv: Boolean,
    ) {
        if (!autoCheckEnabled || hasRunStartupCheck) return
        hasRunStartupCheck = true
        val result = checkForUpdate(
            isTv = isTv,
            isSafeOnly = BuildConfig.SAFE_ONLY,
            currentVersion = BuildConfig.VERSION_NAME,
        )
        if (result is UpdateCheckState.UpdateAvailable) {
            val cleanSkipped = normalizeVersionLabel(skippedVersion)
            if (cleanSkipped.isBlank() || cleanSkipped != result.info.latestVersion) {
                _popupInfo.value = result.info
            }
        }
    }

    suspend fun checkManually(isTv: Boolean): UpdateCheckState {
        val result = checkForUpdate(
            isTv = isTv,
            isSafeOnly = BuildConfig.SAFE_ONLY,
            currentVersion = BuildConfig.VERSION_NAME,
        )
        if (result is UpdateCheckState.UpdateAvailable) {
            _popupInfo.value = result.info
        }
        return result
    }

    fun dismissPopup() {
        _popupInfo.value = null
    }

    suspend fun checkForUpdate(
        isTv: Boolean,
        isSafeOnly: Boolean,
        currentVersion: String = BuildConfig.VERSION_NAME,
    ): UpdateCheckState {
        _state.value = UpdateCheckState.Checking
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url(RELEASES_API_URL)
                    .header("Accept", "application/vnd.github+json")
                    .header("X-GitHub-Api-Version", "2022-11-28")
                    .get()
                    .build()

                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val msg = if (response.code == 404) {
                            "No published releases found yet on GitHub."
                        } else {
                            "GitHub release check failed (HTTP ${response.code})."
                        }
                        return@runCatching UpdateCheckState.Error(msg)
                    }

                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) {
                        return@runCatching UpdateCheckState.Error("Empty response from GitHub Releases.")
                    }

                    val dto = json.decodeFromString(GitHubReleaseDto.serializer(), body)
                    evaluateRelease(
                        release = dto,
                        currentVersion = currentVersion,
                        isTv = isTv,
                        isSafeOnly = isSafeOnly,
                    )
                }
            }.getOrElse { err ->
                appLogger.w("AppUpdateChecker", "Update check failed: ${err.message}")
                UpdateCheckState.Error(err.message ?: "Unable to check for updates.")
            }
        }
        _state.value = result
        return result
    }

    companion object {
        const val REPO_URL = "https://github.com/StylixXD/Styflix"
        const val RELEASES_PAGE_URL = "$REPO_URL/releases"
        const val RELEASES_LATEST_URL = "$REPO_URL/releases/latest"
        const val RELEASES_API_URL = "https://api.github.com/repos/StylixXD/Styflix/releases/latest"

        fun openExternalUrl(context: Context, url: String): Boolean {
            val safe = sanitizeGitHubHttpsUrl(url) ?: return false
            return runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safe)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }

        internal fun evaluateRelease(
            release: GitHubReleaseDto,
            currentVersion: String,
            isTv: Boolean,
            isSafeOnly: Boolean,
        ): UpdateCheckState {
            if (release.draft) {
                return UpdateCheckState.UpToDate(normalizeVersionLabel(currentVersion))
            }
            val latestClean = normalizeVersionLabel(release.tagName.ifBlank { release.name })
            if (latestClean.isBlank()) {
                return UpdateCheckState.UpToDate(normalizeVersionLabel(currentVersion))
            }

            if (!isNewerVersion(latestTag = latestClean, currentVersion = currentVersion)) {
                return UpdateCheckState.UpToDate(normalizeVersionLabel(currentVersion))
            }

            val bestApk = selectBestApkAsset(
                assets = release.assets,
                isTv = isTv,
                isSafeOnly = isSafeOnly,
            )
            val safeReleaseUrl = sanitizeGitHubHttpsUrl(release.htmlUrl) ?: RELEASES_LATEST_URL
            val safeApkUrl = bestApk?.browserDownloadUrl?.let(::sanitizeGitHubHttpsUrl)

            val info = AppUpdateInfo(
                latestVersion = latestClean,
                releaseTag = release.tagName.ifBlank { "v$latestClean" },
                releaseTitle = release.name.ifBlank { "Styflix v$latestClean" },
                changelog = release.body.trim(),
                releaseUrl = safeReleaseUrl,
                apkDownloadUrl = safeApkUrl,
                apkFileName = bestApk?.name?.takeIf { safeApkUrl != null },
                apkSizeBytes = bestApk?.size ?: 0L,
            )
            return UpdateCheckState.UpdateAvailable(info)
        }

        internal fun normalizeVersionLabel(raw: String): String =
            raw.trim().removePrefix("v").removePrefix("V")

        internal fun isNewerVersion(latestTag: String, currentVersion: String): Boolean {
            val latest = parseSemVer(latestTag) ?: return false
            val current = parseSemVer(currentVersion) ?: return false

            val maxLen = maxOf(latest.parts.size, current.parts.size)
            for (i in 0 until maxLen) {
                val l = latest.parts.getOrElse(i) { 0 }
                val c = current.parts.getOrElse(i) { 0 }
                if (l != c) return l > c
            }

            // Equal numeric cores: stable (empty preRelease) > pre-release
            return when {
                latest.preRelease.isEmpty() && current.preRelease.isNotEmpty() -> true
                latest.preRelease.isNotEmpty() && current.preRelease.isEmpty() -> false
                latest.preRelease.isEmpty() && current.preRelease.isEmpty() -> false
                else -> latest.preRelease.compareTo(current.preRelease, ignoreCase = true) > 0
            }
        }

        internal fun selectBestApkAsset(
            assets: List<GitHubReleaseAssetDto>,
            isTv: Boolean,
            isSafeOnly: Boolean,
        ): GitHubReleaseAssetDto? {
            val apkAssets = assets.filter { asset ->
                asset.name.endsWith(".apk", ignoreCase = true) &&
                    sanitizeGitHubHttpsUrl(asset.browserDownloadUrl) != null
            }
            if (apkAssets.isEmpty()) return null

            if (isSafeOnly) {
                apkAssets.firstOrNull { it.name.contains("safe", ignoreCase = true) }?.let { return it }
            }
            if (isTv) {
                apkAssets.firstOrNull { it.name.contains("tv", ignoreCase = true) }?.let { return it }
            }
            return apkAssets.firstOrNull { asset ->
                val lower = asset.name.lowercase(Locale.ROOT)
                !lower.contains("tv") && !lower.contains("safe") && !lower.contains("debug")
            } ?: apkAssets.firstOrNull { asset ->
                val lower = asset.name.lowercase(Locale.ROOT)
                !lower.contains("tv") && !lower.contains("safe")
            } ?: apkAssets.first()
        }

        internal fun sanitizeGitHubHttpsUrl(raw: String): String? {
            val trimmed = raw.trim()
            if (!trimmed.startsWith("https://", ignoreCase = true)) return null
            val parsed = trimmed.toHttpUrlOrNull() ?: return null
            if (!parsed.isHttps) return null
            val host = parsed.host.lowercase(Locale.ROOT)
            val allowed = host == "github.com" ||
                host.endsWith(".github.com") ||
                host.endsWith(".githubusercontent.com")
            return if (allowed) trimmed else null
        }

        private data class SemVer(
            val parts: List<Int>,
            val preRelease: String,
        )

        private fun parseSemVer(raw: String): SemVer? {
            val clean = normalizeVersionLabel(raw).substringBefore('+')
            if (clean.isBlank()) return null
            val dashIdx = clean.indexOf('-')
            val numericPart = if (dashIdx >= 0) clean.substring(0, dashIdx) else clean
            val preRelease = if (dashIdx >= 0) clean.substring(dashIdx + 1).trim() else ""
            val segments = numericPart.split('.')
                .mapNotNull { seg ->
                    val digits = seg.takeWhile { it.isDigit() }
                    digits.toIntOrNull()
                }
            if (segments.isEmpty()) return null
            return SemVer(parts = segments, preRelease = preRelease)
        }
    }
}
