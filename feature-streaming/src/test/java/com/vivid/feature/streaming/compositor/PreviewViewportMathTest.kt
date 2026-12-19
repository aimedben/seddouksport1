package com.vivid.feature.streaming.compositor

import com.vivid.core.data.SceneComposition
import com.vivid.core.data.SceneLayer
import com.vivid.core.data.SceneSource
import com.vivid.core.data.SceneSourceType
import com.vivid.core.data.SceneTransform
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs

class PreviewViewportMathTest {

    @Test
    fun `landscape 16_9 fills 20_9 phone without black bars or distortion`() {
        val vp = requireNotNull(PreviewViewportMath.computeCenterCropViewPort(2400, 1080, 1920, 1080))
        assertCoversContainer(vp, 2400, 1080)
        assertAspectMatches(vp.width, vp.height, 1920, 1080)
        assertEquals(2400, vp.width)
        assertEquals(0, vp.x)
        assertEquals(1350, vp.height)
        assertEquals(-135, vp.y)
    }

    @Test
    fun `landscape 16_9 fills 21_9 ultrawide phone without black bars`() {
        val vp = requireNotNull(PreviewViewportMath.computeCenterCropViewPort(2520, 1080, 1280, 720))
        assertCoversContainer(vp, 2520, 1080)
        assertAspectMatches(vp.width, vp.height, 1280, 720)
    }

    @Test
    fun `landscape 16_9 fills 4_3 tablet by cropping sides`() {
        val vp = requireNotNull(PreviewViewportMath.computeCenterCropViewPort(2048, 1536, 1920, 1080))
        assertCoversContainer(vp, 2048, 1536)
        assertAspectMatches(vp.width, vp.height, 1920, 1080)
        assertEquals(1536, vp.height)
        assertEquals(0, vp.y)
        assertTrue(vp.x < 0)
    }

    @Test
    fun `portrait 9_16 fills 20_9 portrait phone without black bars`() {
        val vp = requireNotNull(PreviewViewportMath.computeCenterCropViewPort(1080, 2400, 720, 1280))
        assertCoversContainer(vp, 1080, 2400)
        assertAspectMatches(vp.width, vp.height, 720, 1280)
        assertEquals(2400, vp.height)
        assertEquals(0, vp.y)
        assertEquals(1350, vp.width)
        assertEquals(-135, vp.x)
    }

    @Test
    fun `portrait canvas on landscape container fills container without distortion`() {
        val vp = requireNotNull(PreviewViewportMath.computeCenterCropViewPort(2400, 1080, 720, 1280))
        assertCoversContainer(vp, 2400, 1080)
        assertAspectMatches(vp.width, vp.height, 720, 1280)
    }

    @Test
    fun `odd container dimensions never leave a 1px gap`() {
        val vp = requireNotNull(PreviewViewportMath.computeCenterCropViewPort(2399, 1079, 1280, 720))
        assertCoversContainer(vp, 2399, 1079)
        assertAspectMatches(vp.width, vp.height, 1280, 720)
    }

    @Test
    fun `non-positive dimensions return null`() {
        assertNull(PreviewViewportMath.computeCenterCropViewPort(0, 1080, 1280, 720))
        assertNull(PreviewViewportMath.computeCenterCropViewPort(2400, -1, 1280, 720))
        assertNull(PreviewViewportMath.computeCenterCropViewPort(2400, 1080, 0, 720))
        assertNull(PreviewViewportMath.computeCenterCropViewPort(2400, 1080, 1280, 0))
    }

    @Test
    fun `4_3 camera sensor center-crops vertically into 16_9 canvas`() {
        val uv = PreviewViewportMath.computeCenterCropUvBounds(1280, 960, 1280, 720)
        assertEquals(0f, uv.left, 0.001f)
        assertEquals(1f, uv.right, 0.001f)
        assertEquals(0.125f, uv.top, 0.001f)
        assertEquals(0.875f, uv.bottom, 0.001f)
    }

    @Test
    fun `matching 16_9 sensor and canvas keep full UV bounds`() {
        val uv = PreviewViewportMath.computeCenterCropUvBounds(1280, 720, 1920, 1080)
        assertEquals(UvBounds(0f, 0f, 1f, 1f), uv)
    }

    @Test
    fun `wide sensor crops horizontally into 16_9 canvas`() {
        val uv = PreviewViewportMath.computeCenterCropUvBounds(2520, 1080, 1920, 1080)
        assertEquals(0f, uv.top, 0.001f)
        assertEquals(1f, uv.bottom, 0.001f)
        assertTrue(uv.left > 0.1f && uv.right < 0.9f)
        val croppedAspect = ((uv.right - uv.left) * 2520.0) / ((uv.bottom - uv.top) * 1080.0)
        assertEquals(16.0 / 9.0, croppedAspect, 0.01)
    }

    @Test
    fun `isFullBleedDefaultScene only matches unrotated full-canvas auto-default single layer`() {
        val source = SceneSource("scene-default:CAMERA", SceneSourceType.CAMERA, "0")
        val fullDefault = SceneComposition(
            canvasWidth = 1280,
            canvasHeight = 720,
            sources = listOf(source),
            layers = listOf(SceneLayer("l1", source.id, followsPrimaryInput = true)),
        )
        assertTrue(PreviewViewportMath.isFullBleedDefaultScene(fullDefault))

        val rotated = fullDefault.copy(
            layers = listOf(SceneLayer("l1", source.id, transform = SceneTransform(rotationDegrees = 15f))),
        )
        assertFalse(PreviewViewportMath.isFullBleedDefaultScene(rotated))

        val customSource = SceneSource("custom-cam", SceneSourceType.CAMERA, "0")
        val customScene = SceneComposition(
            canvasWidth = 1280,
            canvasHeight = 720,
            sources = listOf(customSource),
            layers = listOf(SceneLayer("l1", customSource.id)),
        )
        assertFalse(PreviewViewportMath.isFullBleedDefaultScene(customScene))
    }

    @Test
    fun `resolveLegacyPreviewSourceSize matches ScreenRender drawPreview convention`() {
        assertEquals(1280 to 720, PreviewViewportMath.resolveLegacyPreviewSourceSize(1280, 720, isPreviewPortrait = false))
        assertEquals(720 to 1280, PreviewViewportMath.resolveLegacyPreviewSourceSize(1280, 720, isPreviewPortrait = true))
        assertEquals(720 to 1280, PreviewViewportMath.resolveLegacyPreviewSourceSize(720, 1280, isPreviewPortrait = true))
        assertEquals(1280 to 720, PreviewViewportMath.resolveLegacyPreviewSourceSize(720, 1280, isPreviewPortrait = false))
        assertNull(PreviewViewportMath.resolveLegacyPreviewSourceSize(0, 720, false))
    }

    private fun assertCoversContainer(vp: PixelViewPort, viewW: Int, viewH: Int) {
        assertNotNull(vp)
        assertTrue(vp.x <= 0, "Left gap detected: vp=$vp for ${viewW}x$viewH")
        assertTrue(vp.y <= 0, "Bottom/top gap detected: vp=$vp for ${viewW}x$viewH")
        assertTrue(vp.x + vp.width >= viewW, "Right gap detected: vp=$vp for ${viewW}x$viewH")
        assertTrue(vp.y + vp.height >= viewH, "Top/bottom gap detected: vp=$vp for ${viewW}x$viewH")
    }

    private fun assertAspectMatches(vpW: Int, vpH: Int, srcW: Int, srcH: Int) {
        val vpAspect = vpW.toDouble() / vpH.toDouble()
        val srcAspect = srcW.toDouble() / srcH.toDouble()
        assertTrue(
            abs(vpAspect - srcAspect) < 0.01,
            "Aspect ratio distorted: viewport=$vpAspect source=$srcAspect",
        )
    }
}
