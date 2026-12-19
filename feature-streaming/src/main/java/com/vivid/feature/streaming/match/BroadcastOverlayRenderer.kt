package com.vivid.feature.streaming.match

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Renders original, TV-broadcast-inspired scoreboard bars and animated match event
 * banners directly onto transparent ARGB_8888 bitmaps for compositing inside the
 * outgoing RootEncoder video stream (never Android UI controls).
 */
class BroadcastOverlayRenderer {

    private val logoCache = mutableMapOf<String, Bitmap?>()

    fun clearLogoCache() {
        logoCache.values.forEach { it?.recycle() }
        logoCache.clear()
    }

    private fun loadLogo(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        if (logoCache.containsKey(path)) return logoCache[path]
        val file = File(path)
        if (!file.isFile) {
            logoCache[path] = null
            return null
        }
        val bmp = runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            var sample = 1
            while (opts.outWidth / sample > 256 || opts.outHeight / sample > 256) {
                sample *= 2
            }
            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
        logoCache[path] = bmp
        return bmp
    }

    /** Renders the configured scoreboard onto a transparent bitmap ready for GL upload. */
    fun renderScoreboard(state: MatchState): Bitmap? {
        val cfg = state.scoreboardConfig
        if (!cfg.visible) return null

        val width = 760
        val height = when (cfg.template) {
            ScoreboardTemplate.DUAL_BAR -> 112
            ScoreboardTemplate.COMPACT_PILL -> 78
            else -> 94
        }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawScoreboardOnCanvas(canvas, width.toFloat(), height.toFloat(), state)
        return bitmap
    }

    /** Draws the full broadcast overlay frame (scoreboard + active animation banner + replay badge). */
    fun renderCompositeOverlay(
        canvasWidth: Int,
        canvasHeight: Int,
        state: MatchState,
        nowMs: Long,
    ): Bitmap {
        val w = canvasWidth.coerceAtLeast(320)
        val h = canvasHeight.coerceAtLeast(180)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawCompositeOverlay(canvas, w.toFloat(), h.toFloat(), state, nowMs)
        return bitmap
    }

    fun drawCompositeOverlay(
        canvas: Canvas,
        canvasW: Float,
        canvasH: Float,
        state: MatchState,
        nowMs: Long,
    ) {
        val cfg = state.scoreboardConfig
        if (cfg.visible) {
            val baseW = (canvasW * 0.52f * cfg.scale).coerceIn(canvasW * 0.25f, canvasW * 0.92f)
            val aspect = when (cfg.template) {
                ScoreboardTemplate.DUAL_BAR -> 112f / 760f
                ScoreboardTemplate.COMPACT_PILL -> 78f / 760f
                else -> 94f / 760f
            }
            val barW = baseW
            val barH = barW * aspect
            val x = ((canvasW - barW) * cfg.positionX.coerceIn(0f, 1f))
            val y = ((canvasH - barH) * cfg.positionY.coerceIn(0f, 1f))
            canvas.save()
            canvas.translate(x, y)
            drawScoreboardOnCanvas(canvas, barW, barH, state)
            canvas.restore()
        }

        // Instant Replay persistent badge when replay is on air
        if (state.replay.isPlayingReplay) {
            drawReplayBadge(canvas, canvasW, canvasH, state.replay.eventTitle, state.replay.selectedSpeed.label)
        }

        // Active animated event banner (auto-hidden when expired)
        val graphic = state.activeGraphic
        if (graphic != null && !graphic.isExpired(nowMs)) {
            drawEventBanner(canvas, canvasW, canvasH, graphic, nowMs)
        }
    }

    private fun drawScoreboardOnCanvas(
        canvas: Canvas,
        w: Float,
        h: Float,
        state: MatchState,
    ) {
        val cfg = state.scoreboardConfig
        val bgBase = parseColorSafe(cfg.backgroundColorHex, Color.rgb(14, 14, 24))
        val alpha = (cfg.backgroundAlpha.coerceIn(0.25f, 1f) * 255).roundToInt()
        val bgColor = Color.argb(alpha, Color.red(bgBase), Color.green(bgBase), Color.blue(bgBase))
        val accent = parseColorSafe(cfg.accentColorHex, Color.rgb(107, 53, 255))
        val textColor = parseColorSafe(cfg.textColorHex, Color.WHITE)
        val homeColor = parseColorSafe(state.homeTeam.primaryColorHex, Color.rgb(29, 78, 216))
        val awayColor = parseColorSafe(state.awayTeam.primaryColorHex, Color.rgb(24, 119, 242))
        val radius = (cfg.cornerRadiusDp / 94f) * h
        val weightTypeface = if (cfg.boldTypography) Typeface.DEFAULT_BOLD else Typeface.DEFAULT

        val rect = RectF(0f, 0f, w, h)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when (cfg.template) {
                ScoreboardTemplate.GLASS_EDGE -> Color.argb((alpha * 0.72f).roundToInt(), 18, 18, 32)
                else -> bgColor
            }
        }
        canvas.drawRoundRect(rect, radius, radius, bgPaint)

        // Subtle border for crisp broadcast contrast
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (h * 0.025f).coerceAtLeast(1.5f)
            color = Color.argb(70, 255, 255, 255)
        }
        canvas.drawRoundRect(rect, radius, radius, borderPaint)

        // Template-specific side color strips
        val stripW = w * 0.018f
        val homeStrip = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = homeColor }
        val awayStrip = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = awayColor }
        if (cfg.template == ScoreboardTemplate.DUAL_BAR) {
            canvas.drawRoundRect(RectF(0f, 0f, w * 0.5f, h * 0.14f), radius, radius, homeStrip)
            canvas.drawRoundRect(RectF(w * 0.5f, 0f, w, h * 0.14f), radius, radius, awayStrip)
        } else {
            canvas.drawRect(RectF(0f, h * 0.14f, stripW, h * 0.86f), homeStrip)
            canvas.drawRect(RectF(w - stripW, h * 0.14f, w, h * 0.86f), awayStrip)
        }

        // Accent pill for central score block
        val scoreBoxW = w * 0.24f
        val scoreBoxLeft = (w - scoreBoxW) / 2f
        val scoreBoxRight = scoreBoxLeft + scoreBoxW
        val scoreRect = RectF(scoreBoxLeft, h * 0.1f, scoreBoxRight, h * 0.9f)
        val scoreBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                scoreRect.left,
                scoreRect.top,
                scoreRect.right,
                scoreRect.bottom,
                accent,
                darken(accent, 0.7f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(scoreRect, radius * 0.7f, radius * 0.7f, scoreBg)

        // Draw team logos (if uploaded & valid) or color circle badges
        val logoDiameter = ((cfg.logoSizePx / 94f) * h).coerceIn(h * 0.36f, h * 0.66f)
        val logoY = (h - logoDiameter) / 2f
        drawTeamEmblem(canvas, state.homeTeam.logoPath, state.homeTeam.abbreviation, homeColor, w * 0.045f, logoY, logoDiameter)
        drawTeamEmblem(
            canvas,
            state.awayTeam.logoPath,
            state.awayTeam.abbreviation,
            awayColor,
            w - w * 0.045f - logoDiameter,
            logoY,
            logoDiameter,
        )

        // Team abbreviations
        val abbrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = h * 0.36f
            typeface = weightTypeface
            textAlign = Paint.Align.CENTER
        }
        val homeCenterX = ((w * 0.045f + logoDiameter) + scoreBoxLeft) / 2f
        val awayCenterX = (scoreBoxRight + (w - w * 0.045f - logoDiameter)) / 2f
        val textCenterY = h * 0.5f - (abbrPaint.descent() + abbrPaint.ascent()) / 2f
        canvas.drawText(state.homeTeam.abbreviation.take(4).uppercase(), homeCenterX, textCenterY, abbrPaint)
        canvas.drawText(state.awayTeam.abbreviation.take(4).uppercase(), awayCenterX, textCenterY, abbrPaint)

        // Score text
        val scorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = h * 0.44f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val scoreY = (if (cfg.showClock || cfg.showPeriod) h * 0.40f else h * 0.50f) -
            (scorePaint.descent() + scorePaint.ascent()) / 2f
        canvas.drawText("${state.homeScore}  -  ${state.awayScore}", w / 2f, scoreY, scorePaint)

        // Clock / Period / Added Time row inside central block
        if (cfg.showClock || cfg.showPeriod) {
            val parts = buildList {
                if (cfg.showPeriod) add(state.clock.period.shortLabel)
                if (cfg.showClock) add(state.clock.formatMmSs())
                if (cfg.showAddedTime) state.clock.formatAddedTime()?.let { add(it) }
            }
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(235, 255, 255, 255)
                textSize = h * 0.21f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(parts.joinToString(" • "), w / 2f, h * 0.80f, metaPaint)
        }
    }

    private fun drawTeamEmblem(
        canvas: Canvas,
        logoPath: String?,
        abbr: String,
        fallbackColor: Int,
        x: Float,
        y: Float,
        diameter: Float,
    ) {
        val dst = RectF(x, y, x + diameter, y + diameter)
        val logo = loadLogo(logoPath)
        if (logo != null && !logo.isRecycled) {
            val clipPath = Path().apply { addOval(dst, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawBitmap(logo, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            canvas.drawOval(
                dst,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                    color = Color.argb(120, 255, 255, 255)
                },
            )
        } else {
            canvas.drawOval(dst, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fallbackColor })
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = diameter * 0.36f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            val ty = dst.centerY() - (p.descent() + p.ascent()) / 2f
            canvas.drawText(abbr.take(2).uppercase(), dst.centerX(), ty, p)
        }
    }

    private fun drawReplayBadge(
        canvas: Canvas,
        canvasW: Float,
        canvasH: Float,
        title: String,
        speedLabel: String,
    ) {
        val pad = min(canvasW, canvasH) * 0.03f
        val pillW = (canvasW * 0.28f).coerceIn(180f, 340f)
        val pillH = (canvasH * 0.068f).coerceIn(40f, 72f)
        val left = canvasW - pillW - pad
        val top = pad
        val rect = RectF(left, top, left + pillW, top + pillH)
        canvas.drawRoundRect(
            rect,
            pillH * 0.3f,
            pillH * 0.3f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(230, 10, 20, 36)
            },
        )
        canvas.drawRoundRect(
            rect,
            pillH * 0.3f,
            pillH * 0.3f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                color = Color.rgb(37, 244, 238)
            },
        )
        val dotR = pillH * 0.16f
        canvas.drawCircle(
            left + pillH * 0.42f,
            rect.centerY(),
            dotR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 53, 85) },
        )
        val label = "${title.ifBlank { "REPLAY" }.uppercase()}  $speedLabel"
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = pillH * 0.40f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.LEFT
        }
        val ty = rect.centerY() - (p.descent() + p.ascent()) / 2f
        canvas.drawText(label, left + pillH * 0.72f, ty, p)
    }

    private fun drawEventBanner(
        canvas: Canvas,
        canvasW: Float,
        canvasH: Float,
        graphic: ActiveGraphicOverlay,
        nowMs: Long,
    ) {
        val progress = graphic.progressAt(nowMs)
        val enterT = (progress / 0.16f).coerceIn(0f, 1f)
        val exitT = ((1f - progress) / 0.18f).coerceIn(0f, 1f)
        val env = min(enterT, exitT)
        val eased = 1f - (1f - env) * (1f - env)

        val accent = parseColorSafe(graphic.accentColorHex, Color.rgb(107, 53, 255))
        val bannerW = (canvasW * 0.68f).coerceIn(260f, 680f)
        val bannerH = (canvasH * 0.14f).coerceIn(66f, 130f)
        val baseLeft = (canvasW - bannerW) / 2f
        val baseTop = canvasH * 0.74f

        canvas.save()
        var alphaFactor = eased
        when (graphic.style) {
            GraphicAnimationStyle.SLIDE -> {
                val offsetX = (1f - eased) * (-bannerW * 0.35f)
                canvas.translate(offsetX, 0f)
            }
            GraphicAnimationStyle.ZOOM_BURST -> {
                val s = 0.75f + 0.25f * eased
                canvas.scale(s, s, canvasW / 2f, baseTop + bannerH / 2f)
            }
            GraphicAnimationStyle.WIPE -> {
                canvas.clipRect(baseLeft, baseTop - 10f, baseLeft + bannerW * eased, baseTop + bannerH + 10f)
                alphaFactor = 1f
            }
            GraphicAnimationStyle.FADE -> Unit
        }

        val alpha = (alphaFactor * 245).roundToInt().coerceIn(0, 255)
        val rect = RectF(baseLeft, baseTop, baseLeft + bannerW, baseTop + bannerH)
        val radius = bannerH * 0.22f

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left,
                rect.top,
                rect.right,
                rect.bottom,
                Color.argb(alpha, 16, 15, 28),
                Color.argb(alpha, 26, 20, 44),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(rect, radius, radius, bg)

        val stripeRect = RectF(rect.left, rect.top, rect.left + bannerW * 0.025f, rect.bottom)
        canvas.drawRoundRect(
            stripeRect,
            radius,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(alpha, Color.red(accent), Color.green(accent), Color.blue(accent))
            },
        )

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(alpha, 255, 255, 255)
            textSize = bannerH * 0.42f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val titleY = if (graphic.subtitle.isNotBlank()) rect.top + bannerH * 0.44f else rect.centerY() - (titlePaint.descent() + titlePaint.ascent()) / 2f
        canvas.drawText(graphic.title.uppercase(), rect.centerX(), titleY, titlePaint)

        if (graphic.subtitle.isNotBlank()) {
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((alpha * 0.86f).roundToInt(), Color.red(accent), Color.green(accent), Color.blue(accent))
                textSize = bannerH * 0.23f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(graphic.subtitle, rect.centerX(), rect.top + bannerH * 0.78f, subPaint)
        }
        canvas.restore()
    }

    private fun parseColorSafe(hex: String, fallback: Int): Int =
        runCatching { Color.parseColor(hex) }.getOrDefault(fallback)

    private fun darken(color: Int, factor: Float): Int = Color.rgb(
        (Color.red(color) * factor).roundToInt().coerceIn(0, 255),
        (Color.green(color) * factor).roundToInt().coerceIn(0, 255),
        (Color.blue(color) * factor).roundToInt().coerceIn(0, 255),
    )
}
