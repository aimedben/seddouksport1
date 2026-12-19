package com.vivid.feature.streaming.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vivid.feature.streaming.destinations.BroadcastEndedSummary
import com.vivid.feature.streaming.destinations.LiveBroadcastViewModel

/**
 * Screen 7: "Diffusion terminée !" summary screen with celebratory particles,
 * real duration, real video link copy/open actions, and navigation actions.
 */
@Composable
fun BroadcastEndedScreen(
    summary: BroadcastEndedSummary,
    onOpenWatchUrl: (String) -> Unit,
    onNewBroadcast: () -> Unit,
    onReturnHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val platformName = LiveBroadcastViewModel.displayName(summary.platform)
    val watchUrl = summary.watchUrl
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioColors.Background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        // Subtle confetti accents matching reference
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .align(Alignment.TopCenter),
        ) {
            val confetti = listOf(
                Triple(0.14f, 0.25f, StudioColors.VioletAccent),
                Triple(0.24f, 0.14f, StudioColors.Success),
                Triple(0.35f, 0.34f, StudioColors.LivePink),
                Triple(0.46f, 0.12f, StudioColors.GoldPro),
                Triple(0.60f, 0.18f, StudioColors.FacebookBlue),
                Triple(0.72f, 0.28f, StudioColors.LivePink),
                Triple(0.84f, 0.16f, StudioColors.Success),
                Triple(0.90f, 0.40f, StudioColors.GoldPro),
                Triple(0.18f, 0.56f, StudioColors.FacebookBlue),
                Triple(0.80f, 0.62f, StudioColors.VioletEnd),
            )
            confetti.forEachIndexed { i, (xf, yf, color) ->
                val cx = size.width * xf
                val cy = size.height * yf
                rotate(degrees = (i * 37f) % 180f, pivot = Offset(cx, cy)) {
                    drawRect(
                        color = color.copy(alpha = 0.72f),
                        topLeft = Offset(cx - 5.dp.toPx(), cy - 2.5.dp.toPx()),
                        size = Size(10.dp.toPx(), 5.dp.toPx()),
                    )
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val minScreenHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minScreenHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(modifier = Modifier.height(28.dp))

            // Glowing green check circle
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF42EB83),
                                StudioColors.Success,
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Diffusion terminée",
                    tint = Color.White,
                    modifier = Modifier.size(62.dp),
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "Diffusion terminée !",
                color = StudioColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Votre live a été correctement\nterminé sur $platformName.",
                color = StudioColors.TextSecondary,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                textAlign = TextAlign.Center,
            )

            if (summary.durationSeconds > 0L) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Durée : ${formatDurationHms(summary.durationSeconds)}",
                    color = StudioColors.TextMuted,
                    fontSize = 13.sp,
                )
            }

            if (!summary.notice.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StudioColors.WarningSoft,
                    border = BorderStroke(1.dp, StudioColors.Warning.copy(alpha = 0.4f)),
                ) {
                    Text(
                        text = summary.notice,
                        color = StudioColors.Warning,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(12.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Real video URL card (shown only when platform returned a real link)
            if (!watchUrl.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = StudioColors.SurfaceCard,
                    border = BorderStroke(1.dp, StudioColors.Border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlatformBrandBadge(platform = summary.platform, size = 34.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Lien de votre vidéo :",
                                color = StudioColors.TextSecondary,
                                fontSize = 12.sp,
                            )
                            Text(
                                text = watchUrl,
                                color = Color(0xFF7CA7FF),
                                fontSize = 13.sp,
                                textDecoration = TextDecoration.Underline,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable { onOpenWatchUrl(watchUrl) },
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(watchUrl))
                                copied = true
                            },
                            modifier = Modifier.testTag("ended_copy_link_button"),
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                                contentDescription = if (copied) "Copié" else "Copier le lien",
                                tint = if (copied) StudioColors.Success else StudioColors.TextPrimary,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(28.dp))
            }

                Spacer(modifier = Modifier.height(20.dp))
                }

                Column(modifier = Modifier.fillMaxWidth()) {

            if (!watchUrl.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ended_open_platform_button")
                        .height(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(StudioColors.PrimaryVioletBrush)
                        .clickable { onOpenWatchUrl(watchUrl) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Voir sur $platformName",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            Surface(
                onClick = onNewBroadcast,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("ended_new_broadcast_button"),
                shape = RoundedCornerShape(16.dp),
                color = StudioColors.SurfaceCardAlt,
                border = BorderStroke(1.dp, StudioColors.Border),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Nouvelle diffusion",
                        color = StudioColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                onClick = onReturnHome,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("ended_return_home_button"),
                shape = RoundedCornerShape(16.dp),
                color = StudioColors.SurfaceCard,
                border = BorderStroke(1.dp, StudioColors.Border),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Retour à l'accueil",
                        color = StudioColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
                }
            }
        }
    }
}
