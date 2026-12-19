package com.vivid.feature.streaming.ui.studio.match

import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vivid.feature.streaming.match.CustomAnimationEntry
import com.vivid.feature.streaming.match.StingerSource
import com.vivid.feature.streaming.ui.studio.StudioColors

/**
 * Full-width modal video preview for bundled or user-uploaded replay stinger animations
 * so the operator can verify the transition directly inside Match Control Center.
 */
@Composable
fun StingerPreviewDialog(
    entry: CustomAnimationEntry,
    source: StingerSource,
    initialAudioEnabled: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var muted by remember { mutableStateOf(!initialAudioEnabled) }

    val videoUri = remember(source, context) {
        when (source) {
            is StingerSource.BundledRaw ->
                Uri.parse("android.resource://${context.packageName}/${source.resId}")
            is StingerSource.LocalFile -> Uri.fromFile(source.file)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = StudioColors.SurfaceCard,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("stinger_preview_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.name,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Text(
                            text = "Transition Replay • ${"%.1f".format(entry.durationMs / 1000f)} s",
                            color = StudioColors.TextSecondary,
                            fontSize = 11.sp,
                        )
                    }
                    IconButton(onClick = { muted = !muted }) {
                        Icon(
                            imageVector = if (muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                            contentDescription = if (muted) "Activer le son" else "Couper le son",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("stinger_preview_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Fermer l'aperçu",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoURI(videoUri)
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    val vol = if (muted) 0f else 0.9f
                                    mp.setVolume(vol, vol)
                                    start()
                                }
                            }
                        },
                        update = { view ->
                            // Update mute state gracefully if user toggles sound during preview
                            runCatching {
                                val field = VideoView::class.java.getDeclaredField("mMediaPlayer")
                                field.isAccessible = true
                                val mp = field.get(view) as? android.media.MediaPlayer
                                val vol = if (muted) 0f else 0.9f
                                mp?.setVolume(vol, vol)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Text(
                    text = "Pendant un direct, cette vidéo s'affiche en plein écran à l'entrée et à la sortie de chaque Replay, aussi bien sur YouTube que sur votre écran.",
                    color = StudioColors.TextMuted,
                    fontSize = 11.sp,
                )
            }
        }
    }
}
