package com.vivid.feature.streaming.ui.studio.match

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vivid.feature.streaming.match.GraphicAnimationStyle
import com.vivid.feature.streaming.match.MatchConfig
import com.vivid.feature.streaming.match.MatchState
import com.vivid.feature.streaming.match.ScoreboardConfig
import com.vivid.feature.streaming.match.ScoreboardTemplate
import com.vivid.feature.streaming.match.Team
import com.vivid.feature.streaming.match.TeamSide
import com.vivid.feature.streaming.ui.studio.StudioColors

private val ClubColorSwatches = listOf(
    "#6B35FF", "#1877F2", "#EF4444", "#2ED56E",
    "#F59E0B", "#0EA5E9", "#EC4899", "#111827",
    "#FFFFFF", "#FACC15",
)

@Composable
fun MatchSetupTab(
    state: MatchState,
    onUpdateConfig: (MatchConfig) -> Unit,
    onUpdateHomeTeam: (Team) -> Unit,
    onUpdateAwayTeam: (Team) -> Unit,
    onImportLogo: (TeamSide, Uri) -> Unit,
) {
    val homeLogoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) onImportLogo(TeamSide.HOME, uri) }

    val awayLogoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) onImportLogo(TeamSide.AWAY, uri) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BroadcastMonitorPreview(state = state)

        TeamConfigCard(
            heading = "Équipe Domicile",
            team = state.homeTeam,
            onTeamChange = onUpdateHomeTeam,
            onPickLogo = {
                homeLogoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            tagPrefix = "match_home",
        )

        TeamConfigCard(
            heading = "Équipe Extérieur",
            team = state.awayTeam,
            onTeamChange = onUpdateAwayTeam,
            onPickLogo = {
                awayLogoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            tagPrefix = "match_away",
        )

        MatchSectionCard(title = "Informations du match") {
            StudioMatchTextField(
                label = "Titre du match",
                value = state.config.title,
                onValueChange = { onUpdateConfig(state.config.copy(title = it)) },
                testTag = "match_config_title",
            )
            StudioMatchTextField(
                label = "Compétition",
                value = state.config.competition,
                onValueChange = { onUpdateConfig(state.config.copy(competition = it)) },
                testTag = "match_config_competition",
            )
            StudioMatchTextField(
                label = "Stade / Lieu",
                value = state.config.stadium,
                onValueChange = { onUpdateConfig(state.config.copy(stadium = it)) },
                testTag = "match_config_stadium",
            )
            StudioMatchTextField(
                label = "Date du match",
                value = state.config.dateIso,
                onValueChange = { onUpdateConfig(state.config.copy(dateIso = it)) },
                testTag = "match_config_date",
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioMatchTextField(
                    label = "Mi-temps (min)",
                    value = state.config.halfDurationMinutes.toString(),
                    onValueChange = { v ->
                        v.toIntOrNull()?.coerceIn(1, 90)?.let {
                            onUpdateConfig(state.config.copy(halfDurationMinutes = it))
                        }
                    },
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                    testTag = "match_config_half_duration",
                )
                StudioMatchTextField(
                    label = "Périodes",
                    value = state.config.periodCount.toString(),
                    onValueChange = { v ->
                        v.toIntOrNull()?.coerceIn(1, 4)?.let {
                            onUpdateConfig(state.config.copy(periodCount = it))
                        }
                    },
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                    testTag = "match_config_periods",
                )
                StudioMatchTextField(
                    label = "Pause (min)",
                    value = state.config.halfTimeDurationMinutes.toString(),
                    onValueChange = { v ->
                        v.toIntOrNull()?.coerceIn(1, 30)?.let {
                            onUpdateConfig(state.config.copy(halfTimeDurationMinutes = it))
                        }
                    },
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                    testTag = "match_config_halftime",
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun TeamConfigCard(
    heading: String,
    team: Team,
    onTeamChange: (Team) -> Unit,
    onPickLogo: () -> Unit,
    tagPrefix: String,
) {
    MatchSectionCard(title = heading) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TeamLogoDot(team = team, sizeDp = 54f)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (team.logoPath != null) "Logo personnalisé chargé" else "Aucun logo importé",
                    color = StudioColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "PNG, JPG ou WebP • qualité originale",
                    color = StudioColors.TextMuted,
                    fontSize = 11.sp,
                )
            }
            Surface(
                onClick = onPickLogo,
                shape = RoundedCornerShape(12.dp),
                color = StudioColors.VioletSoft,
                border = BorderStroke(1.dp, StudioColors.VioletAccent.copy(alpha = 0.5f)),
                modifier = Modifier.testTag("${tagPrefix}_logo_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.AddPhotoAlternate,
                        contentDescription = "Importer le logo",
                        tint = StudioColors.VioletEnd,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Logo", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioMatchTextField(
                label = "Nom du club",
                value = team.name,
                onValueChange = { onTeamChange(team.copy(name = it)) },
                modifier = Modifier.weight(2f),
                testTag = "${tagPrefix}_name",
            )
            StudioMatchTextField(
                label = "Abrév.",
                value = team.abbreviation,
                onValueChange = { onTeamChange(team.copy(abbreviation = it.take(4).uppercase())) },
                modifier = Modifier.weight(1f),
                testTag = "${tagPrefix}_abbr",
            )
        }

        ColorSwatchRow(
            label = "Couleur principale",
            selectedHex = team.primaryColorHex,
            onSelect = { onTeamChange(team.copy(primaryColorHex = it)) },
        )
        ColorSwatchRow(
            label = "Couleur secondaire",
            selectedHex = team.secondaryColorHex,
            onSelect = { onTeamChange(team.copy(secondaryColorHex = it)) },
        )
    }
}

@Composable
fun ScoreboardEditorTab(
    state: MatchState,
    onUpdateConfig: (ScoreboardConfig) -> Unit,
    onSelectTemplate: (ScoreboardTemplate) -> Unit,
) {
    val cfg = state.scoreboardConfig
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BroadcastMonitorPreview(state = state)

        MatchSectionCard(title = "Affichage en direct") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (cfg.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = null,
                    tint = if (cfg.visible) StudioColors.Success else StudioColors.TextMuted,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (cfg.visible) "Scoreboard visible dans le flux vidéo" else "Scoreboard masqué",
                        color = StudioColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Rendu directement dans le flux YouTube/RTMP",
                        color = StudioColors.TextMuted,
                        fontSize = 11.sp,
                    )
                }
                Switch(
                    checked = cfg.visible,
                    onCheckedChange = { onUpdateConfig(cfg.copy(visible = it)) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = StudioColors.Success,
                    ),
                    modifier = Modifier.testTag("scoreboard_visible_toggle"),
                )
            }
        }

        MatchSectionCard(title = "Modèles TV") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ScoreboardTemplate.entries.forEach { template ->
                    val selected = cfg.template == template
                    Surface(
                        onClick = { onSelectTemplate(template) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) StudioColors.VioletSoft else StudioColors.SurfaceCardAlt,
                        border = BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) StudioColors.VioletEnd else StudioColors.Border,
                        ),
                        modifier = Modifier
                            .width(148.dp)
                            .testTag("scoreboard_template_${template.name.lowercase()}"),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = template.labelFr,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = StudioColors.VioletEnd,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = template.subtitleFr,
                                color = StudioColors.TextSecondary,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                            )
                        }
                    }
                }
            }
        }

        MatchSectionCard(title = "Position, taille et style") {
            MatchSliderRow(
                label = "Position X",
                value = cfg.positionX,
                range = 0f..1f,
                valueLabel = "${(cfg.positionX * 100).toInt()}%",
                onValueChange = { onUpdateConfig(cfg.copy(positionX = it)) },
            )
            MatchSliderRow(
                label = "Position Y",
                value = cfg.positionY,
                range = 0f..1f,
                valueLabel = "${(cfg.positionY * 100).toInt()}%",
                onValueChange = { onUpdateConfig(cfg.copy(positionY = it)) },
            )
            MatchSliderRow(
                label = "Échelle",
                value = cfg.scale,
                range = 0.65f..1.45f,
                valueLabel = "${"%.2f".format(cfg.scale)}x",
                onValueChange = { onUpdateConfig(cfg.copy(scale = it)) },
            )
            MatchSliderRow(
                label = "Taille logos",
                value = cfg.logoSizePx.toFloat(),
                range = 28f..60f,
                valueLabel = "${cfg.logoSizePx} px",
                onValueChange = { onUpdateConfig(cfg.copy(logoSizePx = it.toInt())) },
            )
            MatchSliderRow(
                label = "Opacité fond",
                value = cfg.backgroundAlpha,
                range = 0.35f..1f,
                valueLabel = "${(cfg.backgroundAlpha * 100).toInt()}%",
                onValueChange = { onUpdateConfig(cfg.copy(backgroundAlpha = it)) },
            )
            MatchSliderRow(
                label = "Arrondi",
                value = cfg.cornerRadiusDp,
                range = 2f..22f,
                valueLabel = "${cfg.cornerRadiusDp.toInt()} dp",
                onValueChange = { onUpdateConfig(cfg.copy(cornerRadiusDp = it)) },
            )
        }

        MatchSectionCard(title = "Couleurs et options") {
            ColorSwatchRow(
                label = "Couleur d'accent",
                selectedHex = cfg.accentColorHex,
                onSelect = { onUpdateConfig(cfg.copy(accentColorHex = it)) },
            )
            ColorSwatchRow(
                label = "Couleur de fond",
                selectedHex = cfg.backgroundColorHex,
                onSelect = { onUpdateConfig(cfg.copy(backgroundColorHex = it)) },
            )
            ColorSwatchRow(
                label = "Couleur du texte",
                selectedHex = cfg.textColorHex,
                onSelect = { onUpdateConfig(cfg.copy(textColorHex = it)) },
            )
            MatchToggleRow("Afficher le chronomètre", cfg.showClock) {
                onUpdateConfig(cfg.copy(showClock = it))
            }
            MatchToggleRow("Afficher la période", cfg.showPeriod) {
                onUpdateConfig(cfg.copy(showPeriod = it))
            }
            MatchToggleRow("Temps additionnel (+N')", cfg.showAddedTime) {
                onUpdateConfig(cfg.copy(showAddedTime = it))
            }
            MatchToggleRow("Typographie grasse", cfg.boldTypography) {
                onUpdateConfig(cfg.copy(boldTypography = it))
            }
            Spacer(Modifier.height(4.dp))
            Text("Animation d'entrée", color = StudioColors.TextSecondary, fontSize = 12.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GraphicAnimationStyle.entries.forEach { style ->
                    val active = cfg.animationStyle == style
                    Surface(
                        onClick = { onUpdateConfig(cfg.copy(animationStyle = style)) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) StudioColors.VioletStart else StudioColors.SurfaceCardAlt,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = style.labelFr,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
internal fun MatchSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StudioColors.SurfaceCard,
        border = BorderStroke(1.dp, StudioColors.Border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                color = StudioColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            content()
        }
    }
}

@Composable
internal fun StudioMatchTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    testTag: String = "",
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = StudioColors.SurfaceInput,
            unfocusedContainerColor = StudioColors.SurfaceInput,
            focusedBorderColor = StudioColors.VioletAccent,
            unfocusedBorderColor = StudioColors.Border,
            focusedTextColor = StudioColors.TextPrimary,
            unfocusedTextColor = StudioColors.TextPrimary,
            focusedLabelColor = StudioColors.VioletEnd,
            unfocusedLabelColor = StudioColors.TextSecondary,
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
    )
}

@Composable
internal fun ColorSwatchRow(
    label: String,
    selectedHex: String,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = label, color = StudioColors.TextSecondary, fontSize = 12.sp)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ClubColorSwatches.forEach { hex ->
                val color = parseHexOrDefault(hex, StudioColors.VioletStart)
                val isSelected = selectedHex.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) StudioColors.GoldPro else Color.White.copy(alpha = 0.25f),
                            shape = CircleShape,
                        )
                        .clickable { onSelect(hex) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = if (hex.equals("#FFFFFF", true) || hex.equals("#FACC15", true)) Color.Black else Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MatchSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = StudioColors.TextSecondary, fontSize = 12.sp)
            Text(valueLabel, color = StudioColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = StudioColors.VioletEnd,
                activeTrackColor = StudioColors.VioletStart,
                inactiveTrackColor = StudioColors.Border,
            ),
        )
    }
}

@Composable
internal fun MatchToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = StudioColors.TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = StudioColors.VioletStart,
            ),
        )
    }
}
