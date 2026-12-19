package com.vivid.feature.streaming.match

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.view.Surface
import com.pedro.encoder.input.gl.render.filters.BaseFilterRender
import com.pedro.encoder.utils.gl.GlUtil
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * GLES2 filter installed inside RootEncoder's filter chain so that:
 * 1. The **match scoreboard** and **animated broadcast event graphics** are rendered
 *    directly into the outgoing RTMP video stream AND live preview.
 * 2. When **Instant Replay** is active, the replay frame texture replaces only the
 *    composited video output while the camera keeps capturing continuously and the
 *    RTMP streaming connection never disconnects.
 * 3. When a **Full-Screen Stinger Transition** plays (intro to replay or outro back
 *    to live), decoded hardware video frames from [StingerTransitionPlayer] render
 *    aspect-preserving center-crop full-screen over BOTH the outgoing stream and preview.
 * 4. During replay, stinger, or swapped dual-monitor view, a lightweight `320×180`
 *    offscreen capture of `previousTexId` (always live stadium camera!) feeds the
 *    cameraman's local PiP monitor without opening a second Camera2 session.
 */
class BroadcastOverlayFilterRender(
    private val overlaySource: () -> Bitmap?,
    private val replayFrameSource: () -> Bitmap?,
    private val shouldCaptureReplayFrame: () -> Boolean,
    private val onReplayFrameCaptured: (Bitmap) -> Unit,
    private val isStingerActive: () -> Boolean = { false },
    private val stingerVideoSize: () -> Pair<Int, Int> = { 1920 to 1080 },
    private val onStingerSurfaceReady: (Surface?) -> Unit = {},
    private val shouldCaptureLiveMonitor: () -> Boolean = { false },
    private val onLiveMonitorCaptured: (Bitmap) -> Unit = {},
    private val onProgramMonitorCaptured: (Bitmap) -> Unit = {},
    private val shouldCaptureProgramMonitor: () -> Boolean = { false },
) : BaseFilterRender() {
    @Volatile
    var isReleased: Boolean = false
        private set

    // Main compositor shader (camera / replay + overlay bitmap)
    private var program = 0
    private var aPosition = -1
    private var aTexCoord = -1
    private var uMvp = -1
    private var uSt = -1
    private var uCamera = -1
    private var uOverlay = -1
    private var uReplay = -1
    private var uHasOverlay = -1
    private var uHasReplay = -1

    // Separate OES shader for hardware-decoded full-screen stinger video
    private var stingerProgram = 0
    private var saPosition = -1
    private var saTexCoord = -1
    private var suMvp = -1
    private var suSt = -1
    private var suTex = -1
    private var stingerTexId = 0
    private var stingerSurfaceTexture: SurfaceTexture? = null
    private var stingerSurface: Surface? = null
    private val stingerFrameAvailable = AtomicBoolean(false)
    private var hasStingerFrame = false
    private val stingerStMatrix = FloatArray(16)
    private val stingerMvpMatrix = FloatArray(16)

    // Simple passthrough shader for lightweight 320x180 monitor thumbnail FBO
    private var monitorProgram = 0
    private var maPosition = -1
    private var maTexCoord = -1
    private var muTex = -1
    private var liveMonitorFbo = 0
    private var liveMonitorTexId = 0
    private var liveMonitorBuf: ByteBuffer? = null
    private var lastLiveMonitorCaptureMs = 0L
    private var lastProgramMonitorCaptureMs = 0L
    private val monitorFboWidth = 320
    private val monitorFboHeight = 180

    private var overlayTexId = 0
    private var replayTexId = 0
    private var hasOverlayTex = false
    private var hasReplayTex = false

    private val pendingOverlay = AtomicReference<Bitmap?>(null)
    private var lastUploadedOverlay: Bitmap? = null
    private var readbackBuffer: ByteBuffer? = null
    private var readbackFullBitmap: Bitmap? = null
    private var readbackW = 0
    private var readbackH = 0

    init {
        val vertices = floatArrayOf(
            -1f, -1f, 0f, 0f, 0f,
            1f, -1f, 0f, 1f, 0f,
            -1f, 1f, 0f, 0f, 1f,
            1f, 1f, 0f, 1f, 1f,
        )
        squareVertex = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(vertices)
                position(0)
            }
        Matrix.setIdentityM(MVPMatrix, 0)
        Matrix.setIdentityM(STMatrix, 0)
        Matrix.setIdentityM(stingerStMatrix, 0)
        Matrix.setIdentityM(stingerMvpMatrix, 0)
    }

    /** Optional push API for direct bitmap injection from [BroadcastOverlayController]. */
    fun submitOverlayBitmap(bitmap: Bitmap?) {
        pendingOverlay.getAndSet(bitmap)?.recycle()
    }

    @Synchronized
    override fun initGlFilter(context: Context) {
        isReleased = false
        program = GlUtil.createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        check(program != 0) { "Failed to compile BroadcastOverlayFilterRender shader" }
        aPosition = GLES20.glGetAttribLocation(program, "aPosition")
        aTexCoord = GLES20.glGetAttribLocation(program, "aTextureCoord")
        uMvp = GLES20.glGetUniformLocation(program, "uMVPMatrix")
        uSt = GLES20.glGetUniformLocation(program, "uSTMatrix")
        uCamera = GLES20.glGetUniformLocation(program, "uCamera")
        uOverlay = GLES20.glGetUniformLocation(program, "uOverlay")
        uReplay = GLES20.glGetUniformLocation(program, "uReplay")
        uHasOverlay = GLES20.glGetUniformLocation(program, "uHasOverlay")
        uHasReplay = GLES20.glGetUniformLocation(program, "uHasReplay")

        val ids = IntArray(2)
        GLES20.glGenTextures(2, ids, 0)
        overlayTexId = ids[0]
        replayTexId = ids[1]
        configure2DTexture(overlayTexId)
        configure2DTexture(replayTexId)

        initStingerGl()
        initMonitorFbo()
    }

    private fun initStingerGl() {
        runCatching {
            val sp = GlUtil.createProgram(STINGER_VERTEX_SHADER, STINGER_FRAGMENT_SHADER)
            if (sp == 0) return
            stingerProgram = sp
            saPosition = GLES20.glGetAttribLocation(sp, "aPosition")
            saTexCoord = GLES20.glGetAttribLocation(sp, "aTextureCoord")
            suMvp = GLES20.glGetUniformLocation(sp, "uMVPMatrix")
            suSt = GLES20.glGetUniformLocation(sp, "uSTMatrix")
            suTex = GLES20.glGetUniformLocation(sp, "uStinger")

            val extIds = IntArray(1)
            GLES20.glGenTextures(1, extIds, 0)
            stingerTexId = extIds[0]
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, stingerTexId)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            val st = SurfaceTexture(stingerTexId).apply {
                setOnFrameAvailableListener {
                    stingerFrameAvailable.set(true)
                }
            }
            val surface = Surface(st)
            stingerSurfaceTexture = st
            stingerSurface = surface
            onStingerSurfaceReady(surface)
        }
    }

    private fun initMonitorFbo() {
        runCatching {
            val mp = GlUtil.createProgram(MONITOR_VERTEX_SHADER, MONITOR_FRAGMENT_SHADER)
            if (mp == 0) return
            monitorProgram = mp
            maPosition = GLES20.glGetAttribLocation(mp, "aPosition")
            maTexCoord = GLES20.glGetAttribLocation(mp, "aTextureCoord")
            muTex = GLES20.glGetUniformLocation(mp, "uTex")

            val tex = IntArray(1)
            GLES20.glGenTextures(1, tex, 0)
            liveMonitorTexId = tex[0]
            configure2DTexture(liveMonitorTexId)
            GLES20.glTexImage2D(
                GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA,
                monitorFboWidth, monitorFboHeight, 0,
                GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null,
            )

            val fbo = IntArray(1)
            GLES20.glGenFramebuffers(1, fbo, 0)
            liveMonitorFbo = fbo[0]
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, liveMonitorFbo)
            GLES20.glFramebufferTexture2D(
                GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
                GLES20.GL_TEXTURE_2D, liveMonitorTexId, 0,
            )
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            liveMonitorBuf = ByteBuffer.allocateDirect(monitorFboWidth * monitorFboHeight * 4)
                .order(ByteOrder.nativeOrder())
        }
    }

    private fun configure2DTexture(texId: Int) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    }

    /**
     * Overriding [draw] directly (matching [SceneCompositorFilterRender]) guarantees exact
     * ordering between the base camera/replay/overlay pass, the full-screen OES stinger
     * video pass, and the throttled `320×180` dual-monitor readback.
     */
    @Synchronized
    override fun draw() {
        if (isReleased || program == 0) return

        val outputFbo = getRenderHandler().fboId[0]
        val nowMs = System.currentTimeMillis()

        // 0. Pull any newly decoded stinger video frame on the GL thread
        val st = stingerSurfaceTexture
        if (st != null && stingerFrameAvailable.compareAndSet(true, false)) {
            runCatching {
                st.updateTexImage()
                st.getTransformMatrix(stingerStMatrix)
                hasStingerFrame = true
            }
        }
        val stingerOn = isStingerActive()
        if (!stingerOn) {
            hasStingerFrame = false
        }

        // 1. Optional lightweight capture of live stadium camera (previousTexId) for cameraman PiP
        if (liveMonitorFbo != 0 && shouldCaptureLiveMonitor() &&
            (nowMs - lastLiveMonitorCaptureMs >= MONITOR_CAPTURE_INTERVAL_MS)
        ) {
            lastLiveMonitorCaptureMs = nowMs
            captureTextureToMonitor(previousTexId, onLiveMonitorCaptured)
        }

        // 2. Bind RootEncoder's output FBO and full viewport
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, outputFbo)
        GLES20.glViewport(0, 0, width, height)
        GLES20.glDisable(GLES20.GL_BLEND)

        try {
            // Upload broadcast graphics bitmap ONLY when changed
            val pushed = pendingOverlay.getAndSet(null) ?: overlaySource()
            if (pushed != null && !pushed.isRecycled) {
                if (pushed !== lastUploadedOverlay) {
                    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, overlayTexId)
                    GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, pushed, 0)
                    lastUploadedOverlay = pushed
                }
                hasOverlayTex = true
            } else if (pushed == null) {
                lastUploadedOverlay = null
                hasOverlayTex = false
            }

            // Upload current replay playback frame when replaying
            val replayBmp = replayFrameSource()
            if (replayBmp != null && !replayBmp.isRecycled) {
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, replayTexId)
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, replayBmp, 0)
                hasReplayTex = true
                // Keep a lightweight copy for the cameraman's PiP when swapped
                if (shouldCaptureProgramMonitor() &&
                    !stingerOn &&
                    (nowMs - lastProgramMonitorCaptureMs >= MONITOR_CAPTURE_INTERVAL_MS)
                ) {
                    lastProgramMonitorCaptureMs = nowMs
                    val copy = runCatching {
                        replayBmp.copy(Bitmap.Config.ARGB_8888, false)
                    }.getOrNull()
                    if (copy != null) onProgramMonitorCaptured(copy)
                }
                replayBmp.recycle()
            } else {
                hasReplayTex = false
            }

            if (stingerOn && hasStingerFrame && stingerProgram != 0) {
                // Full-screen center-crop stinger video pass (replaces camera/replay for BOTH stream & preview)
                drawStingerFullscreen()
                if (shouldCaptureProgramMonitor() &&
                    (nowMs - lastProgramMonitorCaptureMs >= MONITOR_CAPTURE_INTERVAL_MS) &&
                    width > 0 && height > 0
                ) {
                    lastProgramMonitorCaptureMs = nowMs
                    captureCurrentFboThumbnail(onProgramMonitorCaptured)
                }
            } else {
                // Standard camera / replay + scoreboard & event graphic pass
                GLES20.glUseProgram(program)
                squareVertex.position(0)
                GLES20.glVertexAttribPointer(aPosition, 3, GLES20.GL_FLOAT, false, 20, squareVertex)
                GLES20.glEnableVertexAttribArray(aPosition)
                squareVertex.position(3)
                GLES20.glVertexAttribPointer(aTexCoord, 2, GLES20.GL_FLOAT, false, 20, squareVertex)
                GLES20.glEnableVertexAttribArray(aTexCoord)

                GLES20.glUniformMatrix4fv(uMvp, 1, false, MVPMatrix, 0)
                GLES20.glUniformMatrix4fv(uSt, 1, false, STMatrix, 0)

                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, previousTexId)
                GLES20.glUniform1i(uCamera, 0)

                GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, overlayTexId)
                GLES20.glUniform1i(uOverlay, 1)

                GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, replayTexId)
                GLES20.glUniform1i(uReplay, 2)

                GLES20.glUniform1f(uHasOverlay, if (hasOverlayTex) 1f else 0f)
                GLES20.glUniform1f(uHasReplay, if (hasReplayTex) 1f else 0f)

                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                GlUtil.disableResources(aPosition, aTexCoord)

                // Throttled capture into the continuous rolling replay buffer (camera feed stays live)
                if (!hasReplayTex && !stingerOn && shouldCaptureReplayFrame() && width > 0 && height > 0) {
                    captureCurrentFrameToBuffer()
                }
            }
        } finally {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        }
    }

    override fun drawFilter() = Unit

    private fun drawStingerFullscreen() {
        val (vidW, vidH) = stingerVideoSize()
        val outW = width.coerceAtLeast(1).toFloat()
        val outH = height.coerceAtLeast(1).toFloat()
        val srcAspect = vidW.coerceAtLeast(1).toFloat() / vidH.coerceAtLeast(1).toFloat()
        val dstAspect = outW / outH

        // Aspect-preserving center-crop (FILL) so zero black bars & zero stretching in 16:9 or portrait
        Matrix.setIdentityM(stingerMvpMatrix, 0)
        val scaleX: Float
        val scaleY: Float
        if (srcAspect > dstAspect) {
            scaleX = srcAspect / dstAspect
            scaleY = 1f
        } else {
            scaleX = 1f
            scaleY = dstAspect / srcAspect
        }
        Matrix.scaleM(stingerMvpMatrix, 0, scaleX, scaleY, 1f)

        GLES20.glUseProgram(stingerProgram)
        squareVertex.position(0)
        GLES20.glVertexAttribPointer(saPosition, 3, GLES20.GL_FLOAT, false, 20, squareVertex)
        GLES20.glEnableVertexAttribArray(saPosition)
        squareVertex.position(3)
        GLES20.glVertexAttribPointer(saTexCoord, 2, GLES20.GL_FLOAT, false, 20, squareVertex)
        GLES20.glEnableVertexAttribArray(saTexCoord)

        GLES20.glUniformMatrix4fv(suMvp, 1, false, stingerMvpMatrix, 0)
        GLES20.glUniformMatrix4fv(suSt, 1, false, stingerStMatrix, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, stingerTexId)
        GLES20.glUniform1i(suTex, 0)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GlUtil.disableResources(saPosition, saTexCoord)
    }

    private fun captureTextureToMonitor(texId: Int, sink: (Bitmap) -> Unit) {
        val buf = liveMonitorBuf ?: return
        if (monitorProgram == 0 || liveMonitorFbo == 0 || texId == 0) return

        val prevFbo = IntArray(1)
        val prevViewport = IntArray(4)
        GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, prevFbo, 0)
        GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, prevViewport, 0)

        runCatching {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, liveMonitorFbo)
            GLES20.glViewport(0, 0, monitorFboWidth, monitorFboHeight)
            GLES20.glUseProgram(monitorProgram)
            squareVertex.position(0)
            GLES20.glVertexAttribPointer(maPosition, 3, GLES20.GL_FLOAT, false, 20, squareVertex)
            GLES20.glEnableVertexAttribArray(maPosition)
            squareVertex.position(3)
            GLES20.glVertexAttribPointer(maTexCoord, 2, GLES20.GL_FLOAT, false, 20, squareVertex)
            GLES20.glEnableVertexAttribArray(maTexCoord)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            GLES20.glUniform1i(muTex, 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.disableResources(maPosition, maTexCoord)

            buf.position(0)
            GLES20.glReadPixels(
                0, 0, monitorFboWidth, monitorFboHeight,
                GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buf,
            )
            buf.position(0)
            val raw = Bitmap.createBitmap(monitorFboWidth, monitorFboHeight, Bitmap.Config.ARGB_8888)
            raw.copyPixelsFromBuffer(buf)
            val flip = android.graphics.Matrix().apply {
                postScale(1f, -1f)
                postTranslate(0f, monitorFboHeight.toFloat())
            }
            val upright = Bitmap.createBitmap(raw, 0, 0, monitorFboWidth, monitorFboHeight, flip, false)
            if (upright !== raw) raw.recycle()
            sink(upright)
        }.also {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, prevFbo[0])
            GLES20.glViewport(prevViewport[0], prevViewport[1], prevViewport[2], prevViewport[3])
        }
    }

    private fun captureCurrentFboThumbnail(sink: (Bitmap) -> Unit) {
        if (width <= 0 || height <= 0) return
        ensureReadbackBuffer()
        val buf = readbackBuffer ?: return
        val full = readbackFullBitmap?.takeIf { !it.isRecycled } ?: return
        buf.position(0)
        runCatching {
            GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buf)
            buf.position(0)
            full.copyPixelsFromBuffer(buf)
            val matrix = android.graphics.Matrix().apply {
                postScale(monitorFboWidth.toFloat() / width, -monitorFboHeight.toFloat() / height)
                postTranslate(0f, monitorFboHeight.toFloat())
            }
            val thumb = Bitmap.createBitmap(full, 0, 0, width, height, matrix, true)
            sink(thumb)
        }
    }

    private fun captureCurrentFrameToBuffer() {
        val targetW = (width / 2).coerceIn(160, 640)
        val targetH = (height / 2).coerceIn(90, 360)
        ensureReadbackBuffer()
        val buf = readbackBuffer ?: return
        val full = readbackFullBitmap?.takeIf { !it.isRecycled } ?: return
        buf.position(0)
        runCatching {
            GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buf)
            buf.position(0)
            full.copyPixelsFromBuffer(buf)
            // Flip vertically (OpenGL bottom-left origin -> Android Bitmap top-left origin) & downscale
            val matrix = android.graphics.Matrix().apply {
                postScale(targetW.toFloat() / width, -targetH.toFloat() / height)
                postTranslate(0f, targetH.toFloat())
            }
            val scaled = Bitmap.createBitmap(full, 0, 0, width, height, matrix, true)
            onReplayFrameCaptured(scaled)
        }
    }

    private fun ensureReadbackBuffer() {
        if (readbackBuffer == null || readbackW != width || readbackH != height) {
            readbackW = width
            readbackH = height
            readbackBuffer = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
            readbackFullBitmap?.recycle()
            readbackFullBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        }
    }

    override fun disableResources() {
        GlUtil.disableResources(aPosition, aTexCoord)
    }

    @Synchronized
    override fun release() {
        isReleased = true
        onStingerSurfaceReady(null)
        pendingOverlay.getAndSet(null)?.recycle()
        lastUploadedOverlay = null
        readbackFullBitmap?.recycle()
        readbackFullBitmap = null
        readbackBuffer = null
        liveMonitorBuf = null
        runCatching { stingerSurface?.release() }
        stingerSurface = null
        runCatching { stingerSurfaceTexture?.release() }
        stingerSurfaceTexture = null
        stingerFrameAvailable.set(false)
        hasStingerFrame = false

        if (overlayTexId != 0 || replayTexId != 0) {
            GLES20.glDeleteTextures(2, intArrayOf(overlayTexId, replayTexId), 0)
            overlayTexId = 0
            replayTexId = 0
        }
        if (stingerTexId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(stingerTexId), 0)
            stingerTexId = 0
        }
        if (liveMonitorTexId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(liveMonitorTexId), 0)
            liveMonitorTexId = 0
        }
        if (liveMonitorFbo != 0) {
            GLES20.glDeleteFramebuffers(1, intArrayOf(liveMonitorFbo), 0)
            liveMonitorFbo = 0
        }
        if (program != 0) {
            GLES20.glDeleteProgram(program)
            program = 0
        }
        if (stingerProgram != 0) {
            GLES20.glDeleteProgram(stingerProgram)
            stingerProgram = 0
        }
        if (monitorProgram != 0) {
            GLES20.glDeleteProgram(monitorProgram)
            monitorProgram = 0
        }
        hasOverlayTex = false
        hasReplayTex = false
    }

    companion object {
        private const val MONITOR_CAPTURE_INTERVAL_MS = 125L // ~8 fps lightweight PiP monitor

        private const val VERTEX_SHADER = """
            uniform mat4 uMVPMatrix;
            uniform mat4 uSTMatrix;
            attribute vec4 aPosition;
            attribute vec2 aTextureCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = uMVPMatrix * aPosition;
                vTexCoord = (uSTMatrix * vec4(aTextureCoord, 0.0, 1.0)).xy;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vTexCoord;
            uniform sampler2D uCamera;
            uniform sampler2D uOverlay;
            uniform sampler2D uReplay;
            uniform float uHasOverlay;
            uniform float uHasReplay;
            void main() {
                vec2 flipUv = vec2(vTexCoord.x, 1.0 - vTexCoord.y);
                vec4 baseColor = uHasReplay > 0.5
                    ? texture2D(uReplay, flipUv)
                    : texture2D(uCamera, vTexCoord);
                if (uHasOverlay > 0.5) {
                    vec4 ov = texture2D(uOverlay, flipUv);
                    gl_FragColor = vec4(mix(baseColor.rgb, ov.rgb, ov.a), 1.0);
                } else {
                    gl_FragColor = baseColor;
                }
            }
        """

        private const val STINGER_VERTEX_SHADER = """
            uniform mat4 uMVPMatrix;
            uniform mat4 uSTMatrix;
            attribute vec4 aPosition;
            attribute vec2 aTextureCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = uMVPMatrix * aPosition;
                vTexCoord = (uSTMatrix * vec4(aTextureCoord, 0.0, 1.0)).xy;
            }
        """

        private const val STINGER_FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTexCoord;
            uniform samplerExternalOES uStinger;
            void main() {
                gl_FragColor = texture2D(uStinger, vTexCoord);
            }
        """

        private const val MONITOR_VERTEX_SHADER = """
            attribute vec4 aPosition;
            attribute vec2 aTextureCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = aPosition;
                vTexCoord = aTextureCoord;
            }
        """

        private const val MONITOR_FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vTexCoord;
            uniform sampler2D uTex;
            void main() {
                gl_FragColor = texture2D(uTex, vTexCoord);
            }
        """
    }
}
