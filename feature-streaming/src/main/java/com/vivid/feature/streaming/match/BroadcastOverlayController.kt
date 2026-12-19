package com.vivid.feature.streaming.match

import android.content.Context
import android.graphics.Bitmap
import com.pedro.encoder.input.gl.render.filters.BaseFilterRender
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single coordinator pushing rendered scoreboard bars, animated match event
 * banners, rolling replay frames, full-screen stinger transition videos, and
 * cameraman dual-monitor preview frames directly into RootEncoder's GL filter chain.
 */
@Singleton
class BroadcastOverlayController @Inject constructor(
    val replayBuffer: RollingReplayBuffer,
) {
    private val renderer = BroadcastOverlayRenderer()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val stingerPlayer = StingerTransitionPlayer()

    private val latestOverlayBitmap = AtomicReference<Bitmap?>(null)
    private var latestState: MatchState = MatchState()

    private val _overlayActive = MutableStateFlow(false)
    val overlayActive: StateFlow<Boolean> = _overlayActive.asStateFlow()

    private val _stingerPhase = MutableStateFlow(StingerPhase.NONE)
    val stingerPhase: StateFlow<StingerPhase> = _stingerPhase.asStateFlow()

    private val _stingerProgress = MutableStateFlow(0f)
    val stingerProgress: StateFlow<Float> = _stingerProgress.asStateFlow()

    /** Lightweight 320x180 continuous raw stadium camera feed for cameraman PiP monitor. */
    private val _liveMonitorFrame = MutableStateFlow<Bitmap?>(null)
    val liveMonitorFrame: StateFlow<Bitmap?> = _liveMonitorFrame.asStateFlow()

    /** Lightweight 320x180 program (replay/stinger) feed for cameraman PiP monitor when swapped. */
    private val _programMonitorFrame = MutableStateFlow<Bitmap?>(null)
    val programMonitorFrame: StateFlow<Bitmap?> = _programMonitorFrame.asStateFlow()

    private val _monitorSwapped = MutableStateFlow(false)
    val monitorSwapped: StateFlow<Boolean> = _monitorSwapped.asStateFlow()

    private var stingerWatchJob: Job? = null

    @Volatile
    private var bufferCaptureEnabled: Boolean = true

    @Volatile
    private var activeWidgetSink: ((String, Bitmap) -> Boolean)? = null

    /** Optional hook to also publish scoreboard updates into the existing SceneBitmapRegistry. */
    fun bindSceneWidgetSink(sink: ((String, Bitmap) -> Boolean)?) {
        activeWidgetSink = sink
    }

    fun setBufferCaptureEnabled(enabled: Boolean) {
        bufferCaptureEnabled = enabled
    }

    fun toggleMonitorSwap() {
        _monitorSwapped.value = !_monitorSwapped.value
    }

    fun setMonitorSwapped(swapped: Boolean) {
        _monitorSwapped.value = swapped
    }

    fun onTeamsChanged() {
        renderer.clearLogoCache()
    }

    /** Renders the current match state off the UI thread and updates the live broadcast overlay. */
    fun publishState(state: MatchState, nowMs: Long = System.currentTimeMillis()) {
        latestState = state
        val shouldShow = state.scoreboardConfig.visible ||
            state.replay.isPlayingReplay ||
            _stingerPhase.value != StingerPhase.NONE ||
            (state.activeGraphic != null && !state.activeGraphic.isExpired(nowMs))
        _overlayActive.value = shouldShow

        scope.launch {
            val bmp = renderer.renderCompositeOverlay(1280, 720, state, nowMs)
            val prev = latestOverlayBitmap.getAndSet(bmp)
            if (prev != null && prev !== bmp && !prev.isRecycled) {
                prev.recycle()
            }
            activeWidgetSink?.let { sink ->
                renderer.renderScoreboard(state)?.let { scoreboardBmp ->
                    try {
                        sink(SCOREBOARD_WIDGET_SOURCE_ID, scoreboardBmp)
                    } finally {
                        scoreboardBmp.recycle()
                    }
                }
            }
        }
    }

    /**
     * Plays a full-screen stinger transition onto the broadcast GL pipeline AND runs a
     * deterministic cut-point watcher so [onCutPoint] always fires once at [cutPointFraction]
     * and [onFinished] always cleans up even if hardware playback finishes early or fails.
     */
    fun playStingerTransition(
        context: Context,
        phase: StingerPhase,
        source: StingerSource,
        audioEnabled: Boolean,
        cutPointFraction: Float,
        onCutPoint: () -> Unit,
        onProgress: (Float) -> Unit = {},
        onFinished: () -> Unit,
    ) {
        cancelStinger()
        val cutFraction = cutPointFraction.coerceIn(0.30f, 0.85f)
        val cutFired = AtomicBoolean(false)
        val finishFired = AtomicBoolean(false)

        fun fireCutPointOnce() {
            if (cutFired.compareAndSet(false, true)) {
                onCutPoint()
            }
        }

        fun finishOnce() {
            if (finishFired.compareAndSet(false, true)) {
                fireCutPointOnce()
                _stingerPhase.value = StingerPhase.NONE
                _stingerProgress.value = 0f
                onProgress(0f)
                onFinished()
            }
        }

        _stingerPhase.value = phase
        _stingerProgress.value = 0f
        _overlayActive.value = true

        val durationMs = java.util.concurrent.atomic.AtomicLong(source.durationHintMs.coerceAtLeast(800L))
        val startedAtMs = System.currentTimeMillis()
        val playerStarted = stingerPlayer.play(
            context = context,
            source = source,
            audioEnabled = audioEnabled,
            onPreparedDuration = { realDur ->
                if (realDur > 100L) durationMs.set(realDur)
            },
            onCompleted = {
                stingerWatchJob?.cancel()
                finishOnce()
            },
            onError = {
                stingerWatchJob?.cancel()
                finishOnce()
            },
        )

        stingerWatchJob = scope.launch {
            if (!playerStarted) {
                // No live GL surface attached (e.g., previewing from offscreen tab or unit test):
                // briefly step through progress so UI state stays coherent, then execute cut cleanly.
                delay(180L)
                fireCutPointOnce()
                delay(180L)
                finishOnce()
                return@launch
            }
            while (isActive && !finishFired.get()) {
                val playerProgress = stingerPlayer.currentProgressOrNull()
                val elapsed = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
                val targetDur = durationMs.get().coerceAtLeast(800L)
                val wallProgress = (elapsed.toFloat() / targetDur.toFloat()).coerceIn(0f, 1f)
                val progress = playerProgress ?: wallProgress
                _stingerProgress.value = progress
                onProgress(progress)
                if (progress >= cutFraction) {
                    fireCutPointOnce()
                }
                if (elapsed >= targetDur + 750L) {
                    stingerPlayer.stop()
                    finishOnce()
                    break
                }
                delay(40L)
            }
        }
    }

    fun cancelStinger() {
        stingerWatchJob?.cancel()
        stingerWatchJob = null
        stingerPlayer.stop()
        _stingerPhase.value = StingerPhase.NONE
        _stingerProgress.value = 0f
    }

    /** Creates a fresh [BaseFilterRender] for RootEncoder's filter chain. */
    fun createFilterRender(): BaseFilterRender? = runCatching {
        BroadcastOverlayFilterRender(
            overlaySource = { latestOverlayBitmap.get()?.takeIf { !it.isRecycled } },
            replayFrameSource = {
                if (replayBuffer.isPlaying) {
                    replayBuffer.samplePlaybackFrame(System.currentTimeMillis())?.first
                } else {
                    null
                }
            },
            shouldCaptureReplayFrame = {
                bufferCaptureEnabled && replayBuffer.shouldCaptureFrame(System.currentTimeMillis())
            },
            onReplayFrameCaptured = { frame ->
                scope.launch {
                    try {
                        replayBuffer.pushBitmap(frame, System.currentTimeMillis())
                    } finally {
                        frame.recycle()
                    }
                }
            },
            isStingerActive = { _stingerPhase.value != StingerPhase.NONE },
            stingerVideoSize = { stingerPlayer.videoWidth to stingerPlayer.videoHeight },
            onStingerSurfaceReady = { surface -> stingerPlayer.attachSurface(surface) },
            shouldCaptureLiveMonitor = {
                replayBuffer.isPlaying ||
                    _stingerPhase.value != StingerPhase.NONE ||
                    _monitorSwapped.value
            },
            onLiveMonitorCaptured = { bmp ->
                // Never recycle old Compose-bound bitmaps; let GC reclaim small 320x180 frames safely.
                _liveMonitorFrame.value = bmp
            },
            shouldCaptureProgramMonitor = {
                _monitorSwapped.value ||
                    replayBuffer.isPlaying ||
                    _stingerPhase.value != StingerPhase.NONE
            },
            onProgramMonitorCaptured = { bmp ->
                _programMonitorFrame.value = bmp
            },
        )
    }.getOrNull()

    fun clear() {
        cancelStinger()
        latestOverlayBitmap.getAndSet(null)?.recycle()
        _liveMonitorFrame.value = null
        _programMonitorFrame.value = null
        _monitorSwapped.value = false
        renderer.clearLogoCache()
        _overlayActive.value = false
    }

    companion object {
        const val SCOREBOARD_WIDGET_SOURCE_ID = "seddouk_scoreboard"
    }
}
