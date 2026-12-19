package com.vivid.feature.streaming.ui.studio

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

/**
 * Sports Live Studio visual tokens derived directly from the approved
 * 8-screen dark broadcast reference.
 */
object StudioColors {
    val Background = Color(0xFF0A0A12)
    val BackgroundElevated = Color(0xFF10101C)
    val SurfaceCard = Color(0xFF171625)
    val SurfaceCardAlt = Color(0xFF1E1D30)
    val SurfaceInput = Color(0xFF1C1B2B)
    val Border = Color(0xFF2B2A42)
    val BorderSubtle = Color(0x1FFFFFFF)

    val GlassDark = Color(0xB80E0E18)
    val GlassCircle = Color(0x99161624)
    val NavBar = Color(0xF50B0B14)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFA4A4BA)
    val TextMuted = Color(0xFF72728A)

    val VioletStart = Color(0xFF6B35FF)
    val VioletEnd = Color(0xFF9340FF)
    val VioletAccent = Color(0xFF8B5CF6)
    val VioletSoft = Color(0x2E7C3AED)

    val LivePink = Color(0xFFF42A68)
    val LiveRed = Color(0xFFFF3555)
    val LiveStop = Color(0xFFFF2E55)
    val LiveBadge = Color(0xFFE91E43)

    val Success = Color(0xFF2ED56E)
    val SuccessSoft = Color(0x292ED56E)
    val Warning = Color(0xFFF59E0B)
    val WarningSoft = Color(0x29F59E0B)
    val Error = Color(0xFFEF4444)
    val ErrorSoft = Color(0x29EF4444)

    val YouTubeRed = Color(0xFFFF0000)
    val FacebookBlue = Color(0xFF1877F2)
    val InstagramPink = Color(0xFFE1306C)
    val InstagramOrange = Color(0xFFF77737)
    val InstagramPurple = Color(0xFF833AB4)
    val TikTokCyan = Color(0xFF25F4EE)
    val TikTokPink = Color(0xFFFE2C55)

    val GoldPro = Color(0xFFFBBF24)

    val PrimaryVioletBrush: Brush = Brush.horizontalGradient(listOf(VioletStart, VioletEnd))
    val GoLiveBrush: Brush = Brush.horizontalGradient(listOf(LivePink, LiveRed))
    val TopCameraScrim: Brush = Brush.verticalGradient(
        listOf(Color(0x99080810), Color(0x33080810), Color.Transparent),
    )
    val BottomCameraScrim: Brush = Brush.verticalGradient(
        listOf(Color.Transparent, Color(0x55080810), Color(0xCC080810)),
    )
    val DrawerItemActiveBrush: Brush = Brush.horizontalGradient(
        listOf(Color(0xFF6B35FF), Color(0x406B35FF)),
    )
    val ProCardBrush: Brush = Brush.horizontalGradient(
        listOf(Color(0xFF261C4D), Color(0xFF3E2672)),
    )
}

fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

fun formatDurationHms(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val h = safe / 3600L
    val m = (safe % 3600L) / 60L
    val s = safe % 60L
    return "%02d:%02d:%02d".format(h, m, s)
}

fun formatCompactCount(count: Int): String = when {
    count >= 1_000_000 -> "%.1f M".format(count / 1_000_000f).replace('.', ',')
    count >= 1_000 -> "%.1f K".format(count / 1_000f).replace('.', ',')
    else -> count.toString()
}
