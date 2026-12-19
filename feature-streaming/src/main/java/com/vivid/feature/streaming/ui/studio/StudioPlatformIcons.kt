package com.vivid.feature.streaming.ui.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.vivid.feature.streaming.destinations.LivePlatform

@Composable
fun PlatformBrandBadge(
    platform: LivePlatform,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    when (platform) {
        LivePlatform.YOUTUBE -> {
            Box(
                modifier = modifier
                    .size(width = size * 1.15f, height = size * 0.82f)
                    .clip(RoundedCornerShape(size * 0.24f))
                    .background(StudioColors.YouTubeRed),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(size * 0.4f)) {
                    val path = Path().apply {
                        moveTo(this@Canvas.size.width * 0.22f, this@Canvas.size.height * 0.14f)
                        lineTo(this@Canvas.size.width * 0.86f, this@Canvas.size.height * 0.5f)
                        lineTo(this@Canvas.size.width * 0.22f, this@Canvas.size.height * 0.86f)
                        close()
                    }
                    drawPath(path, Color.White)
                }
            }
        }
        LivePlatform.FACEBOOK -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(StudioColors.FacebookBlue),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "f",
                    color = Color.White,
                    fontSize = (size.value * 0.68f).sp,
                    fontWeight = FontWeight.Black,
                )
            }
        }
        LivePlatform.INSTAGRAM -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(RoundedCornerShape(size * 0.28f))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                StudioColors.InstagramPurple,
                                StudioColors.InstagramPink,
                                StudioColors.InstagramOrange,
                                Color(0xFFFFD600),
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(100f, 100f),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(size * 0.62f)) {
                    val stroke = Stroke(width = this.size.width * 0.11f)
                    drawRoundRect(
                        color = Color.White,
                        cornerRadius = CornerRadius(this.size.width * 0.28f, this.size.width * 0.28f),
                        style = stroke,
                    )
                    drawCircle(
                        color = Color.White,
                        radius = this.size.width * 0.22f,
                        style = stroke,
                    )
                    drawCircle(
                        color = Color.White,
                        radius = this.size.width * 0.06f,
                        center = Offset(this.size.width * 0.76f, this.size.height * 0.24f),
                    )
                }
            }
        }
        LivePlatform.TIKTOK -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(RoundedCornerShape(size * 0.28f))
                    .background(Color(0xFF0A0A0F)),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(size * 0.64f)) {
                    val w = this.size.width
                    val h = this.size.height
                    val stroke = w * 0.14f

                    fun drawNote(offsetX: Float, offsetY: Float, color: Color) {
                        drawCircle(
                            color = color,
                            radius = w * 0.16f,
                            center = Offset(w * 0.38f + offsetX, h * 0.68f + offsetY),
                            style = Stroke(stroke),
                        )
                        drawLine(
                            color = color,
                            start = Offset(w * 0.54f + offsetX, h * 0.68f + offsetY),
                            end = Offset(w * 0.54f + offsetX, h * 0.16f + offsetY),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round,
                        )
                        drawArc(
                            color = color,
                            startAngle = 90f,
                            sweepAngle = 90f,
                            useCenter = false,
                            topLeft = Offset(w * 0.54f + offsetX, h * 0.08f + offsetY),
                            size = Size(w * 0.34f, h * 0.28f),
                            style = Stroke(stroke, cap = StrokeCap.Round),
                        )
                    }

                    drawNote(-w * 0.04f, -h * 0.03f, StudioColors.TikTokCyan)
                    drawNote(w * 0.04f, h * 0.03f, StudioColors.TikTokPink)
                    drawNote(0f, 0f, Color.White)
                }
            }
        }
    }
}

/** Electric violet play-triangle emblem used in the Sports Live Studio drawer. */
@Composable
fun StudioBrandEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val outer = Path().apply {
            moveTo(w * 0.16f, h * 0.12f)
            lineTo(w * 0.88f, h * 0.5f)
            lineTo(w * 0.16f, h * 0.88f)
            close()
        }
        drawPath(
            path = outer,
            brush = StudioColors.PrimaryVioletBrush,
            style = Stroke(width = w * 0.13f, cap = StrokeCap.Round),
        )
        val inner = Path().apply {
            moveTo(w * 0.34f, h * 0.32f)
            lineTo(w * 0.68f, h * 0.5f)
            lineTo(w * 0.34f, h * 0.68f)
            close()
        }
        drawPath(
            path = inner,
            color = StudioColors.VioletEnd.copy(alpha = 0.85f),
            style = Stroke(width = w * 0.07f, cap = StrokeCap.Round),
        )
    }
}
