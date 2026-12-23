package com.aperture.app.data.network

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Privacy guard that blocks known advertising, analytics, telemetry, fingerprinting,
 * and popunder/tracking hosts & paths across all outbound app traffic, and strips
 * tracking query parameters from unsigned URLs.
 *
 * Intentionally avoids blocking legitimate media CDNs, metadata APIs (TVMaze/Jikan),
 * GitHub, or Firebase Auth / Firestore endpoints.
 */
object TrackerBlocker {

    private val blockedCounter = AtomicLong(0L)

    fun blockedCount(): Long = blockedCounter.get()

    internal fun resetCounterForTest() {
        blockedCounter.set(0L)
    }

    /**
     * Exact host or parent-domain suffixes (matched on exact host or `.suffix` boundary).
     */
    private val BLOCKED_DOMAIN_SUFFIXES: Set<String> = hashSetOf(
        // Google Ads, Analytics, Tag Manager, Measurement
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "googletagmanager.com",
        "google-analytics.com",
        "analytics.google.com",
        "adservice.google.com",
        "adservices.googleapis.com",
        "imasdk.googleapis.com",
        "app-measurement.com",
        "firebaselogging.googleapis.com",
        "firebaselogging-pa.googleapis.com",
        "crashlytics.com",
        "crashlyticsreports-pa.googleapis.com",
        "firebase-perfn.googleapis.com",

        // Meta / Facebook / Instagram pixels & SDK endpoints
        "connect.facebook.net",
        "pixel.facebook.com",
        "an.facebook.com",
        "graph.facebook.com",

        // TikTok / X / Snapchat / Microsoft / Yahoo ad & tracking
        "analytics.tiktok.com",
        "ads.tiktok.com",
        "business-api.tiktok.com",
        "ads-api.twitter.com",
        "analytics.twitter.com",
        "tr.snapchat.com",
        "sc-static.net",
        "bat.bing.com",
        "ads.yahoo.com",
        "gemini.yahoo.com",
        "analytics.yahoo.com",
        "clarity.ms",

        // Analytics, attribution, session replay & fingerprinting SDKs
        "mixpanel.com",
        "amplitude.com",
        "segment.io",
        "segment.com",
        "branch.io",
        "app.link",
        "appsflyer.com",
        "adjust.com",
        "adjust.io",
        "kochava.com",
        "singular.net",
        "onesignal.com",
        "braze.com",
        "appboy.com",
        "hotjar.com",
        "hotjar.io",
        "fullstory.com",
        "mouseflow.com",
        "luckyorange.com",
        "sentry.io",
        "bugsnag.com",
        "rollbar.com",
        "newrelic.com",
        "nr-data.net",
        "datadoghq.com",
        "browser-intake-datadoghq.com",
        "intercom.io",
        "intercomcdn.com",
        "fingerprintjs.com",
        "fpjs.io",
        "fpnpmcdn.net",
        "stats.wp.com",
        "mc.yandex.ru",
        "metrika.yandex.ru",
        "yandex.ru",
        "umami.is",
        "plausible.io",

        // Ad networks, RTB & streaming popunder/redirect trackers
        "adnxs.com",
        "adsystem.com",
        "amazon-adsystem.com",
        "adsrvr.org",
        "criteo.com",
        "criteo.net",
        "pubmatic.com",
        "rubiconproject.com",
        "openx.net",
        "smartadserver.com",
        "yieldmo.com",
        "casalemedia.com",
        "indexww.com",
        "advertising.com",
        "adform.net",
        "adcolony.com",
        "applovin.com",
        "applvn.com",
        "ironsrc.com",
        "supersonicads.com",
        "unityads.unity3d.com",
        "vungle.com",
        "inmobi.com",
        "chartboost.com",
        "tapjoy.com",
        "moatads.com",
        "iasds01.com",
        "scorecardresearch.com",
        "quantserve.com",
        "quantcount.com",
        "comscore.com",
        "taboola.com",
        "outbrain.com",
        "mgid.com",
        "revcontent.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "exoclick.com",
        "exosrv.com",
        "juicyads.com",
        "trafficjunky.net",
        "trafficjunky.com",
        "adsterra.com",
        "highperformanceformat.com",
        "highcpmgate.com",
        "effectivegatecpm.com",
        "profitableratecpm.com",
        "monetag.com",
        "clickadu.com",
        "hilltopads.com",
        "hilltopads.net",
        "onclickalgo.com",
        "adcash.com",
        "acscdn.com",
        "histats.com",
        "statcounter.com",
        "onesignal.net",
        "pushwoosh.com",
        "cleverpush.com",
        "al5sm.com",
        "galaksion.com",
        "evadav.com",
    )

    /**
     * Exact host prefix/label patterns that identify dedicated tracker hosts on any domain.
     */
    private val TRACKER_SUBDOMAIN_LABELS: Set<String> = hashSetOf(
        "adservice",
        "adserver",
        "ads",
        "adtrack",
        "adtracker",
        "analytics",
        "telemetry",
        "metrics",
        "tracking",
        "tracker",
        "track",
        "pixel",
        "beacon",
        "events-tracker",
        "stats-collect",
        "clicktrack",
    )

    /**
     * Tracking script / pixel / beacon path fragments blocked regardless of host.
     */
    private val BLOCKED_PATH_SUFFIXES: List<String> = listOf(
        "/__utm.gif",
        "/pixel.gif",
        "/pixel.png",
        "/gtag/js",
        "/analytics.js",
        "/fbevents.js",
        "/ga.js",
        "/adsbygoogle.js",
        "/popunder.js",
        "/prebid.js",
    )

    private val BLOCKED_PATH_SEGMENTS: List<String> = listOf(
        "/g/collect",
        "/j/collect",
        "/r/collect",
        "/pagead/",
        "/ccm/collect",
        "/measurement/conversion",
    )

    /**
     * Tracking query parameter names stripped from unsigned URLs.
     */
    private val TRACKING_QUERY_PARAMS: Set<String> = hashSetOf(
        "utm_source",
        "utm_medium",
        "utm_campaign",
        "utm_term",
        "utm_content",
        "utm_id",
        "utm_source_platform",
        "utm_creative_format",
        "utm_marketing_tactic",
        "fbclid",
        "gclid",
        "gbraid",
        "wbraid",
        "dclid",
        "msclkid",
        "yclid",
        "twclid",
        "ttclid",
        "mc_cid",
        "mc_eid",
        "igshid",
        "si",
        "spm",
        "ref_src",
        "ref_url",
        "_ga",
        "_gl",
        "_hsenc",
        "_hsmi",
        "hsctatracking",
        "mkt_tok",
        "oly_anon_id",
        "oly_enc_id",
        "wickedid",
        "vero_id",
        "rb_clickid",
        "s_kwcid",
    )

    /**
     * Presence of any of these query parameter names indicates a cryptographically signed URL
     * (e.g., CloudFront, S3, CDN tokens). We never strip query params from signed URLs so video
     * streams and downloads do not break.
     */
    private val SIGNED_URL_PARAM_NAMES: Set<String> = hashSetOf(
        "sign",
        "sig",
        "signature",
        "auth",
        "token",
        "expires",
        "expire",
        "exp",
        "policy",
        "key-pair-id",
        "x-amz-signature",
        "x-amz-credential",
        "x-goog-signature",
        "hdnts",
        "hdnea",
        "md5",
    )

    fun isBlocked(url: HttpUrl): Boolean {
        val host = url.host.lowercase(Locale.ROOT).trimEnd('.')
        val path = url.encodedPath.lowercase(Locale.ROOT)
        return isBlockedHost(host) || isBlockedPath(path)
    }

    fun isBlockedUrl(rawUrl: String): Boolean {
        val parsed = rawUrl.trim().toHttpUrlOrNull() ?: return false
        return isBlocked(parsed)
    }

    fun isBlockedHost(rawHost: String): Boolean {
        val host = rawHost.lowercase(Locale.ROOT).trimEnd('.')
        if (host.isEmpty()) return false

        // Match exact blocked domain or any subdomain of it
        for (blocked in BLOCKED_DOMAIN_SUFFIXES) {
            if (host == blocked || host.endsWith(".$blocked")) {
                return true
            }
        }

        // Match dedicated tracker subdomain labels (e.g., analytics.example.com, pixel.cdn.net)
        // Skip safe top-level API hosts we rely on.
        val firstLabel = host.substringBefore('.')
        if (firstLabel in TRACKER_SUBDOMAIN_LABELS && host.contains('.')) {
            return true
        }

        return false
    }

    private fun isBlockedPath(encodedPathLower: String): Boolean {
        if (BLOCKED_PATH_SUFFIXES.any { encodedPathLower.endsWith(it) }) return true
        if (BLOCKED_PATH_SEGMENTS.any { encodedPathLower.contains(it) }) return true
        if (encodedPathLower == "/collect" || encodedPathLower == "/beacon") return true
        return false
    }

    /**
     * Strips known cross-site tracking parameters from unsigned URLs.
     * Leaves signed CDN/streaming URLs completely intact.
     */
    fun stripTrackingParams(url: HttpUrl): HttpUrl {
        val names = url.queryParameterNames
        if (names.isEmpty()) return url

        // Never alter signed URLs
        if (names.any { it.lowercase(Locale.ROOT) in SIGNED_URL_PARAM_NAMES }) {
            return url
        }

        val toRemove = names.filter { it.lowercase(Locale.ROOT) in TRACKING_QUERY_PARAMS }
        if (toRemove.isEmpty()) return url

        val builder = url.newBuilder()
        toRemove.forEach { builder.removeAllQueryParameters(it) }
        return builder.build()
    }

    fun stripTrackingParams(rawUrl: String): String {
        val parsed = rawUrl.trim().toHttpUrlOrNull() ?: return rawUrl
        return stripTrackingParams(parsed).toString()
    }

    internal fun recordBlocked() {
        blockedCounter.incrementAndGet()
    }
}
