package com.vivid.feature.streaming.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.StayCurrentLandscape
import androidx.compose.material.icons.filled.StayCurrentPortrait
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.vivid.core.data.AppOrientation
import com.vivid.feature.streaming.destinations.BroadcastFormConfig
import com.vivid.feature.streaming.destinations.BroadcastPrivacy
import com.vivid.feature.streaming.destinations.BroadcastQuality
import com.vivid.feature.streaming.destinations.DestinationUiState
import com.vivid.feature.streaming.destinations.LiveBroadcastViewModel
import com.vivid.feature.streaming.destinations.LivePlatform

/**
 * Screen 3: Platform live broadcast configuration screen ("Configuration du live")
 * matching the YouTube reference layout for all 4 destinations.
 */
@Composable
fun LiveConfigScreen(
    platform: LivePlatform,
    destination: DestinationUiState,
    isStarting: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onSelectTarget: (String) -> Unit,
    onDisconnect: () -> Unit,
    onEditRtmpConfig: () -> Unit,
    onStartLive: (BroadcastFormConfig) -> Unit,
    modifier: Modifier = Modifier,
    initialOrientation: AppOrientation = AppOrientation.LANDSCAPE,
) {
    var title by remember(platform) { mutableStateOf("Match en direct") }
    var description by remember(platform) { mutableStateOf("Suivez le match en direct !") }
    var privacy by remember(platform) { mutableStateOf(BroadcastPrivacy.PUBLIC) }
    var quality by remember(platform) { mutableStateOf(BroadcastQuality.FHD_1080P_30) }
    var orientation by remember(platform) { mutableStateOf(initialOrientation) }
    var privacyMenuExpanded by remember { mutableStateOf(false) }
    var qualityMenuExpanded by remember { mutableStateOf(false) }
    var targetDialogOpen by remember { mutableStateOf(false) }
    var helpDialogOpen by remember { mutableStateOf(false) }

    val platformName = LiveBroadcastViewModel.displayName(platform)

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
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("live_config_back"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Retour",
                        tint = StudioColors.TextPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlatformBrandBadge(platform = platform, size = 30.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = platformName,
                        color = StudioColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                    )
                }
                IconButton(
                    onClick = { helpDialogOpen = true },
                    modifier = Modifier.testTag("live_config_help"),
                ) {
                    Icon(
                        imageVector = Icons.Default.HelpOutline,
                        contentDescription = "Aide",
                        tint = StudioColors.TextPrimary,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                // Connected badge
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = StudioColors.Success,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Compte connecté",
                        color = StudioColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Connected account card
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
                        if (!destination.accountAvatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = destination.accountAvatarUrl,
                                contentDescription = destination.accountName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(StudioColors.VioletSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = StudioColors.VioletAccent,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = destination.accountName ?: platformName,
                                color = StudioColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = destination.accountHandle ?: "Connecté",
                                color = StudioColors.TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Surface(
                            onClick = {
                                if (destination.requiresManualRtmpConfig) {
                                    onEditRtmpConfig()
                                } else {
                                    targetDialogOpen = true
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = StudioColors.SurfaceCardAlt,
                            border = BorderStroke(1.dp, StudioColors.Border),
                            modifier = Modifier.testTag("live_config_change_account"),
                        ) {
                            Text(
                                text = "Changer",
                                color = StudioColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = "Configuration du live",
                    color = StudioColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (destination.supportsTitleAndPrivacy) {
                    Text(
                        text = "Titre du direct",
                        color = StudioColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        singleLine = true,
                        placeholder = { Text("Ex : Match en direct") },
                        shape = RoundedCornerShape(14.dp),
                        colors = studioTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("live_config_title_input"),
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Description (optionnel)",
                        color = StudioColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        minLines = 2,
                        maxLines = 4,
                        placeholder = { Text("Suivez le match en direct !") },
                        shape = RoundedCornerShape(14.dp),
                        colors = studioTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("live_config_description_input"),
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Visibilité",
                        color = StudioColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box {
                        DropdownFieldButton(
                            text = privacyLabel(privacy),
                            onClick = { privacyMenuExpanded = true },
                            testTag = "live_config_privacy_picker",
                        )
                        DropdownMenu(
                            expanded = privacyMenuExpanded,
                            onDismissRequest = { privacyMenuExpanded = false },
                            modifier = Modifier.background(StudioColors.SurfaceCardAlt),
                        ) {
                            BroadcastPrivacy.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = privacyLabel(option),
                                            color = StudioColors.TextPrimary,
                                        )
                                    },
                                    onClick = {
                                        privacy = option
                                        privacyMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                } else if (!destination.setupHint.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StudioColors.SurfaceCard,
                        border = BorderStroke(1.dp, StudioColors.Border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = destination.setupHint,
                            color = StudioColors.TextSecondary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }

                Text(
                    text = "Qualité vidéo",
                    color = StudioColors.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box {
                    DropdownFieldButton(
                        text = "${quality.resolutionLabel} • ${quality.fps} FPS",
                        onClick = { qualityMenuExpanded = true },
                        testTag = "live_config_quality_picker",
                    )
                    DropdownMenu(
                        expanded = qualityMenuExpanded,
                        onDismissRequest = { qualityMenuExpanded = false },
                        modifier = Modifier.background(StudioColors.SurfaceCardAlt),
                    ) {
                        BroadcastQuality.entries.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "${option.resolutionLabel} • ${option.fps} FPS",
                                        color = StudioColors.TextPrimary,
                                    )
                                },
                                onClick = {
                                    quality = option
                                    qualityMenuExpanded = false
                                },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Orientation de diffusion",
                    color = StudioColors.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OrientationChoicePill(
                        label = "Paysage 16:9",
                        icon = Icons.Default.StayCurrentLandscape,
                        selected = orientation == AppOrientation.LANDSCAPE,
                        onClick = { orientation = AppOrientation.LANDSCAPE },
                        testTag = "live_config_orientation_landscape",
                        modifier = Modifier.weight(1f),
                    )
                    OrientationChoicePill(
                        label = "Portrait 9:16",
                        icon = Icons.Default.StayCurrentPortrait,
                        selected = orientation == AppOrientation.PORTRAIT,
                        onClick = { orientation = AppOrientation.PORTRAIT },
                        testTag = "live_config_orientation_portrait",
                        modifier = Modifier.weight(1f),
                    )
                }

                val displayedError = errorMessage ?: destination.errorMessage
                if (!displayedError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StudioColors.ErrorSoft,
                        border = BorderStroke(1.dp, StudioColors.Error.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = displayedError,
                            color = StudioColors.Error,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }

            // Primary violet CTA button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .height(54.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(StudioColors.PrimaryVioletBrush)
                    .clickable(enabled = !isStarting) {
                        onStartLive(
                            BroadcastFormConfig(
                                platform = platform,
                                title = title.trim(),
                                description = description.trim(),
                                privacy = privacy,
                                quality = quality,
                                orientation = orientation,
                                rtmpServerUrl = destination.rtmpServerUrl,
                            ),
                        )
                    }
                    .testTag("live_config_start_button"),
                contentAlignment = Alignment.Center,
            ) {
                if (isStarting) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Préparation…",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                        )
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Démarrer le live",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                        )
                    }
                }
            }
        }
    }

    if (targetDialogOpen) {
        AlertDialog(
            onDismissRequest = { targetDialogOpen = false },
            containerColor = StudioColors.SurfaceCard,
            titleContentColor = StudioColors.TextPrimary,
            textContentColor = StudioColors.TextSecondary,
            title = { Text("Compte $platformName", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    destination.targets.forEach { target ->
                        val selected = target.id == destination.selectedTargetId
                        Surface(
                            onClick = {
                                onSelectTarget(target.id)
                                targetDialogOpen = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) StudioColors.VioletSoft else StudioColors.SurfaceCardAlt,
                            border = BorderStroke(
                                1.dp,
                                if (selected) StudioColors.VioletAccent else StudioColors.Border,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = target.name,
                                    color = StudioColors.TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                target.subtitle?.let {
                                    Text(text = it, color = StudioColors.TextSecondary, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        targetDialogOpen = false
                        onDisconnect()
                    },
                ) {
                    Text("Déconnecter", color = StudioColors.Error)
                }
            },
            dismissButton = {
                TextButton(onClick = { targetDialogOpen = false }) {
                    Text("Fermer", color = StudioColors.TextSecondary)
                }
            },
        )
    }

    if (helpDialogOpen) {
        AlertDialog(
            onDismissRequest = { helpDialogOpen = false },
            containerColor = StudioColors.SurfaceCard,
            titleContentColor = StudioColors.TextPrimary,
            textContentColor = StudioColors.TextSecondary,
            title = { Text("Aide diffusion $platformName") },
            text = {
                Text(
                    when (platform) {
                        LivePlatform.YOUTUBE -> "Sports Live Studio crée un broadcast et un flux RTMPS réel via l'API YouTube Live, démarre l'encodage caméra/micro, puis passe en LIVE uniquement lorsque YouTube confirme la réception vidéo."
                        LivePlatform.FACEBOOK -> "Connectez votre compte Meta autorisé et sélectionnez une Page éligible. Nécessite FACEBOOK_APP_ID configuré dans les Secrets AI Studio."
                        LivePlatform.INSTAGRAM -> "Collez votre clé depuis Instagram Live Producer. Après avoir démarré ici, cliquez sur Go Live dans Instagram Live Producer."
                        LivePlatform.TIKTOK -> "Utilisez l'URL serveur et la clé de flux fournies par votre tableau de bord TikTok LIVE (si votre compte est éligible)."
                    },
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = { helpDialogOpen = false }) {
                    Text("Compris", color = StudioColors.VioletAccent)
                }
            },
        )
    }
}

@Composable
private fun DropdownFieldButton(
    text: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = StudioColors.SurfaceInput,
        border = BorderStroke(1.dp, StudioColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                color = StudioColors.TextPrimary,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = StudioColors.TextSecondary,
            )
        }
    }
}

private fun privacyLabel(privacy: BroadcastPrivacy): String = when (privacy) {
    BroadcastPrivacy.PUBLIC -> "Public"
    BroadcastPrivacy.UNLISTED -> "Non répertorié"
    BroadcastPrivacy.PRIVATE -> "Privé"
}

@Composable
private fun OrientationChoicePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) StudioColors.Success.copy(alpha = 0.2f) else StudioColors.SurfaceInput,
        border = BorderStroke(1.dp, if (selected) StudioColors.Success else StudioColors.Border),
        modifier = modifier
            .height(52.dp)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) StudioColors.Success else StudioColors.TextSecondary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = if (selected) Color.White else StudioColors.TextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
