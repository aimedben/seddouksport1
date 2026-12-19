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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vivid.feature.streaming.CameraErrorUi
import com.vivid.feature.streaming.match.MatchState

/**
 * Main Sports Live Studio full-screen camera interface.
 * Controls float directly over the live edge-to-edge RootEncoder camera feed.
 * Bottom navigation contains exactly 4 tabs: Caméra, Match, Widgets, Plus.
 * Quick match toolbar sits only on the Android UI overlay (never inside the broadcast texture).
 */
@Composable
fun StudioCameraOverlay(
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
    modifier: Modifier = Modifier,
    matchState: MatchState? = null,
    onQuickGoalHome: () -> Unit = {},
    onQuickGoalAway: () -> Unit = {},
    onQuickUndo: () -> Unit = {},
    onQuickReplay: () -> Unit = {},
    onQuickReturnToLive: () -> Unit = {},
    onToggleScoreboardVisibility: () -> Unit = {},
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight
        if (isLandscape) {
            LandscapeStudioCameraOverlay(
                cameraPermissionGranted = cameraPermissionGranted,
                cameraError = cameraError,
                resolutionBadge = resolutionBadge,
                torchEnabled = torchEnabled,
                zoomRatio = zoomRatio,
                micMuted = micMuted,
                statusMessage = statusMessage,
                statusIsError = statusIsError,
                onRequestPermissions = onRequestPermissions,
                onRetryCamera = onRetryCamera,
                onResolutionClick = onResolutionClick,
                onSettingsClick = onSettingsClick,
                onToggleTorch = onToggleTorch,
                onCycleZoom = onCycleZoom,
                onFlipCamera = onFlipCamera,
                onToggleMic = onToggleMic,
                onGoLiveClick = onGoLiveClick,
                onMatchTabClick = onMatchTabClick,
                onWidgetsTabClick = onWidgetsTabClick,
                onMoreTabClick = onMoreTabClick,
                matchState = matchState,
                onQuickGoalHome = onQuickGoalHome,
                onQuickReplay = onQuickReplay,
                onQuickReturnToLive = onQuickReturnToLive,
                onToggleScoreboardVisibility = onToggleScoreboardVisibility,
            )
            return@BoxWithConstraints
        }
        Box(modifier = Modifier.fillMaxSize()) {
        // Subtle gradient scrims for icon legibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(128.dp)
                .background(StudioColors.TopCameraScrim)
                .align(Alignment.TopCenter),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .background(StudioColors.BottomCameraScrim)
                .align(Alignment.BottomCenter),
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Standby status pill
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = StudioColors.GlassDark,
                    border = BorderStroke(1.dp, StudioColors.BorderSubtle),
                    modifier = Modifier.testTag("camera_standby_pill"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(StudioColors.LiveRed),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "En veille",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Resolution badge (HD / FHD)
                Surface(
                    onClick = onResolutionClick,
                    shape = RoundedCornerShape(10.dp),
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
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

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
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            // Middle viewport region — status pill & permission/error recovery cards
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                // Transient status feedback pill near top center
                androidx.compose.animation.AnimatedVisibility(
                    visible = !statusMessage.isNullOrBlank(),
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp, start = 20.dp, end = 20.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (statusIsError) Color(0xE63B1319) else StudioColors.GlassDark,
                        border = BorderStroke(
                            1.dp,
                            if (statusIsError) StudioColors.Error else StudioColors.BorderSubtle,
                        ),
                    ) {
                        Text(
                            text = statusMessage.orEmpty(),
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }

                // Center camera permission or error recovery card
                if (!cameraPermissionGranted) {
                    CameraStateCard(
                        icon = Icons.Default.PhotoCamera,
                        iconTint = StudioColors.VioletAccent,
                        title = "Accès caméra requis",
                        description = "Autorisez la caméra et le microphone pour afficher l'aperçu en direct et diffuser vos matchs.",
                        actionLabel = "Autoriser",
                        onAction = onRequestPermissions,
                        testTag = "camera_permission_card",
                        buttonTestTag = "camera_permission_grant_button",
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp, vertical = 8.dp)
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
                            .padding(horizontal = 24.dp, vertical = 8.dp)
                            .verticalScroll(rememberScrollState()),
                    )
                }
            }

            // Bottom Controls + Quick Match Toolbar + Bottom Navigation Bar
            Column(modifier = Modifier.fillMaxWidth()) {
                // Quick-access Match Toolbar (Android UI only, never composited into video stream)
                if (matchState != null) {
                    QuickMatchToolbar(
                        matchState = matchState,
                        onOpenMatch = onMatchTabClick,
                        onGoalHome = onQuickGoalHome,
                        onGoalAway = onQuickGoalAway,
                        onUndo = onQuickUndo,
                        onReplay = onQuickReplay,
                        onReturnToLive = onQuickReturnToLive,
                        onToggleScoreboard = onToggleScoreboardVisibility,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }

                // Floating camera controls + Go Live button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    // Left vertical tool rail (Torch, Zoom, Flip Camera)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.align(Alignment.BottomStart),
                    ) {
                        FloatingCameraCircle(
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

                        FloatingCameraCircle(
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

                        FloatingCameraCircle(
                            onClick = onFlipCamera,
                            active = false,
                            contentDescription = "Changer de caméra",
                            testTag = "camera_flip_button",
                        ) {
                            Icon(
                                imageVector = Icons.Default.Cameraswitch,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    // Prominent Magenta-Red "Passer en direct" pill button
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .testTag("go_live_button")
                            .height(52.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(StudioColors.GoLiveBrush)
                            .clickable(onClick = onGoLiveClick)
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Podcasts,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Passer en direct",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                            )
                        }
                    }

                    // Bottom-right Microphone toggle
                    FloatingCameraCircle(
                        onClick = onToggleMic,
                        active = micMuted,
                        activeColor = StudioColors.Error.copy(alpha = 0.85f),
                        contentDescription = if (micMuted) "Activer le microphone" else "Couper le microphone",
                        testTag = "camera_mic_button",
                        modifier = Modifier.align(Alignment.BottomEnd),
                    ) {
                        Icon(
                            imageVector = if (micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                // Bottom Navigation Bar: CAMERA | MATCH | WIDGETS | MORE
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioColors.NavBar)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StudioNavTab(
                        icon = Icons.Default.Videocam,
                        label = "Caméra",
                        active = true,
                        onClick = {},
                        testTag = "nav_tab_camera",
                    )
                    StudioNavTab(
                        icon = Icons.Default.SportsSoccer,
                        label = "Match",
                        active = false,
                        onClick = onMatchTabClick,
                        testTag = "nav_tab_match",
                    )
                    StudioNavTab(
                        icon = Icons.Default.GridView,
                        label = "Widgets",
                        active = false,
                        onClick = onWidgetsTabClick,
                        testTag = "nav_tab_widgets",
                    )
                    StudioNavTab(
                        icon = Icons.Default.MoreHoriz,
                        label = "Plus",
                        active = false,
                        onClick = onMoreTabClick,
                        testTag = "nav_tab_more",
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun QuickMatchToolbar(
    matchState: MatchState,
    onOpenMatch: () -> Unit,
    onGoalHome: () -> Unit,
    onGoalAway: () -> Unit,
    onUndo: () -> Unit,
    onReplay: () -> Unit,
    onReturnToLive: () -> Unit,
    onToggleScoreboard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isReplaying = matchState.replay.isPlayingReplay
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Mini live score pill opening Match Control Center
        Surface(
            onClick = onOpenMatch,
            shape = RoundedCornerShape(14.dp),
            color = Color(0xCC121120),
            border = BorderStroke(1.dp, StudioColors.VioletAccent.copy(alpha = 0.5f)),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("quick_match_score_pill"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${matchState.homeTeam.abbreviation} ${matchState.homeScore}-${matchState.awayScore} ${matchState.awayTeam.abbreviation}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    style = MaterialTheme.typography.labelMedium.tabular(),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = matchState.clock.formatMmSs(),
                    color = StudioColors.VioletAccent,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                )
            }
        }

        // Quick goal buttons
        QuickMatchChip(
            label = "+But ${matchState.homeTeam.abbreviation}",
            accent = StudioColors.Success,
            onClick = onGoalHome,
            testTag = "quick_goal_home",
        )
        QuickMatchChip(
            label = "+But ${matchState.awayTeam.abbreviation}",
            accent = StudioColors.LivePink,
            onClick = onGoalAway,
            testTag = "quick_goal_away",
        )

        // Undo last event
        QuickMatchIconChip(
            icon = Icons.AutoMirrored.Filled.Undo,
            contentDescription = "Annuler la dernière action",
            enabled = matchState.canUndo,
            active = false,
            onClick = onUndo,
            testTag = "quick_undo",
        )

        // Replay vs Return to Live
        if (isReplaying) {
            QuickMatchChip(
                label = "Direct",
                icon = Icons.Default.LiveTv,
                accent = StudioColors.LiveRed,
                onClick = onReturnToLive,
                testTag = "quick_return_live",
            )
        } else {
            QuickMatchChip(
                label = "Replay",
                icon = Icons.Default.Replay10,
                accent = StudioColors.GoldPro,
                onClick = onReplay,
                testTag = "quick_replay",
            )
        }

        // Scoreboard overlay visibility toggle
        QuickMatchIconChip(
            icon = if (matchState.scoreboardConfig.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
            contentDescription = if (matchState.scoreboardConfig.visible) "Masquer le score" else "Afficher le score",
            enabled = true,
            active = matchState.scoreboardConfig.visible,
            onClick = onToggleScoreboard,
            testTag = "quick_toggle_scoreboard",
        )
    }
}

@Composable
private fun QuickMatchChip(
    label: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    icon: ImageVector? = null,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xCC151424),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun QuickMatchIconChip(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = if (active) StudioColors.VioletStart.copy(alpha = 0.55f) else Color(0xCC151424),
        border = BorderStroke(
            1.dp,
            if (active) StudioColors.VioletAccent else StudioColors.BorderSubtle,
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) Color.White else StudioColors.TextMuted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun FloatingCameraCircle(
    onClick: () -> Unit,
    active: Boolean,
    contentDescription: String,
    testTag: String,
    modifier: Modifier = Modifier,
    activeColor: Color = StudioColors.VioletStart.copy(alpha = 0.85f),
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) activeColor else StudioColors.GlassCircle,
        border = BorderStroke(1.dp, StudioColors.BorderSubtle),
        modifier = modifier
            .size(48.dp)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun StudioNavTab(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) StudioColors.VioletAccent else StudioColors.TextSecondary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = if (active) StudioColors.VioletAccent else StudioColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
internal fun CameraStateCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    description: String,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String,
    buttonTestTag: String,
    modifier: Modifier = Modifier,
    actionIcon: ImageVector? = null,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xEC141322),
        border = BorderStroke(1.dp, StudioColors.Border),
        modifier = modifier.testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                color = StudioColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                color = StudioColors.TextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .testTag(buttonTestTag)
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioColors.PrimaryVioletBrush)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (actionIcon != null) {
                        Icon(
                            imageVector = actionIcon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = actionLabel,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}
