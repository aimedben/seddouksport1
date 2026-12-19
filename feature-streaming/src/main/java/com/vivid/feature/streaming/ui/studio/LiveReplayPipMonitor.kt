package com.vivid.feature.streaming.ui.studio

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vivid.feature.streaming.match.StingerPhase

/**
 * Full-screen local cameraman monitor shown when the user swaps the PiP window during
 * an instant replay or stinger transition. Displays the continuous raw stadium camera
 * (`liveMonitorFrame`) locally so the cameraman can keep framing live play while viewers
 * watch the replay/stinger on YouTube. NEVER modifies the outgoing RTMP stream or opens
 * a second Camera2 session.
 */
@Composable
fun SwappedLiveMonitorLayer(
    liveMonitorFrame: Bitmap?,
    modifier: Modifier = Modifier,
) {
    val imageBitmap = remember(liveMonitorFrame) {
        liveMonitorFrame?.takeIf { !it.isRecycled }?.asImageBitmap()
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("swapped_live_monitor_layer"),
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = "Caméra stade en direct",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Videocam,
                    contentDescription = null,
                    tint = StudioColors.LiveRed,
                    modifier = Modifier.size(38.dp),
                )
                Text(
                    text = "RETOUR STADE (LIVE)",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Synchronisation de l'image…",
                    color = StudioColors.TextSecondary,
                    fontSize = 11.sp,
                )
            }
        }

        // Subtle local-only frame badge so the cameraman always knows what is full-screen locally
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color.Black.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, StudioColors.LiveRed.copy(alpha = 0.7f)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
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
                    text = "ÉCRAN CAMÉRAMAN : STADE (LIVE) • REPLAY À L'ANTENNE",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp,
                )
            }
        }
    }
}

/**
 * Floating 16:9 broadcast Picture-in-Picture monitor allowing the cameraman to monitor
 * BOTH the live stadium camera AND what viewers currently see (replay/stinger).
 * Tapping anywhere on the card permutes (swaps) which feed fills the main screen and
 * which stays in the corner window.
 */
@Composable
fun LiveReplayPipMonitor(
    isPlayingReplay: Boolean,
    stingerPhase: StingerPhase,
    stingerProgress: Float,
    monitorSwapped: Boolean,
    liveMonitorFrame: Bitmap?,
    programMonitorFrame: Bitmap?,
    onToggleSwap: () -> Unit,
    onReturnToLive: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 168.dp,
) {
    val visible = isPlayingReplay || stingerPhase != StingerPhase.NONE
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.88f),
        exit = fadeOut() + scaleOut(targetScale = 0.88f),
        modifier = modifier,
    ) {
        val showingProgramInPip = monitorSwapped
        val activeBitmap = if (showingProgramInPip) programMonitorFrame else liveMonitorFrame
        val imageBitmap = remember(activeBitmap) {
            activeBitmap?.takeIf { !it.isRecycled }?.asImageBitmap()
        }
        val accent = if (showingProgramInPip) StudioColors.TikTokCyan else StudioColors.LiveRed
        val badgeText = when {
            showingProgramInPip && stingerPhase != StingerPhase.NONE -> "ANTENNE • TRANS."
            showingProgramInPip -> "ANTENNE • REPLAY"
            else -> "STADE • LIVE"
        }
        val swapHint = if (showingProgramInPip) "Voir Replay" else "Voir Live"

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF0A0D16),
            border = BorderStroke(2.dp, accent.copy(alpha = 0.9f)),
            modifier = Modifier
                .width(cardWidth)
                .shadow(14.dp, RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onToggleSwap)
                .testTag("pip_dual_monitor_card"),
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(Color(0xFF05070D)),
                ) {
                    if (imageBitmap != null) {
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = badgeText,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF141827), Color(0xFF0B0E18)),
                                    ),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (showingProgramInPip) Icons.Default.Replay else Icons.Default.Videocam,
                                contentDescription = null,
                                tint = accent.copy(alpha = 0.85f),
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }

                    // Top-left live/replay badge
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(accent),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = badgeText,
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }

                    // Bottom gradient bar with clear swap affordance
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)),
                                ),
                            )
                            .padding(horizontal = 7.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = "Permuter live et replay",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = swapHint,
                                color = Color.White,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (isPlayingReplay && stingerPhase == StingerPhase.NONE) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = StudioColors.LiveRed.copy(alpha = 0.9f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onReturnToLive)
                                    .testTag("pip_quick_return_live"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LiveTv,
                                        contentDescription = "Direct",
                                        tint = Color.White,
                                        modifier = Modifier.size(10.dp),
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Text(
                                        text = "DIRECT",
                                        color = Color.White,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }
                    }

                    if (stingerPhase != StingerPhase.NONE) {
                        LinearProgressIndicator(
                            progress = { stingerProgress.coerceIn(0f, 1f) },
                            color = StudioColors.Success,
                            trackColor = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact status indicator shown during the ~3-second full-screen stinger transition
 * so the cameraman knows whether the app is entering Replay or returning to Live.
 */
@Composable
fun StingerStatusPill(
    stingerPhase: StingerPhase,
    stingerProgress: Float,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = stingerPhase != StingerPhase.NONE,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        val label = when (stingerPhase) {
            StingerPhase.INTRO_TO_REPLAY -> "TRANSITION REPLAY"
            StingerPhase.OUTRO_TO_LIVE -> "RETOUR AU DIRECT"
            StingerPhase.NONE -> ""
        }
        val color = if (stingerPhase == StingerPhase.INTRO_TO_REPLAY) {
            StudioColors.TikTokCyan
        } else {
            StudioColors.LiveRed
        }
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color.Black.copy(alpha = 0.78f),
            border = BorderStroke(1.5.dp, color),
            modifier = Modifier.testTag("stinger_status_pill"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(color),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "$label • ${(stingerProgress * 100f).toInt()}%",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                )
            }
        }
    }
}
