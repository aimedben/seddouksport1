package com.vivid.feature.streaming.ui.studio.match

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.vivid.feature.streaming.match.ActiveGraphicOverlay
import com.vivid.feature.streaming.match.MatchState
import com.vivid.feature.streaming.match.ScoreboardTemplate
import com.vivid.feature.streaming.match.Team
import com.vivid.feature.streaming.ui.studio.StudioColors
import com.vivid.feature.streaming.ui.studio.tabular
import java.io.File

internal fun parseHexOrDefault(hex: String, fallback: Color): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(fallback)

/**
 * Live 16:9 broadcast monitor preview showing the selected scoreboard template,
 * optional instant replay badge, and active animated graphic banner.
 */
@Composable
fun BroadcastMonitorPreview(
    state: MatchState,
    modifier: Modifier = Modifier,
    previewGraphic: ActiveGraphicOverlay? = null,
) {
    val cfg = state.scoreboardConfig
    val graphic = previewGraphic ?: state.activeGraphic

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF0E1B1E), Color(0xFF132A1F), Color(0xFF0B141A)),
                ),
            )
            .border(1.dp, StudioColors.Border, RoundedCornerShape(18.dp))
            .testTag("match_scoreboard_preview"),
    ) {
        // Subtle pitch lines for authentic sports broadcast monitor feel
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
                .border(0.8.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp)),
        )
        Box(
            modifier = Modifier
                .size(64.dp)
                .align(Alignment.Center)
                .border(0.8.dp, Color.White.copy(alpha = 0.08f), CircleShape),
        )

        // Scoreboard overlay positioned according to cfg.positionX / cfg.positionY
        if (cfg.visible) {
            val alignment = when {
                cfg.positionY < 0.35f && cfg.positionX < 0.35f -> Alignment.TopStart
                cfg.positionY < 0.35f && cfg.positionX > 0.65f -> Alignment.TopEnd
                cfg.positionY < 0.35f -> Alignment.TopCenter
                cfg.positionY > 0.65f && cfg.positionX < 0.35f -> Alignment.BottomStart
                cfg.positionY > 0.65f && cfg.positionX > 0.65f -> Alignment.BottomEnd
                cfg.positionY > 0.65f -> Alignment.BottomCenter
                else -> Alignment.TopCenter
            }
            Box(
                modifier = Modifier
                    .align(alignment)
                    .padding(12.dp),
            ) {
                ScoreboardBarPreview(state = state)
            }
        } else {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = StudioColors.GlassDark,
                border = BorderStroke(1.dp, StudioColors.BorderSubtle),
                modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
            ) {
                Text(
                    text = "Scoreboard masqué",
                    color = StudioColors.TextMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        // Replay pill badge
        if (state.replay.isPlayingReplay) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xE60A1424),
                border = BorderStroke(1.dp, StudioColors.TikTokCyan),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(StudioColors.LiveRed),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${state.replay.eventTitle.ifBlank { "REPLAY" }.uppercase()} ${state.replay.selectedSpeed.label}",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Animated event banner preview
        if (graphic != null) {
            val accent = parseHexOrDefault(graphic.accentColorHex, StudioColors.VioletStart)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xEB100F1C),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.8f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .width(5.dp)
                            .height(42.dp)
                            .background(accent),
                    )
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = graphic.title.uppercase(),
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp,
                        )
                        if (graphic.subtitle.isNotBlank()) {
                            Text(
                                text = graphic.subtitle,
                                color = accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ScoreboardBarPreview(
    state: MatchState,
    modifier: Modifier = Modifier,
) {
    val cfg = state.scoreboardConfig
    val bgBase = parseHexOrDefault(cfg.backgroundColorHex, StudioColors.BackgroundElevated)
    val bgAlpha = if (cfg.template == ScoreboardTemplate.GLASS_EDGE) {
        (cfg.backgroundAlpha * 0.72f).coerceIn(0.3f, 0.95f)
    } else {
        cfg.backgroundAlpha.coerceIn(0.35f, 1f)
    }
    val accent = parseHexOrDefault(cfg.accentColorHex, StudioColors.VioletStart)
    val textColor = parseHexOrDefault(cfg.textColorHex, Color.White)
    val homeColor = parseHexOrDefault(state.homeTeam.primaryColorHex, StudioColors.VioletStart)
    val awayColor = parseHexOrDefault(state.awayTeam.primaryColorHex, StudioColors.FacebookBlue)
    val corner = cfg.cornerRadiusDp.dp.coerceIn(4.dp, 22.dp)
    val barHeight = when (cfg.template) {
        ScoreboardTemplate.COMPACT_PILL -> 36.dp
        ScoreboardTemplate.DUAL_BAR -> 46.dp
        else -> 42.dp
    }
    val logoDp = (cfg.logoSizePx * 0.55f).dp.coerceIn(18.dp, 28.dp)

    Surface(
        shape = RoundedCornerShape(corner),
        color = bgBase.copy(alpha = bgAlpha),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = modifier.height(barHeight),
    ) {
        Column {
            if (cfg.template == ScoreboardTemplate.DUAL_BAR) {
                Row(modifier = Modifier.fillMaxWidth().height(3.dp)) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight().background(homeColor))
                    Box(modifier = Modifier.weight(1f).fillMaxHeight().background(awayColor))
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (cfg.template != ScoreboardTemplate.DUAL_BAR) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(22.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(homeColor),
                    )
                }
                TeamLogoDot(team = state.homeTeam, sizeDp = logoDp.value)
                Text(
                    text = state.homeTeam.abbreviation.take(4).uppercase(),
                    color = textColor,
                    fontSize = 11.sp,
                    fontWeight = if (cfg.boldTypography) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )

                // Center score + clock pill
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = accent,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "${state.homeScore} - ${state.awayScore}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.labelLarge.tabular(),
                        )
                        if (cfg.showClock || cfg.showPeriod) {
                            val parts = buildList {
                                if (cfg.showPeriod) add(state.clock.period.shortLabel)
                                if (cfg.showClock) add(state.clock.formatMmSs())
                                if (cfg.showAddedTime) state.clock.formatAddedTime()?.let { add(it) }
                            }
                            Text(
                                text = parts.joinToString(" "),
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.labelSmall.tabular(),
                            )
                        }
                    }
                }

                Text(
                    text = state.awayTeam.abbreviation.take(4).uppercase(),
                    color = textColor,
                    fontSize = 11.sp,
                    fontWeight = if (cfg.boldTypography) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
                TeamLogoDot(team = state.awayTeam, sizeDp = logoDp.value)
                if (cfg.template != ScoreboardTemplate.DUAL_BAR) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(22.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(awayColor),
                    )
                }
            }
        }
    }
}

@Composable
internal fun TeamLogoDot(
    team: Team,
    sizeDp: Float,
    modifier: Modifier = Modifier,
) {
    val bg = parseHexOrDefault(team.primaryColorHex, StudioColors.VioletStart)
    val file = team.logoPath?.let(::File)?.takeIf { it.isFile }
    if (file != null) {
        AsyncImage(
            model = file,
            contentDescription = "Logo ${team.name}",
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
        )
    } else {
        Box(
            modifier = modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(bg)
                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = team.abbreviation.take(2).uppercase(),
                color = Color.White,
                fontSize = (sizeDp * 0.36f).sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
