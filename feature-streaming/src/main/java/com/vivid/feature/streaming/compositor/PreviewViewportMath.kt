package com.vivid.feature.streaming.compositor

import com.vivid.core.data.SceneComposition
import kotlin.math.abs
import kotlin.math.ceil

/** OpenGL pixel viewport rectangle matching RootEncoder's `ViewPort`. */
data class PixelViewPort(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)

/** Normalized canonical top-left-origin texture UV bounds inside [0f, 1f]. */
data class UvBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

/**
 * Pure aspect-preserving center-crop (fill/cover) geometry helpers shared between
 * the local preview viewport (`ScreenRender`) and full-bleed default camera layers
 * (`SceneCompositorFilterRender`). Never stretches the image and never modifies the
 * outgoing encoder resolution or stream aspect ratio.
 */
object PreviewViewportMath {
    private const val ASPECT_EPSILON = 0.005

    /**
     * Computes an aspect-preserving center-crop viewport covering 100% of
     * `[0, viewWidth] × [0, viewHeight]` with zero black bars or 1px rounding gaps.
     * Returns `null` if any dimension is non-positive.
     */
    fun computeCenterCropViewPort(
        viewWidth: Int,
        viewHeight: Int,
        srcWidth: Int,
        srcHeight: Int,
    ): PixelViewPort? {
        if (viewWidth <= 0 || viewHeight <= 0 || srcWidth <= 0 || srcHeight <= 0) return null
        val srcAspect = srcWidth.toDouble() / srcHeight.toDouble()
        val viewAspect = viewWidth.toDouble() / viewHeight.toDouble()
        return if (srcAspect > viewAspect) {
            val vpW = ceil(viewHeight.toDouble() * srcAspect).toInt().coerceAtLeast(viewWidth)
            val vpX = -((vpW - viewWidth) / 2)
            PixelViewPort(x = vpX, y = 0, width = vpW, height = viewHeight)
        } else {
            val vpH = ceil(viewWidth.toDouble() / srcAspect).toInt().coerceAtLeast(viewHeight)
            val vpY = -((vpH - viewHeight) / 2)
            PixelViewPort(x = 0, y = vpY, width = viewWidth, height = vpH)
        }
    }

    /**
     * Resolves the upright source dimensions that match RootEncoder's `ScreenRender.drawPreview`
     * axis convention for a given `encoderSize` and `isPreviewPortrait` flag.
     */
    fun resolveLegacyPreviewSourceSize(
        encoderWidth: Int,
        encoderHeight: Int,
        isPreviewPortrait: Boolean,
    ): Pair<Int, Int>? {
        if (encoderWidth <= 0 || encoderHeight <= 0) return null
        val ratio = encoderWidth.toFloat() / encoderHeight.toFloat()
        return if (ratio >= 1f) {
            if (isPreviewPortrait) encoderHeight to encoderWidth else encoderWidth to encoderHeight
        } else {
            if (isPreviewPortrait) encoderWidth to encoderHeight else encoderHeight to encoderWidth
        }
    }

    /**
     * Computes canonical top-left-origin UV bounds that center-crop a source texture
     * `(srcWidth × srcHeight)` to fill `(dstWidth × dstHeight)` without stretching.
     */
    fun computeCenterCropUvBounds(
        srcWidth: Int,
        srcHeight: Int,
        dstWidth: Int,
        dstHeight: Int,
    ): UvBounds {
        if (srcWidth <= 0 || srcHeight <= 0 || dstWidth <= 0 || dstHeight <= 0) {
            return UvBounds(0f, 0f, 1f, 1f)
        }
        val srcAspect = srcWidth.toDouble() / srcHeight.toDouble()
        val dstAspect = dstWidth.toDouble() / dstHeight.toDouble()
        if (abs(srcAspect - dstAspect) <= ASPECT_EPSILON) {
            return UvBounds(0f, 0f, 1f, 1f)
        }
        return if (srcAspect > dstAspect) {
            val visibleW = (dstAspect / srcAspect).toFloat().coerceIn(0f, 1f)
            val padX = (1f - visibleW) / 2f
            UvBounds(left = padX, top = 0f, right = 1f - padX, bottom = 1f)
        } else {
            val visibleH = (srcAspect / dstAspect).toFloat().coerceIn(0f, 1f)
            val padY = (1f - visibleH) / 2f
            UvBounds(left = 0f, top = padY, right = 1f, bottom = 1f - padY)
        }
    }

    /**
     * True for the auto-generated full-bleed default single-source scene (used by
     * Sports Live Studio before custom multi-layer scene editing). Custom compositions
     * preserve exact letterboxed canvas framing in the compositor.
     */
    fun isFullBleedDefaultScene(composition: SceneComposition): Boolean {
        if (composition.sources.isEmpty() || !composition.sources.all { it.id.startsWith("scene-default:") }) {
            return false
        }
        if (composition.layers.size != 1) return false
        val t = composition.layers[0].transform
        return abs(t.rotationDegrees) < 0.001f &&
            abs(t.x) < 0.001f &&
            abs(t.y) < 0.001f &&
            abs(t.width - 1f) < 0.001f &&
            abs(t.height - 1f) < 0.001f
    }
}
