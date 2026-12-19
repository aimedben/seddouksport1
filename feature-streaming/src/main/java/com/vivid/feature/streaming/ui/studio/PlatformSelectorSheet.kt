package com.vivid.feature.streaming.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.vivid.feature.streaming.destinations.DestinationConnectionState
import com.vivid.feature.streaming.destinations.DestinationUiState
import com.vivid.feature.streaming.destinations.LivePlatform

/**
 * Screen 2: "Choisir une plateforme" — displays YouTube, Facebook, Instagram,
 * and TikTok cards with real connection states and actions.
 */
@Composable
fun PlatformSelectorScreen(
    destinations: Map<LivePlatform, DestinationUiState>,
    connectingPlatform: LivePlatform?,
    onConnectClick: (LivePlatform) -> Unit,
    onConfigureLiveClick: (LivePlatform) -> Unit,
    onDisconnectClick: (LivePlatform) -> Unit,
    onConfigureRtmpClick: (LivePlatform) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ordered = remember {
        listOf(
            LivePlatform.YOUTUBE,
            LivePlatform.FACEBOOK,
            LivePlatform.INSTAGRAM,
            LivePlatform.TIKTOK,
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioColors.Background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("platform_selector_close"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Fermer",
                        tint = StudioColors.TextPrimary,
                    )
                }
            }

            Text(
                text = "Choisir une plateforme",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = StudioColors.TextPrimary,
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Connectez votre compte pour diffuser\nen direct",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = StudioColors.TextSecondary,
                    lineHeight = 20.sp,
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(22.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ordered.forEach { platform ->
                    val state = destinations[platform] ?: DestinationUiState(platform = platform)
                    val isBusy = connectingPlatform == platform ||
                        state.connectionState == DestinationConnectionState.CONNECTING
                    PlatformCard(
                        platform = platform,
                        state = state,
                        isBusy = isBusy,
                        onPrimaryAction = {
                            when {
                                state.connectionState == DestinationConnectionState.CONNECTED ->
                                    onConfigureLiveClick(platform)
                                state.requiresManualRtmpConfig ->
                                    onConfigureRtmpClick(platform)
                                else ->
                                    onConnectClick(platform)
                            }
                        },
                        onDisconnect = { onDisconnectClick(platform) },
                        onCardClick = {
                            when {
                                state.connectionState == DestinationConnectionState.CONNECTED ->
                                    onConfigureLiveClick(platform)
                                state.requiresManualRtmpConfig ->
                                    onConfigureRtmpClick(platform)
                                else ->
                                    onConnectClick(platform)
                            }
                        },
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                onClick = onClose,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("platform_selector_cancel"),
                shape = RoundedCornerShape(16.dp),
                color = StudioColors.SurfaceCardAlt,
                border = BorderStroke(1.dp, StudioColors.Border),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Annuler",
                        color = StudioColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PlatformCard(
    platform: LivePlatform,
    state: DestinationUiState,
    isBusy: Boolean,
    onPrimaryAction: () -> Unit,
    onDisconnect: () -> Unit,
    onCardClick: () -> Unit,
) {
    val (title, subtitle) = when (platform) {
        LivePlatform.YOUTUBE -> "YouTube" to "Diffusion directe avec Google"
        LivePlatform.FACEBOOK -> "Facebook" to "Live sur votre page"
        LivePlatform.INSTAGRAM -> "Instagram" to "Live Producer"
        LivePlatform.TIKTOK -> "TikTok" to "LIVE officiel"
    }

    val (statusLabel, statusColor) = when (state.connectionState) {
        DestinationConnectionState.NOT_CONNECTED -> "Non connecté" to StudioColors.TextMuted
        DestinationConnectionState.CONNECTING -> "Connexion…" to StudioColors.Warning
        DestinationConnectionState.CONNECTED -> "Connecté" to StudioColors.Success
        DestinationConnectionState.CONFIG_REQUIRED -> "Configuration requise" to StudioColors.Warning
        DestinationConnectionState.AUTH_PENDING -> "Autorisation en attente" to StudioColors.Warning
        DestinationConnectionState.UNAVAILABLE -> "Indisponible" to StudioColors.Error
        DestinationConnectionState.ERROR -> "Échec de connexion" to StudioColors.Error
    }

    val actionLabel = when {
        state.connectionState == DestinationConnectionState.CONNECTED -> "Configurer"
        state.requiresManualRtmpConfig -> "Configurer"
        state.connectionState == DestinationConnectionState.UNAVAILABLE -> "Info"
        else -> "Se connecter"
    }

    val dotColor = when (state.connectionState) {
        DestinationConnectionState.CONNECTED -> StudioColors.Success
        DestinationConnectionState.CONNECTING,
        DestinationConnectionState.AUTH_PENDING,
        DestinationConnectionState.CONFIG_REQUIRED,
        -> StudioColors.Warning
        DestinationConnectionState.ERROR,
        DestinationConnectionState.UNAVAILABLE,
        -> StudioColors.Error
        DestinationConnectionState.NOT_CONNECTED -> StudioColors.TextMuted
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("platform_card_${platform.id}")
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = !isBusy, onClick = onCardClick),
        shape = RoundedCornerShape(20.dp),
        color = StudioColors.SurfaceCard,
        border = BorderStroke(
            width = 1.dp,
            color = if (state.connectionState == DestinationConnectionState.CONNECTED) {
                StudioColors.Success.copy(alpha = 0.45f)
            } else {
                StudioColors.Border
            },
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (state.connectionState == DestinationConnectionState.CONNECTED && !state.accountAvatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = state.accountAvatarUrl,
                        contentDescription = state.accountName ?: title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(StudioColors.SurfaceCardAlt),
                    )
                } else {
                    PlatformBrandBadge(platform = platform, size = 46.dp)
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = StudioColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                    Text(
                        text = if (state.connectionState == DestinationConnectionState.CONNECTED && !state.accountName.isNullOrBlank()) {
                            state.accountName
                        } else {
                            subtitle
                        },
                        color = if (state.connectionState == DestinationConnectionState.CONNECTED && !state.accountName.isNullOrBlank()) {
                            StudioColors.TextPrimary
                        } else {
                            StudioColors.TextSecondary
                        },
                        fontWeight = if (state.connectionState == DestinationConnectionState.CONNECTED && !state.accountName.isNullOrBlank()) {
                            FontWeight.SemiBold
                        } else {
                            FontWeight.Normal
                        },
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = statusLabel,
                            color = if (state.connectionState == DestinationConnectionState.NOT_CONNECTED) {
                                StudioColors.TextSecondary
                            } else {
                                statusColor
                            },
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (!state.setupHint.isNullOrBlank() &&
                state.connectionState != DestinationConnectionState.CONNECTED
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = state.setupHint,
                    color = StudioColors.TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
            }

            if (!state.errorMessage.isNullOrBlank() &&
                state.connectionState == DestinationConnectionState.ERROR
            ) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = state.errorMessage,
                    color = StudioColors.Error,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.connectionState == DestinationConnectionState.CONNECTED) {
                    TextButton(
                        onClick = onDisconnect,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("platform_disconnect_${platform.id}"),
                    ) {
                        Text(
                            text = "Déconnecter",
                            color = StudioColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                Box(
                    modifier = Modifier
                        .testTag("platform_connect_${platform.id}")
                        .height(36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (state.connectionState == DestinationConnectionState.UNAVAILABLE) {
                                StudioColors.SurfaceCardAlt
                            } else {
                                StudioColors.VioletStart
                            },
                        )
                        .clickable(enabled = !isBusy, onClick = onPrimaryAction)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = actionLabel,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dialog for configuring Instagram Live Producer or TikTok LIVE RTMP credentials.
 * Stored encrypted via [DataStoreRtmpDestinationCredentialsStore].
 */
@Composable
fun RtmpConfigDialog(
    platform: LivePlatform,
    initialServerUrl: String,
    setupHint: String?,
    onSave: (serverUrl: String, streamKey: String, accountLabel: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val label = if (platform == LivePlatform.INSTAGRAM) "Instagram Live Producer" else "TikTok LIVE"
    var serverUrl by remember(platform, initialServerUrl) { mutableStateOf(initialServerUrl) }
    var streamKey by remember(platform) { mutableStateOf("") }
    var accountLabel by remember(platform) { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioColors.SurfaceCard,
        titleContentColor = StudioColors.TextPrimary,
        textContentColor = StudioColors.TextSecondary,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlatformBrandBadge(platform = platform, size = 32.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(label, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!setupHint.isNullOrBlank()) {
                    Text(
                        text = setupHint,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = StudioColors.TextSecondary,
                    )
                }
                OutlinedTextField(
                    value = accountLabel,
                    onValueChange = { accountLabel = it },
                    label = { Text("Nom du compte (optionnel)") },
                    singleLine = true,
                    colors = studioTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("rtmp_account_label_input"),
                )
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = { Text("URL du serveur RTMP(S)") },
                    placeholder = { Text("rtmps://...") },
                    singleLine = true,
                    colors = studioTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("rtmp_server_url_input"),
                )
                OutlinedTextField(
                    value = streamKey,
                    onValueChange = { streamKey = it },
                    label = { Text("Clé de flux") },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showKey) "Masquer" else "Afficher",
                                tint = StudioColors.TextSecondary,
                            )
                        }
                    },
                    colors = studioTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("rtmp_stream_key_input"),
                )
            }
        },
        confirmButton = {
            Box(
                modifier = Modifier
                    .testTag("rtmp_config_save_button")
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioColors.PrimaryVioletBrush)
                    .clickable(enabled = streamKey.isNotBlank()) {
                        onSave(serverUrl, streamKey, accountLabel)
                    }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "Enregistrer",
                    color = if (streamKey.isNotBlank()) Color.White else Color.White.copy(alpha = 0.5f),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, StudioColors.Border),
            ) {
                Text("Annuler", color = StudioColors.TextSecondary)
            }
        },
    )
}

@Composable
internal fun studioTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = StudioColors.TextPrimary,
    unfocusedTextColor = StudioColors.TextPrimary,
    focusedContainerColor = StudioColors.SurfaceInput,
    unfocusedContainerColor = StudioColors.SurfaceInput,
    focusedBorderColor = StudioColors.VioletAccent,
    unfocusedBorderColor = StudioColors.Border,
    focusedLabelColor = StudioColors.VioletAccent,
    unfocusedLabelColor = StudioColors.TextSecondary,
    cursorColor = StudioColors.VioletAccent,
)
