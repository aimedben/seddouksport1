package com.vivid.feature.streaming.ui.studio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vivid.feature.streaming.destinations.ActiveBroadcastStatus
import com.vivid.feature.streaming.destinations.BroadcastLifecyclePhase
import com.vivid.feature.streaming.destinations.LiveBroadcastViewModel
import com.vivid.feature.streaming.match.MatchEventType
import com.vivid.feature.streaming.match.MatchPeriod
import com.vivid.feature.streaming.match.MatchState
import com.vivid.feature.streaming.match.ReplayDurationOption
import com.vivid.feature.streaming.match.ReplaySpeedOption
import com.vivid.feature.streaming.match.TeamSide
import kotlinx.coroutines.delay

/**
 * Seddouk Sports Live Match Broadcast Control Center rendered directly over
 * the full-screen live RootEncoder camera preview.
 *
 * Organized for one-handed smartphone operation during a live football match:
 * - Compact Top Telemetry Strip (LIVE badge, score, timer, bitrate, mic/cam, health, Lock).
 * - Group 1: Score & Goals (GOAL HOME, GOAL AWAY, CANCEL GOAL w/ confirm, UNDO/REDO).
 * - Group 2: Match Events (expandable sheet: Cards, Penalties, Offside, Substitutions,
 *            Corner, Throw-in, Free kick, Periods, Clock, Score Correction).
 * - Group 3: Replay & Graphics (REPLAY, SLOW MOTION, RETURN TO LIVE, SHOW/HIDE SCOREBOARD,
 *            EVENT ANIMATIONS, SAVE CLIP).
 * - Lock / Focus Mode: collapses all controls into a minimal live indicator + deliberate unlock
 *   without ever stopping camera capture or the active stream.
 *
 * Never displays "LIVE" until platform ingestion / encoder confirms [BroadcastLifecyclePhase.LIVE].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveLiveOverlay(
    status: ActiveBroadcastStatus,
    startedAtMs: Long?,
    micMuted: Boolean,
    isStopping: Boolean,
    expanded: Boolean,
    onToggleExpanded: (Boolean) -> Unit,
    onFlipCamera: () -> Unit,
    onToggleMic: () -> Unit,
    onShare: () -> Unit,
    onMore: () -> Unit,
    onStopLive: () -> Unit,
    modifier: Modifier = Modifier,
    chatOverlaySlot: @Composable () -> Unit = {},
    matchState: MatchState? = null,
    onGoalHome: () -> Unit = {},
    onGoalAway: () -> Unit = {},
    onCancelGoal: () -> Unit = {},
    onUndo: () -> Unit = {},
    onRedo: () -> Unit = {},
    onAdjustScore: (TeamSide, Int) -> Unit = { _, _ -> },
    onRecordEvent: (MatchEventType, TeamSide, String?) -> Unit = { _, _, _ -> },
    onTriggerGraphic: (MatchEventType) -> Unit = {},
    onToggleClock: () -> Unit = {},
    onAddStoppageMinute: () -> Unit = {},
    onSetPeriod: (MatchPeriod) -> Unit = {},
    onStartReplay: (ReplayDurationOption?) -> Unit = {},
    onSelectReplayDuration: (ReplayDurationOption) -> Unit = {},
    onSelectReplaySpeed: (ReplaySpeedOption) -> Unit = {},
    onReturnToLive: () -> Unit = {},
    onSaveReplayClip: () -> Unit = {},
    onToggleScoreboard: () -> Unit = {},
    onOpenMatchCenter: () -> Unit = {},
) {
    val isConfirmedLive = status.phase == BroadcastLifecyclePhase.LIVE
    val isError = status.phase == BroadcastLifecyclePhase.ERROR
    val isReconnecting = status.phase == BroadcastLifecyclePhase.RECONNECTING
    val platformName = LiveBroadcastViewModel.displayName(status.platform)

    var controlsLocked by rememberSaveable { mutableStateOf(false) }
    var showEventsSheet by remember { mutableStateOf(false) }
    var showGraphicsSheet by remember { mutableStateOf(false) }
    var showHealthSheet by remember { mutableStateOf(false) }
    var showStopConfirm by remember { mutableStateOf(false) }
    var showCancelGoalConfirm by remember { mutableStateOf(false) }
    var pendingPlayerEvent by remember { mutableStateOf<MatchEventType?>(null) }

    var elapsedSeconds by remember(startedAtMs) { mutableLongStateOf(0L) }
    LaunchedEffect(startedAtMs, isConfirmedLive) {
        if (startedAtMs == null) {
            elapsedSeconds = 0L
            return@LaunchedEffect
        }
        while (true) {
            elapsedSeconds = ((System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)) / 1000L
            delay(1000L)
        }
    }

    val healthColor = when {
        isError -> StudioColors.Error
        isReconnecting -> StudioColors.Warning
        isConfirmedLive && (status.measuredBitrateKbps ?: 0) >= 1500 -> StudioColors.Success
        isConfirmedLive -> StudioColors.Success
        else -> StudioColors.Warning
    }

    val battery = rememberBatteryTelemetry()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight
        // Light scrims — camera preview stays huge & clear
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (controlsLocked) 76.dp else if (isLandscape) 68.dp else 104.dp)
                .background(StudioColors.TopCameraScrim)
                .align(Alignment.TopCenter),
        )
        if (!controlsLocked && !isLandscape) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .background(StudioColors.BottomCameraScrim)
                    .align(Alignment.BottomCenter),
            )
        }

        // --- TOP BAR (minimal in Lock Mode, compact telemetry in Normal Mode) ---
        if (controlsLocked) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(
                        if (isLandscape) {
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                        } else {
                            WindowInsets.statusBars
                        },
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiveStatusBadge(status = status, isConfirmedLive = isConfirmedLive, isError = isError)
                Spacer(Modifier.width(8.dp))
                if (matchState != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = StudioColors.GlassDark,
                        border = BorderStroke(1.dp, StudioColors.Success.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = "${matchState.homeTeam.abbreviation} ${matchState.homeScore}-${matchState.awayScore} ${matchState.awayTeam.abbreviation} • ${matchState.clock.formatMmSs()}",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = { controlsLocked = false },
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xDD101815),
                    border = BorderStroke(1.5.dp, StudioColors.Success),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("active_live_unlock_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.LockOpen,
                            contentDescription = "Déverrouiller les commandes",
                            tint = StudioColors.Success,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Déverrouiller",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(
                        if (isLandscape) {
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                        } else {
                            WindowInsets.statusBars
                        },
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiveStatusBadge(status = status, isConfirmedLive = isConfirmedLive, isError = isError)
                Spacer(Modifier.width(6.dp))

                // Match score + timer pill
                if (matchState != null) {
                    Surface(
                        onClick = onOpenMatchCenter,
                        shape = RoundedCornerShape(10.dp),
                        color = StudioColors.GlassDark,
                        border = BorderStroke(1.dp, StudioColors.Success.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("active_live_score_pill"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${matchState.homeTeam.abbreviation} ${matchState.homeScore}-${matchState.awayScore} ${matchState.awayTeam.abbreviation}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                style = MaterialTheme.typography.labelMedium.tabular(),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = matchState.clock.formatMmSs(),
                                color = StudioColors.Success,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                style = MaterialTheme.typography.labelSmall.tabular(),
                            )
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                // Network / bitrate health pill (tappable for diagnostics & latency info)
                Surface(
                    onClick = { showHealthSheet = true },
                    shape = RoundedCornerShape(10.dp),
                    color = StudioColors.GlassDark,
                    border = BorderStroke(1.dp, healthColor.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("active_live_health_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(healthColor),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = status.measuredBitrateKbps?.let { "${it}k" } ?: formatDurationHms(elapsedSeconds),
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                        )
                    }
                }

                if (isLandscape && battery.percent != null) {
                    Spacer(Modifier.width(6.dp))
                    TelemetryChip(
                        icon = if (battery.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                        text = "${battery.percent}%",
                        tint = when {
                            battery.isCharging -> StudioColors.Success
                            battery.percent <= 20 -> StudioColors.Error
                            else -> Color.White
                        },
                        testTag = "active_live_battery_pill",
                    )
                }

                Spacer(Modifier.width(6.dp))

                // Lock / Focus Mode button
                Surface(
                    onClick = { controlsLocked = true },
                    shape = CircleShape,
                    color = StudioColors.GlassDark,
                    border = BorderStroke(1.dp, StudioColors.BorderSubtle),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("active_live_lock_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Verrouiller les commandes",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // --- LANDSCAPE SIDE RAILS (left utility rail + right Stop/Score/Goal/Replay rail) ---
        if (!controlsLocked && isLandscape) {
            if (!isConfirmedLive) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isError) Color(0xDD3B1319) else Color(0xDD1A192A),
                    border = BorderStroke(1.dp, if (isError) StudioColors.Error else StudioColors.Warning),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                        .padding(top = 56.dp, start = 84.dp, end = 220.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!isError) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 2.dp,
                                color = StudioColors.Warning,
                            )
                            Spacer(Modifier.width(7.dp))
                        }
                        Text(
                            text = status.errorMessage ?: status.statusDetail ?: "Connexion à $platformName…",
                            color = if (isError) StudioColors.Error else Color.White,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
                    .padding(start = 12.dp, top = 58.dp, bottom = 56.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiveBarIcon(
                    icon = Icons.Default.Cameraswitch,
                    contentDescription = "Changer caméra",
                    onClick = onFlipCamera,
                    testTag = "live_bar_camera",
                )
                LiveBarIcon(
                    icon = if (micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                    contentDescription = if (micMuted) "Activer micro" else "Couper micro",
                    activeTint = if (micMuted) StudioColors.Error else Color.White,
                    onClick = onToggleMic,
                    testTag = "live_bar_mic",
                )
                LiveBarIcon(
                    icon = Icons.Default.SportsSoccer,
                    contentDescription = "Match Center",
                    activeTint = StudioColors.Success,
                    onClick = onOpenMatchCenter,
                    testTag = "live_bar_match_center",
                )
                LiveBarIcon(
                    icon = Icons.Default.Share,
                    contentDescription = "Partager",
                    onClick = onShare,
                    testTag = "live_bar_share",
                )
                LiveBarIcon(
                    icon = Icons.Default.MoreHoriz,
                    contentDescription = "Menu",
                    onClick = onMore,
                    testTag = "live_bar_more",
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End))
                    .padding(end = 12.dp, top = 58.dp, bottom = 56.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Surface(
                    onClick = { if (!isStopping) showStopConfirm = true },
                    shape = RoundedCornerShape(16.dp),
                    color = StudioColors.LiveRed,
                    modifier = Modifier
                        .height(56.dp)
                        .testTag("live_bar_stop_compact"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = "Arrêter le direct", tint = Color.White, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isStopping) "Arrêt…" else "Arrêter",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                }
                if (matchState != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.testTag("live_group_score"),
                    ) {
                        LiveActionPill(
                            label = "BUT ${matchState.homeTeam.abbreviation}",
                            icon = Icons.Default.SportsSoccer,
                            containerColor = StudioColors.Success.copy(alpha = 0.25f),
                            borderColor = StudioColors.Success,
                            onClick = onGoalHome,
                            testTag = "live_goal_home_button",
                            modifier = Modifier.height(56.dp),
                        )
                        LiveActionPill(
                            label = "BUT ${matchState.awayTeam.abbreviation}",
                            icon = Icons.Default.SportsSoccer,
                            containerColor = StudioColors.LivePink.copy(alpha = 0.25f),
                            borderColor = StudioColors.LivePink,
                            onClick = onGoalAway,
                            testTag = "live_goal_away_button",
                            modifier = Modifier.height(56.dp),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LiveActionPill(
                            label = "Annuler",
                            icon = Icons.Default.Block,
                            containerColor = StudioColors.Error.copy(alpha = 0.2f),
                            borderColor = StudioColors.Error.copy(alpha = 0.75f),
                            onClick = { showCancelGoalConfirm = true },
                            testTag = "live_cancel_goal_button",
                        )
                        if (matchState.replay.isPlayingReplay) {
                            CompactLiveChip(
                                label = "DIRECT",
                                icon = Icons.Default.LiveTv,
                                accent = StudioColors.LiveRed,
                                active = true,
                                onClick = onReturnToLive,
                                testTag = "live_return_to_live_button",
                            )
                        } else {
                            CompactLiveChip(
                                label = "Replay ${matchState.replay.selectedDuration.seconds}s",
                                icon = Icons.Default.Replay,
                                accent = StudioColors.Success,
                                active = false,
                                onClick = { onStartReplay(null) },
                                testTag = "live_replay_button",
                            )
                        }
                    }
                }
            }

            // Compact landscape bottom action strip
            if (matchState != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Color(0xD60A0A12))
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("live_group_replay_graphics"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiveIconButton(
                        icon = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Annuler dernière action",
                        enabled = matchState.canUndo,
                        onClick = onUndo,
                        testTag = "live_undo_button",
                    )
                    LiveIconButton(
                        icon = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Rétablir dernière action",
                        enabled = matchState.canRedo,
                        onClick = onRedo,
                        testTag = "live_redo_button",
                    )
                    CompactLiveChip(
                        label = if (matchState.replay.selectedSpeed == ReplaySpeedOption.X1) "Ralenti" else matchState.replay.selectedSpeed.label,
                        icon = Icons.Default.SlowMotionVideo,
                        accent = StudioColors.GoldPro,
                        active = matchState.replay.selectedSpeed != ReplaySpeedOption.X1,
                        onClick = {
                            val next = when (matchState.replay.selectedSpeed) {
                                ReplaySpeedOption.X1 -> ReplaySpeedOption.X05
                                ReplaySpeedOption.X05 -> ReplaySpeedOption.X025
                                ReplaySpeedOption.X025 -> ReplaySpeedOption.X1
                            }
                            onSelectReplaySpeed(next)
                        },
                        testTag = "live_slow_motion_button",
                    )
                    CompactLiveChip(
                        label = if (matchState.scoreboardConfig.visible) "Score ON" else "Score OFF",
                        icon = if (matchState.scoreboardConfig.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        accent = StudioColors.Success,
                        active = matchState.scoreboardConfig.visible,
                        onClick = onToggleScoreboard,
                        testTag = "live_toggle_scoreboard_button",
                    )
                    CompactLiveChip(
                        label = "Événements",
                        icon = Icons.Default.Flag,
                        accent = StudioColors.VioletAccent,
                        active = showEventsSheet,
                        onClick = { showEventsSheet = true },
                        testTag = "live_events_sheet_button",
                    )
                    CompactLiveChip(
                        label = "Animations",
                        icon = Icons.Default.AutoAwesome,
                        accent = StudioColors.GoldPro,
                        active = showGraphicsSheet,
                        onClick = { showGraphicsSheet = true },
                        testTag = "live_graphics_sheet_button",
                    )
                    CompactLiveChip(
                        label = if (matchState.clock.isRunning) "Pause" else "Chrono",
                        icon = if (matchState.clock.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        accent = StudioColors.Success,
                        active = matchState.clock.isRunning,
                        onClick = onToggleClock,
                        testTag = "live_clock_toggle_button",
                    )
                    CompactLiveChip(
                        label = "Sauver clip",
                        icon = Icons.Default.BookmarkAdd,
                        accent = Color(0xFF38BDF8),
                        active = false,
                        onClick = onSaveReplayClip,
                        testTag = "live_save_clip_button",
                    )
                }
            }
        }

        // --- PORTRAIT BOTTOM LIVE BROADCAST CONTROL CENTER (hidden when locked or landscape) ---
        AnimatedVisibility(
            visible = !controlsLocked && !isLandscape,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xE00A0A12))
                    .windowInsetsPadding(WindowInsets.navigationBars),
            ) {
                // Status/error banner when preparing, reconnecting, or errored
                if (!isConfirmedLive) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isError) Color(0xDD3B1319) else Color(0xDD1A192A),
                        border = BorderStroke(1.dp, if (isError) StudioColors.Error else StudioColors.Warning),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!isError) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = StudioColors.Warning,
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = status.errorMessage ?: status.statusDetail ?: "Connexion à $platformName…",
                                color = if (isError) StudioColors.Error else Color.White,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Real chat overlay when expanded panel collapsed
                if (!expanded) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                    ) {
                        chatOverlaySlot()
                    }
                }

                if (matchState != null && expanded) {
                    // GROUP 1 — SCORE & GOALS
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("live_group_score"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LiveActionPill(
                            label = "BUT ${matchState.homeTeam.abbreviation}",
                            icon = Icons.Default.SportsSoccer,
                            containerColor = StudioColors.Success.copy(alpha = 0.22f),
                            borderColor = StudioColors.Success,
                            onClick = onGoalHome,
                            testTag = "live_goal_home_button",
                            modifier = Modifier.weight(1.25f),
                        )
                        LiveActionPill(
                            label = "BUT ${matchState.awayTeam.abbreviation}",
                            icon = Icons.Default.SportsSoccer,
                            containerColor = StudioColors.LivePink.copy(alpha = 0.22f),
                            borderColor = StudioColors.LivePink,
                            onClick = onGoalAway,
                            testTag = "live_goal_away_button",
                            modifier = Modifier.weight(1.25f),
                        )
                        LiveActionPill(
                            label = "Annuler",
                            icon = Icons.Default.Block,
                            containerColor = StudioColors.Error.copy(alpha = 0.18f),
                            borderColor = StudioColors.Error.copy(alpha = 0.7f),
                            onClick = { showCancelGoalConfirm = true },
                            testTag = "live_cancel_goal_button",
                            modifier = Modifier.weight(1f),
                        )
                        LiveIconButton(
                            icon = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Annuler dernière action",
                            enabled = matchState.canUndo,
                            onClick = onUndo,
                            testTag = "live_undo_button",
                        )
                        LiveIconButton(
                            icon = Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Rétablir dernière action",
                            enabled = matchState.canRedo,
                            onClick = onRedo,
                            testTag = "live_redo_button",
                        )
                    }

                    // GROUP 3 — REPLAY & GRAPHICS (one-handed scrollable row)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                            .testTag("live_group_replay_graphics"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (matchState.replay.isPlayingReplay) {
                            CompactLiveChip(
                                label = "DIRECT",
                                icon = Icons.Default.LiveTv,
                                accent = StudioColors.LiveRed,
                                active = true,
                                onClick = onReturnToLive,
                                testTag = "live_return_to_live_button",
                            )
                        } else {
                            CompactLiveChip(
                                label = "Replay ${matchState.replay.selectedDuration.seconds}s",
                                icon = Icons.Default.Replay,
                                accent = StudioColors.Success,
                                active = false,
                                onClick = { onStartReplay(null) },
                                testTag = "live_replay_button",
                            )
                        }
                        CompactLiveChip(
                            label = if (matchState.replay.selectedSpeed == ReplaySpeedOption.X1) "Ralenti" else matchState.replay.selectedSpeed.label,
                            icon = Icons.Default.SlowMotionVideo,
                            accent = StudioColors.GoldPro,
                            active = matchState.replay.selectedSpeed != ReplaySpeedOption.X1,
                            onClick = {
                                val next = when (matchState.replay.selectedSpeed) {
                                    ReplaySpeedOption.X1 -> ReplaySpeedOption.X05
                                    ReplaySpeedOption.X05 -> ReplaySpeedOption.X025
                                    ReplaySpeedOption.X025 -> ReplaySpeedOption.X1
                                }
                                onSelectReplaySpeed(next)
                            },
                            testTag = "live_slow_motion_button",
                        )
                        CompactLiveChip(
                            label = if (matchState.scoreboardConfig.visible) "Score ON" else "Score OFF",
                            icon = if (matchState.scoreboardConfig.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            accent = StudioColors.Success,
                            active = matchState.scoreboardConfig.visible,
                            onClick = onToggleScoreboard,
                            testTag = "live_toggle_scoreboard_button",
                        )
                        CompactLiveChip(
                            label = "Événements",
                            icon = Icons.Default.Flag,
                            accent = StudioColors.VioletAccent,
                            active = showEventsSheet,
                            onClick = { showEventsSheet = true },
                            testTag = "live_events_sheet_button",
                        )
                        CompactLiveChip(
                            label = "Animations",
                            icon = Icons.Default.AutoAwesome,
                            accent = StudioColors.VioletAccent,
                            active = showGraphicsSheet,
                            onClick = { showGraphicsSheet = true },
                            testTag = "live_graphics_sheet_button",
                        )
                        CompactLiveChip(
                            label = if (matchState.clock.isRunning) "Pause" else "Chrono",
                            icon = if (matchState.clock.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                            accent = StudioColors.Success,
                            active = matchState.clock.isRunning,
                            onClick = onToggleClock,
                            testTag = "live_clock_toggle_button",
                        )
                        CompactLiveChip(
                            label = "Sauver clip",
                            icon = Icons.Default.BookmarkAdd,
                            accent = StudioColors.TikTokCyan,
                            active = false,
                            onClick = onSaveReplayClip,
                            testTag = "live_save_clip_button",
                        )
                    }
                }

                // Bottom Utility Bar (minimal clutter, always reachable)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioColors.NavBar)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiveBarItem(
                        icon = if (expanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                        label = if (expanded) "Réduire" else "Match",
                        tint = StudioColors.Success,
                        onClick = { onToggleExpanded(!expanded) },
                        testTag = "active_live_toggle_panel",
                    )
                    LiveBarItem(
                        icon = Icons.Default.Cameraswitch,
                        label = "Caméra",
                        onClick = onFlipCamera,
                        testTag = "live_bar_camera",
                    )
                    LiveBarItem(
                        icon = if (micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        label = "Micro",
                        tint = if (micMuted) StudioColors.Error else StudioColors.TextPrimary,
                        onClick = onToggleMic,
                        testTag = "live_bar_mic",
                    )
                    LiveBarItem(
                        icon = Icons.Default.Tune,
                        label = "Centre",
                        onClick = onOpenMatchCenter,
                        testTag = "live_bar_match_center",
                    )
                    LiveBarItem(
                        icon = Icons.Default.Share,
                        label = "Partager",
                        onClick = onShare,
                        testTag = "live_bar_share",
                    )
                    LiveBarItem(
                        icon = Icons.Default.MoreHoriz,
                        label = "Plus",
                        onClick = onMore,
                        testTag = "live_bar_more",
                    )
                    Surface(
                        onClick = { showStopConfirm = true },
                        enabled = !isStopping,
                        shape = RoundedCornerShape(16.dp),
                        color = StudioColors.LiveStop,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("live_bar_stop_compact"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isStopping) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White,
                                )
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Stop, contentDescription = "Arrêter le live", tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("Stop", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Confirmation Dialog: Stop Live ---
    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = { showStopConfirm = false },
            containerColor = StudioColors.SurfaceCard,
            title = { Text("Arrêter le direct ?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "La diffusion sur $platformName va se terminer définitivement (${formatDurationHms(elapsedSeconds)}).",
                    color = StudioColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showStopConfirm = false
                        onStopLive()
                    },
                    modifier = Modifier.testTag("confirm_stop_live_button"),
                ) {
                    Text("Arrêter", color = StudioColors.LiveStop, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStopConfirm = false }) {
                    Text("Continuer", color = StudioColors.TextPrimary)
                }
            },
        )
    }

    // --- Confirmation Dialog: Cancel Last Goal ---
    if (showCancelGoalConfirm) {
        AlertDialog(
            onDismissRequest = { showCancelGoalConfirm = false },
            containerColor = StudioColors.SurfaceCard,
            title = { Text("Annuler le dernier but ?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Le score officiel sera recalculé et le bandeau « BUT ANNULÉ » sera diffusé.",
                    color = StudioColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCancelGoalConfirm = false
                        onCancelGoal()
                    },
                    modifier = Modifier.testTag("confirm_cancel_goal_button"),
                ) {
                    Text("Confirmer", color = StudioColors.Error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelGoalConfirm = false }) {
                    Text("Retour", color = StudioColors.TextPrimary)
                }
            },
        )
    }

    // --- Group 2 Bottom Sheet: Categorized Match Events, Clock & Score Correction ---
    if (showEventsSheet && matchState != null) {
        ModalBottomSheet(
            onDismissRequest = { showEventsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = StudioColors.BackgroundElevated,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Événements du match", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)

                SheetCategoryTitle("Cartons & sanctions")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SheetEventButton("Carton jaune", Icons.Default.Style, Color(0xFFFACC15), Modifier.weight(1f)) {
                        showEventsSheet = false; pendingPlayerEvent = MatchEventType.YELLOW_CARD
                    }
                    SheetEventButton("Carton rouge", Icons.Default.Style, StudioColors.Error, Modifier.weight(1f)) {
                        showEventsSheet = false; pendingPlayerEvent = MatchEventType.RED_CARD
                    }
                    SheetEventButton("Penalty", Icons.Default.SportsSoccer, StudioColors.VioletAccent, Modifier.weight(1f)) {
                        showEventsSheet = false; pendingPlayerEvent = MatchEventType.PENALTY
                    }
                }

                SheetCategoryTitle("Actions de jeu")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SheetEventButton("Hors-jeu", Icons.Default.Flag, StudioColors.Warning, Modifier.weight(1f)) {
                        onRecordEvent(MatchEventType.OFFSIDE, TeamSide.NONE, null); showEventsSheet = false
                    }
                    SheetEventButton("Remplacement", Icons.Default.SwapHoriz, Color(0xFF38BDF8), Modifier.weight(1f)) {
                        showEventsSheet = false; pendingPlayerEvent = MatchEventType.SUBSTITUTION
                    }
                }

                SheetCategoryTitle("Coups de pied arrêtés")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SheetEventButton("Corner", Icons.Default.Flag, StudioColors.Success, Modifier.weight(1f)) {
                        onRecordEvent(MatchEventType.CORNER, TeamSide.NONE, null); showEventsSheet = false
                    }
                    SheetEventButton("Touche", Icons.Default.SwapHoriz, StudioColors.TextSecondary, Modifier.weight(1f)) {
                        onRecordEvent(MatchEventType.THROW_IN, TeamSide.NONE, null); showEventsSheet = false
                    }
                    SheetEventButton("Coup franc", Icons.Default.SportsSoccer, StudioColors.Warning, Modifier.weight(1f)) {
                        onRecordEvent(MatchEventType.FREE_KICK, TeamSide.NONE, null); showEventsSheet = false
                    }
                }

                SheetCategoryTitle("Chrono & Périodes")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SheetEventButton(if (matchState.clock.isRunning) "Pause" else "Démarrer", if (matchState.clock.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow, StudioColors.Success, Modifier.weight(1f)) {
                        onToggleClock()
                    }
                    SheetEventButton("+1' add.", Icons.Default.Timer, StudioColors.GoldPro, Modifier.weight(1f)) {
                        onAddStoppageMinute()
                    }
                    SheetEventButton("Coup d'envoi", Icons.Default.PlayArrow, StudioColors.VioletAccent, Modifier.weight(1f)) {
                        onSetPeriod(MatchPeriod.FIRST_HALF); onRecordEvent(MatchEventType.MATCH_START, TeamSide.NONE, null); showEventsSheet = false
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SheetEventButton("Mi-temps", Icons.Default.Pause, StudioColors.VioletAccent, Modifier.weight(1f)) {
                        onSetPeriod(MatchPeriod.HALF_TIME); showEventsSheet = false
                    }
                    SheetEventButton("2ème MT", Icons.Default.PlayArrow, StudioColors.Success, Modifier.weight(1f)) {
                        onSetPeriod(MatchPeriod.SECOND_HALF); showEventsSheet = false
                    }
                    SheetEventButton("Fin match", Icons.Default.Stop, StudioColors.LivePink, Modifier.weight(1f)) {
                        onSetPeriod(MatchPeriod.FULL_TIME); showEventsSheet = false
                    }
                }

                SheetCategoryTitle("Correction du score")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SheetEventButton("-1 ${matchState.homeTeam.abbreviation}", Icons.Default.Block, StudioColors.Error, Modifier.weight(1f)) {
                        onAdjustScore(TeamSide.HOME, -1)
                    }
                    SheetEventButton("+1 ${matchState.homeTeam.abbreviation}", Icons.Default.Add, StudioColors.Success, Modifier.weight(1f)) {
                        onAdjustScore(TeamSide.HOME, +1)
                    }
                    SheetEventButton("-1 ${matchState.awayTeam.abbreviation}", Icons.Default.Block, StudioColors.Error, Modifier.weight(1f)) {
                        onAdjustScore(TeamSide.AWAY, -1)
                    }
                    SheetEventButton("+1 ${matchState.awayTeam.abbreviation}", Icons.Default.Add, StudioColors.LivePink, Modifier.weight(1f)) {
                        onAdjustScore(TeamSide.AWAY, +1)
                    }
                }

                SheetCategoryTitle("Durée du Replay")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ReplayDurationOption.entries.forEach { opt ->
                        CompactLiveChip(
                            label = opt.label,
                            accent = StudioColors.Success,
                            active = matchState.replay.selectedDuration == opt,
                            onClick = { onSelectReplayDuration(opt) },
                            testTag = "live_replay_dur_${opt.seconds}",
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    // --- Event Animation Trigger Sheet (never changes score!) ---
    if (showGraphicsSheet && matchState != null) {
        ModalBottomSheet(
            onDismissRequest = { showGraphicsSheet = false },
            containerColor = StudioColors.BackgroundElevated,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Animations graphiques", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Déclenche uniquement l'animation à l'antenne sans modifier le score officiel.",
                    color = StudioColors.TextSecondary,
                    fontSize = 12.sp,
                )
                val quickAnims = listOf(
                    MatchEventType.GOAL_HOME to "Animation BUT",
                    MatchEventType.OFFSIDE to "Hors-jeu",
                    MatchEventType.PENALTY to "Penalty",
                    MatchEventType.YELLOW_CARD to "Carton jaune",
                    MatchEventType.RED_CARD to "Carton rouge",
                    MatchEventType.CORNER to "Corner",
                    MatchEventType.FREE_KICK to "Coup franc",
                    MatchEventType.SUBSTITUTION to "Remplacement",
                )
                quickAnims.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { (type, label) ->
                            LiveActionPill(
                                label = label,
                                icon = Icons.Default.AutoAwesome,
                                containerColor = StudioColors.SurfaceCard,
                                borderColor = StudioColors.Success.copy(alpha = 0.45f),
                                onClick = {
                                    onTriggerGraphic(type)
                                    showGraphicsSheet = false
                                },
                                testTag = "live_anim_${type.name.lowercase()}",
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // --- Optional Team + Shirt Number Dialog for Cards / Penalty / Substitution ---
    val pendingEv = pendingPlayerEvent
    if (pendingEv != null && matchState != null) {
        var selectedSide by remember { mutableStateOf(TeamSide.HOME) }
        var shirtText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingPlayerEvent = null },
            containerColor = StudioColors.SurfaceCard,
            title = { Text(pendingEv.labelFr, color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        CompactLiveChip(
                            label = matchState.homeTeam.abbreviation,
                            accent = StudioColors.Success,
                            active = selectedSide == TeamSide.HOME,
                            onClick = { selectedSide = TeamSide.HOME },
                            testTag = "event_team_home",
                        )
                        CompactLiveChip(
                            label = matchState.awayTeam.abbreviation,
                            accent = StudioColors.LivePink,
                            active = selectedSide == TeamSide.AWAY,
                            onClick = { selectedSide = TeamSide.AWAY },
                            testTag = "event_team_away",
                        )
                    }
                    OutlinedTextField(
                        value = shirtText,
                        onValueChange = { shirtText = it.filter(Char::isDigit).take(2) },
                        label = { Text("N° joueur (optionnel)", color = StudioColors.TextSecondary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = StudioColors.Success,
                            unfocusedBorderColor = StudioColors.Border,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                        ),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onRecordEvent(pendingEv, selectedSide, shirtText.takeIf { it.isNotBlank() })
                    pendingPlayerEvent = null
                }) {
                    Text("Valider", color = StudioColors.Success, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPlayerEvent = null }) {
                    Text("Annuler", color = StudioColors.TextSecondary)
                }
            },
        )
    }

    // --- Stream Health & YouTube Latency Diagnostics Sheet ---
    if (showHealthSheet) {
        ModalBottomSheet(
            onDismissRequest = { showHealthSheet = false },
            containerColor = StudioColors.BackgroundElevated,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.NetworkCheck, contentDescription = null, tint = StudioColors.Success)
                    Spacer(Modifier.width(8.dp))
                    Text("Santé du flux & Latence", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                DiagnosticRow("Plateforme", platformName)
                DiagnosticRow("État", status.phase.name)
                DiagnosticRow("Débit d'envoi mesuré", status.measuredBitrateKbps?.let { "$it kbps" } ?: "En attente…")
                DiagnosticRow("Débit cible configuré", status.configuredBitrateKbps?.let { "$it kbps" } ?: "Auto")
                DiagnosticRow("Images / seconde", status.fps?.let { "$it FPS" } ?: "Auto")
                DiagnosticRow("Intervalle keyframes", "${status.keyframeIntervalSec} s (H.264 / AAC)")
                if (status.reconnectAttempt > 0) {
                    DiagnosticRow("Reconnexions", "${status.reconnectAttempt}/${status.maxReconnectAttempts}")
                }
                DiagnosticRow("Micro", if (micMuted) "Coupé" else "Actif")
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StudioColors.SurfaceCard,
                    border = BorderStroke(1.dp, StudioColors.Border),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Optimisation latence YouTube", color = StudioColors.Success, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            "• Encodeur mobile (contrôlé par l'app) : H.264 + AAC, keyframes toutes les 2 s, adaptation automatique du débit.\n" +
                                "• Latence YouTube (contrôlée par YouTube) : l'app demande « low » à la création du direct. Pour activer « Ultra-faible », configurez-la dans YouTube Studio.\n" +
                                "• Mesure réelle : filmez un chronomètre ou frappez dans vos mains devant la caméra et comparez avec l'écran d'un spectateur.",
                            color = StudioColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun LiveStatusBadge(
    status: ActiveBroadcastStatus,
    isConfirmedLive: Boolean,
    isError: Boolean,
) {
    val badgeBg = when {
        isConfirmedLive -> StudioColors.LiveBadge
        isError -> StudioColors.Error
        else -> StudioColors.Warning
    }
    val badgeText = when (status.phase) {
        BroadcastLifecyclePhase.LIVE -> "LIVE"
        BroadcastLifecyclePhase.PREPARING_PLATFORM -> "PRÉPARATION"
        BroadcastLifecyclePhase.CONNECTING_ENCODER -> "CONNEXION"
        BroadcastLifecyclePhase.WAITING_FOR_PLATFORM -> "EN ATTENTE"
        BroadcastLifecyclePhase.RECONNECTING -> "RECONNEXION"
        BroadcastLifecyclePhase.ERROR -> "ERREUR"
        else -> "EN VEILLE"
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = badgeBg,
        modifier = Modifier.testTag("active_live_badge"),
    ) {
        Text(
            text = badgeText,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 11.sp,
            letterSpacing = 0.7.sp,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun LiveActionPill(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.2.dp, borderColor),
        modifier = modifier
            .height(48.dp)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = borderColor, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(4.dp))
            Text(text = label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
        }
    }
}

@Composable
private fun LiveIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = StudioColors.SurfaceCard,
        border = BorderStroke(1.dp, if (enabled) StudioColors.Border else StudioColors.BorderSubtle),
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) Color.White else StudioColors.TextMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun CompactLiveChip(
    label: String,
    accent: Color,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
    icon: ImageVector? = null,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (active) accent.copy(alpha = 0.28f) else StudioColors.SurfaceCard,
        border = BorderStroke(1.dp, if (active) accent else StudioColors.Border),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
            }
            Text(text = label, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SheetCategoryTitle(title: String) {
    Text(
        text = title,
        color = StudioColors.Success,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun SheetEventButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = StudioColors.SurfaceCard,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier.height(50.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = StudioColors.TextSecondary, fontSize = 13.sp)
        Text(value, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
private fun LiveBarIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
    activeTint: Color = Color.White,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = StudioColors.GlassCircle,
        border = BorderStroke(1.dp, StudioColors.BorderSubtle),
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = activeTint,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

@Composable
private fun LiveBarItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    tint: Color = StudioColors.TextPrimary,
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = label,
            color = StudioColors.TextSecondary,
            fontSize = 10.sp,
            maxLines = 1,
        )
    }
}
