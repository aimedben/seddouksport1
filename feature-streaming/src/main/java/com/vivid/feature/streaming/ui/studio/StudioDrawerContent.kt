package com.vivid.feature.streaming.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class StudioDrawerItem {
    CAMERA,
    MATCH,
    LIVE_CHAT,
    ACCOUNTS,
    BROADCAST_HISTORY,
    RECORDINGS,
    WIDGETS,
    STORAGE,
    SETTINGS,
    HELP,
}

/**
 * Sports Live Studio navigation drawer matching the dark obsidian layout
 * with subtle diagonal violet light ribbon. Houses Live Chat, Connected Platforms,
 * Broadcast History, Saved Recordings, Match Control Center, Widgets, Storage & Backup,
 * Application Settings, and Help & Support.
 */
@Composable
fun StudioDrawerContent(
    activeItem: StudioDrawerItem,
    onSelect: (StudioDrawerItem) -> Unit,
    onOpenStudioMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(304.dp)
            .background(StudioColors.Background),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val path = Path().apply {
                moveTo(w * 0.55f, 0f)
                lineTo(w, 0f)
                lineTo(w, h * 0.42f)
                cubicTo(w * 0.72f, h * 0.30f, w * 0.75f, h * 0.14f, w * 0.55f, 0f)
                close()
            }
            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0x668E44FF), Color(0x226B35FF), Color.Transparent),
                    start = Offset(w, 0f),
                    end = Offset(w * 0.5f, h * 0.45f),
                ),
            )
            val lower = Path().apply {
                moveTo(w, h * 0.30f)
                lineTo(w, h * 0.78f)
                lineTo(w * 0.36f, h * 0.96f)
                lineTo(w * 0.72f, h * 0.52f)
                close()
            }
            drawPath(
                path = lower,
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color(0x406B35FF), Color(0x188E44FF)),
                    start = Offset(w * 0.3f, h),
                    end = Offset(w, h * 0.3f),
                ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 18.dp),
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            StudioBrandEmblem(size = 44.dp)
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Sports Live Studio",
                color = StudioColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Seddouk Sports • Créez • Diffusez",
                color = StudioColors.TextSecondary,
                fontSize = 12.sp,
            )

            Spacer(modifier = Modifier.height(18.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                DrawerRow(
                    icon = Icons.Default.Videocam,
                    label = "Caméra",
                    active = activeItem == StudioDrawerItem.CAMERA,
                    onClick = { onSelect(StudioDrawerItem.CAMERA) },
                    testTag = "drawer_home",
                )
                DrawerRow(
                    icon = Icons.Default.SportsSoccer,
                    label = "Centre de Match",
                    active = activeItem == StudioDrawerItem.MATCH,
                    onClick = { onSelect(StudioDrawerItem.MATCH) },
                    testTag = "drawer_match",
                )
                DrawerRow(
                    icon = Icons.Default.GridView,
                    label = "Widgets",
                    active = activeItem == StudioDrawerItem.WIDGETS,
                    onClick = { onSelect(StudioDrawerItem.WIDGETS) },
                    testTag = "drawer_widgets",
                )

                HorizontalDivider(
                    color = StudioColors.Border.copy(alpha = 0.6f),
                    thickness = 0.8.dp,
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                )

                DrawerRow(
                    icon = Icons.Default.ChatBubbleOutline,
                    label = "Chat en direct",
                    active = activeItem == StudioDrawerItem.LIVE_CHAT,
                    onClick = { onSelect(StudioDrawerItem.LIVE_CHAT) },
                    testTag = "drawer_live_chat",
                )
                DrawerRow(
                    icon = Icons.Default.PersonOutline,
                    label = "Plateformes connectées",
                    active = activeItem == StudioDrawerItem.ACCOUNTS,
                    onClick = { onSelect(StudioDrawerItem.ACCOUNTS) },
                    testTag = "drawer_accounts",
                )
                DrawerRow(
                    icon = Icons.Default.History,
                    label = "Historique des lives",
                    active = activeItem == StudioDrawerItem.BROADCAST_HISTORY,
                    onClick = { onSelect(StudioDrawerItem.BROADCAST_HISTORY) },
                    testTag = "drawer_broadcast_history",
                )
                DrawerRow(
                    icon = Icons.Default.VideoLibrary,
                    label = "Enregistrements",
                    active = activeItem == StudioDrawerItem.RECORDINGS,
                    onClick = { onSelect(StudioDrawerItem.RECORDINGS) },
                    testTag = "drawer_recordings",
                )

                HorizontalDivider(
                    color = StudioColors.Border.copy(alpha = 0.6f),
                    thickness = 0.8.dp,
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                )

                DrawerRow(
                    icon = Icons.Default.FolderOpen,
                    label = "Stockage & Sauvegarde",
                    active = activeItem == StudioDrawerItem.STORAGE,
                    onClick = { onSelect(StudioDrawerItem.STORAGE) },
                    testTag = "drawer_storage",
                )
                DrawerRow(
                    icon = Icons.Default.Settings,
                    label = "Paramètres",
                    active = activeItem == StudioDrawerItem.SETTINGS,
                    onClick = { onSelect(StudioDrawerItem.SETTINGS) },
                    testTag = "drawer_settings",
                )
                DrawerRow(
                    icon = Icons.AutoMirrored.Filled.HelpOutline,
                    label = "Aide & Support",
                    active = activeItem == StudioDrawerItem.HELP,
                    onClick = { onSelect(StudioDrawerItem.HELP) },
                    testTag = "drawer_help",
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Bottom card linking to real advanced Studio Mode settings
            Surface(
                onClick = onOpenStudioMode,
                shape = RoundedCornerShape(18.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, StudioColors.VioletAccent.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("drawer_studio_mode_card"),
            ) {
                Row(
                    modifier = Modifier
                        .background(StudioColors.ProCardBrush)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.WorkspacePremium,
                        contentDescription = null,
                        tint = StudioColors.GoldPro,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Mode Studio",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        )
                        Text(
                            text = "Fonctionnalités avancées",
                            color = StudioColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerRow(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val bgModifier = if (active) {
        Modifier.background(StudioColors.DrawerItemActiveBrush)
    } else {
        Modifier
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .then(bgModifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) Color.White else StudioColors.TextPrimary.copy(alpha = 0.85f),
            modifier = Modifier.size(21.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            color = if (active) Color.White else StudioColors.TextPrimary.copy(alpha = 0.9f),
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = 14.sp,
        )
    }
}
