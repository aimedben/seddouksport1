package com.vivid.feature.streaming.ui.studio.match

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import com.vivid.feature.streaming.match.ActiveGraphicOverlay
import com.vivid.feature.streaming.match.CustomAnimationEntry
import com.vivid.feature.streaming.match.GraphicAnimationStyle
import com.vivid.feature.streaming.match.MatchEvent
import com.vivid.feature.streaming.match.MatchEventType
import com.vivid.feature.streaming.match.MatchState
import com.vivid.feature.streaming.match.ReplayDurationOption
import com.vivid.feature.streaming.match.ReplaySpeedOption
import com.vivid.feature.streaming.match.StingerSource
import com.vivid.feature.streaming.match.StingerTransitionPlayer
import com.vivid.feature.streaming.match.TeamSide
import com.vivid.feature.streaming.ui.studio.StudioColors

@Composable
fun InstantReplayTab(
    state: MatchState,
    availableStingers: List<CustomAnimationEntry>,
    resolveStingerSource: (CustomAnimationEntry) -> StingerSource?,
    onSelectDuration: (ReplayDurationOption) -> Unit,
    onSelectSpeed: (ReplaySpeedOption) -> Unit,
    onEventTitleChange: (String) -> Unit,
    onStartReplay: () -> Unit,
    onReturnToLive: () -> Unit,
    onSaveClip: () -> Unit,
    onToggleStingerEnabled: (Boolean) -> Unit = {},
    onToggleStingerAudio: (Boolean) -> Unit = {},
    onStingerCutPointChange: (Float) -> Unit = {},
    onPreviewStinger: (CustomAnimationEntry) -> Unit = {},
    onOpenAnimationsTab: () -> Unit = {},
) {
    val replay = state.replay
    val bufferRatio = (replay.bufferReadySeconds / replay.maxBufferSeconds.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BroadcastMonitorPreview(state = state)

        MatchSectionCard(title = "Tampon vidéo glissant (Direct continu)") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (replay.isPlayingReplay) StudioColors.TikTokCyan else StudioColors.Success),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (replay.isPlayingReplay) "Replay à l'antenne" else "Capture continue active",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = "${"%.1f".format(replay.bufferReadySeconds)}s / ${replay.maxBufferSeconds}s",
                    color = StudioColors.TextSecondary,
                    fontSize = 12.sp,
                )
            }
            LinearProgressIndicator(
                progress = { bufferRatio },
                color = if (replay.isPlayingReplay) StudioColors.TikTokCyan else StudioColors.Success,
                trackColor = StudioColors.Border,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )
            Text(
                text = "La caméra continue de filmer et le flux YouTube/RTMP reste connecté pendant le replay.",
                color = StudioColors.TextMuted,
                fontSize = 11.sp,
            )
        }

        // Active Full-Screen Replay Transition (Stinger) Card
        val activeStinger = remember(availableStingers, replay.selectedStingerId) {
            availableStingers.firstOrNull { it.id == replay.selectedStingerId }
                ?: availableStingers.firstOrNull()
                ?: CustomAnimationEntry.bundledDefault()
        }
        val activeSource = remember(activeStinger) { resolveStingerSource(activeStinger) }
        MatchSectionCard(title = "Transition Replay plein écran (Stinger)") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Jouer l'animation avant & après",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Déclenchée à l'entrée en Replay et au retour Direct.",
                        color = StudioColors.TextMuted,
                        fontSize = 11.sp,
                    )
                }
                Switch(
                    checked = replay.stingerEnabled,
                    onCheckedChange = onToggleStingerEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = StudioColors.VioletStart,
                    ),
                    modifier = Modifier.testTag("replay_stinger_toggle"),
                )
            }

            if (replay.stingerEnabled) {
                StingerCompactRow(
                    entry = activeStinger,
                    source = activeSource,
                    selected = true,
                    onSelect = {},
                    onPreview = { onPreviewStinger(activeStinger) },
                    onDelete = null,
                    testTagPrefix = "replay_active_stinger",
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Son de la transition",
                        color = StudioColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                    Switch(
                        checked = replay.stingerAudioEnabled,
                        onCheckedChange = onToggleStingerAudio,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = StudioColors.Success,
                        ),
                        modifier = Modifier.testTag("replay_stinger_audio_toggle"),
                    )
                }

                MatchSliderRow(
                    label = "Point de bascule Live ↔ Replay",
                    value = replay.stingerCutPointFraction,
                    range = 0.35f..0.80f,
                    valueLabel = "${(replay.stingerCutPointFraction * 100f).toInt()}%",
                    onValueChange = onStingerCutPointChange,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        onClick = { onPreviewStinger(activeStinger) },
                        shape = RoundedCornerShape(10.dp),
                        color = StudioColors.VioletSoft,
                        border = BorderStroke(1.dp, StudioColors.VioletAccent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("replay_stinger_preview_btn"),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Tester", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(
                        onClick = onOpenAnimationsTab,
                        shape = RoundedCornerShape(10.dp),
                        color = StudioColors.SurfaceCardAlt,
                        border = BorderStroke(1.dp, StudioColors.Border),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("replay_stinger_manage_btn"),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.VideoFile, contentDescription = null, tint = StudioColors.TikTokCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Changer / Importer", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        MatchSectionCard(title = "Paramètres du Replay") {
            Text("Durée avant l'action", color = StudioColors.TextSecondary, fontSize = 12.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReplayDurationOption.entries.forEach { option ->
                    val selected = replay.selectedDuration == option
                    Surface(
                        onClick = { onSelectDuration(option) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) StudioColors.VioletStart else StudioColors.SurfaceCardAlt,
                        border = BorderStroke(1.dp, if (selected) StudioColors.VioletEnd else StudioColors.Border),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("replay_duration_${option.seconds}"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(option.label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }

            Text("Vitesse de lecture", color = StudioColors.TextSecondary, fontSize = 12.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReplaySpeedOption.entries.forEach { speed ->
                    val selected = replay.selectedSpeed == speed
                    Surface(
                        onClick = { onSelectSpeed(speed) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) StudioColors.TikTokCyan.copy(alpha = 0.25f) else StudioColors.SurfaceCardAlt,
                        border = BorderStroke(
                            1.dp,
                            if (selected) StudioColors.TikTokCyan else StudioColors.Border,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("replay_speed_${speed.name.lowercase()}"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                speed.label,
                                color = if (selected) StudioColors.TikTokCyan else Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
            }

            StudioMatchTextField(
                label = "Titre affiché (ex: BUT, OCCASION, FAUTE)",
                value = replay.eventTitle,
                onValueChange = onEventTitleChange,
                testTag = "replay_event_title_input",
            )
        }

        // Main Replay Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioColors.PrimaryVioletBrush)
                    .clickable(onClick = onStartReplay)
                    .testTag("replay_start_button"),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Replay, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Lancer Replay", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioColors.LiveRed)
                    .clickable(onClick = onReturnToLive)
                    .testTag("replay_return_live_button"),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LiveTv, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Retour au direct", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }

        Surface(
            onClick = onSaveClip,
            shape = RoundedCornerShape(14.dp),
            color = StudioColors.SurfaceCardAlt,
            border = BorderStroke(1.dp, StudioColors.Border),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("replay_save_clip_button"),
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.MovieCreation, contentDescription = null, tint = StudioColors.GoldPro, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sauvegarder le moment en clip MP4", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun BroadcastGraphicsTab(
    state: MatchState,
    availableStingers: List<CustomAnimationEntry>,
    resolveStingerSource: (CustomAnimationEntry) -> StingerSource?,
    onTriggerGraphic: (MatchEventType) -> Unit,
    onHideGraphic: () -> Unit,
    onDurationChange: (Long) -> Unit,
    onStyleChange: (GraphicAnimationStyle) -> Unit,
    onImportAnimation: (Uri) -> Unit,
    onSelectStinger: (String) -> Unit = {},
    onDeleteAnimation: (String) -> Unit = {},
    onPreviewStinger: (CustomAnimationEntry) -> Unit = {},
) {
    var previewType by remember { mutableStateOf<MatchEventType?>(null) }
    val animationPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) onImportAnimation(uri) }

    val previewOverlay = previewType?.let { type ->
        ActiveGraphicOverlay(
            id = "preview",
            type = type,
            title = type.bannerTitle,
            subtitle = "${state.homeTeam.abbreviation} ${state.homeScore} - ${state.awayScore} ${state.awayTeam.abbreviation}",
            accentColorHex = type.accentHex,
            style = state.graphicStyle,
            startedAtMs = System.currentTimeMillis(),
            durationMs = state.graphicDurationMs,
            persistent = true,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BroadcastMonitorPreview(state = state, previewGraphic = previewOverlay)

        MatchSectionCard(title = "Réglages des animations") {
            MatchSliderRow(
                label = "Durée d'affichage",
                value = state.graphicDurationMs / 1000f,
                range = 1.5f..10f,
                valueLabel = "${"%.1f".format(state.graphicDurationMs / 1000f)} s",
                onValueChange = { onDurationChange((it * 1000f).toLong()) },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GraphicAnimationStyle.entries.forEach { style ->
                    val active = state.graphicStyle == style
                    Surface(
                        onClick = { onStyleChange(style) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) StudioColors.VioletStart else StudioColors.SurfaceCardAlt,
                        modifier = Modifier.weight(1f).height(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(style.labelFr, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    onClick = onHideGraphic,
                    shape = RoundedCornerShape(12.dp),
                    color = StudioColors.ErrorSoft,
                    border = BorderStroke(1.dp, StudioColors.Error.copy(alpha = 0.5f)),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("graphics_hide_button"),
                ) {
                    Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = StudioColors.Error, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Masquer", color = StudioColors.Error, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(
                    onClick = {
                        animationPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = StudioColors.VioletSoft,
                    border = BorderStroke(1.dp, StudioColors.VioletAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("graphics_import_button"),
                ) {
                    Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = StudioColors.VioletEnd, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Importer GIF/MP4", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        MatchSectionCard(
            title = "Animations vidéo Replay (Stingers) • ${availableStingers.size}",
        ) {
            Text(
                text = "La vidéo sélectionnée s'affiche en plein écran à chaque déclenchement du Replay ET au retour au direct (sur YouTube et sur l'écran).",
                color = StudioColors.TextMuted,
                fontSize = 11.sp,
            )
            availableStingers.forEach { entry ->
                val isSelected = state.replay.selectedStingerId == entry.id
                val source = remember(entry) { resolveStingerSource(entry) }
                StingerCompactRow(
                    entry = entry,
                    source = source,
                    selected = isSelected,
                    onSelect = { onSelectStinger(entry.id) },
                    onPreview = { onPreviewStinger(entry) },
                    onDelete = if (entry.isBundled) null else ({ onDeleteAnimation(entry.id) }),
                    testTagPrefix = "stinger_item_${entry.id}",
                )
            }
            Surface(
                onClick = {
                    animationPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                    )
                },
                shape = RoundedCornerShape(12.dp),
                color = StudioColors.VioletSoft,
                border = BorderStroke(1.dp, StudioColors.VioletAccent.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("graphics_import_stinger_button"),
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = StudioColors.VioletEnd, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Importer une vidéo d'animation (MP4 / WebM / GIF)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        MatchSectionCard(title = "Bannières animées (ne modifient pas le score)") {
            val types = listOf(
                MatchEventType.GOAL_HOME,
                MatchEventType.CANCEL_GOAL,
                MatchEventType.OFFSIDE,
                MatchEventType.PENALTY,
                MatchEventType.YELLOW_CARD,
                MatchEventType.RED_CARD,
                MatchEventType.SUBSTITUTION,
                MatchEventType.MATCH_START,
                MatchEventType.HALF_TIME,
                MatchEventType.FULL_TIME,
                MatchEventType.INSTANT_REPLAY,
            )
            types.chunked(2).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    row.forEach { type ->
                        val accent = parseHexOrDefault(type.accentHex, StudioColors.VioletStart)
                        Surface(
                            onClick = {
                                previewType = type
                                onTriggerGraphic(type)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = StudioColors.SurfaceCardAlt,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("graphic_trigger_${type.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(accent),
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = type.bannerTitle,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    if (row.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun MatchHistoryTab(
    state: MatchState,
    onEditEvent: (String, String?, String?, String?) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onSaveMatch: () -> Unit,
    onExportSummary: () -> Unit,
) {
    var editing by remember { mutableStateOf<MatchEvent?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                onClick = onSaveMatch,
                shape = RoundedCornerShape(14.dp),
                color = StudioColors.VioletSoft,
                border = BorderStroke(1.dp, StudioColors.VioletAccent.copy(alpha = 0.55f)),
                modifier = Modifier.weight(1f).height(50.dp).testTag("match_history_save"),
            ) {
                Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Save, contentDescription = null, tint = StudioColors.VioletEnd, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sauvegarder", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
            Surface(
                onClick = onExportSummary,
                shape = RoundedCornerShape(14.dp),
                color = StudioColors.SuccessSoft,
                border = BorderStroke(1.dp, StudioColors.Success.copy(alpha = 0.55f)),
                modifier = Modifier.weight(1f).height(50.dp).testTag("match_history_export"),
            ) {
                Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = StudioColors.Success, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Exporter résumé", color = StudioColors.Success, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }

        MatchSectionCard(title = "Chronologie du match (${state.events.size})") {
            if (state.events.isEmpty()) {
                Text(
                    text = "Aucun événement enregistré pour le moment.",
                    color = StudioColors.TextMuted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                state.events.sortedByDescending { it.timestampMs }.forEach { ev ->
                    val accent = parseHexOrDefault(ev.type.accentHex, StudioColors.VioletStart)
                    val teamText = when (ev.teamSide) {
                        TeamSide.HOME -> state.homeTeam.abbreviation
                        TeamSide.AWAY -> state.awayTeam.abbreviation
                        TeamSide.NONE -> ""
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StudioColors.SurfaceCardAlt,
                        border = BorderStroke(1.dp, if (ev.isCancelled) StudioColors.Error.copy(alpha = 0.35f) else StudioColors.Border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = accent.copy(alpha = 0.2f),
                            ) {
                                Text(
                                    text = ev.formatMinute(),
                                    color = accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ev.type.labelFr + if (teamText.isNotBlank()) " • $teamText" else "",
                                    color = if (ev.isCancelled) StudioColors.TextMuted else Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = if (ev.isCancelled) TextDecoration.LineThrough else TextDecoration.None,
                                )
                                val meta = listOfNotNull(
                                    ev.formatPlayer(),
                                    ev.note,
                                    if (ev.isCancelled) "Annulé" else null,
                                    if (!ev.replayClipPath.isNullOrBlank()) "Replay dispo" else null,
                                ).joinToString(" • ")
                                if (meta.isNotBlank()) {
                                    Text(meta, color = StudioColors.TextSecondary, fontSize = 11.sp)
                                }
                            }
                            IconButton(onClick = { editing = ev }) {
                                Icon(Icons.Default.Edit, contentDescription = "Modifier", tint = StudioColors.TextSecondary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDeleteEvent(ev.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Supprimer", tint = StudioColors.Error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        if (state.savedMatches.isNotEmpty()) {
            MatchSectionCard(title = "Matchs sauvegardés (${state.savedMatches.size})") {
                state.savedMatches.take(10).forEach { record ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StudioColors.SurfaceCardAlt,
                        border = BorderStroke(1.dp, StudioColors.Border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(record.config.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "${record.homeTeam.abbreviation} vs ${record.awayTeam.abbreviation} • ${record.events.size} événements",
                                    color = StudioColors.TextSecondary,
                                    fontSize = 11.sp,
                                )
                            }
                            Text(
                                "${record.homeScore} - ${record.awayScore}",
                                color = StudioColors.VioletEnd,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    editing?.let { ev ->
        var pName by remember(ev.id) { mutableStateOf(ev.playerName.orEmpty()) }
        var pNum by remember(ev.id) { mutableStateOf(ev.shirtNumber.orEmpty()) }
        var note by remember(ev.id) { mutableStateOf(ev.note.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = StudioColors.SurfaceCard,
            titleContentColor = StudioColors.TextPrimary,
            title = { Text("Modifier l'événement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioMatchTextField("Joueur", pName, { pName = it })
                    StudioMatchTextField("Numéro", pNum, { pNum = it })
                    StudioMatchTextField("Note", note, { note = it })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onEditEvent(ev.id, pName, pNum, note)
                    editing = null
                }) {
                    Text("Enregistrer", color = StudioColors.Success, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) {
                    Text("Annuler", color = StudioColors.TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun StingerCompactRow(
    entry: CustomAnimationEntry,
    source: StingerSource?,
    selected: Boolean,
    onSelect: () -> Unit,
    onPreview: () -> Unit,
    onDelete: (() -> Unit)?,
    testTagPrefix: String,
) {
    val context = LocalContext.current
    var thumb by remember(source?.cacheKey) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(source?.cacheKey) {
        if (source != null && entry.isVideo) {
            thumb = StingerTransitionPlayer.extractThumbnail(context, source)
        }
    }

    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) StudioColors.VioletSoft else StudioColors.SurfaceCardAlt,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) StudioColors.TikTokCyan else StudioColors.Border,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTagPrefix),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 16:9 Thumbnail
            Box(
                modifier = Modifier
                    .width(82.dp)
                    .height(46.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                val img = remember(thumb) { thumb?.takeIf { !it.isRecycled }?.asImageBitmap() }
                if (img != null) {
                    Image(
                        bitmap = img,
                        contentDescription = entry.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.VideoFile,
                        contentDescription = null,
                        tint = StudioColors.TikTokCyan,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${if (entry.isVideo) "VIDÉO" else "GIF"} • ${"%.1f".format(entry.durationMs / 1000f)} s",
                        color = StudioColors.TextSecondary,
                        fontSize = 10.5.sp,
                    )
                    if (selected) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = StudioColors.TikTokCyan.copy(alpha = 0.2f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = StudioColors.TikTokCyan,
                                    modifier = Modifier.size(10.dp),
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = "ACTIVE REPLAY",
                                    color = StudioColors.TikTokCyan,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }
            }
            IconButton(
                onClick = onPreview,
                modifier = Modifier.testTag("${testTagPrefix}_preview"),
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Aperçu ${entry.name}",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("${testTagPrefix}_delete"),
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Supprimer ${entry.name}",
                        tint = StudioColors.Error,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
    }
}
