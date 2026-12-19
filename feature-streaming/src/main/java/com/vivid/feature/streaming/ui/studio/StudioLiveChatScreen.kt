package com.vivid.feature.streaming.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vivid.feature.chat.model.ChatConnectionState
import com.vivid.feature.chat.model.ChatMessage
import com.vivid.feature.chat.model.ChatPlatform
import com.vivid.feature.chat.ui.ChatOverlayViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Harmonized Seddouk Sports Live Chat control panel accessed from the sidebar drawer.
 * Visually unified with [StudioColors], cards, borders, typography, and controls.
 * Reuses the real [ChatOverlayViewModel] connection & message feed without mock messages.
 */
@Composable
fun StudioLiveChatScreen(
    onBack: () -> Unit,
    onOpenChatSettings: () -> Unit,
    onSendMessage: ((String) -> Boolean)? = null,
    activePlatformLabel: String = "YouTube",
    modifier: Modifier = Modifier,
    chatViewModel: ChatOverlayViewModel = hiltViewModel(),
) {
    val uiState by chatViewModel.uiState.collectAsStateWithLifecycle()
    var composerText by remember { mutableStateOf("") }
    var composerStatus by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val isConnected = uiState.youtubeConnection is ChatConnectionState.Connected ||
        uiState.connection is ChatConnectionState.Connected ||
        uiState.kickConnection is ChatConnectionState.Connected
    val isConnecting = uiState.youtubeConnection is ChatConnectionState.Connecting ||
        uiState.connection is ChatConnectionState.Connecting ||
        uiState.kickConnection is ChatConnectionState.Connecting

    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioColors.Background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar matching Studio screens
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("live_chat_back")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Retour",
                        tint = StudioColors.TextPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Chat en direct",
                        color = StudioColors.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Panneau de diffusion • $activePlatformLabel",
                        color = StudioColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                }
                IconButton(
                    onClick = onOpenChatSettings,
                    modifier = Modifier.testTag("live_chat_settings"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Paramètres du chat",
                        tint = StudioColors.TextPrimary,
                    )
                }
            }

            // Platform connection status strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChatPlatformStatusChip(
                    label = "YouTube",
                    state = uiState.youtubeConnection,
                    brandColor = StudioColors.YouTubeRed,
                    modifier = Modifier.weight(1f),
                )
                ChatPlatformStatusChip(
                    label = "Twitch",
                    state = uiState.connection,
                    brandColor = StudioColors.VioletAccent,
                    modifier = Modifier.weight(1f),
                )
                ChatPlatformStatusChip(
                    label = "Kick",
                    state = uiState.kickConnection,
                    brandColor = StudioColors.Success,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(8.dp))

            // Messages area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                when {
                    isConnecting && uiState.messages.isEmpty() -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(color = StudioColors.VioletEnd)
                            Text(
                                text = "Connexion au chat en direct…",
                                color = StudioColors.TextSecondary,
                                fontSize = 14.sp,
                            )
                        }
                    }

                    uiState.messages.isEmpty() -> {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = StudioColors.SurfaceCard,
                            border = BorderStroke(1.dp, StudioColors.Border),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .fillMaxWidth()
                                .testTag("live_chat_empty_state"),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(StudioColors.VioletSoft),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ChatBubbleOutline,
                                        contentDescription = null,
                                        tint = StudioColors.VioletEnd,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                                Text(
                                    text = if (isConnected) {
                                        "En attente de messages"
                                    } else {
                                        "Chat non connecté"
                                    },
                                    color = StudioColors.TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (isConnected) {
                                        "Les commentaires de vos spectateurs apparaîtront ici en temps réel."
                                    } else {
                                        "Connectez YouTube ou configurez votre canal de chat dans les paramètres pour lire les commentaires en direct."
                                    },
                                    color = StudioColors.TextSecondary,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 18.sp,
                                )
                                Spacer(Modifier.height(4.dp))
                                Surface(
                                    onClick = onOpenChatSettings,
                                    shape = RoundedCornerShape(12.dp),
                                    color = StudioColors.VioletStart,
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 20.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            "Configurer le chat",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize().testTag("live_chat_message_list"),
                        ) {
                            items(uiState.messages, key = { it.id }) { msg ->
                                StudioChatMessageCard(message = msg)
                            }
                        }
                    }
                }
            }

            // Status hint for read-only / send feedback
            composerStatus?.let { hint ->
                Text(
                    text = hint,
                    color = StudioColors.Warning,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }

            // Bottom Composer matching Studio dark surface language
            Surface(
                color = StudioColors.NavBar,
                border = BorderStroke(0.8.dp, StudioColors.Border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = composerText,
                        onValueChange = {
                            composerText = it
                            composerStatus = null
                        },
                        placeholder = {
                            Text(
                                "Écrire un message…",
                                color = StudioColors.TextMuted,
                                fontSize = 13.sp,
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = StudioColors.SurfaceInput,
                            unfocusedContainerColor = StudioColors.SurfaceInput,
                            focusedBorderColor = StudioColors.VioletAccent,
                            unfocusedBorderColor = StudioColors.Border,
                            focusedTextColor = StudioColors.TextPrimary,
                            unfocusedTextColor = StudioColors.TextPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("live_chat_composer_input"),
                    )
                    Surface(
                        onClick = {
                            val trimmed = composerText.trim()
                            if (trimmed.isEmpty()) return@Surface
                            val sent = onSendMessage?.invoke(trimmed) == true
                            if (sent) {
                                composerText = ""
                                composerStatus = null
                            } else {
                                composerStatus = "Aucune session d'envoi active (mode lecture ou déconnecté)."
                            }
                        },
                        shape = CircleShape,
                        color = if (composerText.isNotBlank()) StudioColors.VioletStart else StudioColors.SurfaceCardAlt,
                        border = BorderStroke(1.dp, StudioColors.Border),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("live_chat_send_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Envoyer",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatPlatformStatusChip(
    label: String,
    state: ChatConnectionState,
    brandColor: Color,
    modifier: Modifier = Modifier,
) {
    val (dotColor, statusText) = when (state) {
        is ChatConnectionState.Connected -> StudioColors.Success to "Connecté"
        is ChatConnectionState.Connecting -> StudioColors.Warning to "Connexion…"
        is ChatConnectionState.Disconnected -> StudioColors.TextMuted to "Inactif"
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = StudioColors.SurfaceCard,
        border = BorderStroke(
            1.dp,
            if (state is ChatConnectionState.Connected) brandColor.copy(alpha = 0.6f) else StudioColors.Border,
        ),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Spacer(Modifier.width(6.dp))
            Column {
                Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(statusText, color = StudioColors.TextSecondary, fontSize = 9.sp)
            }
        }
    }
}

@Composable
private fun StudioChatMessageCard(message: ChatMessage) {
    val roleAccent = when {
        message.isBroadcaster -> StudioColors.GoldPro
        message.isModerator -> StudioColors.Success
        else -> StudioColors.VioletAccent
    }
    val roleLabel = when {
        message.isBroadcaster -> "DIFFUSEUR"
        message.isModerator -> "MOD"
        else -> null
    }
    val avatarColor = when (message.platform) {
        ChatPlatform.YOUTUBE -> StudioColors.YouTubeRed
        ChatPlatform.KICK -> StudioColors.Success
        ChatPlatform.TWITCH -> StudioColors.VioletStart
    }
    val cardBorder = when {
        message.isBroadcaster -> StudioColors.GoldPro.copy(alpha = 0.5f)
        message.isModerator -> StudioColors.Success.copy(alpha = 0.45f)
        else -> StudioColors.Border
    }
    val timeStr = remember(message.timestamp) {
        if (message.timestamp > 0L) {
            SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date(message.timestamp))
        } else {
            ""
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (message.isBroadcaster) Color(0xFF1F1A2C) else StudioColors.SurfaceCard,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(avatarColor.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = message.displayName.take(1).uppercase(),
                    color = avatarColor,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = message.displayName,
                        color = roleAccent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                    )
                    if (roleLabel != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = roleAccent.copy(alpha = 0.18f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (message.isBroadcaster) Icons.Default.Videocam else Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = roleAccent,
                                    modifier = Modifier.size(10.dp),
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = roleLabel,
                                    color = roleAccent,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (message.bitsAmount > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = StudioColors.GoldPro, modifier = Modifier.size(12.dp))
                            Text("${message.bitsAmount}", color = StudioColors.GoldPro, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (timeStr.isNotEmpty()) {
                        Text(timeStr, color = StudioColors.TextMuted, fontSize = 10.sp)
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = message.text,
                    color = StudioColors.TextPrimary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }
        }
    }
}
