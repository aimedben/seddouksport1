package com.vivid.feature.streaming.destinations

import android.content.Intent
import android.content.IntentSender
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * User-visible feedback event for destination actions and broadcast lifecycle.
 * Every asynchronous button action emits either loading, success, or error state.
 */
data class BroadcastFeedback(
    val message: String,
    val isError: Boolean,
    val id: Long,
)

/**
 * Central MVVM coordinator for Sports Live Studio's destination selector,
 * account connection, live configuration, active broadcast status, and
 * broadcast-ended summary.
 *
 * Delegates all actual OAuth, API calls, and RTMP/RTMPS transmission to the
 * injected [LiveDestinationAdapter] implementations — zero fake states.
 */
@HiltViewModel
class LiveBroadcastViewModel @Inject constructor(
    youtubeAdapter: YouTubeDestinationAdapter,
    facebookAdapter: FacebookDestinationAdapter,
    instagramAdapter: InstagramDestinationAdapter,
    tiktokAdapter: TikTokDestinationAdapter,
) : ViewModel() {

    private val adapters: Map<LivePlatform, LiveDestinationAdapter> = mapOf(
        LivePlatform.YOUTUBE to youtubeAdapter,
        LivePlatform.FACEBOOK to facebookAdapter,
        LivePlatform.INSTAGRAM to instagramAdapter,
        LivePlatform.TIKTOK to tiktokAdapter,
    )

    val orderedPlatforms: List<LivePlatform> = listOf(
        LivePlatform.YOUTUBE,
        LivePlatform.FACEBOOK,
        LivePlatform.INSTAGRAM,
        LivePlatform.TIKTOK,
    )

    val destinations: StateFlow<Map<LivePlatform, DestinationUiState>> = combine(
        youtubeAdapter.destinationState,
        facebookAdapter.destinationState,
        instagramAdapter.destinationState,
        tiktokAdapter.destinationState,
    ) { yt, fb, ig, tt ->
        linkedMapOf(
            LivePlatform.YOUTUBE to yt,
            LivePlatform.FACEBOOK to fb,
            LivePlatform.INSTAGRAM to ig,
            LivePlatform.TIKTOK to tt,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = orderedPlatforms.associateWith { adapters.getValue(it).destinationState.value },
    )

    val activeBroadcast: StateFlow<ActiveBroadcastStatus?> = combine(
        youtubeAdapter.broadcastStatus,
        facebookAdapter.broadcastStatus,
        instagramAdapter.broadcastStatus,
        tiktokAdapter.broadcastStatus,
    ) { yt, fb, ig, tt ->
        listOf(yt, fb, ig, tt).firstOrNull { status ->
            status.phase != BroadcastLifecyclePhase.IDLE &&
                status.phase != BroadcastLifecyclePhase.ENDED
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = null,
    )

    private val _selectedPlatform = MutableStateFlow<LivePlatform?>(null)
    val selectedPlatform: StateFlow<LivePlatform?> = _selectedPlatform.asStateFlow()

    private val _connectingPlatform = MutableStateFlow<LivePlatform?>(null)
    val connectingPlatform: StateFlow<LivePlatform?> = _connectingPlatform.asStateFlow()

    private val _isStartingBroadcast = MutableStateFlow(false)
    val isStartingBroadcast: StateFlow<Boolean> = _isStartingBroadcast.asStateFlow()

    private val _isStoppingBroadcast = MutableStateFlow(false)
    val isStoppingBroadcast: StateFlow<Boolean> = _isStoppingBroadcast.asStateFlow()

    private val _pendingGoogleConsent = MutableStateFlow<IntentSender?>(null)
    val pendingGoogleConsent: StateFlow<IntentSender?> = _pendingGoogleConsent.asStateFlow()

    private val _pendingBrowserOAuthUrl = MutableStateFlow<String?>(null)
    val pendingBrowserOAuthUrl: StateFlow<String?> = _pendingBrowserOAuthUrl.asStateFlow()

    private val _pendingRtmpConfigPlatform = MutableStateFlow<LivePlatform?>(null)
    val pendingRtmpConfigPlatform: StateFlow<LivePlatform?> = _pendingRtmpConfigPlatform.asStateFlow()

    private val _lastEndedSummary = MutableStateFlow<BroadcastEndedSummary?>(null)
    val lastEndedSummary: StateFlow<BroadcastEndedSummary?> = _lastEndedSummary.asStateFlow()

    private val _feedback = MutableStateFlow<BroadcastFeedback?>(null)
    val feedback: StateFlow<BroadcastFeedback?> = _feedback.asStateFlow()

    private var feedbackCounter = 0L

    fun selectPlatform(platform: LivePlatform) {
        _selectedPlatform.value = platform
        adapters.getValue(platform).clearError()
    }

    fun clearSelectedPlatform() {
        _selectedPlatform.value = null
    }

    fun connectPlatform(platform: LivePlatform) {
        if (_connectingPlatform.value != null) return
        val adapter = adapters.getValue(platform)
        adapter.clearError()
        _connectingPlatform.value = platform
        viewModelScope.launch {
            try {
                when (val outcome = adapter.connect()) {
                    is ConnectOutcome.Connected -> {
                        _selectedPlatform.value = platform
                        emitFeedback("${displayName(platform)} connecté", isError = false)
                    }
                    is ConnectOutcome.NeedsGoogleConsentIntent -> {
                        _pendingGoogleConsent.value = outcome.intentSender
                    }
                    is ConnectOutcome.LaunchBrowserOAuth -> {
                        _pendingBrowserOAuthUrl.value = outcome.authUrl
                    }
                    is ConnectOutcome.NeedsRtmpConfiguration -> {
                        _pendingRtmpConfigPlatform.value = platform
                    }
                    is ConnectOutcome.Unavailable -> {
                        emitFeedback(outcome.reason, isError = true)
                    }
                    is ConnectOutcome.Failed -> {
                        emitFeedback(outcome.reason, isError = true)
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                emitFeedback(t.message ?: "Échec de connexion à ${displayName(platform)}.", isError = true)
            } finally {
                _connectingPlatform.value = null
            }
        }
    }

    fun onGoogleConsentResult(resultOk: Boolean, data: Intent?) {
        _pendingGoogleConsent.value = null
        val youtube = adapters.getValue(LivePlatform.YOUTUBE)
        _connectingPlatform.value = LivePlatform.YOUTUBE
        viewModelScope.launch {
            try {
                when (val outcome = youtube.onGoogleConsentResult(resultOk, data)) {
                    is ConnectOutcome.Connected -> {
                        _selectedPlatform.value = LivePlatform.YOUTUBE
                        emitFeedback("Compte YouTube connecté", isError = false)
                    }
                    is ConnectOutcome.NeedsGoogleConsentIntent -> {
                        _pendingGoogleConsent.value = outcome.intentSender
                    }
                    is ConnectOutcome.Unavailable -> emitFeedback(outcome.reason, isError = true)
                    is ConnectOutcome.Failed -> emitFeedback(outcome.reason, isError = true)
                    is ConnectOutcome.LaunchBrowserOAuth -> _pendingBrowserOAuthUrl.value = outcome.authUrl
                    is ConnectOutcome.NeedsRtmpConfiguration -> _pendingRtmpConfigPlatform.value = LivePlatform.YOUTUBE
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                emitFeedback(t.message ?: "Autorisation Google interrompue.", isError = true)
            } finally {
                _connectingPlatform.value = null
            }
        }
    }

    fun consumeGoogleConsent() {
        _pendingGoogleConsent.value = null
    }

    fun consumeBrowserOAuth() {
        _pendingBrowserOAuthUrl.value = null
    }

    fun openRtmpConfig(platform: LivePlatform) {
        _pendingRtmpConfigPlatform.value = platform
    }

    fun dismissRtmpConfig() {
        _pendingRtmpConfigPlatform.value = null
    }

    fun saveRtmpConfiguration(
        platform: LivePlatform,
        serverUrl: String,
        streamKey: String,
        accountLabel: String,
        openLiveConfigAfter: Boolean = true,
    ) {
        val adapter = adapters.getValue(platform)
        viewModelScope.launch {
            try {
                val res = adapter.saveRtmpConfiguration(serverUrl, streamKey, accountLabel)
                res.onSuccess {
                    _pendingRtmpConfigPlatform.value = null
                    if (openLiveConfigAfter) {
                        _selectedPlatform.value = platform
                    }
                    emitFeedback("${displayName(platform)} configuré", isError = false)
                }.onFailure { err ->
                    emitFeedback(err.message ?: "Configuration RTMP invalide.", isError = true)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                emitFeedback(t.message ?: "Impossible d'enregistrer la configuration.", isError = true)
            }
        }
    }

    fun disconnectPlatform(platform: LivePlatform) {
        viewModelScope.launch {
            try {
                adapters.getValue(platform).disconnect()
                if (_selectedPlatform.value == platform) {
                    _selectedPlatform.value = null
                }
                emitFeedback("${displayName(platform)} déconnecté", isError = false)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                emitFeedback(t.message ?: "Erreur lors de la déconnexion.", isError = true)
            }
        }
    }

    fun selectTarget(platform: LivePlatform, targetId: String) {
        viewModelScope.launch {
            try {
                adapters.getValue(platform).selectTarget(targetId)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                emitFeedback(t.message ?: "Impossible de changer de destination.", isError = true)
            }
        }
    }

    fun startBroadcast(
        config: BroadcastFormConfig,
        onStarted: () -> Unit = {},
    ) {
        if (_isStartingBroadcast.value) return
        val adapter = adapters.getValue(config.platform)
        adapter.clearError()
        _isStartingBroadcast.value = true
        viewModelScope.launch {
            try {
                when (val result = adapter.startBroadcast(config)) {
                    is BroadcastStartResult.Started -> {
                        _selectedPlatform.value = null
                        emitFeedback("Préparation du direct sur ${displayName(config.platform)}…", isError = false)
                        onStarted()
                    }
                    is BroadcastStartResult.Failed -> {
                        emitFeedback(result.reason, isError = true)
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                emitFeedback(t.message ?: "Impossible de démarrer la diffusion.", isError = true)
            } finally {
                _isStartingBroadcast.value = false
            }
        }
    }

    fun stopBroadcast(platformOverride: LivePlatform? = null) {
        if (_isStoppingBroadcast.value) return
        val target = platformOverride ?: activeBroadcast.value?.platform ?: return
        _isStoppingBroadcast.value = true
        viewModelScope.launch {
            try {
                val res = adapters.getValue(target).stopBroadcast()
                res.onSuccess { summary ->
                    _lastEndedSummary.value = summary
                }.onFailure { err ->
                    emitFeedback(err.message ?: "Erreur lors de l'arrêt du direct.", isError = true)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                emitFeedback(t.message ?: "Erreur lors de l'arrêt du direct.", isError = true)
            } finally {
                _isStoppingBroadcast.value = false
            }
        }
    }

    fun dismissEndedSummary() {
        _lastEndedSummary.value = null
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    fun clearError(platform: LivePlatform) {
        adapters.getValue(platform).clearError()
    }

    private fun emitFeedback(message: String, isError: Boolean) {
        _feedback.value = BroadcastFeedback(message = message, isError = isError, id = ++feedbackCounter)
    }

    companion object {
        fun displayName(platform: LivePlatform): String = when (platform) {
            LivePlatform.YOUTUBE -> "YouTube"
            LivePlatform.FACEBOOK -> "Facebook"
            LivePlatform.INSTAGRAM -> "Instagram"
            LivePlatform.TIKTOK -> "TikTok"
        }
    }
}
