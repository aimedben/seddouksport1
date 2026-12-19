package com.vivid.feature.streaming.ui.studio.match

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vivid.feature.streaming.match.MatchEventType
import com.vivid.feature.streaming.match.MatchPeriod
import com.vivid.feature.streaming.match.MatchState
import com.vivid.feature.streaming.match.TeamSide
import com.vivid.feature.streaming.ui.studio.StudioColors
import com.vivid.feature.streaming.ui.studio.tabular

@Composable
fun MatchClockTab(
    state: MatchState,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onSelectPeriod: (MatchPeriod) -> Unit,
    onAdjustSeconds: (Long) -> Unit,
    onSetExact: (minutes: Int, seconds: Int, addedMinutes: Int) -> Unit,
) {
    var manualMin by remember(state.clock.elapsedSeconds) { mutableStateOf(state.clock.minutes.toString()) }
    var manualSec by remember(state.clock.elapsedSeconds) { mutableStateOf(state.clock.seconds.toString()) }
    var addedTime by remember(state.clock.addedTimeMinutes) { mutableIntStateOf(state.clock.addedTimeMinutes) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Big broadcast clock card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = StudioColors.SurfaceCard,
            border = BorderStroke(
                1.2.dp,
                if (state.clock.isRunning) StudioColors.Success.copy(alpha = 0.65f) else StudioColors.Border,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (state.clock.isRunning) StudioColors.SuccessSoft else StudioColors.VioletSoft,
                ) {
                    Text(
                        text = state.clock.period.displayLabel.uppercase(),
                        color = if (state.clock.isRunning) StudioColors.Success else StudioColors.VioletEnd,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = state.clock.formatMmSs(),
                        style = MaterialTheme.typography.displayLarge.tabular().copy(
                            color = Color.White,
                            fontSize = 54.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        modifier = Modifier.testTag("match_clock_display"),
                    )
                    state.clock.formatAddedTime()?.let { extra ->
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = extra,
                            color = StudioColors.Warning,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (state.clock.isRunning) StudioColors.Warning else StudioColors.Success,
                            )
                            .clickable {
                                if (state.clock.isRunning) onPause() else onStartOrResume()
                            }
                            .testTag("match_clock_toggle_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (state.clock.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (state.clock.isRunning) "Pause" else if (state.clock.elapsedSeconds > 0L) "Reprendre" else "Démarrer",
                                color = Color.Black,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Surface(
                        onClick = onReset,
                        shape = RoundedCornerShape(14.dp),
                        color = StudioColors.SurfaceCardAlt,
                        border = BorderStroke(1.dp, StudioColors.Border),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("match_clock_reset_button"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Réinitialiser",
                                tint = StudioColors.TextPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }

        MatchSectionCard(title = "Périodes du match") {
            val periods = listOf(
                MatchPeriod.FIRST_HALF,
                MatchPeriod.HALF_TIME,
                MatchPeriod.SECOND_HALF,
                MatchPeriod.EXTRA_TIME_FIRST,
                MatchPeriod.EXTRA_TIME_SECOND,
                MatchPeriod.FULL_TIME,
            )
            periods.chunked(2).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    row.forEach { period ->
                        val active = state.clock.period == period
                        Surface(
                            onClick = { onSelectPeriod(period) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) StudioColors.VioletStart else StudioColors.SurfaceCardAlt,
                            border = BorderStroke(1.dp, if (active) StudioColors.VioletEnd else StudioColors.Border),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("match_period_${period.name.lowercase()}"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = period.displayLabel,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }

        MatchSectionCard(title = "Temps additionnel (+)") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(0, 1, 2, 3, 4, 5, 6, 8).forEach { min ->
                    val selected = addedTime == min
                    Surface(
                        onClick = {
                            addedTime = min
                            onSetExact(state.clock.minutes, state.clock.seconds, min)
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) StudioColors.Warning else StudioColors.SurfaceCardAlt,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (min == 0) "0" else "+$min'",
                                color = if (selected) Color.Black else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        MatchSectionCard(title = "Ajustement manuel") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(-60L to "-1 min", -10L to "-10 s", 10L to "+10 s", 60L to "+1 min").forEach { (delta, label) ->
                    Surface(
                        onClick = { onAdjustSeconds(delta) },
                        shape = RoundedCornerShape(10.dp),
                        color = StudioColors.SurfaceCardAlt,
                        border = BorderStroke(1.dp, StudioColors.Border),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StudioMatchTextField(
                    label = "Minutes",
                    value = manualMin,
                    onValueChange = { manualMin = it },
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                )
                StudioMatchTextField(
                    label = "Secondes",
                    value = manualSec,
                    onValueChange = { manualSec = it },
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .height(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioColors.PrimaryVioletBrush)
                        .clickable {
                            onSetExact(
                                manualMin.toIntOrNull() ?: state.clock.minutes,
                                manualSec.toIntOrNull() ?: state.clock.seconds,
                                addedTime,
                            )
                        }
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Appliquer", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun MatchEventsTab(
    state: MatchState,
    onRecordEvent: (MatchEventType, TeamSide, String?, String?) -> Unit,
    onCancelLastGoal: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSetPeriod: (MatchPeriod) -> Unit,
) {
    var pendingEvent by remember { mutableStateOf<Pair<MatchEventType, TeamSide>?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Live score header strip + Undo / Redo
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = StudioColors.SurfaceCard,
            border = BorderStroke(1.dp, StudioColors.Border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TeamLogoDot(state.homeTeam, 30f)
                        Spacer(Modifier.width(8.dp))
                        Text(state.homeTeam.abbreviation, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Transparent,
                    ) {
                        Box(
                            modifier = Modifier
                                .background(StudioColors.PrimaryVioletBrush)
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .testTag("match_score_display"),
                        ) {
                            Text(
                                text = "${state.homeScore}  -  ${state.awayScore}",
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.titleLarge.tabular(),
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(state.awayTeam.abbreviation, color = Color.White, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        TeamLogoDot(state.awayTeam, 30f)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        onClick = onUndo,
                        enabled = state.canUndo,
                        shape = RoundedCornerShape(12.dp),
                        color = StudioColors.SurfaceCardAlt,
                        border = BorderStroke(1.dp, StudioColors.Border),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("match_undo_button"),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Annuler",
                                tint = if (state.canUndo) Color.White else StudioColors.TextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Annuler",
                                color = if (state.canUndo) Color.White else StudioColors.TextMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    Surface(
                        onClick = onRedo,
                        enabled = state.canRedo,
                        shape = RoundedCornerShape(12.dp),
                        color = StudioColors.SurfaceCardAlt,
                        border = BorderStroke(1.dp, StudioColors.Border),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("match_redo_button"),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Redo,
                                contentDescription = "Rétablir",
                                tint = if (state.canRedo) Color.White else StudioColors.TextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Rétablir",
                                color = if (state.canRedo) Color.White else StudioColors.TextMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        // Primary Goal Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            EventActionButton(
                label = "BUT ${state.homeTeam.abbreviation}",
                icon = Icons.Default.SportsSoccer,
                bgColor = StudioColors.Success,
                contentColor = Color.Black,
                onClick = { pendingEvent = MatchEventType.GOAL_HOME to TeamSide.HOME },
                testTag = "event_goal_home",
                modifier = Modifier.weight(1f).height(64.dp),
            )
            EventActionButton(
                label = "BUT ${state.awayTeam.abbreviation}",
                icon = Icons.Default.SportsSoccer,
                bgColor = StudioColors.FacebookBlue,
                contentColor = Color.White,
                onClick = { pendingEvent = MatchEventType.GOAL_AWAY to TeamSide.AWAY },
                testTag = "event_goal_away",
                modifier = Modifier.weight(1f).height(64.dp),
            )
        }

        EventActionButton(
            label = "ANNULER LE DERNIER BUT",
            icon = Icons.Default.Cancel,
            bgColor = StudioColors.ErrorSoft,
            contentColor = StudioColors.Error,
            borderColor = StudioColors.Error.copy(alpha = 0.55f),
            onClick = onCancelLastGoal,
            testTag = "event_cancel_goal",
            modifier = Modifier.fillMaxWidth().height(52.dp),
        )

        // Match incidents grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EventActionButton(
                label = "Hors-jeu",
                icon = Icons.Default.Flag,
                bgColor = StudioColors.WarningSoft,
                contentColor = StudioColors.Warning,
                borderColor = StudioColors.Warning.copy(alpha = 0.45f),
                onClick = { onRecordEvent(MatchEventType.OFFSIDE, TeamSide.NONE, null, null) },
                testTag = "event_offside",
                modifier = Modifier.weight(1f).height(54.dp),
            )
            EventActionButton(
                label = "Penalty",
                icon = Icons.Default.SportsSoccer,
                bgColor = StudioColors.VioletSoft,
                contentColor = StudioColors.VioletEnd,
                borderColor = StudioColors.VioletAccent.copy(alpha = 0.45f),
                onClick = { pendingEvent = MatchEventType.PENALTY to TeamSide.HOME },
                testTag = "event_penalty",
                modifier = Modifier.weight(1f).height(54.dp),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EventActionButton(
                label = "Carton jaune",
                icon = Icons.Default.Style,
                bgColor = Color(0x29FACC15),
                contentColor = Color(0xFFFACC15),
                borderColor = Color(0x80FACC15),
                onClick = { pendingEvent = MatchEventType.YELLOW_CARD to TeamSide.HOME },
                testTag = "event_yellow_card",
                modifier = Modifier.weight(1f).height(54.dp),
            )
            EventActionButton(
                label = "Carton rouge",
                icon = Icons.Default.Style,
                bgColor = StudioColors.ErrorSoft,
                contentColor = StudioColors.Error,
                borderColor = StudioColors.Error.copy(alpha = 0.5f),
                onClick = { pendingEvent = MatchEventType.RED_CARD to TeamSide.HOME },
                testTag = "event_red_card",
                modifier = Modifier.weight(1f).height(54.dp),
            )
        }
        EventActionButton(
            label = "Remplacement",
            icon = Icons.Default.SwapHoriz,
            bgColor = Color(0x2438BDF8),
            contentColor = Color(0xFF38BDF8),
            borderColor = Color(0x7038BDF8),
            onClick = { pendingEvent = MatchEventType.SUBSTITUTION to TeamSide.HOME },
            testTag = "event_substitution",
            modifier = Modifier.fillMaxWidth().height(54.dp),
        )

        MatchSectionCard(title = "Transitions de période") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EventActionButton(
                    label = "Mi-temps",
                    icon = Icons.Default.Timer,
                    bgColor = StudioColors.SurfaceCardAlt,
                    contentColor = Color.White,
                    borderColor = StudioColors.Border,
                    onClick = { onSetPeriod(MatchPeriod.HALF_TIME) },
                    testTag = "event_half_time",
                    modifier = Modifier.weight(1f).height(50.dp),
                )
                EventActionButton(
                    label = "2ème MT",
                    icon = Icons.Default.PlayArrow,
                    bgColor = StudioColors.SurfaceCardAlt,
                    contentColor = Color.White,
                    borderColor = StudioColors.Border,
                    onClick = { onSetPeriod(MatchPeriod.SECOND_HALF) },
                    testTag = "event_second_half",
                    modifier = Modifier.weight(1f).height(50.dp),
                )
                EventActionButton(
                    label = "Fin",
                    icon = Icons.Default.Flag,
                    bgColor = Color(0x2DF42A68),
                    contentColor = StudioColors.LivePink,
                    borderColor = StudioColors.LivePink.copy(alpha = 0.5f),
                    onClick = { onSetPeriod(MatchPeriod.FULL_TIME) },
                    testTag = "event_full_time",
                    modifier = Modifier.weight(1f).height(50.dp),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    pendingEvent?.let { (type, defaultSide) ->
        EventPlayerDialog(
            state = state,
            type = type,
            initialSide = defaultSide,
            onDismiss = { pendingEvent = null },
            onConfirm = { side, playerName, shirt ->
                onRecordEvent(type, side, playerName, shirt)
                pendingEvent = null
            },
        )
    }
}

@Composable
private fun EventActionButton(
    label: String,
    icon: ImageVector,
    bgColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    borderColor: Color = Color.Transparent,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = if (borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null,
        modifier = modifier.testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                color = contentColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun EventPlayerDialog(
    state: MatchState,
    type: MatchEventType,
    initialSide: TeamSide,
    onDismiss: () -> Unit,
    onConfirm: (TeamSide, String?, String?) -> Unit,
) {
    var side by remember { mutableStateOf(initialSide) }
    var playerName by remember { mutableStateOf("") }
    var shirtNumber by remember { mutableStateOf("") }
    val showTeamSelector = type != MatchEventType.GOAL_HOME && type != MatchEventType.GOAL_AWAY

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioColors.SurfaceCard,
        titleContentColor = StudioColors.TextPrimary,
        textContentColor = StudioColors.TextSecondary,
        title = { Text(type.labelFr, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (showTeamSelector) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            TeamSide.HOME to state.homeTeam.abbreviation,
                            TeamSide.AWAY to state.awayTeam.abbreviation,
                        ).forEach { (candidate, abbr) ->
                            val selected = side == candidate
                            Surface(
                                onClick = { side = candidate },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) StudioColors.VioletStart else StudioColors.SurfaceCardAlt,
                                modifier = Modifier.weight(1f).height(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(abbr, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                StudioMatchTextField(
                    label = "Nom du joueur (optionnel)",
                    value = playerName,
                    onValueChange = { playerName = it },
                    testTag = "event_dialog_player_name",
                )
                StudioMatchTextField(
                    label = "Numéro de maillot (optionnel)",
                    value = shirtNumber,
                    onValueChange = { shirtNumber = it.take(3) },
                    keyboardType = KeyboardType.Number,
                    testTag = "event_dialog_shirt_number",
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(side, playerName.ifBlank { null }, shirtNumber.ifBlank { null }) },
                modifier = Modifier.testTag("event_dialog_confirm"),
            ) {
                Text("Valider", color = StudioColors.Success, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = StudioColors.TextSecondary)
            }
        },
    )
}
