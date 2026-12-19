package com.vivid.feature.streaming.ui.studio

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class StudioSettingsState(
    val isFrontCamera: Boolean = false,
    val resolutionLabel: String = "1080p (Full HD)",
    val fps: Int = 60,
    val zoomRatio: Float = 1f,
    val minZoom: Float = 1f,
    val maxZoom: Float = 5f,
    val micMuted: Boolean = false,
    val micVolumePercent: Int = 80,
    val qualityLabel: String = "Haute qualité",
)

/**
 * Screen 6: Sports Live Studio grouped dark settings screen matching the reference layout.
 * All rows map to real device/engine controls or existing settings screens.
 */
@Composable
fun StudioSettingsScreen(
    state: StudioSettingsState,
    onBack: () -> Unit,
    onFlipCamera: () -> Unit,
    onCycleResolution: () -> Unit,
    onCycleFps: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onToggleMic: () -> Unit,
    onMicVolumeChange: (Int) -> Unit,
    onOpenStreamingSettings: () -> Unit,
    onOpenWidgets: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenStorage: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val networkStatus = remember(context) { readNetworkStatus(context) }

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
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("studio_settings_back"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Retour",
                        tint = StudioColors.TextPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Text(
                    text = "Paramètres",
                    color = StudioColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                SectionHeader("Caméra")
                SettingsCard {
                    SettingsRow(
                        icon = Icons.Default.PhotoCamera,
                        title = if (state.isFrontCamera) "Caméra avant" else "Caméra arrière",
                        onClick = onFlipCamera,
                        testTag = "settings_row_camera_flip",
                    )
                    SettingsDivider()
                    SettingsRow(
                        icon = Icons.Default.AspectRatio,
                        title = "Résolution",
                        value = state.resolutionLabel,
                        onClick = onCycleResolution,
                        testTag = "settings_row_resolution",
                    )
                    SettingsDivider()
                    SettingsRow(
                        icon = Icons.Default.Speed,
                        title = "FPS",
                        value = "${state.fps} FPS",
                        onClick = onCycleFps,
                        testTag = "settings_row_fps",
                    )
                    SettingsDivider()
                    SettingsSliderRow(
                        icon = Icons.Default.ZoomIn,
                        title = "Zoom",
                        value = state.zoomRatio,
                        valueRange = state.minZoom..state.maxZoom.coerceAtLeast(state.minZoom + 0.5f),
                        valueLabel = "${"%.1f".format(state.zoomRatio)}x",
                        onValueChange = onZoomChange,
                        testTag = "settings_slider_zoom",
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                SectionHeader("Audio")
                SettingsCard {
                    SettingsRow(
                        icon = Icons.Default.Mic,
                        title = "Microphone",
                        value = if (state.micMuted) "Coupé" else "Micro intégré",
                        onClick = onToggleMic,
                        testTag = "settings_row_mic",
                    )
                    SettingsDivider()
                    SettingsSliderRow(
                        icon = Icons.Default.VolumeUp,
                        title = "Volume micro",
                        value = state.micVolumePercent.toFloat(),
                        valueRange = 0f..100f,
                        valueLabel = "${state.micVolumePercent}%",
                        onValueChange = { onMicVolumeChange(it.toInt()) },
                        testTag = "settings_slider_mic_volume",
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                SectionHeader("Streaming")
                SettingsCard {
                    SettingsRow(
                        icon = Icons.Default.Tune,
                        title = "Qualité de diffusion",
                        value = state.qualityLabel,
                        onClick = onOpenStreamingSettings,
                        testTag = "settings_row_quality",
                    )
                    SettingsDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Wifi,
                            contentDescription = null,
                            tint = StudioColors.TextPrimary,
                            modifier = Modifier.size(21.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Connexion réseau",
                            color = StudioColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        NetworkSignalBars(level = networkStatus.bars)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = networkStatus.label,
                            color = StudioColors.TextSecondary,
                            fontSize = 13.sp,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                SectionHeader("Gestion des données")
                SettingsCard {
                    SettingsRow(
                        icon = Icons.Default.FolderOpen,
                        title = "Stockage & Sauvegarde",
                        value = "SeddoukSports",
                        onClick = onOpenStorage,
                        testTag = "settings_row_storage",
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                SettingsCard {
                    SettingsRow(
                        icon = Icons.Default.GridView,
                        title = "Widgets",
                        onClick = onOpenWidgets,
                        testTag = "settings_row_widgets",
                    )
                    SettingsDivider()
                    SettingsRow(
                        icon = Icons.Default.Palette,
                        title = "Thème",
                        onClick = onOpenTheme,
                        testTag = "settings_row_theme",
                    )
                    SettingsDivider()
                    SettingsRow(
                        icon = Icons.Default.Info,
                        title = "À propos",
                        onClick = onOpenAbout,
                        testTag = "settings_row_about",
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        color = StudioColors.TextSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StudioColors.SurfaceCard,
        border = BorderStroke(1.dp, StudioColors.Border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column { content() }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = StudioColors.Border.copy(alpha = 0.65f),
        thickness = 0.8.dp,
        modifier = Modifier.padding(horizontal = 14.dp),
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    value: String? = null,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = StudioColors.TextPrimary,
            modifier = Modifier.size(21.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            color = StudioColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        if (!value.isNullOrBlank()) {
            Text(
                text = value,
                color = StudioColors.TextSecondary,
                fontSize = 13.sp,
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = StudioColors.TextSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SettingsSliderRow(
    icon: ImageVector,
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = StudioColors.TextPrimary,
            modifier = Modifier.size(21.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            color = StudioColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(88.dp),
        )
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = StudioColors.VioletEnd,
                activeTrackColor = StudioColors.VioletStart,
                inactiveTrackColor = StudioColors.Border,
            ),
            modifier = Modifier
                .weight(1f)
                .testTag(testTag),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = valueLabel,
            color = StudioColors.TextSecondary,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun NetworkSignalBars(level: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(14.dp),
    ) {
        val heights = listOf(5.dp, 8.dp, 11.dp, 14.dp)
        heights.forEachIndexed { index, h ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(h)
                    .clip(RoundedCornerShape(1.dp))
                    .background(
                        when {
                            index >= level -> StudioColors.Border
                            level >= 3 -> StudioColors.Success
                            level == 2 -> StudioColors.Warning
                            else -> StudioColors.Error
                        },
                    ),
            )
        }
    }
}

private data class NetworkStatusInfo(val label: String, val bars: Int)

private fun readNetworkStatus(context: Context): NetworkStatusInfo = runCatching {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return NetworkStatusInfo("Inconnue", 0)
    val network = cm.activeNetwork ?: return NetworkStatusInfo("Hors ligne", 0)
    val caps = cm.getNetworkCapabilities(network) ?: return NetworkStatusInfo("Hors ligne", 0)
    when {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkStatusInfo("Excellente", 4)
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
            val down = caps.linkDownstreamBandwidthKbps
            when {
                down >= 20_000 -> NetworkStatusInfo("Excellente", 4)
                down >= 8_000 -> NetworkStatusInfo("Bonne", 3)
                else -> NetworkStatusInfo("Wi-Fi", 3)
            }
        }
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
            val up = caps.linkUpstreamBandwidthKbps
            when {
                up >= 5_000 -> NetworkStatusInfo("Bonne (4G/5G)", 3)
                up >= 1_500 -> NetworkStatusInfo("Moyenne", 2)
                else -> NetworkStatusInfo("Faible", 1)
            }
        }
        else -> NetworkStatusInfo("Connecté", 2)
    }
}.getOrDefault(NetworkStatusInfo("Inconnue", 0))
