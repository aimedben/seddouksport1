package com.vivid.feature.streaming.ui.studio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vivid.feature.streaming.CameraErrorUi
import com.vivid.feature.streaming.match.MatchState

/**
 * Professional landscape football broadcast camera interface.
 *
 * Maximizes unobstructed pitch preview in the center while placing ergonomic,
 * safe-area-aware broadcast controls around the edges:
 * - TOP: Standby status, network connection, real battery level, resolution/FPS, settings.
 * - LEFT: Camera flip, zoom, flashlight, microphone status/toggle.
 * - RIGHT: Start Live (56dp), scoreboard visibility, quick goal (56dp), instant replay.
 * - BOTTOM: Compact match summary & quick navigation tabs.
 */
@Composable
internal fun LandscapeStudioCameraOverlay(
    cameraPermissionGranted: Boolean,
    cameraError: CameraErrorUi?,
    resolutionBadge: String,
    torchEnabled: Boolean,
    zoomRatio: Float,
    micMuted: Boolean,
    statusMessage: String?,
    statusIsError: Boolean,
    onRequestPermissions: () -> Unit,
    onRetryCamera: () -> Unit,
    onResolutionClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onToggleTorch: () -> Unit,
    onCycleZoom: () -> Unit,
    onFlipCamera: () -> Unit,
    onToggleMic: () -> Unit,
    onGoLiveClick: () -> Unit,
    onMatchTabClick: () -> Unit,
    onWidgetsTabClick: () -> Unit,
    onMoreTabClick: () -> Unit,
    matchState: MatchState?,
    onQuickGoalHome: () -> Unit,
    onQuickReplay: () -> Unit,
    onQuickReturnToLive: () -> Unit,
    onToggleScoreboardVisibility: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val battery = rememberBatteryTelemetry()
    val networkConnected = rememberNetworkConnected()

    Box(modifier = modifier.fillMaxSize()) {
        // Subtle top & bottom gradient scrims so pitch center stays clean
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
                .background(StudioColors.TopCameraScrim)
                .align(Alignment.TopCenter),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .background(StudioColors.BottomCameraScrim)
                .align(Alignment.BottomCenter),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            // --- TOP BAR ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Standby status pill
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StudioColors.GlassDark,
                    border = BorderStroke(1.dp, StudioColors.BorderSubtle),
                    modifier = Modifier.testTag("camera_standby_pill"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(StudioColors.LiveRed),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = "En veille",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                        )
                    }
                }

                // Network indicator
                TelemetryChip(
                    icon = if (networkConnected) Icons.Default.Wifi else Icons.Default.WifiOff,
                    text = if (networkConnected) "En ligne" else "Hors ligne",
                    tint = if (networkConnected) StudioColors.Success else StudioColors.Error,
                    testTag = "landscape_network_pill",
                )

                // Battery indicator
                if (battery.percent != null) {
                    TelemetryChip(
                        icon = if (battery.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                        text = "${battery.percent}%",
                        tint = when {
                            battery.isCharging -> StudioColors.Success
                            battery.percent <= 20 -> StudioColors.Error
                            else -> Color.White
                        },
                        testTag = "landscape_battery_pill",
                    )
                }

                // Resolution & FPS badge
                Surface(
                    onClick = onResolutionClick,
                    shape = RoundedCornerShape(12.dp),
                    color = StudioColors.GlassDark,
                    border = BorderStroke(1.dp, StudioColors.BorderSubtle),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("camera_resolution_badge"),
                ) {
                    Text(
                        text = resolutionBadge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    )
                }

                // Settings button
                Surface(
                    onClick = onSettingsClick,
                    shape = CircleShape,
                    color = StudioColors.GlassDark,
                    border = BorderStroke(1.dp, StudioColors.BorderSubtle),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("open_settings"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Paramètres",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
            }

            // --- LEFT SIDE: Camera switch, Zoom, Torch, Mic ---
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(top = 48.dp, bottom = 52.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LandscapeCircleControl(
                    onClick = onFlipCamera,
                    active = false,
                    contentDescription = "Changer de caméra",
                    testTag = "camera_flip_button",
                ) {
                    Icon(Icons.Default.Cameraswitch, null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                LandscapeCircleControl(
                    onClick = onCycleZoom,
                    active = zoomRatio > 1.05f,
                    contentDescription = "Zoom ${"%.1f".format(zoomRatio)}x",
                    testTag = "camera_zoom_button",
                ) {
                    Text(
                        text = "${"%.1f".format(zoomRatio)}x",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        style = MaterialTheme.typography.labelMedium.tabular(),
                    )
                }
                LandscapeCircleControl(
                    onClick = onToggleTorch,
                    active = torchEnabled,
                    contentDescription = if (torchEnabled) "Désactiver le flash" else "Activer le flash",
                    testTag = "camera_torch_button",
                ) {
                    Icon(
                        imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                        contentDescription = null,
                        tint = if (torchEnabled) StudioColors.GoldPro else Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
                LandscapeCircleControl(
                    onClick = onToggleMic,
                    active = micMuted,
                    activeColor = StudioColors.Error.copy(alpha = 0.85f),
                    contentDescription = if (micMuted) "Activer le microphone" else "Couper le microphone",
                    testTag = "camera_mic_button",
                ) {
                    Icon(
                        imageVector = if (micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            // --- RIGHT SIDE: Go Live (56dp), Scoreboard, Goal (56dp), Replay ---
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(top = 48.dp, bottom = 52.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.End,
            ) {
                // Primary Go Live button (56dp tall for unmistakable thumb tap)
                Box(
                    modifier = Modifier
                        .testTag("go_live_button")
                        .height(56.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(StudioColors.GoLiveBrush)
                        .clickable(onClick = onGoLiveClick)
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Podcasts, null, tint = Color.White, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "DIRECT",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                        )
                    }
                }

                if (matchState != null) {
                    // Quick Goal shortcut (56dp touch height)
                    LandscapeActionPill(
                        label = "+But ${matchState.homeTeam.abbreviation}",
                        icon = Icons.Default.SportsSoccer,
                        accent = StudioColors.Success,
                        heightDp = 56,
                        onClick = onQuickGoalHome,
                        testTag = "quick_goal_home",
                    )

                    val isReplaying = matchState.replay.isPlayingReplay
                    LandscapeActionPill(
                        label = if (isReplaying) "Direct" else "Replay",
                        icon = if (isReplaying) Icons.Default.LiveTv else Icons.Default.Replay10,
                        accent = if (isReplaying) StudioColors.LiveRed else StudioColors.GoldPro,
                        heightDp = 48,
                        onClick = if (isReplaying) onQuickReturnToLive else onQuickReplay,
                        testTag = if (isReplaying) "quick_return_live" else "quick_replay",
                    )

                    LandscapeActionPill(
                        label = if (matchState.scoreboardConfig.visible) "Score ON" else "Score OFF",
                        icon = if (matchState.scoreboardConfig.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        accent = if (matchState.scoreboardConfig.visible) StudioColors.Success else StudioColors.TextSecondary,
                        heightDp = 48,
                        onClick = onToggleScoreboardVisibility,
                        testTag = "quick_toggle_scoreboard",
                    )
                }
            }

            // --- CENTER: Transient notice & permission/error recovery ---
            AnimatedVisibility(
                visible = !statusMessage.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 56.dp, start = 84.dp, end = 128.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (statusIsError) Color(0xE63B1319) else StudioColors.GlassDark,
                    border = BorderStroke(1.dp, if (statusIsError) StudioColors.Error else StudioColors.BorderSubtle),
                ) {
                    Text(
                        text = statusMessage.orEmpty(),
                        color = Color.White,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            if (!cameraPermissionGranted) {
                CameraStateCard(
                    icon = Icons.Default.PhotoCamera,
                    iconTint = StudioColors.VioletAccent,
                    title = "Accès caméra requis",
                    description = "Autorisez la caméra et le microphone pour afficher l'aperçu et diffuser en direct.",
                    actionLabel = "Autoriser",
                    onAction = onRequestPermissions,
                    testTag = "camera_permission_card",
                    buttonTestTag = "camera_permission_grant_button",
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 88.dp, vertical = 56.dp)
                        .verticalScroll(rememberScrollState()),
                )
            } else if (cameraError != null) {
                CameraStateCard(
                    icon = Icons.Default.ErrorOutline,
                    iconTint = StudioColors.Error,
                    title = "Caméra indisponible",
                    description = stringResource(cameraError.messageRes) +
                        cameraError.detail.takeIf { it.isNotBlank() }?.let { "\n($it)" }.orEmpty(),
                    actionLabel = "Réessayer",
                    onAction = onRetryCamera,
                    actionIcon = Icons.Default.Refresh,
                    testTag = "camera_error_card",
                    buttonTestTag = "camera_error_retry_button",
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 88.dp, vertical = 56.dp)
                        .verticalScroll(rememberScrollState()),
                )
            }

            // --- BOTTOM BAR: Compact match pill + navigation tabs ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (matchState != null) {
                    Surface(
                        onClick = onMatchTabClick,
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xD8121120),
                        border = BorderStroke(1.dp, StudioColors.Success.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("quick_match_score_pill"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${matchState.homeTeam.abbreviation} ${matchState.homeScore}-${matchState.awayScore} ${matchState.awayTeam.abbreviation}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                style = MaterialTheme.typography.labelMedium.tabular(),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = matchState.clock.formatMmSs(),
                                color = StudioColors.Success,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                style = MaterialTheme.typography.labelMedium.tabular(),
                            )
                        }
                    }
                }

                LandscapeNavPill(Icons.Default.Videocam, "Caméra", true, {}, "nav_tab_camera")
                LandscapeNavPill(Icons.Default.SportsSoccer, "Match", false, onMatchTabClick, "nav_tab_match")
                LandscapeNavPill(Icons.Default.GridView, "Widgets", false, onWidgetsTabClick, "nav_tab_widgets")
                LandscapeNavPill(Icons.Default.MoreHoriz, "Plus", false, onMoreTabClick, "nav_tab_more")
            }
        }
    }
}

@Composable
internal fun TelemetryChip(
    icon: ImageVector,
    text: String,
    tint: Color,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = StudioColors.GlassDark,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
        modifier = Modifier.testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = text,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                style = MaterialTheme.typography.labelSmall.tabular(),
            )
        }
    }
}

@Composable
private fun LandscapeCircleControl(
    onClick: () -> Unit,
    active: Boolean,
    contentDescription: String,
    testTag: String,
    activeColor: Color = StudioColors.VioletStart.copy(alpha = 0.85f),
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) activeColor else StudioColors.GlassCircle,
        border = BorderStroke(1.dp, StudioColors.BorderSubtle),
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun LandscapeActionPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    heightDp: Int,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color(0xDC12151C),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.75f)),
        modifier = Modifier
            .height(heightDp.dp)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LandscapeNavPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (active) StudioColors.VioletStart.copy(alpha = 0.35f) else StudioColors.GlassDark,
        border = BorderStroke(
            1.dp,
            if (active) StudioColors.VioletAccent else StudioColors.BorderSubtle,
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) StudioColors.VioletAccent else Color.White,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                color = if (active) Color.White else StudioColors.TextSecondary,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.sp,
            )
        }
    }
}
