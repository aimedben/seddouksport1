package com.vivid.feature.streaming.youtube

import android.content.Intent
import android.content.IntentSender
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

data class YouTubeAuthState(
    val phase: YouTubeAuthPhase = YouTubeAuthPhase.DISCONNECTED,
    val isAuthenticating: Boolean = false,
    val session: YouTubeAuthSession? = null,
    val pendingConsentIntent: IntentSender? = null,
    val error: YouTubeError? = null,
) {
    val isConnected: Boolean
        get() = phase == YouTubeAuthPhase.CONNECTED &&
            session != null &&
            session.accessToken.isNotBlank() &&
            session.channels.isNotEmpty()
}

/**
 * Manages YouTube OAuth session state, encrypted persistence, channel
 * discovery via `channels.list(part=snippet, mine=true)`, disconnect/revoke,
 * and transparent token refresh + 401 retry.
 *
 * Single source of truth: an account only enters [YouTubeAuthPhase.CONNECTED]
 * after a valid OAuth access token is obtained AND `channels.list(mine=true)`
 * succeeds with at least one YouTube channel.
 */
@Singleton
class YouTubeAuthManager @Inject constructor(
    private val authClient: YouTubeAuthClient,
    private val tokenStore: YouTubeTokenStore,
    private val api: YouTubeLiveApi,
) {
    internal var timeSourceMs: () -> Long = { System.currentTimeMillis() }

    private val authMutex = Mutex()
    private val _state = MutableStateFlow(YouTubeAuthState())
    val state: StateFlow<YouTubeAuthState> = _state.asStateFlow()

    suspend fun restoreSession() = authMutex.withLock {
        val stored = tokenStore.read()
        if (stored == null || stored.accessToken.isBlank() || stored.channels.isEmpty()) {
            _state.value = YouTubeAuthState(phase = YouTubeAuthPhase.DISCONNECTED)
            return@withLock
        }
        val now = timeSourceMs()
        if (stored.isExpired(now)) {
            _state.value = YouTubeAuthState(
                phase = YouTubeAuthPhase.TOKEN_EXPIRED,
                session = stored,
                error = YouTubeError.TokenExpired,
            )
        } else {
            _state.value = YouTubeAuthState(
                phase = YouTubeAuthPhase.CONNECTED,
                session = stored,
            )
        }
    }

    suspend fun connect() = authMutex.withLock {
        _state.value = _state.value.copy(
            phase = YouTubeAuthPhase.AUTHENTICATING,
            isAuthenticating = true,
            error = null,
            pendingConsentIntent = null,
        )
        when (val outcome = authClient.authorize()) {
            is YouTubeAuthOutcome.Authorized ->
                completeAuthorization(outcome.accessToken, outcome.expiresAtEpochMs, outcome.accountEmail)
            is YouTubeAuthOutcome.NeedsUserConsent -> {
                _state.value = _state.value.copy(
                    phase = YouTubeAuthPhase.AWAITING_CONSENT,
                    isAuthenticating = false,
                    pendingConsentIntent = outcome.intentSender,
                    error = null,
                )
            }
            is YouTubeAuthOutcome.Failed -> {
                _state.value = _state.value.copy(
                    phase = if (outcome.error is YouTubeError.AuthCancelled) {
                        YouTubeAuthPhase.DISCONNECTED
                    } else {
                        YouTubeAuthPhase.AUTHORIZATION_FAILED
                    },
                    isAuthenticating = false,
                    error = outcome.error,
                )
            }
        }
    }

    suspend fun onConsentResult(resultOk: Boolean, data: Intent?) = authMutex.withLock {
        _state.value = _state.value.copy(pendingConsentIntent = null)
        if (data == null) {
            val error = if (resultOk) {
                YouTubeError.AuthorizationFailed("Google authorization returned an empty result.")
            } else {
                YouTubeError.AuthCancelled
            }
            _state.value = _state.value.copy(
                phase = if (resultOk) YouTubeAuthPhase.AUTHORIZATION_FAILED else YouTubeAuthPhase.DISCONNECTED,
                isAuthenticating = false,
                error = error,
            )
            return@withLock
        }
        _state.value = _state.value.copy(
            phase = YouTubeAuthPhase.AUTHENTICATING,
            isAuthenticating = true,
            error = null,
        )
        when (val outcome = authClient.handleConsentResult(data)) {
            is YouTubeAuthOutcome.Authorized ->
                completeAuthorization(outcome.accessToken, outcome.expiresAtEpochMs, outcome.accountEmail)
            is YouTubeAuthOutcome.NeedsUserConsent -> {
                _state.value = _state.value.copy(
                    phase = YouTubeAuthPhase.AWAITING_CONSENT,
                    isAuthenticating = false,
                    pendingConsentIntent = outcome.intentSender,
                    error = null,
                )
            }
            is YouTubeAuthOutcome.Failed -> {
                _state.value = _state.value.copy(
                    phase = if (outcome.error is YouTubeError.AuthCancelled) {
                        YouTubeAuthPhase.DISCONNECTED
                    } else {
                        YouTubeAuthPhase.AUTHORIZATION_FAILED
                    },
                    isAuthenticating = false,
                    error = outcome.error,
                )
            }
        }
    }

    fun consumePendingConsentIntent() {
        if (_state.value.pendingConsentIntent != null) {
            _state.value = _state.value.copy(pendingConsentIntent = null)
        }
    }

    fun clearError() {
        val current = _state.value
        if (current.error != null) {
            _state.value = current.copy(
                phase = when {
                    current.phase == YouTubeAuthPhase.AUTHORIZATION_FAILED -> YouTubeAuthPhase.DISCONNECTED
                    else -> current.phase
                },
                error = null,
            )
        }
    }

    suspend fun selectChannel(channelId: String) {
        val current = _state.value.session ?: return
        if (current.channels.none { it.id == channelId }) return
        tokenStore.selectChannel(channelId)
        _state.value = _state.value.copy(session = current.copy(selectedChannelId = channelId))
    }

    suspend fun disconnect() = authMutex.withLock {
        val existingToken = _state.value.session?.accessToken ?: tokenStore.read()?.accessToken
        runCatching { authClient.revokeAccess(existingToken) }
        tokenStore.clear()
        _state.value = YouTubeAuthState(phase = YouTubeAuthPhase.DISCONNECTED)
    }

    /**
     * Executes [block] with a valid OAuth access token.
     *
     * - Refreshes silently via [YouTubeAuthClient.authorize] if the stored
     *   token is expired (within a 60s safety window).
     * - If YouTube returns HTTP 401 (`YouTubeError.TokenExpired`), clears the
     *   cached Play Services token, attempts one silent re-authorization,
     *   persists the new token, and retries [block] once.
     */
    suspend fun <T> withValidToken(
        block: suspend (accessToken: String) -> YouTubeApiResult<T>,
    ): YouTubeApiResult<T> {
        val currentToken = resolveOrRefreshToken(forceRefresh = false)
            ?: return YouTubeApiResult.Failure(_state.value.error ?: YouTubeError.AuthorizationRequired)

        val firstAttempt = block(currentToken)
        if (firstAttempt !is YouTubeApiResult.Failure || firstAttempt.error !is YouTubeError.TokenExpired) {
            return firstAttempt
        }

        // Token was rejected with HTTP 401: evict stale cached token and retry once.
        authClient.clearCachedToken(currentToken)
        val refreshedToken = resolveOrRefreshToken(forceRefresh = true)
            ?: return YouTubeApiResult.Failure(_state.value.error ?: YouTubeError.TokenExpired)

        return block(refreshedToken)
    }

    private suspend fun resolveOrRefreshToken(forceRefresh: Boolean): String? = authMutex.withLock {
        val stored = _state.value.session ?: tokenStore.read()
        val now = timeSourceMs()
        if (!forceRefresh && stored != null && !stored.isExpired(now)) {
            if (_state.value.session == null || _state.value.phase != YouTubeAuthPhase.CONNECTED) {
                _state.value = _state.value.copy(
                    phase = YouTubeAuthPhase.CONNECTED,
                    session = stored,
                    error = null,
                )
            }
            return@withLock stored.accessToken
        }

        when (val outcome = authClient.authorize()) {
            is YouTubeAuthOutcome.Authorized -> {
                val updated = stored?.copy(
                    accessToken = outcome.accessToken,
                    expiresAtEpochMs = outcome.expiresAtEpochMs,
                    accountEmail = outcome.accountEmail ?: stored.accountEmail,
                )
                if (updated != null) {
                    tokenStore.updateToken(outcome.accessToken, outcome.expiresAtEpochMs)
                    _state.value = _state.value.copy(
                        phase = YouTubeAuthPhase.CONNECTED,
                        session = updated,
                        pendingConsentIntent = null,
                        error = null,
                    )
                }
                outcome.accessToken
            }
            is YouTubeAuthOutcome.NeedsUserConsent -> {
                _state.value = _state.value.copy(
                    phase = YouTubeAuthPhase.AWAITING_CONSENT,
                    pendingConsentIntent = outcome.intentSender,
                    error = YouTubeError.TokenExpired,
                )
                null
            }
            is YouTubeAuthOutcome.Failed -> {
                _state.value = _state.value.copy(
                    phase = if (forceRefresh) YouTubeAuthPhase.TOKEN_EXPIRED else YouTubeAuthPhase.AUTHORIZATION_FAILED,
                    error = outcome.error,
                )
                null
            }
        }
    }

    private suspend fun completeAuthorization(
        accessToken: String,
        expiresAtEpochMs: Long,
        accountEmail: String?,
    ) {
        _state.value = _state.value.copy(
            phase = YouTubeAuthPhase.LOADING_CHANNEL,
            isAuthenticating = true,
            pendingConsentIntent = null,
            error = null,
        )
        when (val channelsResult = api.getMyChannels(accessToken)) {
            is YouTubeApiResult.Success -> {
                val channels = channelsResult.data
                if (channels.isEmpty()) {
                    _state.value = _state.value.copy(
                        phase = YouTubeAuthPhase.AUTHORIZATION_FAILED,
                        isAuthenticating = false,
                        session = null,
                        error = YouTubeError.NoYouTubeChannel,
                    )
                    return
                }
                val previousSelected = _state.value.session?.selectedChannelId
                    ?: tokenStore.read()?.selectedChannelId
                val selectedId = channels.firstOrNull { it.id == previousSelected }?.id ?: channels.first().id
                val newSession = YouTubeAuthSession(
                    accessToken = accessToken,
                    expiresAtEpochMs = expiresAtEpochMs,
                    channels = channels,
                    selectedChannelId = selectedId,
                    accountEmail = accountEmail,
                )
                tokenStore.save(newSession)
                _state.value = YouTubeAuthState(
                    phase = YouTubeAuthPhase.CONNECTED,
                    isAuthenticating = false,
                    session = newSession,
                    pendingConsentIntent = null,
                    error = null,
                )
            }
            is YouTubeApiResult.Failure -> {
                val error = channelsResult.error
                if (error is YouTubeError.TokenExpired) {
                    runCatching { authClient.clearCachedToken(accessToken) }
                }
                _state.value = _state.value.copy(
                    phase = if (error is YouTubeError.TokenExpired) {
                        YouTubeAuthPhase.TOKEN_EXPIRED
                    } else {
                        YouTubeAuthPhase.AUTHORIZATION_FAILED
                    },
                    isAuthenticating = false,
                    session = null,
                    error = error,
                )
            }
        }
    }
}
