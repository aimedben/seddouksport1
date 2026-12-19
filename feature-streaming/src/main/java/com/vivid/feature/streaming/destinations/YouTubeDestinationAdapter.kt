package com.vivid.feature.streaming.destinations

import android.content.Intent
import com.vivid.feature.streaming.StreamingEngine
import com.vivid.feature.streaming.youtube.YouTubeAuthManager
import com.vivid.feature.streaming.youtube.YouTubeAuthPhase
import com.vivid.feature.streaming.youtube.YouTubeError
import com.vivid.feature.streaming.youtube.YouTubeLiveCoordinator
import com.vivid.feature.streaming.youtube.YouTubeLiveStatus
import com.vivid.feature.streaming.youtube.YouTubeLiveUiState
import com.vivid.feature.streaming.youtube.buildYouTubeWatchUrl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class YouTubeDestinationAdapter @Inject constructor(
    private val authManager: YouTubeAuthManager,
    private val coordinator: YouTubeLiveCoordinator,
    private val engine: StreamingEngine,
    scope: CoroutineScope,
) : LiveDestinationAdapter {

    override val platform: LivePlatform = LivePlatform.YOUTUBE

    private var lastTitle: String = ""
    private var lastWatchUrl: String? = null

    override val destinationState: StateFlow<DestinationUiState> = combine(
        coordinator.uiState,
        authManager.state,
    ) { live, auth ->
        val connState = when {
            auth.phase == YouTubeAuthPhase.AUTHENTICATING ||
                auth.phase == YouTubeAuthPhase.LOADING_CHANNEL ||
                auth.isAuthenticating ||
                live.status == YouTubeLiveStatus.AUTHENTICATING -> DestinationConnectionState.CONNECTING
            auth.phase == YouTubeAuthPhase.AWAITING_CONSENT ||
                auth.pendingConsentIntent != null -> DestinationConnectionState.AUTH_PENDING
            auth.phase == YouTubeAuthPhase.CONNECTED && auth.isConnected -> DestinationConnectionState.CONNECTED
            auth.phase == YouTubeAuthPhase.TOKEN_EXPIRED ||
                auth.phase == YouTubeAuthPhase.AUTHORIZATION_FAILED ||
                live.error != null ||
                auth.error != null -> DestinationConnectionState.ERROR
            else -> DestinationConnectionState.NOT_CONNECTED
        }
        val channel = auth.session?.selectedChannel ?: live.selectedChannel
        val targetList = auth.session?.channels?.ifEmpty { null } ?: live.channels
        DestinationUiState(
            platform = LivePlatform.YOUTUBE,
            connectionState = connState,
            accountName = channel?.title,
            accountHandle = channel?.handle,
            accountAvatarUrl = channel?.thumbnailUrl,
            targets = targetList.map { ch ->
                DestinationTarget(
                    id = ch.id,
                    name = ch.title,
                    subtitle = ch.handle,
                    avatarUrl = ch.thumbnailUrl,
                )
            },
            selectedTargetId = channel?.id,
            errorMessage = (live.error ?: auth.error)?.let(::describeError),
            requiresManualRtmpConfig = false,
            supportsTitleAndPrivacy = true,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = DestinationUiState(platform = LivePlatform.YOUTUBE),
    )

    override val broadcastStatus: StateFlow<ActiveBroadcastStatus> =
        coordinator.uiState.combine(engine.streamStartedAtMs) { live, _ ->
            mapActiveStatus(live)
        }.stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = ActiveBroadcastStatus(platform = LivePlatform.YOUTUBE),
        )

    private fun mapActiveStatus(live: YouTubeLiveUiState): ActiveBroadcastStatus {
        val phase = when (live.status) {
            YouTubeLiveStatus.DISCONNECTED,
            YouTubeLiveStatus.AUTHENTICATING,
            YouTubeLiveStatus.CONNECTED,
            -> BroadcastLifecyclePhase.IDLE
            YouTubeLiveStatus.PREPARING_BROADCAST -> BroadcastLifecyclePhase.PREPARING_PLATFORM
            YouTubeLiveStatus.CONNECTING_ENCODER -> BroadcastLifecyclePhase.CONNECTING_ENCODER
            YouTubeLiveStatus.SENDING_VIDEO,
            YouTubeLiveStatus.YOUTUBE_RECEIVING_VIDEO,
            -> BroadcastLifecyclePhase.WAITING_FOR_PLATFORM
            YouTubeLiveStatus.LIVE -> BroadcastLifecyclePhase.LIVE
            YouTubeLiveStatus.RECONNECTING -> BroadcastLifecyclePhase.RECONNECTING
            YouTubeLiveStatus.ERROR -> if (live.activeSession != null) BroadcastLifecyclePhase.ERROR else BroadcastLifecyclePhase.IDLE
        }
        val watch = live.activeSession?.watchUrl ?: lastWatchUrl
        if (live.activeSession != null) {
            lastTitle = live.activeSession.title
            lastWatchUrl = live.activeSession.watchUrl
        }
        return ActiveBroadcastStatus(
            platform = LivePlatform.YOUTUBE,
            phase = phase,
            title = live.activeSession?.title ?: live.config.title,
            watchUrl = watch,
            viewerCount = null,
            measuredBitrateKbps = live.measuredBitrateKbps,
            configuredBitrateKbps = engine.bitrateDiagnostics.value?.targetKbps
                ?: engine.activeEncoder.value?.preset?.videoBitrateKbps,
            fps = engine.measuredEncoderFps.value ?: engine.activeEncoder.value?.fps,
            keyframeIntervalSec = 2,
            reconnectAttempt = live.reconnectAttempt,
            maxReconnectAttempts = live.maxReconnectAttempts,
            statusDetail = when (live.status) {
                YouTubeLiveStatus.PREPARING_BROADCAST -> "Création du direct YouTube…"
                YouTubeLiveStatus.CONNECTING_ENCODER -> "Connexion encodeur RTMPS…"
                YouTubeLiveStatus.SENDING_VIDEO -> "Envoi vidéo vers YouTube…"
                YouTubeLiveStatus.YOUTUBE_RECEIVING_VIDEO -> "YouTube reçoit la vidéo…"
                YouTubeLiveStatus.LIVE -> "Diffusion en direct sur YouTube (latence faible)"
                YouTubeLiveStatus.RECONNECTING -> "Reconnexion (${live.reconnectAttempt}/${live.maxReconnectAttempts})…"
                else -> null
            },
            errorMessage = live.error?.let(::describeError),
        )
    }

    override suspend fun connect(): ConnectOutcome {
        authManager.connect()
        return outcomeFromAuthState()
    }

    override suspend fun onGoogleConsentResult(resultOk: Boolean, data: Intent?): ConnectOutcome {
        authManager.onConsentResult(resultOk, data)
        return outcomeFromAuthState()
    }

    private fun outcomeFromAuthState(): ConnectOutcome {
        val auth = authManager.state.value
        val consent = auth.pendingConsentIntent
        return when {
            consent != null -> ConnectOutcome.NeedsGoogleConsentIntent(consent)
            auth.isConnected -> ConnectOutcome.Connected
            auth.error != null -> ConnectOutcome.Failed(describeError(auth.error))
            else -> ConnectOutcome.Failed("Google authorization was not completed.")
        }
    }

    override suspend fun disconnect() {
        coordinator.disconnectAccount()
        lastWatchUrl = null
    }

    override suspend fun selectTarget(targetId: String) {
        coordinator.selectChannel(targetId)
    }

    override suspend fun startBroadcast(config: BroadcastFormConfig): BroadcastStartResult {
        lastTitle = config.title.trim()
        coordinator.updateTitle(lastTitle)
        coordinator.updateDescription(config.description.trim())
        coordinator.updatePrivacy(config.privacy.toYouTubePrivacy())
        coordinator.updateResolution(config.quality.toYouTubeResolution())
        coordinator.updateFrameRate(config.quality.toYouTubeFrameRate())
        coordinator.updateOrientation(config.orientation)

        val started = coordinator.startLiveInternal()
        return if (started) {
            val url = coordinator.uiState.value.activeSession?.let { buildYouTubeWatchUrl(it.broadcastId) }
            lastWatchUrl = url
            BroadcastStartResult.Started(watchUrl = url)
        } else {
            val reason = coordinator.uiState.value.error?.let(::describeError)
                ?: "Could not start YouTube broadcast."
            BroadcastStartResult.Failed(reason)
        }
    }

    override suspend fun stopBroadcast(): Result<BroadcastEndedSummary> {
        val active = coordinator.uiState.value.activeSession
        val startedAt = engine.streamStartedAtMs.value
        val durationSec = if (startedAt != null) ((engine.timeSource() - startedAt).coerceAtLeast(0L) / 1000L) else 0L
        val title = active?.title ?: lastTitle
        val watchUrl = active?.watchUrl ?: lastWatchUrl
        coordinator.stopLiveInternal()
        val notice = coordinator.uiState.value.completionNotice?.let(::describeError)
        return Result.success(
            BroadcastEndedSummary(
                platform = LivePlatform.YOUTUBE,
                title = title,
                durationSeconds = durationSec,
                watchUrl = watchUrl,
                notice = notice,
            ),
        )
    }

    override fun clearError() {
        coordinator.clearError()
        authManager.clearError()
    }

    companion object {
        internal fun describeError(error: YouTubeError): String = when (error) {
            is YouTubeError.AuthCancelled -> "Google sign-in was cancelled."
            is YouTubeError.AuthorizationRequired -> "Please connect your Google account first."
            is YouTubeError.AuthorizationFailed -> error.reason
            is YouTubeError.TokenExpired -> "Your YouTube authorization expired. Please reconnect."
            is YouTubeError.PlayServicesUnavailable -> "Google Play Services are required for YouTube sign-in."
            is YouTubeError.NoYouTubeChannel -> "This Google account has no YouTube channel."
            is YouTubeError.LiveStreamingNotEnabled -> error.detail ?: "Live streaming is not enabled on this YouTube channel."
            is YouTubeError.QuotaExceeded -> "YouTube API quota exceeded. Please try again later."
            is YouTubeError.MissingBroadcastTitle -> "Please enter a broadcast title."
            is YouTubeError.NetworkError -> error.detail ?: "Network error communicating with YouTube."
            is YouTubeError.ApiError -> error.detail ?: error.reason ?: "YouTube API error (${error.httpCode})."
            is YouTubeError.EncoderError -> error.detail ?: "Streaming encoder failed to connect."
            is YouTubeError.BroadcastTransitionFailed -> error.detail ?: "Could not transition broadcast to LIVE."
            is YouTubeError.InvalidIngestionInfo -> "YouTube did not return a valid RTMPS ingestion URL."
        }
    }
}
