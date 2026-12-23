package com.aperture.app.data.network

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

/**
 * OkHttp interceptor enforcing tracker blocking, tracking-parameter stripping,
 * and privacy opt-out headers (`DNT: 1`, `Sec-GPC: 1`) on every outbound request
 * and redirect hop across API calls, images, subtitles, metadata, and ExoPlayer streams.
 */
class TrackerBlockInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val originalUrl = originalRequest.url

        if (TrackerBlocker.isBlocked(originalUrl)) {
            TrackerBlocker.recordBlocked()
            return blockedResponse(originalRequest)
        }

        val sanitizedUrl = TrackerBlocker.stripTrackingParams(originalUrl)
        val requestBuilder = originalRequest.newBuilder()
            .url(sanitizedUrl)

        if (originalRequest.header("DNT") == null) {
            requestBuilder.header("DNT", "1")
        }
        if (originalRequest.header("Sec-GPC") == null) {
            requestBuilder.header("Sec-GPC", "1")
        }

        return chain.proceed(requestBuilder.build())
    }

    private fun blockedResponse(request: okhttp3.Request): Response =
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(403)
            .message("Blocked by privacy guard")
            .body("".toResponseBody(PLAIN_TEXT))
            .build()

    private companion object {
        val PLAIN_TEXT = "text/plain; charset=utf-8".toMediaType()
    }
}
