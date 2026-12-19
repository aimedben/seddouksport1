package com.vivid.feature.streaming.match

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import com.vivid.feature.streaming.storage.AssetRepository
import com.vivid.feature.streaming.storage.StorageFolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Bounded continuous rolling video frame ring buffer for true instant replay.
 *
 * Unlike a manual MP4 recording toggle, this continuously retains the last
 * [maxDurationSeconds] seconds of timestamped compressed frames from the live
 * compositor pipeline while the camera keeps capturing and RTMP keeps streaming.
 * When replay starts, frames from the selected lookback window are played back
 * at 1x, 0.5x, or 0.25x speed while live frames keep appending safely behind the scenes.
 */
@Singleton
class RollingReplayBuffer @Inject constructor(
    private val assetRepository: AssetRepository,
) {
    data class BufferedFrame(
        val timestampMs: Long,
        val jpegBytes: ByteArray,
        val width: Int,
        val height: Int,
    )

    companion object {
        const val MAX_BUFFER_SECONDS = 30
        const val TARGET_CAPTURE_FPS = 10
        private const val MIN_CAPTURE_INTERVAL_MS = 1_000L / TARGET_CAPTURE_FPS
        private const val MAX_FRAME_COUNT = MAX_BUFFER_SECONDS * TARGET_CAPTURE_FPS
        private const val MAX_BUFFER_BYTES = 32L * 1024L * 1024L // 32 MiB bounded heap budget
        private const val JPEG_QUALITY = 72
        private val CLIP_STAMP = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
    }

    private val lock = Any()
    private val frames = ArrayDeque<BufferedFrame>(MAX_FRAME_COUNT + 4)
    private var totalBytes = 0L
    private var lastCaptureMs = 0L

    // Active playback snapshot (decoupled from live ring buffer writes)
    private var activeSnapshot: List<BufferedFrame> = emptyList()
    private var playbackStartWallMs: Long = 0L
    private var playbackSpeed: Float = 1.0f
    private var playbackDurationVirtualMs: Long = 0L
    @Volatile var isPlaying: Boolean = false
        private set
    @Volatile var isPrepared: Boolean = false
        private set

    fun shouldCaptureFrame(nowMs: Long): Boolean = synchronized(lock) {
        nowMs - lastCaptureMs >= MIN_CAPTURE_INTERVAL_MS
    }

    /** Appends a live frame to the rolling buffer (safe to call even while replaying). */
    fun pushBitmap(bitmap: Bitmap, nowMs: Long) {
        if (bitmap.isRecycled) return
        synchronized(lock) {
            if (nowMs - lastCaptureMs < MIN_CAPTURE_INTERVAL_MS) return
            lastCaptureMs = nowMs
        }
        val jpeg = ByteArrayOutputStream(32_768).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            out.toByteArray()
        }
        pushCompressedFrame(
            BufferedFrame(
                timestampMs = nowMs,
                jpegBytes = jpeg,
                width = bitmap.width,
                height = bitmap.height,
            ),
        )
    }

    /** Low-level insert used directly by unit tests and hardware capture hooks. */
    fun pushCompressedFrame(frame: BufferedFrame) {
        synchronized(lock) {
            frames.addLast(frame)
            totalBytes += frame.jpegBytes.size
            val minTimestamp = frame.timestampMs - (MAX_BUFFER_SECONDS * 1_000L)
            while (
                frames.size > MAX_FRAME_COUNT ||
                totalBytes > MAX_BUFFER_BYTES ||
                (frames.size > 1 && frames.first().timestampMs < minTimestamp)
            ) {
                val dropped = frames.removeFirst()
                totalBytes -= dropped.jpegBytes.size
            }
        }
    }

    /** Seconds of contiguous video currently buffered. */
    fun bufferedDurationSeconds(): Float = synchronized(lock) {
        if (frames.size < 2) return 0f
        val spanMs = (frames.last().timestampMs - frames.first().timestampMs).coerceAtLeast(0L)
        return (spanMs / 1_000f).coerceAtMost(MAX_BUFFER_SECONDS.toFloat())
    }

    fun frameCount(): Int = synchronized(lock) { frames.size }

    /**
     * Snapshots the exact lookback slice at click time WITHOUT starting playback yet.
     * Call [beginPreparedPlayback] at the stinger cut point so the goal moment is
     * never evicted while the full-screen intro transition video plays.
     */
    fun prepareSnapshot(
        seconds: Int,
        speed: Float,
    ): Boolean {
        val clampedSeconds = seconds.coerceIn(1, MAX_BUFFER_SECONDS)
        val clampedSpeed = speed.coerceIn(0.1f, 2.0f)
        synchronized(lock) {
            if (frames.isEmpty()) return false
            val cutoff = frames.last().timestampMs - (clampedSeconds * 1_000L)
            val slice = frames.filter { it.timestampMs >= cutoff }
            if (slice.size < 2) return false
            activeSnapshot = slice
            playbackSpeed = clampedSpeed
            playbackDurationVirtualMs = (slice.last().timestampMs - slice.first().timestampMs).coerceAtLeast(500L)
            isPlaying = false
            isPrepared = true
            return true
        }
    }

    /** Activates a previously prepared snapshot (typically at the stinger cut point). */
    fun beginPreparedPlayback(nowMs: Long = System.currentTimeMillis()): Boolean {
        synchronized(lock) {
            if (!isPrepared || activeSnapshot.size < 2) return false
            playbackStartWallMs = nowMs
            isPrepared = false
            isPlaying = true
            return true
        }
    }

    /** Returns the first frame of the prepared snapshot (or latest live buffered frame) for preview monitors. */
    fun peekLatestFrameData(): BufferedFrame? = synchronized(lock) {
        frames.lastOrNull()
    }

    /** Snapshots the last [seconds] of buffered frames and starts non-destructive playback. */
    fun startPlayback(
        seconds: Int,
        speed: Float,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        if (!prepareSnapshot(seconds, speed)) return false
        return beginPreparedPlayback(nowMs)
    }

    /** Returns the current decoded replay frame & progress (0..1), or null when finished/stopped. */
    fun samplePlaybackFrame(nowMs: Long = System.currentTimeMillis()): Pair<Bitmap, Float>? {
        val frameData = samplePlaybackData(nowMs) ?: return null
        val (frame, progress) = frameData
        val bmp = BitmapFactory.decodeByteArray(frame.jpegBytes, 0, frame.jpegBytes.size) ?: return null
        return bmp to progress
    }

    /** Returns the raw buffered frame & progress (0..1) without Bitmap decoding (JVM-testable). */
    fun samplePlaybackData(nowMs: Long = System.currentTimeMillis()): Pair<BufferedFrame, Float>? {
        synchronized(lock) {
            if (!isPlaying || activeSnapshot.size < 2) return null
            val elapsedWallMs = (nowMs - playbackStartWallMs).coerceAtLeast(0L)
            val elapsedVirtualMs = (elapsedWallMs * playbackSpeed).toLong()
            if (elapsedVirtualMs >= playbackDurationVirtualMs) {
                isPlaying = false
                return null
            }
            val startTs = activeSnapshot.first().timestampMs
            val targetTs = startTs + elapsedVirtualMs
            val frame = activeSnapshot.lastOrNull { it.timestampMs <= targetTs } ?: activeSnapshot.first()
            val progress = (elapsedVirtualMs.toFloat() / playbackDurationVirtualMs.toFloat()).coerceIn(0f, 1f)
            return frame to progress
        }
    }

    fun returnToLive() {
        synchronized(lock) {
            isPlaying = false
            isPrepared = false
            activeSnapshot = emptyList()
        }
    }

    fun clear() {
        synchronized(lock) {
            frames.clear()
            totalBytes = 0L
            activeSnapshot = emptyList()
            isPlaying = false
        }
    }

    /**
     * Saves the current replay slice (or last [seconds] from the rolling buffer) as a
     * playable H.264 MP4 clip inside `SeddoukSports/Recordings/` using Android MediaCodec/MediaMuxer.
     */
    suspend fun saveClip(
        eventLabel: String,
        seconds: Int = 10,
    ): Result<File> = withContext(Dispatchers.IO) {
        val slice: List<BufferedFrame> = synchronized(lock) {
            if (activeSnapshot.size >= 2) {
                activeSnapshot
            } else if (frames.size >= 2) {
                val cutoff = frames.last().timestampMs - (seconds.coerceIn(1, MAX_BUFFER_SECONDS) * 1_000L)
                frames.filter { it.timestampMs >= cutoff }
            } else {
                emptyList()
            }
        }
        if (slice.size < 2) {
            return@withContext Result.failure(IllegalStateException("Tampon de replay insuffisant."))
        }
        runCatching {
            val outDir = assetRepository.folder(StorageFolder.RECORDINGS)
            val safeLabel = AssetRepository.sanitizeFileName(eventLabel.ifBlank { "highlight" })
            val outFile = File(outDir, "${safeLabel}_${CLIP_STAMP.format(Date())}.mp4")
            encodeJpegsToMp4(slice, outFile)
            outFile
        }
    }

    private fun encodeJpegsToMp4(slice: List<BufferedFrame>, outFile: File) {
        val first = slice.first()
        val width = (first.width and 1.inv()).coerceAtLeast(320)
        val height = (first.height and 1.inv()).coerceAtLeast(240)
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, 2_000_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, TARGET_CAPTURE_FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            val info = MediaCodec.BufferInfo()
            val baseTs = slice.first().timestampMs

            fun drain(endOfStream: Boolean) {
                while (true) {
                    val outIdx = codec.dequeueOutputBuffer(info, if (endOfStream) 10_000L else 0L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) return
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            check(!muxerStarted)
                            trackIndex = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                        outIdx >= 0 -> {
                            val buf = codec.getOutputBuffer(outIdx)
                            if (buf != null && info.size > 0 && muxerStarted) {
                                buf.position(info.offset)
                                buf.limit(info.offset + info.size)
                                muxer.writeSampleData(trackIndex, buf, info)
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return
                        }
                    }
                }
            }

            for (frame in slice) {
                val bmp = BitmapFactory.decodeByteArray(frame.jpegBytes, 0, frame.jpegBytes.size) ?: continue
                val scaled = if (bmp.width != width || bmp.height != height) {
                    Bitmap.createScaledBitmap(bmp, width, height, true).also { bmp.recycle() }
                } else {
                    bmp
                }
                val inIdx = codec.dequeueInputBuffer(10_000L)
                if (inIdx >= 0) {
                    val inputBuf = codec.getInputBuffer(inIdx)
                    val yuv = bitmapToNv12(scaled, width, height)
                    inputBuf?.clear()
                    inputBuf?.put(yuv, 0, minOf(yuv.size, inputBuf.capacity()))
                    val ptsUs = ((frame.timestampMs - baseTs).coerceAtLeast(0L)) * 1_000L
                    codec.queueInputBuffer(inIdx, 0, minOf(yuv.size, inputBuf?.capacity() ?: 0), ptsUs, 0)
                }
                scaled.recycle()
                drain(endOfStream = false)
            }

            val endIdx = codec.dequeueInputBuffer(10_000L)
            if (endIdx >= 0) {
                codec.queueInputBuffer(endIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
            drain(endOfStream = true)
        } catch (err: Exception) {
            Timber.w(err, "MP4 replay export failed")
            if (outFile.exists()) outFile.delete()
            throw err
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private fun bitmapToNv12(bitmap: Bitmap, width: Int, height: Int): ByteArray {
        val argb = IntArray(width * height)
        bitmap.getPixels(argb, 0, width, 0, 0, width, height)
        val yuv = ByteArray(width * height * 3 / 2)
        var yIndex = 0
        var uvIndex = width * height
        for (j in 0 until height) {
            for (i in 0 until width) {
                val c = argb[j * width + i]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                yuv[yIndex++] = y.coerceIn(0, 255).toByte()
                if ((j and 1) == 0 && (i and 1) == 0 && uvIndex + 1 < yuv.size) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    yuv[uvIndex++] = u.coerceIn(0, 255).toByte()
                    yuv[uvIndex++] = v.coerceIn(0, 255).toByte()
                }
            }
        }
        return yuv
    }
}
