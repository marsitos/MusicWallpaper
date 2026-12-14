package com.marvincastro.musicwallpaper

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import java.io.File

/** Vista previa del fondo. Si editable = true, la portada y las letras se arrastran con el dedo. */
@SuppressLint("ViewConstructor")
class LayoutView(context: Context, private val editable: Boolean) : View(context) {
    private val prefs = Prefs(context)
    private val renderer = SceneRenderer()
    private var fallback: Bitmap? = null
    private val sample by lazy {
        val b = Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 600f, 600f, Color.rgb(255, 92, 138), Color.rgb(255, 184, 107), Shader.TileMode.CLAMP)
        Canvas(b).apply {
            drawPaint(p)
            p.shader = null; p.color = Color.WHITE; p.textSize = 260f; p.textAlign = Paint.Align.CENTER
            drawText("♪", 300f, 390f, p)
        }
        NowPlaying("Nombre de la canción", "Artista", "Álbum", b)
    }

    var locked = true
        set(v) { field = v; reload() }
    var layout = prefs.layout(true)
        set(v) { field = v; invalidate() }

    /** Avisa cuando el usuario empieza o termina de arrastrar (para ocultar el panel) */
    var onDrag: (Boolean) -> Unit = {}

    private var dragging = 0 // 1 = portada, 2 = letras
    private var lastX = 0f
    private var lastY = 0f

    fun reload() {
        var f = File(context.filesDir, if (locked) Prefs.FILE_LOCK else Prefs.FILE_HOME)
        if (!f.exists()) f = File(context.filesDir, Prefs.FILE_HOME)
        fallback = if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
        layout = prefs.layout(locked)
    }

    override fun onDraw(canvas: Canvas) {
        renderer.drawMusic(canvas, width.toFloat(), height.toFloat(), MusicState.current ?: sample, prefs.fullBleed, layout, fallback)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!editable) return false
        val w = width.toFloat()
        val h = height.toFloat()
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val textTop = h * layout.textY - w * 0.09f * layout.textScale
                val textBottom = h * layout.textY + w * 0.17f * layout.textScale
                dragging = when {
                    e.y in textTop..textBottom -> 2
                    !prefs.fullBleed && renderer.coverRect(w, h, layout).contains(e.x, e.y) -> 1
                    else -> 0
                }
                lastX = e.x; lastY = e.y
                if (dragging != 0) onDrag(true)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = (e.x - lastX) / w
                val dy = (e.y - lastY) / h
                lastX = e.x; lastY = e.y
                if (dragging == 1) layout = layout.copy(
                    coverX = (layout.coverX + dx).coerceIn(0.15f, 0.85f),
                    coverY = (layout.coverY + dy).coerceIn(0.1f, 0.9f))
                if (dragging == 2) layout = layout.copy(
                    textX = (layout.textX + dx).coerceIn(0.2f, 0.8f),
                    textY = (layout.textY + dy).coerceIn(0.08f, 0.92f))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { dragging = 0; onDrag(false) }
        }
        return true
    }
}
