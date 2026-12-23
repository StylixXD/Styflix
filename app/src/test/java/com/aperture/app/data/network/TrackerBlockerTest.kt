package com.aperture.app.data.network

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackerBlockerTest {

    @Test
    fun blocksKnownTrackerDomainsAndSubdomains() {
        val blocked = listOf(
            "https://www.google-analytics.com/collect?v=1",
            "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js",
            "https://ad.doubleclick.net/ddm/trackimp",
            "https://pixel.facebook.com/tr",
            "https://connect.facebook.net/en_US/fbevents.js",
            "https://analytics.tiktok.com/api/v2/pixel",
            "https://api.mixpanel.com/track/",
            "https://api2.amplitude.com/2/httpapi",
            "https://cdn.segment.com/analytics.js/v1/key",
            "https://sdk.appsflyer.com/inappevent",
            "https://popads.net/pop.js",
            "https://sub.adsterra.com/banner",
            "https://analytics.example-stream.com/event",
            "https://telemetry.randomhost.org/ping",
        )
        blocked.forEach { url ->
            assertTrue("Expected blocked: $url", TrackerBlocker.isBlockedUrl(url))
        }
    }

    @Test
    fun blocksTrackerPathsOnAnyHost() {
        val blocked = listOf(
            "https://example.com/g/collect?v=2",
            "https://example.com/__utm.gif",
            "https://cdn.example.com/assets/gtag/js",
            "https://cdn.example.com/fbevents.js",
            "https://example.com/collect",
            "https://example.com/beacon",
        )
        blocked.forEach { url ->
            assertTrue("Expected blocked path: $url", TrackerBlocker.isBlockedUrl(url))
        }
    }

    @Test
    fun allowsLegitimateMediaMetadataAuthAndGitHubHosts() {
        val allowed = listOf(
            "https://h5-api.aoneroom.com/wefeed-h5api-bff/home?host=movieboxhd.net",
            "https://movieboxhd.net/web/movie",
            "https://netfilm.world/spa/videoPlayPage/movies/sample",
            "https://api.tvmaze.com/search/shows?q=breaking+bad",
            "https://api.jikan.moe/v4/anime?q=frieren",
            "https://firestore.googleapis.com/v1/projects/aperture-app-login/databases/default",
            "https://identitytoolkit.googleapis.com/v1/accounts:signInWithIdp",
            "https://securetoken.googleapis.com/v1/token",
            "https://github.com/Ayush9942/Aperture/releases",
            "https://objects.githubusercontent.com/github-production-release-asset/app.apk",
            "https://cdn.example-video.com/hls/master.m3u8",
        )
        allowed.forEach { url ->
            assertFalse("Expected allowed: $url", TrackerBlocker.isBlockedUrl(url))
        }
    }

    @Test
    fun stripsTrackingParamsFromUnsignedUrls() {
        val input = "https://example.com/movie?id=42&utm_source=tg&utm_medium=post&fbclid=abc123&gclid=xyz&page=2"
        val cleaned = TrackerBlocker.stripTrackingParams(input.toHttpUrl()).toString()
        assertEquals("https://example.com/movie?id=42&page=2", cleaned)
    }

    @Test
    fun preservesSignedCdnUrlsWithoutModifyingParams() {
        val signed = "https://cdn.example-video.com/video.mp4?sign=deadbeef&expires=1900000000&si=keep"
        assertEquals(signed, TrackerBlocker.stripTrackingParams(signed))
    }
}
