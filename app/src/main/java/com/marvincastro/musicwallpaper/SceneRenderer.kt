package com.marvincastro.musicwallpaper

import android.graphics.*
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.max
import kotlin.math.min

/** Posiciones y tamaños como fracción de la pantalla, así sirven en cualquier dispositivo */
data class SceneLayout(
    val coverX: Float, val coverY: Float, val coverSize: Float,
    val textX: Float, val textY: Float, val textScale: Float
)

/** Dibuja las escenas. Lo usan el fondo y las vistas previas, para que se vean iguales. */
class SceneRenderer {
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val dimPaint = Paint().apply { color = Color.argb(110, 0, 0, 0) }
    private val gradPaint = Paint()
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        setShadowLayer(8f, 0f, 2f, Color.BLACK)
    }
    private var lastCover: Bitmap? = null
    private var lastBlur: Bitmap? = null

    fun clear() { lastCover = null; lastBlur = null }

    fun coverRect(w: Float, h: Float, l: SceneLayout): RectF {
        val half = w * l.coverSize / 2f
        return RectF(w * l.coverX - half, h * l.coverY - half, w * l.coverX + half, h * l.coverY + half)
    }

    fun drawStatic(c: Canvas, w: Float, h: Float, bmp: Bitmap?) {
        if (bmp != null) return drawCrop(c, w, h, bmp)
        c.drawColor(Color.rgb(40, 40, 90))
        style(w * 0.05f, Color.WHITE, true)
        c.drawText("Sin imagen estática", w / 2f, h / 2f, textPaint)
    }

    fun drawMusic(c: Canvas, w: Float, h: Float, np: NowPlaying, fullBleed: Boolean, l: SceneLayout, fallback: Bitmap?) {
        val cover = np.cover
        if (cover == null || fullBleed) {
            if (cover == null) drawStatic(c, w, h, fallback) else drawCrop(c, w, h, cover)
            gradPaint.shader = LinearGradient(0f, h * 0.5f, 0f, h, Color.TRANSPARENT, Color.argb(210, 0, 0, 0), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w, h, gradPaint)
        } else {
            drawCrop(c, w, h, blurOf(cover))
            c.drawRect(0f, 0f, w, h, dimPaint)
            val rect = coverRect(w, h, l)
            c.save()
            c.clipPath(Path().apply { addRoundRect(rect, w * 0.04f, w * 0.04f, Path.Direction.CW) })
            c.drawBitmap(cover, null, rect, bmpPaint)
            c.restore()
        }
        val cx = w * l.textX
        val y = h * l.textY
        val s = w * l.textScale
        val maxW = min(w * 0.86f, 2f * min(cx, w - cx))
        fun line(text: String, size: Float, color: Int, bold: Boolean, dy: Float) {
            style(size, color, bold)
            c.drawText(TextUtils.ellipsize(text, textPaint, maxW, TextUtils.TruncateAt.END).toString(), cx, y + dy, textPaint)
        }
        line(np.title, s * 0.06f, Color.WHITE, true, 0f)
        line(np.artist, s * 0.045f, Color.WHITE, false, s * 0.075f)
        if (np.album.isNotBlank()) line(np.album, s * 0.038f, Color.argb(200, 255, 255, 255), false, s * 0.135f)
    }

    private fun style(size: Float, color: Int, bold: Boolean) {
        textPaint.textSize = size
        textPaint.color = color
        textPaint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun drawCrop(c: Canvas, w: Float, h: Float, bmp: Bitmap) {
        val scale = max(w / bmp.width, h / bmp.height)
        val dw = bmp.width * scale
        val dh = bmp.height * scale
        c.drawBitmap(bmp, null, RectF((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f), bmpPaint)
    }

    private fun blurOf(cover: Bitmap): Bitmap {
        lastBlur?.let { if (cover === lastCover) return it }
        return Bitmap.createScaledBitmap(cover, 16, 16, true).also { lastCover = cover; lastBlur = it }
    }
}
