package com.aperture.app.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    @Test
    fun `isNewerVersion compares semantic versions accurately`() {
        assertTrue(AppUpdateChecker.isNewerVersion("v2.0.1", "2.0.0"))
        assertTrue(AppUpdateChecker.isNewerVersion("2.1.0", "2.0.0"))
        assertTrue(AppUpdateChecker.isNewerVersion("v2.10.0", "2.2.0"))
        assertTrue(AppUpdateChecker.isNewerVersion("2.0.0", "2.0.0-beta.1"))
        assertTrue(AppUpdateChecker.isNewerVersion("2.0.1-alpha", "2.0.0"))

        assertFalse(AppUpdateChecker.isNewerVersion("v2.0.0", "2.0.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.9.9", "2.0.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("2.0.0-rc1", "2.0.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("invalid-tag", "2.0.0"))
    }

    @Test
    fun `selectBestApkAsset chooses standard tv or safe apk based on build variant`() {
        val assets = listOf(
            GitHubReleaseAssetDto(
                name = "aperture-tv-release.apk",
                browserDownloadUrl = "https://github.com/Clash-Projects/aperture/releases/download/v2.1.0/aperture-tv-release.apk",
                size = 25_000_000L,
            ),
            GitHubReleaseAssetDto(
                name = "aperture-safe-release.apk",
                browserDownloadUrl = "https://github.com/Clash-Projects/aperture/releases/download/v2.1.0/aperture-safe-release.apk",
                size = 24_000_000L,
            ),
            GitHubReleaseAssetDto(
                name = "aperture-release.apk",
                browserDownloadUrl = "https://github.com/Clash-Projects/aperture/releases/download/v2.1.0/aperture-release.apk",
                size = 24_500_000L,
            ),
            GitHubReleaseAssetDto(
                name = "evil-redirect.apk",
                browserDownloadUrl = "https://evil.example.com/payload.apk",
                size = 100L,
            ),
        )

        val mobile = AppUpdateChecker.selectBestApkAsset(assets, isTv = false, isSafeOnly = false)
        assertEquals("aperture-release.apk", mobile?.name)

        val tv = AppUpdateChecker.selectBestApkAsset(assets, isTv = true, isSafeOnly = false)
        assertEquals("aperture-tv-release.apk", tv?.name)

        val safe = AppUpdateChecker.selectBestApkAsset(assets, isTv = false, isSafeOnly = true)
        assertEquals("aperture-safe-release.apk", safe?.name)
    }

    @Test
    fun `evaluateRelease ignores drafts and non-github urls`() {
        val draft = GitHubReleaseDto(
            tagName = "v2.5.0",
            name = "Draft Release",
            htmlUrl = "https://github.com/Clash-Projects/aperture/releases/tag/v2.5.0",
            draft = true,
        )
        assertTrue(AppUpdateChecker.evaluateRelease(draft, "2.0.0", isTv = false, isSafeOnly = false) is UpdateCheckState.UpToDate)

        val live = GitHubReleaseDto(
            tagName = "v2.1.0",
            name = "Aperture 2.1.0",
            body = "- Added improvements",
            htmlUrl = "https://github.com/Clash-Projects/aperture/releases/tag/v2.1.0",
            assets = listOf(
                GitHubReleaseAssetDto(
                    name = "aperture-release.apk",
                    browserDownloadUrl = "https://github.com/Clash-Projects/aperture/releases/download/v2.1.0/aperture-release.apk",
                    size = 20_000_000L,
                ),
            ),
        )
        val result = AppUpdateChecker.evaluateRelease(live, "2.0.0", isTv = false, isSafeOnly = false)
        assertTrue(result is UpdateCheckState.UpdateAvailable)
        val info = (result as UpdateCheckState.UpdateAvailable).info
        assertEquals("2.1.0", info.latestVersion)
        assertEquals(
            "https://github.com/Clash-Projects/aperture/releases/download/v2.1.0/aperture-release.apk",
            info.apkDownloadUrl,
        )
        assertNull(AppUpdateChecker.sanitizeGitHubHttpsUrl("http://github.com/Clash-Projects/aperture"))
        assertNull(AppUpdateChecker.sanitizeGitHubHttpsUrl("https://evil.com/aperture.apk"))
    }
}
