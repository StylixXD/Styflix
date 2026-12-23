package com.aperture.app.data.cloud

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountDeletionCoordinatorTest {

    private class FakeDeletionGateway(
        override var currentUid: String? = "user_123",
        override var currentEmail: String? = "viewer@example.com",
        override var lastSignInTimestampMs: Long? = 1_000_000L,
        private val activityAvailable: Boolean = true,
        private val remoteProfiles: List<String> = listOf("main", "p_kids"),
        private val reauthError: Exception? = null,
        private val cloudError: Exception? = null,
        private var deleteAuthFailuresRemaining: Int = 0,
        private val throwRecentLoginOnDelete: Boolean = false,
    ) : AccountDeletionGateway {
        val events = mutableListOf<String>()
        var clearedKeys: List<String> = emptyList()

        override fun hasActivity(): Boolean = activityAvailable

        override suspend fun reauthenticateWithGoogle() {
            events += "reauth"
            reauthError?.let { throw it }
        }

        override fun detachRealtimeListeners() {
            events += "detach"
        }

        override suspend fun deleteCloudDataAndCollectProfileIds(uid: String): List<String> {
            events += "delete_cloud:$uid"
            cloudError?.let { throw it }
            return remoteProfiles
        }

        override suspend fun clearLocalPartitions(profileKeys: List<String>) {
            events += "clear_local"
            clearedKeys = profileKeys
        }

        override suspend fun deleteAuthUser() {
            events += "delete_auth"
            if (deleteAuthFailuresRemaining > 0) {
                deleteAuthFailuresRemaining--
                if (throwRecentLoginOnDelete) {
                    throw RecentLoginRequiredException()
                }
                error("Unexpected auth failure")
            }
        }

        override suspend fun clearSessionAndSignOut() {
            events += "clear_session"
        }

        override fun restoreListenersIfSignedIn() {
            events += "restore_listeners"
        }
    }

    @Test
    fun needsRecentSignInReauth_checksWindowAndMissingTimestamps() {
        val now = 1_000_000L
        assertTrue(AccountDeletionCoordinator.needsRecentSignInReauth(null, now))
        assertTrue(AccountDeletionCoordinator.needsRecentSignInReauth(0L, now))
        assertFalse(AccountDeletionCoordinator.needsRecentSignInReauth(now - 60_000L, now))
        assertTrue(
            AccountDeletionCoordinator.needsRecentSignInReauth(
                lastSignInTimestampMs = now - AccountRepository.RECENT_AUTH_WINDOW_MS,
                nowMs = now,
            ),
        )
    }

    @Test
    fun collectProfileKeysToClean_mergesAndDeduplicatesAllSources() {
        val keys = AccountDeletionCoordinator.collectProfileKeysToClean(
            uid = "user_abc",
            remoteProfileIds = listOf("main", "p_1"),
            cachedProfileIds = listOf("p_1", "p_2"),
            activeProfileId = "p_3",
        )
        assertEquals(
            listOf("user_abc:main", "user_abc:p_1", "user_abc:p_2", "user_abc:p_3"),
            keys,
        )
    }

    @Test
    fun execute_failsImmediately_whenSignedOutOrNoActivity() = runBlocking {
        val signedOutGateway = FakeDeletionGateway(currentUid = null)
        val signedOutResult = AccountDeletionCoordinator.execute(
            gateway = signedOutGateway,
            cachedProfileIds = listOf("main"),
            activeProfileId = "main",
            nowMs = 1_010_000L,
        )
        assertTrue(signedOutResult.isFailure)
        assertTrue(signedOutGateway.events.isEmpty())

        val noActivityGateway = FakeDeletionGateway(activityAvailable = false)
        val noActivityResult = AccountDeletionCoordinator.execute(
            gateway = noActivityGateway,
            cachedProfileIds = listOf("main"),
            activeProfileId = "main",
            nowMs = 1_010_000L,
        )
        assertTrue(noActivityResult.isFailure)
        assertTrue(noActivityGateway.events.isEmpty())
    }

    @Test
    fun execute_reauthenticatesBeforeDeletingCloudData_whenSessionIsStale() = runBlocking {
        val now = 2_000_000L
        val gateway = FakeDeletionGateway(
            lastSignInTimestampMs = now - AccountRepository.RECENT_AUTH_WINDOW_MS - 1_000L,
            remoteProfiles = listOf("main", "p_guest"),
        )

        val result = AccountDeletionCoordinator.execute(
            gateway = gateway,
            cachedProfileIds = listOf("p_cached"),
            activeProfileId = "p_guest",
            nowMs = now,
        )

        assertTrue(result.isSuccess)
        assertEquals(
            listOf(
                "reauth",
                "detach",
                "delete_cloud:user_123",
                "clear_local",
                "delete_auth",
                "clear_session",
            ),
            gateway.events,
        )
        assertEquals(
            listOf("user_123:main", "user_123:p_guest", "user_123:p_cached"),
            gateway.clearedKeys,
        )
    }

    @Test
    fun execute_abortsBeforeDeletingCloudOrLocalData_whenReauthFails() = runBlocking {
        val now = 2_000_000L
        val gateway = FakeDeletionGateway(
            lastSignInTimestampMs = now - AccountRepository.RECENT_AUTH_WINDOW_MS - 5_000L,
            reauthError = AccountVerificationMismatchException("Wrong Google account selected"),
        )

        val result = AccountDeletionCoordinator.execute(
            gateway = gateway,
            cachedProfileIds = listOf("main"),
            activeProfileId = "main",
            nowMs = now,
        )

        assertTrue(result.isFailure)
        assertEquals(listOf("reauth", "restore_listeners"), gateway.events)
        assertTrue(gateway.clearedKeys.isEmpty())
    }

    @Test
    fun execute_restoresListenersAndSkipsAuthDelete_whenCloudDeleteFails() = runBlocking {
        val now = 1_010_000L
        val gateway = FakeDeletionGateway(
            lastSignInTimestampMs = now - 5_000L,
            cloudError = IllegalStateException("Firestore unavailable"),
        )

        val result = AccountDeletionCoordinator.execute(
            gateway = gateway,
            cachedProfileIds = listOf("main"),
            activeProfileId = "main",
            nowMs = now,
        )

        assertTrue(result.isFailure)
        assertEquals(
            listOf("detach", "delete_cloud:user_123", "restore_listeners"),
            gateway.events,
        )
        assertTrue(gateway.clearedKeys.isEmpty())
    }

    @Test
    fun execute_retriesAuthDeletionWithReauth_whenRecentLoginRequiredThrown() = runBlocking {
        val now = 1_010_000L
        val gateway = FakeDeletionGateway(
            lastSignInTimestampMs = now - 5_000L,
            deleteAuthFailuresRemaining = 1,
            throwRecentLoginOnDelete = true,
        )

        val result = AccountDeletionCoordinator.execute(
            gateway = gateway,
            cachedProfileIds = listOf("main"),
            activeProfileId = "main",
            nowMs = now,
        )

        assertTrue(result.isSuccess)
        assertEquals(
            listOf(
                "detach",
                "delete_cloud:user_123",
                "clear_local",
                "delete_auth",
                "reauth",
                "delete_auth",
                "clear_session",
            ),
            gateway.events,
        )
    }
}
