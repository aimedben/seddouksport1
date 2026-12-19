package com.vivid.feature.streaming.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Scoreboard
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vivid.feature.streaming.StreamingViewModel
import com.vivid.feature.streaming.match.MatchEventType
import com.vivid.feature.streaming.match.MatchViewModel
import com.vivid.feature.streaming.ui.studio.match.MatchControlTab
import com.vivid.feature.streaming.ui.studio.match.ScoreboardBarPreview

/**
 * Harmonized Sports Live Studio Widgets hub organized into:
 * - Scoreboard
 * - Match Events
 * - Overlays
 * - Broadcast
 *
 * Preserves 100% of real Vivid scenes/widgets/privacy controls via [StreamingViewModel]
 * while matching the exact obsidian-dark + violet/pink visual system of Seddouk Sports.
 */
@Composable
fun StudioWidgetsScreen(
    matchViewModel: MatchViewModel,
    streamingViewModel: StreamingViewModel,
    onBack: () -> Unit,
    onOpenMatchTab: (MatchControlTab) -> Unit,
    onOpenAdvancedSceneEditor: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val matchState by matchViewModel.state.collectAsStateWithLifecycle()
    val scenes by streamingViewModel.scenes.collectAsStateWithLifecycle(emptyList())
    val widgets by streamingViewModel.widgets.collectAsStateWithLifecycle(emptyList())
    val privacyEnabled by streamingViewModel.privacyEnabled.collectAsStateWithLifecycle(false)
    val autoSwitch by streamingViewModel.autoSwitchEnabled.collectAsStateWithLifecycle()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioColors.Background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("studio_widgets_back")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Retour",
                        tint = StudioColors.TextPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Widgets",
                        color = StudioColors.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Éléments graphiques de diffusion",
                        color = StudioColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StudioColors.VioletSoft,
                    onClick = onOpenAdvancedSceneEditor,
                    modifier = Modifier.padding(end = 8.dp).testTag("widgets_open_advanced_editor"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = StudioColors.VioletEnd, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Éditeur", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // CATEGORY 1: SCOREBOARD
                WidgetCategoryHeader("Scoreboard")
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = StudioColors.SurfaceCard,
                    border = BorderStroke(1.dp, StudioColors.Border),
                    modifier = Modifier.fillMaxWidth().testTag("widget_card_scoreboard"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            WidgetIconBox(Icons.Default.Scoreboard, StudioColors.VioletEnd)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Scoreboard TV", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("Scores, logos, équipes et chronomètre", color = StudioColors.TextSecondary, fontSize = 12.sp)
                            }
                            Switch(
                                checked = matchState.scoreboardConfig.visible,
                                onCheckedChange = {
                                    matchViewModel.updateScoreboardConfig(matchState.scoreboardConfig.copy(visible = it))
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = StudioColors.Success,
                                ),
                                modifier = Modifier.testTag("widget_scoreboard_switch"),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(StudioColors.BackgroundElevated, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ScoreboardBarPreview(state = matchState)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WidgetPillButton("Personnaliser", Icons.Default.Tune, Modifier.weight(1f)) {
                                onOpenMatchTab(MatchControlTab.SCOREBOARD)
                            }
                            WidgetPillButton("Chrono", Icons.Default.Timer, Modifier.weight(1f)) {
                                onOpenMatchTab(MatchControlTab.CLOCK)
                            }
                        }
                    }
                }

                // CATEGORY 2: MATCH EVENTS
                WidgetCategoryHeader("Événements de match")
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
                        val quickItems = listOf(
                            Triple("But", Icons.Default.SportsSoccer, MatchEventType.GOAL_HOME to StudioColors.Success),
                            Triple("Penalty", Icons.Default.SportsSoccer, MatchEventType.PENALTY to StudioColors.VioletEnd),
                            Triple("Jaune", Icons.Default.Style, MatchEventType.YELLOW_CARD to Color(0xFFFACC15)),
                            Triple("Rouge", Icons.Default.Style, MatchEventType.RED_CARD to StudioColors.Error),
                            Triple("Hors-jeu", Icons.Default.Flag, MatchEventType.OFFSIDE to StudioColors.Warning),
                            Triple("Rempl.", Icons.Default.SwapHoriz, MatchEventType.SUBSTITUTION to Color(0xFF38BDF8)),
                        )
                        quickItems.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                pair.forEach { (label, icon, meta) ->
                                    val (evType, color) = meta
                                    Surface(
                                        onClick = { matchViewModel.triggerGraphic(evType) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = StudioColors.SurfaceCardAlt,
                                        border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
                                        modifier = Modifier.weight(1f).height(50.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // CATEGORY 3: OVERLAYS
                WidgetCategoryHeader("Overlays et animations")
                WidgetActionCard(
                    icon = Icons.Default.AutoAwesome,
                    accent = StudioColors.LivePink,
                    title = "Bannières animées",
                    subtitle = "${matchState.customAnimations.size} animation(s) personnalisée(s) • Style ${matchState.graphicStyle.labelFr}",
                    active = matchState.activeGraphic != null,
                    statusLabel = if (matchState.activeGraphic != null) "Actif" else "Prêt",
                    onClick = { onOpenMatchTab(MatchControlTab.GRAPHICS) },
                    testTag = "widget_card_animations",
                )
                WidgetActionCard(
                    icon = Icons.Default.Replay,
                    accent = StudioColors.TikTokCyan,
                    title = "Badge Replay instantané",
                    subtitle = "Tampon glissant ${"%.1f".format(matchState.replay.bufferReadySeconds)} s prêt",
                    active = matchState.replay.isPlayingReplay,
                    statusLabel = if (matchState.replay.isPlayingReplay) "En cours" else "Veille",
                    onClick = { onOpenMatchTab(MatchControlTab.REPLAY) },
                    testTag = "widget_card_replay",
                )
                // Existing Vivid StreamWidgets preserved
                widgets.forEach { widget ->
                    WidgetToggleCard(
                        icon = Icons.Default.GridView,
                        accent = StudioColors.VioletAccent,
                        title = widget.name,
                        subtitle = widget.type.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() },
                        checked = widget.enabled,
                        onCheckedChange = { streamingViewModel.updateWidget(widget.copy(enabled = it)) },
                        onClick = onOpenAdvancedSceneEditor,
                    )
                }

                // CATEGORY 4: BROADCAST
                WidgetCategoryHeader("Diffusion et scènes")
                WidgetToggleCard(
                    icon = Icons.Default.BlurOn,
                    accent = StudioColors.Warning,
                    title = "Protection vie privée",
                    subtitle = "Floutage des zones et visages sur le flux",
                    checked = privacyEnabled,
                    onCheckedChange = streamingViewModel::setPrivacyEnabled,
                    onClick = onOpenAdvancedSceneEditor,
                )
                WidgetToggleCard(
                    icon = Icons.Default.Layers,
                    accent = StudioColors.FacebookBlue,
                    title = "Bascule automatique de scènes",
                    subtitle = "${scenes.size} scène(s) configurée(s)",
                    checked = autoSwitch,
                    onCheckedChange = streamingViewModel::setAutoSwitchEnabled,
                    onClick = onOpenAdvancedSceneEditor,
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun WidgetCategoryHeader(title: String) {
    Text(
        text = title.uppercase(),
        color = StudioColors.TextSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
}

@Composable
private fun WidgetIconBox(icon: ImageVector, accent: Color) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .background(accent.copy(alpha = 0.18f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun WidgetPillButton(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = StudioColors.SurfaceCardAlt,
        border = BorderStroke(1.dp, StudioColors.Border),
        modifier = modifier.height(44.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = StudioColors.VioletEnd, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun WidgetActionCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    active: Boolean,
    statusLabel: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = StudioColors.SurfaceCard,
        border = BorderStroke(1.dp, if (active) accent.copy(alpha = 0.7f) else StudioColors.Border),
        modifier = Modifier.fillMaxWidth().testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WidgetIconBox(icon, accent)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = StudioColors.TextSecondary, fontSize = 11.sp)
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (active) StudioColors.SuccessSoft else StudioColors.SurfaceCardAlt,
            ) {
                Text(
                    text = statusLabel,
                    color = if (active) StudioColors.Success else StudioColors.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = StudioColors.TextSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun WidgetToggleCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = StudioColors.SurfaceCard,
        border = BorderStroke(1.dp, StudioColors.Border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WidgetIconBox(icon, accent)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = StudioColors.TextSecondary, fontSize = 11.sp)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = StudioColors.Success,
                ),
            )
        }
    }
}
