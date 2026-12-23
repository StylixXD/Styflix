package com.aperture.app.data.tracker

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aperture.app.BuildConfig
import com.aperture.app.data.logging.AppLogger
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

private val Context.traktStore: DataStore<Preferences> by preferencesDataStore(name = "aperture_trakt")

data class TraktSessionState(
    val isConfigured: Boolean = BuildConfig.TRAKT_CLIENT_ID.isNotBlank(),
    val isConnected: Boolean = false,
    val isSigningIn: Boolean = false,
    val username: String = "",
    val displayName: String = "",
    val errorMessage: String? = null,
)

@Serializable
private data class TraktTokenRequest(
    val code: String,
    @SerialName("client_id") val clientId: String,
    @SerialName("redirect_uri") val redirectUri: String,
    @SerialName("grant_type") val grantType: String = "authorization_code",
    @SerialName("code_verifier") val codeVerifier: String,
)

@Serializable
private data class TraktTokenResponse(
    @SerialName("access_token") val accessToken: String = "",
    @SerialName("refresh_token") val refreshToken: String = "",
    @SerialName("expires_in") val expiresInSeconds: Long = 0L,
    @SerialName("error_description") val errorDescription: String? = null,
    val error: String? = null,
)

@Serializable
private data class TraktUserResponse(
    val username: String = "",
    val name: String? = null,
)

/**
 * Handles Trakt.tv OAuth 2.0 PKCE authentication using only [BuildConfig.TRAKT_CLIENT_ID]
 * (no embedded client secret). Persists tokens locally in DataStore.
 */
@Singleton
class TraktAuthRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val appLogger: AppLogger,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _sessionState = MutableStateFlow(
        TraktSessionState(isConfigured = BuildConfig.TRAKT_CLIENT_ID.isNotBlank()),
    )
    val sessionState: StateFlow<TraktSessionState> = _sessionState.asStateFlow()

    init {
        scope.launch { restoreSession() }
    }

    private suspend fun restoreSession() {
        val prefs = context.traktStore.data.first()
        val token = prefs[KEY_ACCESS_TOKEN].orEmpty()
        val username = prefs[KEY_USERNAME].orEmpty()
        val displayName = prefs[KEY_DISPLAY_NAME].orEmpty()
        _sessionState.value = TraktSessionState(
            isConfigured = BuildConfig.TRAKT_CLIENT_ID.isNotBlank(),
            isConnected = token.isNotBlank(),
            username = username,
            displayName = displayName,
        )
    }

    fun startSignIn(activityContext: Context) {
        val clientId = BuildConfig.TRAKT_CLIENT_ID.trim()
        if (clientId.isBlank()) {
            _sessionState.value = _sessionState.value.copy(
                isConfigured = false,
                errorMessage = "Trakt Client ID is not configured in this build.",
            )
            return
        }

        val verifier = generateRandomUrlSafe(64)
        val state = generateRandomUrlSafe(24)
        val challenge = sha256Base64Url(verifier)
        val authUrl = buildAuthorizeUrl(
            clientId = clientId,
            redirectUri = REDIRECT_URI,
            state = state,
            codeChallenge = challenge,
        )

        scope.launch {
            context.traktStore.edit { prefs ->
                prefs[KEY_PENDING_VERIFIER] = verifier
                prefs[KEY_PENDING_STATE] = state
            }
            _sessionState.value = _sessionState.value.copy(
                isSigningIn = true,
                errorMessage = null,
            )
            withContext(Dispatchers.Main) {
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)).apply {
                        if (activityContext !is android.app.Activity) {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                    activityContext.startActivity(intent)
                }.onFailure { err ->
                    appLogger.e(TAG, "Failed to open Trakt browser login", err)
                    _sessionState.value = _sessionState.value.copy(
                        isSigningIn = false,
                        errorMessage = "No browser available for Trakt login",
                    )
                }
            }
        }
    }

    fun handleAuthRedirect(uri: Uri?) {
        if (uri == null) return
        if (uri.scheme != REDIRECT_SCHEME || uri.host != REDIRECT_HOST) return

        val error = uri.getQueryParameter("error")
        if (!error.isNullOrBlank()) {
            val desc = uri.getQueryParameter("error_description") ?: error
            _sessionState.value = _sessionState.value.copy(
                isSigningIn = false,
                errorMessage = "Trakt login cancelled: $desc",
            )
            return
        }

        val code = uri.getQueryParameter("code").orEmpty()
        val state = uri.getQueryParameter("state").orEmpty()
        if (code.isBlank()) return

        scope.launch {
            val prefs = context.traktStore.data.first()
            val expectedState = prefs[KEY_PENDING_STATE].orEmpty()
            val verifier = prefs[KEY_PENDING_VERIFIER].orEmpty()

            if (expectedState.isNotBlank() && state != expectedState) {
                _sessionState.value = _sessionState.value.copy(
                    isSigningIn = false,
                    errorMessage = "Trakt login state mismatch. Please try again.",
                )
                return@launch
            }
            if (verifier.isBlank()) {
                _sessionState.value = _sessionState.value.copy(
                    isSigningIn = false,
                    errorMessage = "Missing PKCE verifier. Please restart Trakt login.",
                )
                return@launch
            }

            _sessionState.value = _sessionState.value.copy(isSigningIn = true, errorMessage = null)
            exchangeCodeForToken(code = code, codeVerifier = verifier)
        }
    }

    private suspend fun exchangeCodeForToken(code: String, codeVerifier: String) {
        val clientId = BuildConfig.TRAKT_CLIENT_ID.trim()
        val payload = json.encodeToString(
            TraktTokenRequest(
                code = code,
                clientId = clientId,
                redirectUri = REDIRECT_URI,
                codeVerifier = codeVerifier,
            ),
        )
        val request = Request.Builder()
            .url("https://api.trakt.tv/oauth/token")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("Content-Type", "application/json")
            .header("trakt-api-version", "2")
            .header("trakt-api-key", clientId)
            .build()

        runCatching {
            okHttpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val parsedErr = runCatching {
                        json.decodeFromString<TraktTokenResponse>(rawBody)
                    }.getOrNull()
                    val msg = parsedErr?.errorDescription
                        ?: parsedErr?.error
                        ?: "Trakt token exchange failed (HTTP ${response.code})"
                    error(msg)
                }
                json.decodeFromString<TraktTokenResponse>(rawBody)
            }
        }.onSuccess { tokenRes ->
            if (tokenRes.accessToken.isBlank()) {
                _sessionState.value = _sessionState.value.copy(
                    isSigningIn = false,
                    errorMessage = "Trakt returned an empty access token.",
                )
                return
            }
            val user = fetchTraktUser(tokenRes.accessToken, clientId)
            val expiresAtMs = if (tokenRes.expiresInSeconds > 0L) {
                System.currentTimeMillis() + tokenRes.expiresInSeconds * 1000L
            } else {
                0L
            }
            context.traktStore.edit { prefs ->
                prefs[KEY_ACCESS_TOKEN] = tokenRes.accessToken
                prefs[KEY_REFRESH_TOKEN] = tokenRes.refreshToken
                prefs[KEY_EXPIRES_AT_MS] = expiresAtMs
                prefs[KEY_USERNAME] = user?.username.orEmpty()
                prefs[KEY_DISPLAY_NAME] = user?.name.orEmpty()
                prefs.remove(KEY_PENDING_VERIFIER)
                prefs.remove(KEY_PENDING_STATE)
            }
            _sessionState.value = TraktSessionState(
                isConfigured = true,
                isConnected = true,
                isSigningIn = false,
                username = user?.username.orEmpty(),
                displayName = user?.name.orEmpty(),
                errorMessage = null,
            )
        }.onFailure { err ->
            appLogger.e(TAG, "Trakt token exchange failed", err)
            _sessionState.value = _sessionState.value.copy(
                isSigningIn = false,
                errorMessage = err.message ?: "Trakt login failed",
            )
        }
    }

    private fun fetchTraktUser(accessToken: String, clientId: String): TraktUserResponse? =
        runCatching {
            val req = Request.Builder()
                .url("https://api.trakt.tv/users/me")
                .get()
                .header("Authorization", "Bearer $accessToken")
                .header("trakt-api-version", "2")
                .header("trakt-api-key", clientId)
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) null else json.decodeFromString<TraktUserResponse>(body)
            }
        }.getOrNull()

    fun disconnect() {
        scope.launch {
            context.traktStore.edit { it.clear() }
            _sessionState.value = TraktSessionState(
                isConfigured = BuildConfig.TRAKT_CLIENT_ID.isNotBlank(),
                isConnected = false,
            )
        }
    }

    companion object {
        private const val TAG = "TraktAuthRepository"
        const val REDIRECT_SCHEME = "aperture"
        const val REDIRECT_HOST = "trakt"
        const val REDIRECT_URI = "$REDIRECT_SCHEME://$REDIRECT_HOST/callback"

        private val KEY_ACCESS_TOKEN = stringPreferencesKey("access_token")
        private val KEY_REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        private val KEY_EXPIRES_AT_MS = longPreferencesKey("expires_at_ms")
        private val KEY_USERNAME = stringPreferencesKey("username")
        private val KEY_DISPLAY_NAME = stringPreferencesKey("display_name")
        private val KEY_PENDING_VERIFIER = stringPreferencesKey("pending_verifier")
        private val KEY_PENDING_STATE = stringPreferencesKey("pending_state")

        internal fun generateRandomUrlSafe(byteCount: Int): String {
            val bytes = ByteArray(byteCount)
            SecureRandom().nextBytes(bytes)
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }

        internal fun sha256Base64Url(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(input.toByteArray(Charsets.US_ASCII))
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
        }

        internal fun buildAuthorizeUrl(
            clientId: String,
            redirectUri: String,
            state: String,
            codeChallenge: String,
        ): String = Uri.parse("https://trakt.tv/oauth/authorize")
            .buildUpon()
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("redirect_uri", redirectUri)
            .appendQueryParameter("state", state)
            .appendQueryParameter("code_challenge", codeChallenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .build()
            .toString()
    }
}
