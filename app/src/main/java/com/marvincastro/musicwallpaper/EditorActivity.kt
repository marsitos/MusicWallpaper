package com.marvincastro.musicwallpaper

import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.marvincastro.musicwallpaper.Ui.dp
import com.marvincastro.musicwallpaper.Ui.pill
import com.marvincastro.musicwallpaper.Ui.round
import com.marvincastro.musicwallpaper.Ui.style

/** Editor a pantalla completa, con las mismas proporciones que el fondo real */
class EditorActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Prefs(this)
        if (Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        val preview = LayoutView(this, true).apply { reload() }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = round(0xE6231C36.toInt(), 24)
            setPadding(dp(16), dp(10), dp(16), dp(12))
        }
        fun row(vararg views: View) = LinearLayout(context()).also { r ->
            views.forEach { r.addView(it, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) }) }
            panel.addView(r)
        }
        fun slider(name: String, min: Float, max: Float, set: (Float) -> Unit): SeekBar {
            panel.addView(TextView(this).apply { text = name; setTextColor(Ui.TEXT) })
            return SeekBar(this).also { s ->
                s.max = 100
                s.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(b: SeekBar?, p: Int, fromUser: Boolean) {
                        if (fromUser) set(min + (max - min) * p / 100f)
                    }
                    override fun onStartTrackingTouch(b: SeekBar?) {}
                    override fun onStopTrackingTouch(b: SeekBar?) {}
                })
                panel.addView(s)
            }
        }

        panel.addView(TextView(this).apply {
            text = "Arrastra la portada o las letras"
            setTextColor(Ui.MUTED); gravity = Gravity.CENTER
        })
        lateinit var lockTab: Button
        lateinit var homeTab: Button
        lateinit var sync: () -> Unit
        fun select(locked: Boolean) {
            prefs.saveLayout(preview.locked, preview.layout) // no perder cambios al cambiar de pestaña
            preview.locked = locked
            sync()
        }
        lockTab = pill("Bloqueo", true) { select(true) }
        homeTab = pill("Inicio", false) { select(false) }
        row(lockTab, homeTab)

        val coverBar = slider("Tamaño de la portada", 0.35f, 0.95f) { preview.layout = preview.layout.copy(coverSize = it) }
        coverBar.isEnabled = !prefs.fullBleed
        val textBar = slider("Tamaño de las letras", 0.7f, 1.5f) { preview.layout = preview.layout.copy(textScale = it) }
        sync = {
            style(lockTab, preview.locked)
            style(homeTab, !preview.locked)
            coverBar.progress = ((preview.layout.coverSize - 0.35f) / 0.6f * 100).toInt()
            textBar.progress = ((preview.layout.textScale - 0.7f) / 0.8f * 100).toInt()
        }
        sync()

        row(
            pill("Restablecer", false) { preview.layout = prefs.defaultLayout(); sync() },
            pill("Guardar", true) {
                prefs.saveLayout(preview.locked, preview.layout)
                Toast.makeText(this, "Diseño guardado", Toast.LENGTH_SHORT).show()
                finish()
            }
        )

        preview.onDrag = { panel.visibility = if (it) View.INVISIBLE else View.VISIBLE }
        setContentView(FrameLayout(this).apply {
            addView(preview, FrameLayout.LayoutParams(-1, -1))
            addView(panel, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins(dp(12), dp(12), dp(12), dp(24)) })
        })
    }

    private fun context() = this
}
