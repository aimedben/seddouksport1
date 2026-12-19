package com.vivid.feature.streaming.youtube

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationClient
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.Parameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Official Android Google OAuth 2.0 scope authorization backed by Play Services
 * [AuthorizationClient]. Requests only the minimum YouTube Data API v3 scope
 * (`https://www.googleapis.com/auth/youtube`), never stores client secrets, and
 * never logs access tokens.
 */
@Singleton
class GoogleAuthorizationYouTubeAuthClient @Inject constructor(
    @ApplicationContext private val context: Context,
    private val httpClient: HttpClient,
) : YouTubeAuthClient {

    internal var clientProvider: () -> AuthorizationClient = { Identity.getAuthorizationClient(context) }
    internal var playServicesAvailable: () -> Boolean = {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
    }
    internal var timeSourceMs: () -> Long = { System.currentTimeMillis() }

    private var lastAccount: android.accounts.Account? = null

    override suspend fun authorize(): YouTubeAuthOutcome {
        if (!playServicesAvailable()) {
            return YouTubeAuthOutcome.Failed(YouTubeError.PlayServicesUnavailable)
        }
        return try {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(YOUTUBE_SCOPE))
                .build()
            val result = clientProvider().authorize(request).awaitResult()
            mapAuthorizationResult(result)
        } catch (ce: CancellationException) {
            throw ce
        } catch (apiEx: ApiException) {
            Timber.w("YouTube OAuth authorize failed with statusCode=%d", apiEx.statusCode)
            YouTubeAuthOutcome.Failed(mapApiException(apiEx))
        } catch (error: Exception) {
            Timber.w("YouTube OAuth authorize failed: %s", error.javaClass.simpleName)
            YouTubeAuthOutcome.Failed(
                YouTubeError.AuthorizationFailed(
                    reason = "Google authorization failed: ${error.localizedMessage ?: error.javaClass.simpleName}",
                ),
            )
        }
    }

    override suspend fun handleConsentResult(data: Intent?): YouTubeAuthOutcome {
        if (data == null) {
            return YouTubeAuthOutcome.Failed(YouTubeError.AuthCancelled)
        }
        return try {
            val result = clientProvider().getAuthorizationResultFromIntent(data)
            mapAuthorizationResult(result)
        } catch (ce: CancellationException) {
            throw ce
        } catch (apiEx: ApiException) {
            Timber.w("YouTube OAuth consent result failed with statusCode=%d", apiEx.statusCode)
            YouTubeAuthOutcome.Failed(mapApiException(apiEx))
        } catch (error: Exception) {
            Timber.w("YouTube OAuth consent parsing failed: %s", error.javaClass.simpleName)
            YouTubeAuthOutcome.Failed(
                YouTubeError.AuthorizationFailed(
                    reason = "Could not complete Google authorization: ${error.localizedMessage ?: error.javaClass.simpleName}",
                ),
            )
        }
    }

    override suspend fun clearCachedToken(accessToken: String) {
        if (accessToken.isBlank()) return
        runCatching {
            val req = ClearTokenRequest.builder().setToken(accessToken).build()
            clientProvider().clearToken(req).awaitResult()
        }.onFailure { error ->
            if (error is CancellationException) throw error
            Timber.w("Failed to clear cached YouTube OAuth token: %s", error.javaClass.simpleName)
        }
    }

    override suspend fun revokeAccess(accessToken: String?) {
        val client = runCatching { clientProvider() }.getOrNull()
        if (!accessToken.isNullOrBlank()) {
            clearCachedToken(accessToken)
            // RFC 7009 token revocation over HTTPS with form-encoded body (not URL query params).
            runCatching {
                httpClient.post(OAUTH_REVOKE_ENDPOINT) {
                    setBody(FormDataContent(Parameters.build { append("token", accessToken) }))
                }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                Timber.w("OAuth token revocation HTTP request failed: %s", error.javaClass.simpleName)
            }
        }
        val account = lastAccount
        if (client != null && account != null) {
            runCatching {
                val revokeReq = RevokeAccessRequest.builder()
                    .setScopes(listOf(YOUTUBE_SCOPE))
                    .setAccount(account)
                    .build()
                client.revokeAccess(revokeReq).awaitResult()
            }.onFailure { error ->
                if (error is CancellationException) throw error
                Timber.w("Play Services revokeAccess failed: %s", error.javaClass.simpleName)
            }
        }
        lastAccount = null
    }

    private fun mapAuthorizationResult(result: AuthorizationResult): YouTubeAuthOutcome {
        val signInAccount = runCatching { result.toGoogleSignInAccount() }.getOrNull()
        signInAccount?.account?.let { lastAccount = it }
        val email = signInAccount?.email?.takeIf { it.isNotBlank() }

        if (result.hasResolution()) {
            val pendingIntent = result.pendingIntent
                ?: return YouTubeAuthOutcome.Failed(
                    YouTubeError.AuthorizationFailed(
                        reason = "Google requested additional consent, but returned no authorization dialog.",
                    ),
                )
            return YouTubeAuthOutcome.NeedsUserConsent(pendingIntent.intentSender)
        }

        val token = result.accessToken?.trim().orEmpty()
        if (token.isEmpty()) {
            return YouTubeAuthOutcome.Failed(
                YouTubeError.AuthorizationFailed(
                    reason = "Google account was selected, but no YouTube OAuth access token was returned. " +
                        "Verify your OAuth consent screen and Android client SHA-1 in Google Cloud Console.",
                ),
            )
        }

        val granted = result.grantedScopes.orEmpty()
        val hasYouTubeScope = granted.any { it.trim().equals(SCOPE_YOUTUBE, ignoreCase = true) }
        if (!hasYouTubeScope) {
            Timber.w("YouTube OAuth scope missing from grantedScopes (count=%d)", granted.size)
            return YouTubeAuthOutcome.Failed(
                YouTubeError.AuthorizationFailed(
                    reason = "YouTube permission ($SCOPE_YOUTUBE) was not granted. Please allow access and try again.",
                ),
            )
        }

        val ttlMs = extractExpiresInMillis(result) ?: DEFAULT_ACCESS_TOKEN_TTL_MS
        val expiresAt = timeSourceMs() + ttlMs
        return YouTubeAuthOutcome.Authorized(
            accessToken = token,
            expiresAtEpochMs = expiresAt,
            accountEmail = email,
        )
    }

    private fun extractExpiresInMillis(result: AuthorizationResult): Long? = runCatching {
        val params = result.tokenResponseParams ?: return@runCatching null
        val seconds = when {
            params.containsKey("expires_in") -> {
                params.getLong("expires_in", -1L).takeIf { it > 0L }
                    ?: params.getInt("expires_in", -1).takeIf { it > 0 }?.toLong()
                    ?: params.getString("expires_in")?.toLongOrNull()?.takeIf { it > 0L }
            }
            else -> null
        } ?: return@runCatching null
        seconds * 1_000L
    }.getOrNull()

    private fun mapApiException(apiEx: ApiException): YouTubeError = when (apiEx.statusCode) {
        CommonStatusCodes.CANCELED,
        Activity.RESULT_CANCELED,
        16, // Identity canceled
        -> YouTubeError.AuthCancelled
        CommonStatusCodes.NETWORK_ERROR -> YouTubeError.NetworkError("Google Play Services network error (${apiEx.statusCode}).")
        CommonStatusCodes.SERVICE_VERSION_UPDATE_REQUIRED,
        CommonStatusCodes.SERVICE_DISABLED,
        -> YouTubeError.PlayServicesUnavailable
        CommonStatusCodes.DEVELOPER_ERROR -> YouTubeError.AuthorizationFailed(
            reason = "Google OAuth configuration error (code 10 / DEVELOPER_ERROR). " +
                "Verify package name com.sportslivestudio.app, signing SHA-1, and OAuth consent screen in Google Cloud Console.",
            statusCode = apiEx.statusCode,
        )
        CommonStatusCodes.SIGN_IN_REQUIRED -> YouTubeError.AuthorizationFailed(
            reason = "Google sign-in is required on this device (code 4).",
            statusCode = apiEx.statusCode,
        )
        CommonStatusCodes.INVALID_ACCOUNT -> YouTubeError.AuthorizationFailed(
            reason = "The selected Google account is invalid or unavailable (code 5).",
            statusCode = apiEx.statusCode,
        )
        else -> YouTubeError.AuthorizationFailed(
            reason = "Google authorization failed (code ${apiEx.statusCode}${apiEx.statusMessage?.let { ": $it" }.orEmpty()}).",
            statusCode = apiEx.statusCode,
        )
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exc ->
            if (cont.isActive) cont.resumeWithException(exc)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }

    companion object {
        const val SCOPE_YOUTUBE = "https://www.googleapis.com/auth/youtube"
        val YOUTUBE_SCOPE = Scope(SCOPE_YOUTUBE)
        private const val OAUTH_REVOKE_ENDPOINT = "https://oauth2.googleapis.com/revoke"
        private const val DEFAULT_ACCESS_TOKEN_TTL_MS = 55 * 60 * 1_000L
    }
}
