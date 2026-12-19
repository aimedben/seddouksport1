package com.vivid.feature.streaming.match

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vivid.feature.streaming.StreamingEngine
import com.vivid.feature.streaming.storage.AssetKind
import com.vivid.feature.streaming.storage.AssetRepository
import com.vivid.feature.streaming.storage.BackupIntegrityReport
import com.vivid.feature.streaming.storage.BackupManager
import com.vivid.feature.streaming.storage.ImportMode
import com.vivid.feature.streaming.storage.RestoreResult
import com.vivid.feature.streaming.storage.StorageFolder
import com.vivid.feature.streaming.storage.StorageSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import javax.inject.Inject

/**
 * Single source of truth for the entire Sports Live Studio Match Control Center,
 * scoreboard editor, animated broadcast graphics, rolling instant replay buffer,
 * full-screen stinger transitions, dual-monitor PiP swap, and SeddoukSports storage.
 */
@HiltViewModel
class MatchViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val matchRepository: MatchRepository,
    val assetRepository: AssetRepository,
    val backupManager: BackupManager,
    val overlayController: BroadcastOverlayController,
    private val streamingEngine: StreamingEngine,
) : ViewModel() {

    private val _state = MutableStateFlow(matchRepository.loadState())
    val state: StateFlow<MatchState> = _state.asStateFlow()

    val storageSummary: StateFlow<StorageSummary> = assetRepository.summary

    private val _notice = MutableStateFlow<Pair<String, Boolean>?>(null)
    val notice: StateFlow<Pair<String, Boolean>?> = _notice.asStateFlow()

    private val _integrityReport = MutableStateFlow<BackupIntegrityReport?>(null)
    val integrityReport: StateFlow<BackupIntegrityReport?> = _integrityReport.asStateFlow()

    private var clockAnchorElapsedMs: Long = 0L
    private var clockAnchorBaseSeconds: Long = 0L
    private var clockJob: Job? = null
    private var replayPollJob: Job? = null
    private var graphicExpiryJob: Job? = null

    init {
        overlayController.bindSceneWidgetSink(streamingEngine::publishSceneWidget)
        streamingEngine.attachBroadcastOverlayFilter {
            overlayController.createFilterRender()
        }
        overlayController.publishState(_state.value)
        startReplayBufferMonitor()
        viewModelScope.launch {
            overlayController.monitorSwapped.collect { swapped ->
                _state.update { s -> s.copy(replay = s.replay.copy(monitorSwapped = swapped)) }
            }
        }
    }

    override fun onCleared() {
        clockJob?.cancel()
        replayPollJob?.cancel()
        graphicExpiryJob?.cancel()
        super.onCleared()
    }

    fun dismissNotice() {
        _notice.value = null
    }

    fun dismissIntegrityReport() {
        _integrityReport.value = null
    }

    private fun showNotice(message: String, isError: Boolean = false) {
        _notice.value = message to isError
    }

    private fun updateAndPersist(persist: Boolean = true, transform: (MatchState) -> MatchState) {
        _state.update(transform)
        val current = _state.value
        overlayController.publishState(current)
        if (persist) {
            matchRepository.persistState(current, triggerAutoBackup = true)
        }
    }

    // --- MATCH & TEAM SETUP ---

    fun updateMatchConfig(config: MatchConfig) {
        updateAndPersist { it.copy(config = config) }
    }

    fun updateHomeTeam(team: Team) {
        overlayController.onTeamsChanged()
        updateAndPersist { it.copy(homeTeam = team) }
    }

    fun updateAwayTeam(team: Team) {
        overlayController.onTeamsChanged()
        updateAndPersist { it.copy(awayTeam = team) }
    }

    fun importTeamLogo(side: TeamSide, uri: Uri) {
        viewModelScope.launch {
            val result = assetRepository.importFromUri(uri, StorageFolder.TEAMS, AssetKind.TEAM_LOGO)
            result.onSuccess { asset ->
                val resolvedPath = assetRepository.resolveFile(asset.relativePath)?.absolutePath
                overlayController.onTeamsChanged()
                updateAndPersist { s ->
                    if (side == TeamSide.HOME) {
                        s.copy(homeTeam = s.homeTeam.copy(logoAssetId = asset.id, logoPath = resolvedPath))
                    } else {
                        s.copy(awayTeam = s.awayTeam.copy(logoAssetId = asset.id, logoPath = resolvedPath))
                    }
                }
                showNotice("Logo importé : ${asset.fileName}")
            }.onFailure { err ->
                showNotice(err.message ?: "Échec de l'import du logo", isError = true)
            }
        }
    }

    /** Returns the bundled default flashback animation followed by all user-uploaded animations. */
    fun availableReplayStingers(current: MatchState = _state.value): List<CustomAnimationEntry> =
        listOf(CustomAnimationEntry.bundledDefault()) + current.customAnimations

    fun resolveStingerEntry(id: String?, current: MatchState = _state.value): CustomAnimationEntry {
        if (id == null || id == CustomAnimationEntry.BUNDLED_DEFAULT_STINGER_ID) {
            return CustomAnimationEntry.bundledDefault()
        }
        return current.customAnimations.firstOrNull { it.id == id }
            ?: CustomAnimationEntry.bundledDefault()
    }

    fun resolveStingerSource(entry: CustomAnimationEntry): StingerSource? {
        if (entry.isBundled || entry.id == CustomAnimationEntry.BUNDLED_DEFAULT_STINGER_ID) {
            return StingerTransitionPlayer.defaultBundledSource()
        }
        val file = assetRepository.resolveFile(entry.relativePath)
            ?: assetRepository.resolveAssetFile(entry.assetId)
            ?: return null
        return StingerSource.LocalFile(file = file, estimatedDurationMs = entry.durationMs)
    }

    fun importCustomAnimation(uri: Uri) {
        viewModelScope.launch {
            val result = assetRepository.importFromUri(uri, StorageFolder.ANIMATIONS, AssetKind.ANIMATION)
            result.onSuccess { asset ->
                val file = assetRepository.resolveFile(asset.relativePath)
                val isVideo = asset.mimeType.startsWith("video/", ignoreCase = true) ||
                    asset.fileName.endsWith(".mp4", ignoreCase = true) ||
                    asset.fileName.endsWith(".webm", ignoreCase = true)
                val durationMs = if (isVideo && file != null) {
                    StingerTransitionPlayer.extractDurationMs(
                        appContext,
                        StingerSource.LocalFile(file, 3_500L),
                    )
                } else {
                    _state.value.graphicDurationMs
                }
                val entry = CustomAnimationEntry(
                    id = UUID.randomUUID().toString(),
                    name = asset.fileName.substringBeforeLast('.'),
                    assetId = asset.id,
                    relativePath = asset.relativePath,
                    mimeType = asset.mimeType,
                    durationMs = durationMs,
                    isBundled = false,
                )
                updateAndPersist { s ->
                    s.copy(
                        customAnimations = s.customAnimations + entry,
                        replay = if (isVideo) {
                            s.replay.copy(
                                selectedStingerId = entry.id,
                                stingerEnabled = true,
                            )
                        } else {
                            s.replay
                        },
                    )
                }
                if (isVideo) {
                    showNotice("Animation replay activée : ${asset.fileName}")
                } else {
                    showNotice("Animation ajoutée : ${asset.fileName}")
                }
            }.onFailure { err ->
                showNotice(err.message ?: "Échec de l'import de l'animation", isError = true)
            }
        }
    }

    fun selectReplayStinger(id: String) {
        updateAndPersist { s ->
            val validId = if (id == CustomAnimationEntry.BUNDLED_DEFAULT_STINGER_ID ||
                s.customAnimations.any { it.id == id }
            ) {
                id
            } else {
                CustomAnimationEntry.BUNDLED_DEFAULT_STINGER_ID
            }
            s.copy(replay = s.replay.copy(selectedStingerId = validId, stingerEnabled = true))
        }
        val label = resolveStingerEntry(id).name
        showNotice("Transition replay sélectionnée : $label")
    }

    fun deleteCustomAnimation(id: String) {
        val current = _state.value
        val target = current.customAnimations.firstOrNull { it.id == id } ?: return
        assetRepository.removeAsset(target.assetId)
        updateAndPersist { s ->
            val remaining = s.customAnimations.filterNot { it.id == id }
            val nextSelected = if (s.replay.selectedStingerId == id) {
                CustomAnimationEntry.BUNDLED_DEFAULT_STINGER_ID
            } else {
                s.replay.selectedStingerId
            }
            s.copy(
                customAnimations = remaining,
                replay = s.replay.copy(selectedStingerId = nextSelected),
            )
        }
        showNotice("Animation supprimée : ${target.name}")
    }

    fun setReplayStingerEnabled(enabled: Boolean) {
        updateAndPersist { s -> s.copy(replay = s.replay.copy(stingerEnabled = enabled)) }
    }

    fun setStingerAudioEnabled(enabled: Boolean) {
        updateAndPersist { s -> s.copy(replay = s.replay.copy(stingerAudioEnabled = enabled)) }
    }

    fun setStingerCutPoint(fraction: Float) {
        val clamped = fraction.coerceIn(0.35f, 0.80f)
        updateAndPersist { s -> s.copy(replay = s.replay.copy(stingerCutPointFraction = clamped)) }
    }

    fun toggleMonitorSwap() {
        overlayController.toggleMonitorSwap()
    }

    fun setMonitorSwapped(swapped: Boolean) {
        overlayController.setMonitorSwapped(swapped)
    }

    // --- SCOREBOARD EDITOR ---

    fun updateScoreboardConfig(config: ScoreboardConfig) {
        updateAndPersist { it.copy(scoreboardConfig = config) }
        streamingEngine.refreshBroadcastOverlay()
    }

    fun toggleScoreboardVisibility() {
        updateAndPersist {
            it.copy(scoreboardConfig = it.scoreboardConfig.copy(visible = !it.scoreboardConfig.visible))
        }
    }

    fun applyScoreboardTemplate(template: ScoreboardTemplate) {
        updateAndPersist {
            it.copy(scoreboardConfig = it.scoreboardConfig.copy(template = template))
        }
    }

    // --- MATCH CLOCK (monotonic, survives screen navigation) ---

    fun startOrResumeClock() {
        val current = _state.value.clock
        if (current.isRunning) return
        val nextPeriod = if (current.period == MatchPeriod.NOT_STARTED) MatchPeriod.FIRST_HALF else current.period
        clockAnchorBaseSeconds = current.elapsedSeconds
        clockAnchorElapsedMs = SystemClock.elapsedRealtime()
        updateAndPersist(persist = false) {
            it.copy(clock = it.clock.copy(isRunning = true, period = nextPeriod))
        }
        if (current.period == MatchPeriod.NOT_STARTED) {
            recordEventInternal(MatchEventType.MATCH_START, TeamSide.NONE, showGraphic = true)
        }
        startClockTicker()
    }

    fun pauseClock() {
        clockJob?.cancel()
        clockJob = null
        updateAndPersist(persist = false) {
            it.copy(clock = it.clock.copy(isRunning = false))
        }
    }

    fun setPeriod(period: MatchPeriod) {
        val running = period != MatchPeriod.HALF_TIME && period != MatchPeriod.FULL_TIME && period != MatchPeriod.NOT_STARTED
        val halfDurSec = _state.value.config.halfDurationMinutes * 60L
        val adjustedSeconds = when (period) {
            MatchPeriod.NOT_STARTED -> 0L
            MatchPeriod.FIRST_HALF -> if (_state.value.clock.elapsedSeconds > halfDurSec) 0L else _state.value.clock.elapsedSeconds
            MatchPeriod.SECOND_HALF -> maxOf(_state.value.clock.elapsedSeconds, halfDurSec)
            else -> _state.value.clock.elapsedSeconds
        }
        clockAnchorBaseSeconds = adjustedSeconds
        clockAnchorElapsedMs = SystemClock.elapsedRealtime()
        updateAndPersist(persist = false) {
            it.copy(
                clock = it.clock.copy(
                    period = period,
                    elapsedSeconds = adjustedSeconds,
                    isRunning = running,
                ),
            )
        }
        if (running) startClockTicker() else {
            clockJob?.cancel()
            clockJob = null
        }
        when (period) {
            MatchPeriod.HALF_TIME -> recordEventInternal(MatchEventType.HALF_TIME, TeamSide.NONE, showGraphic = true)
            MatchPeriod.SECOND_HALF -> recordEventInternal(MatchEventType.SECOND_HALF_START, TeamSide.NONE, showGraphic = true)
            MatchPeriod.FULL_TIME -> recordEventInternal(MatchEventType.FULL_TIME, TeamSide.NONE, showGraphic = true)
            else -> Unit
        }
    }

    fun adjustClockSeconds(deltaSeconds: Long) {
        val current = _state.value.clock
        val next = (current.elapsedSeconds + deltaSeconds).coerceAtLeast(0L)
        clockAnchorBaseSeconds = next
        clockAnchorElapsedMs = SystemClock.elapsedRealtime()
        updateAndPersist(persist = false) {
            it.copy(clock = it.clock.copy(elapsedSeconds = next))
        }
    }

    fun setClockExact(minutes: Int, seconds: Int, addedTimeMinutes: Int) {
        val total = (minutes.coerceAtLeast(0) * 60L) + seconds.coerceIn(0, 59)
        clockAnchorBaseSeconds = total
        clockAnchorElapsedMs = SystemClock.elapsedRealtime()
        updateAndPersist(persist = false) {
            it.copy(
                clock = it.clock.copy(
                    elapsedSeconds = total,
                    addedTimeMinutes = addedTimeMinutes.coerceIn(0, 20),
                ),
            )
        }
    }

    fun resetClock() {
        clockJob?.cancel()
        clockJob = null
        clockAnchorBaseSeconds = 0L
        clockAnchorElapsedMs = SystemClock.elapsedRealtime()
        updateAndPersist(persist = false) {
            it.copy(clock = MatchClockState())
        }
    }

    private fun startClockTicker() {
        clockJob?.cancel()
        clockJob = viewModelScope.launch {
            while (isActive && _state.value.clock.isRunning) {
                val deltaSec = ((SystemClock.elapsedRealtime() - clockAnchorElapsedMs).coerceAtLeast(0L)) / 1000L
                val nextSeconds = clockAnchorBaseSeconds + deltaSec
                if (nextSeconds != _state.value.clock.elapsedSeconds) {
                    _state.update { s -> s.copy(clock = s.clock.copy(elapsedSeconds = nextSeconds)) }
                    overlayController.publishState(_state.value)
                }
                delay(500L)
            }
        }
    }

    // --- MATCH EVENTS (Undo / Redo / Cancel Goal / Score Sync) ---

    fun recordEvent(
        type: MatchEventType,
        teamSide: TeamSide = type.defaultSide,
        playerName: String? = null,
        shirtNumber: String? = null,
        note: String? = null,
    ) {
        recordEventInternal(
            type = type,
            teamSide = teamSide,
            playerName = playerName,
            shirtNumber = shirtNumber,
            note = note,
            showGraphic = true,
        )
    }

    private fun recordEventInternal(
        type: MatchEventType,
        teamSide: TeamSide,
        playerName: String? = null,
        shirtNumber: String? = null,
        note: String? = null,
        showGraphic: Boolean,
    ) {
        val current = _state.value
        val minute = current.clock.minutes + 1
        val eventId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val event = MatchEvent(
            id = eventId,
            type = type,
            teamSide = teamSide,
            matchMinute = minute,
            stoppageMinute = current.clock.addedTimeMinutes,
            playerName = playerName?.trim()?.takeIf { it.isNotEmpty() },
            shirtNumber = shirtNumber?.trim()?.takeIf { it.isNotEmpty() },
            note = note?.trim()?.takeIf { it.isNotEmpty() },
            timestampMs = now,
        )
        updateAndPersist { s ->
            s.copy(
                events = s.events + event,
                undoStack = (s.undoStack + listOf(s.events)).takeLast(30),
                redoStack = emptyList(),
            )
        }
        if (showGraphic) {
            val teamLabel = when (teamSide) {
                TeamSide.HOME -> _state.value.homeTeam.name
                TeamSide.AWAY -> _state.value.awayTeam.name
                TeamSide.NONE -> ""
            }
            val sub = listOfNotNull(
                teamLabel.takeIf { it.isNotBlank() },
                event.formatPlayer(),
                event.formatMinute(),
            ).joinToString(" • ")
            triggerGraphic(type, title = type.bannerTitle, subtitle = sub, teamSide = teamSide)
        }
    }

    /** Cancels the most recent uncancelled goal without ever incrementing the score. */
    fun cancelLastGoal(teamSide: TeamSide? = null) {
        val current = _state.value
        val lastGoal = current.events.lastOrNull { ev ->
            !ev.isCancelled &&
                (ev.type == MatchEventType.GOAL_HOME || ev.type == MatchEventType.GOAL_AWAY) &&
                (teamSide == null || ev.teamSide == teamSide)
        }
        if (lastGoal == null) {
            showNotice("Aucun but récent à annuler.", isError = true)
            return
        }
        val cancelEvent = MatchEvent(
            id = UUID.randomUUID().toString(),
            type = MatchEventType.CANCEL_GOAL,
            teamSide = lastGoal.teamSide,
            matchMinute = current.clock.minutes + 1,
            stoppageMinute = current.clock.addedTimeMinutes,
            note = "Annulation du but ${lastGoal.formatMinute()}",
            timestampMs = System.currentTimeMillis(),
            cancelledEventId = lastGoal.id,
        )
        updateAndPersist { s ->
            val updated = s.events.map { ev ->
                if (ev.id == lastGoal.id) ev.copy(isCancelled = true) else ev
            } + cancelEvent
            s.copy(
                events = updated,
                undoStack = (s.undoStack + listOf(s.events)).takeLast(30),
                redoStack = emptyList(),
            )
        }
        triggerGraphic(
            MatchEventType.CANCEL_GOAL,
            title = "BUT ANNULÉ",
            subtitle = "Score mis à jour : ${_state.value.homeScore} - ${_state.value.awayScore}",
            teamSide = lastGoal.teamSide,
        )
    }

    /** Deterministic score adjustment backed by real goal / cancel events. */
    fun adjustScore(teamSide: TeamSide, delta: Int) {
        if (teamSide == TeamSide.NONE || delta == 0) return
        if (delta > 0) {
            repeat(delta.coerceAtMost(5)) {
                val type = if (teamSide == TeamSide.HOME) MatchEventType.GOAL_HOME else MatchEventType.GOAL_AWAY
                recordEventInternal(type, teamSide, note = "Correction score", showGraphic = false)
            }
            showNotice("Score corrigé : ${_state.value.homeScore} - ${_state.value.awayScore}")
        } else {
            repeat((-delta).coerceAtMost(5)) {
                cancelLastGoal(teamSide)
            }
        }
    }

    fun deleteEvent(eventId: String) {
        updateAndPersist { s ->
            val remaining = s.events.filterNot { it.id == eventId }
            s.copy(
                events = remaining,
                undoStack = (s.undoStack + listOf(s.events)).takeLast(30),
                redoStack = emptyList(),
            )
        }
    }

    fun updateEventDetails(eventId: String, playerName: String?, shirtNumber: String?, note: String?) {
        updateAndPersist { s ->
            s.copy(
                events = s.events.map { ev ->
                    if (ev.id == eventId) {
                        ev.copy(
                            playerName = playerName?.trim()?.takeIf { it.isNotEmpty() },
                            shirtNumber = shirtNumber?.trim()?.takeIf { it.isNotEmpty() },
                            note = note?.trim()?.takeIf { it.isNotEmpty() },
                        )
                    } else {
                        ev
                    }
                },
                undoStack = (s.undoStack + listOf(s.events)).takeLast(30),
                redoStack = emptyList(),
            )
        }
    }

    fun undoLastEvent() {
        val current = _state.value
        val previous = current.undoStack.lastOrNull() ?: return
        updateAndPersist { s ->
            s.copy(
                events = previous,
                undoStack = s.undoStack.dropLast(1),
                redoStack = (s.redoStack + listOf(s.events)).takeLast(30),
            )
        }
        showNotice("Dernier événement annulé")
    }

    fun redoLastEvent() {
        val current = _state.value
        val next = current.redoStack.lastOrNull() ?: return
        updateAndPersist { s ->
            s.copy(
                events = next,
                redoStack = s.redoStack.dropLast(1),
                undoStack = (s.undoStack + listOf(s.events)).takeLast(30),
            )
        }
        showNotice("Événement rétabli")
    }

    // --- ANIMATED BROADCAST GRAPHICS (never modify score!) ---

    fun setGraphicDurationMs(durationMs: Long) {
        updateAndPersist { it.copy(graphicDurationMs = durationMs.coerceIn(1_500L, 12_000L)) }
    }

    fun setGraphicStyle(style: GraphicAnimationStyle) {
        updateAndPersist { it.copy(graphicStyle = style) }
    }

    fun triggerGraphic(
        type: MatchEventType,
        title: String = type.bannerTitle,
        subtitle: String = "",
        teamSide: TeamSide = TeamSide.NONE,
        durationMs: Long = _state.value.graphicDurationMs,
        style: GraphicAnimationStyle = _state.value.graphicStyle,
    ) {
        val overlay = ActiveGraphicOverlay(
            id = UUID.randomUUID().toString(),
            type = type,
            title = title,
            subtitle = subtitle,
            accentColorHex = type.accentHex,
            style = style,
            startedAtMs = System.currentTimeMillis(),
            durationMs = durationMs,
            teamSide = teamSide,
        )
        _state.update { it.copy(activeGraphic = overlay) }
        overlayController.publishState(_state.value)
        streamingEngine.refreshBroadcastOverlay()

        graphicExpiryJob?.cancel()
        graphicExpiryJob = viewModelScope.launch {
            val endAt = overlay.startedAtMs + overlay.durationMs
            while (isActive) {
                val now = System.currentTimeMillis()
                overlayController.publishState(_state.value, now)
                if (now >= endAt) {
                    _state.update { s -> if (s.activeGraphic?.id == overlay.id) s.copy(activeGraphic = null) else s }
                    overlayController.publishState(_state.value, now)
                    break
                }
                delay(60L)
            }
        }
    }

    fun hideActiveGraphic() {
        graphicExpiryJob?.cancel()
        _state.update { it.copy(activeGraphic = null) }
        overlayController.publishState(_state.value)
    }

    // --- INSTANT REPLAY (continuous rolling buffer, camera & stream stay live) ---

    fun selectReplayDuration(option: ReplayDurationOption) {
        _state.update { it.copy(replay = it.replay.copy(selectedDuration = option)) }
    }

    fun selectReplaySpeed(option: ReplaySpeedOption) {
        _state.update { it.copy(replay = it.replay.copy(selectedSpeed = option)) }
    }

    fun setReplayEventTitle(title: String) {
        _state.update { it.copy(replay = it.replay.copy(eventTitle = title.take(24))) }
    }

    fun startInstantReplay(overrideDuration: ReplayDurationOption? = null) {
        val currentState = _state.value
        val current = currentState.replay
        if (current.stingerPhase != StingerPhase.NONE) return
        val dur = overrideDuration ?: current.selectedDuration

        // Snapshot immediately at click time so the goal isn't evicted while the intro stinger plays.
        val prepared = overlayController.replayBuffer.prepareSnapshot(
            seconds = dur.seconds,
            speed = current.selectedSpeed.factor,
        )
        if (!prepared) {
            showNotice("Tampon replay en cours de remplissage. Réessayez dans quelques secondes.", isError = true)
            _state.update {
                it.copy(
                    replay = it.replay.copy(
                        statusMessage = "Tampon insuffisant (${"%.1f".format(overlayController.replayBuffer.bufferedDurationSeconds())}s)",
                    ),
                )
            }
            return
        }

        val stingerEntry = resolveStingerEntry(current.selectedStingerId, currentState)
        val stingerSource = if (current.stingerEnabled && stingerEntry.isVideo) {
            resolveStingerSource(stingerEntry)
        } else {
            null
        }

        if (stingerSource != null) {
            _state.update {
                it.copy(
                    replay = it.replay.copy(
                        selectedDuration = dur,
                        playbackProgress = 0f,
                        stingerPhase = StingerPhase.INTRO_TO_REPLAY,
                        stingerProgress = 0f,
                        statusMessage = "Transition replay • ${stingerEntry.name}",
                    ),
                )
            }
            overlayController.publishState(_state.value)
            streamingEngine.refreshBroadcastOverlay()

            overlayController.playStingerTransition(
                context = appContext,
                phase = StingerPhase.INTRO_TO_REPLAY,
                source = stingerSource,
                audioEnabled = current.stingerAudioEnabled,
                cutPointFraction = current.stingerCutPointFraction,
                onCutPoint = {
                    val activated = overlayController.replayBuffer.beginPreparedPlayback()
                    _state.update { s ->
                        s.copy(
                            replay = s.replay.copy(
                                isPlayingReplay = activated,
                                statusMessage = if (activated) {
                                    "Replay ${dur.label} • ${current.selectedSpeed.label}"
                                } else {
                                    "Direct actif"
                                },
                            ),
                        )
                    }
                    overlayController.publishState(_state.value)
                },
                onProgress = { progress ->
                    _state.update { s -> s.copy(replay = s.replay.copy(stingerProgress = progress)) }
                },
                onFinished = {
                    _state.update { s ->
                        s.copy(
                            replay = s.replay.copy(
                                stingerPhase = StingerPhase.NONE,
                                stingerProgress = 0f,
                            ),
                        )
                    }
                    overlayController.publishState(_state.value)
                },
            )
        } else {
            val activated = overlayController.replayBuffer.beginPreparedPlayback()
            if (!activated) return
            _state.update {
                it.copy(
                    replay = it.replay.copy(
                        isPlayingReplay = true,
                        selectedDuration = dur,
                        playbackProgress = 0f,
                        stingerPhase = StingerPhase.NONE,
                        stingerProgress = 0f,
                        statusMessage = "Replay ${dur.label} • ${current.selectedSpeed.label}",
                    ),
                )
            }
            overlayController.publishState(_state.value)
            streamingEngine.refreshBroadcastOverlay()
        }
    }

    fun returnToLive() {
        val currentState = _state.value
        val current = currentState.replay
        if (current.stingerPhase == StingerPhase.OUTRO_TO_LIVE) return

        val stingerEntry = resolveStingerEntry(current.selectedStingerId, currentState)
        val stingerSource = if (current.stingerEnabled && current.isPlayingReplay && stingerEntry.isVideo) {
            resolveStingerSource(stingerEntry)
        } else {
            null
        }

        if (stingerSource != null) {
            _state.update {
                it.copy(
                    replay = it.replay.copy(
                        stingerPhase = StingerPhase.OUTRO_TO_LIVE,
                        stingerProgress = 0f,
                        statusMessage = "Retour au direct…",
                    ),
                )
            }
            overlayController.publishState(_state.value)
            streamingEngine.refreshBroadcastOverlay()

            overlayController.playStingerTransition(
                context = appContext,
                phase = StingerPhase.OUTRO_TO_LIVE,
                source = stingerSource,
                audioEnabled = current.stingerAudioEnabled,
                cutPointFraction = current.stingerCutPointFraction,
                onCutPoint = {
                    overlayController.replayBuffer.returnToLive()
                    overlayController.setMonitorSwapped(false)
                    _state.update { s ->
                        s.copy(
                            replay = s.replay.copy(
                                isPlayingReplay = false,
                                playbackProgress = 0f,
                                monitorSwapped = false,
                                statusMessage = "Direct actif",
                            ),
                        )
                    }
                    overlayController.publishState(_state.value)
                },
                onProgress = { progress ->
                    _state.update { s -> s.copy(replay = s.replay.copy(stingerProgress = progress)) }
                },
                onFinished = {
                    _state.update { s ->
                        s.copy(
                            replay = s.replay.copy(
                                stingerPhase = StingerPhase.NONE,
                                stingerProgress = 0f,
                                statusMessage = "Direct actif",
                            ),
                        )
                    }
                    overlayController.publishState(_state.value)
                },
            )
        } else {
            overlayController.cancelStinger()
            overlayController.replayBuffer.returnToLive()
            overlayController.setMonitorSwapped(false)
            _state.update {
                it.copy(
                    replay = it.replay.copy(
                        isPlayingReplay = false,
                        playbackProgress = 0f,
                        stingerPhase = StingerPhase.NONE,
                        stingerProgress = 0f,
                        monitorSwapped = false,
                        statusMessage = "Direct actif",
                    ),
                )
            }
            overlayController.publishState(_state.value)
        }
    }

    fun saveReplayClip() {
        val current = _state.value
        val label = current.replay.eventTitle.ifBlank { "moment" }
        viewModelScope.launch {
            val result = overlayController.replayBuffer.saveClip(
                eventLabel = label,
                seconds = current.replay.selectedDuration.seconds,
            )
            result.onSuccess { file ->
                _state.update { s ->
                    val updatedEvents = if (s.events.isNotEmpty()) {
                        s.events.dropLast(1) + s.events.last().copy(replayClipPath = file.absolutePath)
                    } else {
                        s.events
                    }
                    s.copy(
                        events = updatedEvents,
                        replay = s.replay.copy(
                            lastSavedClipPath = file.absolutePath,
                            statusMessage = "Clip enregistré : ${file.name}",
                        ),
                    )
                }
                matchRepository.persistState(_state.value, triggerAutoBackup = false)
                showNotice("Clip sauvegardé dans SeddoukSports/Recordings/")
            }.onFailure { err ->
                showNotice(err.message ?: "Impossible d'enregistrer le clip", isError = true)
            }
        }
    }

    private fun startReplayBufferMonitor() {
        replayPollJob?.cancel()
        replayPollJob = viewModelScope.launch {
            while (isActive) {
                val buf = overlayController.replayBuffer
                val buffered = buf.bufferedDurationSeconds()
                val playing = buf.isPlaying
                val current = _state.value.replay
                val prevPlaying = current.isPlayingReplay
                val transitioning = current.stingerPhase != StingerPhase.NONE

                // Auto-trigger outro stinger when replay clip naturally ends if stinger is enabled
                if (prevPlaying && !playing && !transitioning) {
                    if (current.stingerEnabled) {
                        returnToLive()
                    } else {
                        overlayController.setMonitorSwapped(false)
                        _state.update { s ->
                            s.copy(
                                replay = s.replay.copy(
                                    bufferReadySeconds = buffered,
                                    isCapturingBuffer = true,
                                    isPlayingReplay = false,
                                    monitorSwapped = false,
                                    statusMessage = "Retour au direct",
                                ),
                            )
                        }
                        overlayController.publishState(_state.value)
                    }
                } else {
                    _state.update { s ->
                        s.copy(
                            replay = s.replay.copy(
                                bufferReadySeconds = buffered,
                                isCapturingBuffer = true,
                                isPlayingReplay = if (transitioning) s.replay.isPlayingReplay else playing,
                            ),
                        )
                    }
                }
                delay(400L)
            }
        }
    }

    // --- MATCH HISTORY & SUMMARY ---

    fun saveCurrentMatchToHistory() {
        val record = matchRepository.saveMatchRecord(_state.value)
        _state.update { it.copy(savedMatches = matchRepository.loadSavedMatches()) }
        showNotice("Match enregistré (${record.homeScore} - ${record.awayScore})")
    }

    fun exportMatchSummary(): Pair<String, File> {
        val pair = matchRepository.exportMatchSummaryText(_state.value)
        showNotice("Résumé exporté : ${pair.second.name}")
        return pair
    }

    // --- BACKUP & RESTORE ---

    fun exportFullBackup(destinationUri: Uri? = null) {
        viewModelScope.launch {
            val result = if (destinationUri != null) {
                backupManager.exportBackupToUri(destinationUri)
            } else {
                backupManager.createBackup(includeRecordings = false)
            }
            result.onSuccess { file ->
                showNotice("Sauvegarde créée : ${file.name}")
            }.onFailure { err ->
                showNotice(err.message ?: "Échec de la sauvegarde", isError = true)
            }
        }
    }

    fun checkLatestBackupIntegrity(uri: Uri? = null) {
        viewModelScope.launch {
            val report = when {
                uri != null -> backupManager.verifyBackupUri(uri)
                else -> backupManager.latestBackupFile()?.let { backupManager.verifyBackup(it) }
                    ?: BackupIntegrityReport(
                        valid = false,
                        checkedEntries = 0,
                        message = "Aucune sauvegarde locale trouvée dans SeddoukSports/Backups/.",
                    )
            }
            _integrityReport.value = report
        }
    }

    fun restoreFromBackup(uri: Uri, mode: ImportMode) {
        viewModelScope.launch {
            val result: RestoreResult = backupManager.restoreBackupUri(uri, mode)
            if (result.success) {
                val reloaded = matchRepository.loadState()
                overlayController.onTeamsChanged()
                _state.value = reloaded
                overlayController.publishState(reloaded)
                showNotice(result.message)
            } else {
                showNotice(result.message, isError = true)
            }
        }
    }

    fun restoreLatestLocalBackup(mode: ImportMode) {
        val latest = backupManager.latestBackupFile()
        if (latest == null) {
            showNotice("Aucune sauvegarde locale disponible.", isError = true)
            return
        }
        viewModelScope.launch {
            val result = backupManager.restoreBackup(latest, mode)
            if (result.success) {
                val reloaded = matchRepository.loadState()
                overlayController.onTeamsChanged()
                _state.value = reloaded
                overlayController.publishState(reloaded)
                showNotice(result.message)
            } else {
                showNotice(result.message, isError = true)
            }
        }
    }
}
