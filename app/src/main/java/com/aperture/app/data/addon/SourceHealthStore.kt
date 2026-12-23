package com.aperture.app.data.addon

import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

enum class ProviderFailureReason {
    NONE,
    TIMED_OUT,
    COOLDOWN,
    NO_MATCH,
    NO_STREAMS,
    TORRENT_ONLY,
    UNSUPPORTED_RUNTIME,
    NETWORK_ERROR,
}

data class ProviderHealthSnapshot(
    val lastSuccessAtMs: Long = 0L,
    val avgLatencyMs: Long = 0L,
    val consecutiveFailures: Int = 0,
    val coolingUntilMs: Long = 0L,
    val lastFailureReason: ProviderFailureReason = ProviderFailureReason.NONE,
)

/**
 * Tracks per-provider latency, recent success, and failure cooldowns so playback
 * resolution ranks fast working user-installed addons first and avoids stalling
 * repeatedly on timed-out endpoints (modeled after Zangetsu's PlaybackResolver
 * & NuvioProvider.orderScrapers).
 */
@Singleton
class SourceHealthStore @Inject constructor() {

    private val entries = ConcurrentHashMap<String, ProviderHealthSnapshot>()

    fun recordSuccess(providerKey: String, latencyMs: Long, nowMs: Long = System.currentTimeMillis()) {
        if (providerKey.isBlank()) return
        val safeLatency = latencyMs.coerceAtLeast(1L)
        entries.compute(providerKey) { _, prev ->
            val blendedLatency = if (prev == null || prev.avgLatencyMs <= 0L) {
                safeLatency
            } else {
                ((prev.avgLatencyMs * 3L) + safeLatency) / 4L
            }
            ProviderHealthSnapshot(
                lastSuccessAtMs = nowMs,
                avgLatencyMs = blendedLatency,
                consecutiveFailures = 0,
                coolingUntilMs = 0L,
                lastFailureReason = ProviderFailureReason.NONE,
            )
        }
    }

    fun recordFailure(
        providerKey: String,
        reason: ProviderFailureReason,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        if (providerKey.isBlank()) return
        // Do not cool down providers simply because a specific title wasn't found.
        if (reason == ProviderFailureReason.NO_MATCH ||
            reason == ProviderFailureReason.NO_STREAMS ||
            reason == ProviderFailureReason.TORRENT_ONLY ||
            reason == ProviderFailureReason.NONE
        ) {
            return
        }
        entries.compute(providerKey) { _, prev ->
            val count = (prev?.consecutiveFailures ?: 0) + 1
            val cooldownMs = when {
                reason == ProviderFailureReason.TIMED_OUT && count >= 2 -> TIMEOUT_COOLDOWN_MS
                reason == ProviderFailureReason.NETWORK_ERROR && count >= 3 -> NETWORK_COOLDOWN_MS
                else -> 0L
            }
            ProviderHealthSnapshot(
                lastSuccessAtMs = prev?.lastSuccessAtMs ?: 0L,
                avgLatencyMs = prev?.avgLatencyMs ?: 0L,
                consecutiveFailures = count,
                coolingUntilMs = if (cooldownMs > 0L) nowMs + cooldownMs else 0L,
                lastFailureReason = reason,
            )
        }
    }

    fun isCoolingDown(providerKey: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val snap = entries[providerKey] ?: return false
        return snap.coolingUntilMs > nowMs
    }

    fun snapshot(providerKey: String): ProviderHealthSnapshot? = entries[providerKey]

    fun clear() {
        entries.clear()
    }

    /**
     * Orders candidate keys so recently-successful fast providers come first,
     * unknown providers keep original order, and repeatedly failing providers go last.
     */
    fun <T> rank(items: List<T>, keyOf: (T) -> String, nowMs: Long = System.currentTimeMillis()): List<T> {
        if (items.size <= 1) return items
        val indexed = items.mapIndexed { idx, item -> idx to item }
        return indexed.sortedWith { (idxA, itemA), (idxB, itemB) ->
            val snapA = entries[keyOf(itemA)]
            val snapB = entries[keyOf(itemB)]
            val recentA = snapA != null && (nowMs - snapA.lastSuccessAtMs) <= RECENT_SUCCESS_WINDOW_MS && snapA.lastSuccessAtMs > 0L
            val recentB = snapB != null && (nowMs - snapB.lastSuccessAtMs) <= RECENT_SUCCESS_WINDOW_MS && snapB.lastSuccessAtMs > 0L
            val coolA = snapA != null && snapA.coolingUntilMs > nowMs
            val coolB = snapB != null && snapB.coolingUntilMs > nowMs

            when {
                coolA != coolB -> if (coolA) 1 else -1
                recentA && !recentB -> -1
                !recentA && recentB -> 1
                recentA && recentB -> {
                    val latCmp = snapA!!.avgLatencyMs.compareTo(snapB!!.avgLatencyMs)
                    if (latCmp != 0) latCmp else idxA.compareTo(idxB)
                }
                else -> idxA.compareTo(idxB)
            }
        }.map { it.second }
    }

    companion object {
        private const val RECENT_SUCCESS_WINDOW_MS = 10 * 60 * 1000L // 10 minutes
        private const val TIMEOUT_COOLDOWN_MS = 90 * 1000L // 90 seconds
        private const val NETWORK_COOLDOWN_MS = 60 * 1000L // 60 seconds
    }
}
