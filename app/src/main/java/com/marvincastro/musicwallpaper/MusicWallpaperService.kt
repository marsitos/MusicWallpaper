package com.marvincastro.musicwallpaper

import android.app.KeyguardManager
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.*
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.service.wallpaper.WallpaperService
import android.util.Log
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat
import java.io.File

class MusicWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = MusicEngine()

    inner class MusicEngine : Engine() {

        /** Duración de los fundidos en milisegundos (sube el valor para hacerlos más lentos) */
        private val durationMs = 700f

        private val id = System.identityHashCode(this)
        private val handler = Handler(Looper.getMainLooper())
        private var visible = false
        private var width = 0
        private var height = 0
        private val prefs = Prefs(this@MusicWallpaperService)
        private val keyguard = this@MusicWallpaperService.getSystemService(KeyguardManager::class.java)
        private val power = this@MusicWallpaperService.getSystemService(PowerManager::class.java)

        /** false = canvas normal (más compatible con Xiaomi). Pon true si quieres probar el acelerado por hardware */
        private val useHardwareCanvas = false

        // Escena que ya se ve completa y escena que está apareciendo (fundido)
        private var shown: Bitmap? = null
        private var shownKey: String? = null
        private var target: Bitmap? = null
        private var targetKey: String? = null
        private var animating = false
        private var animStart = 0L

        private val renderer = SceneRenderer()

        private val listener: () -> Unit = { update() }

        private val unlockReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_SCREEN_OFF) releaseScenes() else update()
            }
        }
        private var receiverRegistered = false

        private val alphaPaint = Paint()

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(false)
            // Escuchamos los cambios de música durante toda la vida del fondo
            // (algunos teléfonos marcan el fondo como "no visible" mientras se ve la pantalla de bloqueo)
            MusicState.addListener(listener)
            registerUnlockReceiver()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, w: Int, h: Int) {
            super.onSurfaceChanged(holder, format, w, h)
            width = w; height = h
            releaseScenes()
            update()
        }

        override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) {
            super.onSurfaceRedrawNeeded(holder)
            if (shown == null) update() else drawFrame(if (animating) progress() else 1f)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            Log.d("MusicWP", "#$id visible=$visible")
            if (visible) update()
            else if (!canDraw()) releaseScenes() // libera memoria mientras no se ve
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            handler.removeCallbacks(frameRunnable)
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            MusicState.removeListener(listener)
            unregisterUnlockReceiver()
            releaseScenes()
            super.onDestroy()
        }

        private fun registerUnlockReceiver() {
            if (receiverRegistered) return
            ContextCompat.registerReceiver(
                this@MusicWallpaperService, unlockReceiver,
                IntentFilter().apply {
                    addAction(Intent.ACTION_USER_PRESENT)
                    addAction(Intent.ACTION_SCREEN_OFF)
                }, ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }

        private fun unregisterUnlockReceiver() {
            if (!receiverRegistered) return
            try { this@MusicWallpaperService.unregisterReceiver(unlockReceiver) } catch (_: Exception) {}
            receiverRegistered = false
        }

        // ---------- ¿Estamos en la pantalla de bloqueo? ----------

        private fun isLockScreenNow(): Boolean {
            if (Build.VERSION.SDK_INT >= 34) {
                val f = wallpaperFlags
                val home = f and WallpaperManager.FLAG_SYSTEM != 0
                val lock = f and WallpaperManager.FLAG_LOCK != 0
                if (lock && !home) return true
                if (home && !lock) return false
            }
            // Si el mismo fondo sirve para ambas pantallas, miramos si el teléfono está bloqueado
            return keyguard?.isKeyguardLocked == true
        }

        // ---------- Lógica de escenas y transiciones ----------

        /**
         * Se puede dibujar si el fondo está visible, o si el teléfono está encendido en la
         * pantalla de bloqueo (aunque el sistema diga "no visible").
         */
        private fun canDraw(): Boolean {
            if (width == 0 || height == 0) return false
            if (visible) return true
            return power?.isInteractive == true && keyguard?.isKeyguardLocked == true
        }

        private fun update() {
            val locked = isLockScreenNow()
            Log.d("MusicWP", "#$id update visible=$visible locked=$locked musica=${MusicState.current?.title} canDraw=${canDraw()}")
            if (!canDraw()) return
            val np = MusicState.current
            val showMusic = np != null && (if (locked) prefs.musicOnLock else prefs.musicOnHome)
            val scene = if (showMusic) np else null
            val key = if (scene != null) musicKey(scene, locked) else staticKey(locked)

            if (!animating && key == shownKey) { drawFrame(1f); return }
            if (animating && key == targetKey) return

            val bmp = renderScene(locked, scene) ?: return

            if (shown == null) { // primera imagen: aparece sin fundido
                shown = bmp; shownKey = key
                drawFrame(1f)
                return
            }
            if (animating) commitProgress() // si había un fundido a medias, congelarlo y seguir desde ahí

            target = bmp; targetKey = key
            animStart = System.nanoTime()
            animating = true
            Log.d("MusicWP", "#$id fundido: inicio")
            handler.post(frameRunnable)
        }

        private fun progress(): Float {
            val t = ((System.nanoTime() - animStart) / 1_000_000f / durationMs).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t) // suavizado (empieza y termina despacio)
        }

        private val frameRunnable = object : Runnable {
            override fun run() {
                if (!animating) return
                val raw = (System.nanoTime() - animStart) / 1_000_000f / durationMs
                drawFrame(progress())
                if (raw >= 1f) finishAnimation() else handler.postDelayed(this, 16)
            }
        }

        private fun finishAnimation() {
            shown = target; shownKey = targetKey
            target = null; targetKey = null
            animating = false
            Log.d("MusicWP", "#$id fundido: fin")
            drawFrame(1f)
            // Algunos sistemas descartan el último cuadro: lo repetimos un instante después
            handler.postDelayed({ if (!animating && shown != null) drawFrame(1f) }, 250)
        }

        /** Pega lo que lleva de fundido sobre la escena actual para empezar otro fundido sin saltos */
        private fun commitProgress() {
            handler.removeCallbacks(frameRunnable)
            val s = shown; val t = target
            if (s != null && t != null) {
                alphaPaint.alpha = (progress() * 255).toInt()
                Canvas(s).drawBitmap(t, 0f, 0f, alphaPaint)
            }
            target = null; targetKey = null
            shownKey = null
            animating = false
        }

        private fun releaseScenes() {
            handler.removeCallbacks(frameRunnable)
            animating = false
            shown = null; shownKey = null
            target = null; targetKey = null
            renderer.clear()
        }

        private fun drawFrame(p: Float) {
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = if (useHardwareCanvas && Build.VERSION.SDK_INT >= 26) holder.lockHardwareCanvas() else holder.lockCanvas()
                if (canvas == null) { Log.d("MusicWP", "lockCanvas devolvió null"); return }
                val s = shown
                if (s != null) canvas.drawBitmap(s, 0f, 0f, null) else canvas.drawColor(Color.BLACK)
                val t = target
                if (animating && t != null) {
                    alphaPaint.alpha = (p * 255).toInt()
                    canvas.drawBitmap(t, 0f, 0f, alphaPaint)
                }
            } catch (e: Throwable) {
                Log.e("MusicWP", "drawFrame falló", e)
            } finally {
                canvas?.let { try { holder.unlockCanvasAndPost(it) } catch (_: Exception) {} }
            }
        }

        // ---------- Renderizado de cada escena a un bitmap ----------

        private fun musicKey(np: NowPlaying, locked: Boolean) =
            "m|${np.title}|${np.artist}|${np.album}|${System.identityHashCode(np.cover)}|${prefs.fullBleed}|$locked|$width|${prefs.layout(locked)}"

        private fun staticFile(locked: Boolean): File? {
            val lockF = File(filesDir, Prefs.FILE_LOCK)
            val homeF = File(filesDir, Prefs.FILE_HOME)
            return if (locked && lockF.exists()) lockF else if (homeF.exists()) homeF else null
        }

        private fun staticKey(locked: Boolean): String {
            val f = staticFile(locked)
            return "s|${f?.name}|${f?.lastModified()}|${f?.length()}|$width"
        }

        private fun renderScene(locked: Boolean, np: NowPlaying?): Bitmap? {
            val bmp = try {
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            } catch (_: OutOfMemoryError) { return null }
            val c = Canvas(bmp)
            if (np == null) drawStatic(c, locked) else drawMusic(c, np, locked)
            return bmp
        }

        private fun drawMusic(c: Canvas, np: NowPlaying, locked: Boolean) {
            renderer.drawMusic(c, width.toFloat(), height.toFloat(), np, prefs.fullBleed, prefs.layout(locked), staticBitmap(locked))
        }

        private fun staticBitmap(locked: Boolean): Bitmap? = staticFile(locked)?.let {
            try { BitmapFactory.decodeFile(it.absolutePath) } catch (_: Throwable) { null }
        }

        private fun drawStatic(c: Canvas, locked: Boolean) {
            renderer.drawStatic(c, width.toFloat(), height.toFloat(), staticBitmap(locked))
        }
    }
}
