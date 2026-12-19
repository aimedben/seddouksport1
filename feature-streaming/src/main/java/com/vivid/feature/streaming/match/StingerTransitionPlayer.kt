package com.vivid.feature.streaming.match

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.view.Surface
import com.vivid.feature.streaming.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Source of a full-screen replay stinger transition animation.
 */
sealed class StingerSource {
    data class BundledRaw(val resId: Int, val estimatedDurationMs: Long) : StingerSource()
    data class LocalFile(val file: File, val estimatedDurationMs: Long) : StingerSource()

    val cacheKey: String
        get() = when (this) {
            is BundledRaw -> "raw:$resId"
            is LocalFile -> "file:${file.absolutePath}:${file.lastModified()}"
        }

    val durationHintMs: Long
        get() = when (this) {
            is BundledRaw -> estimatedDurationMs.coerceAtLeast(800L)
            is LocalFile -> estimatedDurationMs.coerceAtLeast(800L)
        }
}

/**
 * Wraps Android's [MediaPlayer] to decode a full-screen H.264/WebM stinger transition
 * directly onto RootEncoder's [SurfaceTexture] (`GL_TEXTURE_EXTERNAL_OES`) so that the
 * animation plays identically on the outgoing YouTube/RTMP broadcast and local preview.
 */
class StingerTransitionPlayer {
    private val lock = Any()
    private var mediaPlayer: MediaPlayer? = null
    private var currentSurface: Surface? = null
    private val playing = AtomicBoolean(false)

    @Volatile
    var videoWidth: Int = 1920
        private set

    @Volatile
    var videoHeight: Int = 1080
        private set

    @Volatile
    var durationMs: Long = CustomAnimationEntry.BUNDLED_DEFAULT_STINGER_DURATION_MS
        private set

    val isPlaying: Boolean get() = playing.get()

    fun attachSurface(surface: Surface?) {
        synchronized(lock) {
            currentSurface = surface
            runCatching { mediaPlayer?.setSurface(surface) }
        }
    }

    /**
     * Starts playback of [source] onto the attached GL [Surface].
     * Returns `true` if MediaPlayer preparation began successfully; `false` if no surface
     * is currently attached or playback could not be initialized (caller should fall back to
     * timed/instant transition).
     */
    fun play(
        context: Context,
        source: StingerSource,
        audioEnabled: Boolean,
        onPreparedDuration: (Long) -> Unit = {},
        onCompleted: () -> Unit = {},
        onError: (Throwable?) -> Unit = {},
    ): Boolean {
        val surface = synchronized(lock) { currentSurface }
        if (surface == null || !surface.isValid) {
            Timber.d("StingerTransitionPlayer: no valid GL surface attached; skipping hardware decode")
            return false
        }
        stopInternal()
        return runCatching {
            val mp = MediaPlayer()
            synchronized(lock) { mediaPlayer = mp }
            mp.setSurface(surface)
            val vol = if (audioEnabled) 0.85f else 0f
            mp.setVolume(vol, vol)
            mp.isLooping = false

            when (source) {
                is StingerSource.BundledRaw -> {
                    context.resources.openRawResourceFd(source.resId).use { afd ->
                        mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    }
                }
                is StingerSource.LocalFile -> {
                    require(source.file.isFile && source.file.canRead()) {
                        "Fichier animation introuvable : ${source.file.name}"
                    }
                    mp.setDataSource(source.file.absolutePath)
                }
            }

            mp.setOnVideoSizeChangedListener { _, w, h ->
                if (w > 0 && h > 0) {
                    videoWidth = w
                    videoHeight = h
                }
            }
            mp.setOnPreparedListener { player ->
                val dur = player.duration.takeIf { it > 100 }?.toLong() ?: source.durationHintMs
                durationMs = dur
                if (player.videoWidth > 0 && player.videoHeight > 0) {
                    videoWidth = player.videoWidth
                    videoHeight = player.videoHeight
                }
                playing.set(true)
                onPreparedDuration(dur)
                runCatching { player.start() }.onFailure { err ->
                    playing.set(false)
                    stopInternal()
                    onError(err)
                }
            }
            mp.setOnCompletionListener {
                playing.set(false)
                stopInternal()
                onCompleted()
            }
            mp.setOnErrorListener { _, what, extra ->
                Timber.w("Stinger MediaPlayer error what=%d extra=%d", what, extra)
                playing.set(false)
                stopInternal()
                onError(IllegalStateException("MediaPlayer error $what/$extra"))
                true
            }
            durationMs = source.durationHintMs
            mp.prepareAsync()
            true
        }.getOrElse { err ->
            Timber.w(err, "Failed to start stinger transition playback")
            playing.set(false)
            stopInternal()
            onError(err)
            false
        }
    }

    /** Current playback progress in `[0f, 1f]`, or `null` if unavailable. */
    fun currentProgressOrNull(): Float? {
        val mp = synchronized(lock) { mediaPlayer } ?: return null
        if (!playing.get()) return null
        return runCatching {
            val dur = mp.duration.takeIf { it > 0 } ?: return null
            val pos = mp.currentPosition.coerceAtLeast(0)
            (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
        }.getOrNull()
    }

    fun stop() {
        stopInternal()
    }

    fun release() {
        synchronized(lock) {
            currentSurface = null
        }
        stopInternal()
    }

    private fun stopInternal() {
        playing.set(false)
        val mp = synchronized(lock) {
            val prev = mediaPlayer
            mediaPlayer = null
            prev
        } ?: return
        runCatching { if (mp.isPlaying) mp.stop() }
        runCatching { mp.reset() }
        runCatching { mp.release() }
    }

    companion object {
        private val thumbnailCache = ConcurrentHashMap<String, Bitmap>()

        fun defaultBundledSource(): StingerSource.BundledRaw = StingerSource.BundledRaw(
            resId = R.raw.default_replay_stinger,
            estimatedDurationMs = CustomAnimationEntry.BUNDLED_DEFAULT_STINGER_DURATION_MS,
        )

        /** Extracts real duration in milliseconds from a local video file or raw resource. */
        suspend fun extractDurationMs(context: Context, source: StingerSource): Long = withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                when (source) {
                    is StingerSource.BundledRaw -> {
                        context.resources.openRawResourceFd(source.resId).use { afd ->
                            retriever.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                        }
                    }
                    is StingerSource.LocalFile -> {
                        if (!source.file.isFile) return@withContext source.durationHintMs
                        retriever.setDataSource(source.file.absolutePath)
                    }
                }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?.takeIf { it > 0L }
                    ?: source.durationHintMs
            } catch (err: Exception) {
                Timber.d(err, "Unable to extract video duration for %s", source.cacheKey)
                source.durationHintMs
            } finally {
                runCatching { retriever.release() }
            }
        }

        /** Extracts a cached ~320px-wide thumbnail bitmap from the middle of a stinger video. */
        suspend fun extractThumbnail(context: Context, source: StingerSource): Bitmap? = withContext(Dispatchers.IO) {
            val key = source.cacheKey
            thumbnailCache[key]?.takeIf { !it.isRecycled }?.let { return@withContext it }
            val retriever = MediaMetadataRetriever()
            try {
                when (source) {
                    is StingerSource.BundledRaw -> {
                        context.resources.openRawResourceFd(source.resId).use { afd ->
                            retriever.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                        }
                    }
                    is StingerSource.LocalFile -> {
                        if (!source.file.isFile) return@withContext null
                        retriever.setDataSource(source.file.absolutePath)
                    }
                }
                val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?: source.durationHintMs
                // Grab a visually rich mid-point frame (~40% into the stinger)
                val targetUs = (durMs * 400L).coerceAtLeast(100_000L)
                val raw = retriever.getFrameAtTime(targetUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(0L)
                    ?: return@withContext null
                val targetW = 320
                val targetH = ((raw.height.toFloat() / raw.width.coerceAtLeast(1)) * targetW)
                    .toInt()
                    .coerceIn(120, 320)
                val scaled = if (raw.width > targetW) {
                    Bitmap.createScaledBitmap(raw, targetW, targetH, true).also {
                        if (it !== raw) raw.recycle()
                    }
                } else {
                    raw
                }
                thumbnailCache[key] = scaled
                scaled
            } catch (err: Exception) {
                Timber.d(err, "Unable to extract thumbnail for %s", key)
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
    }
}
