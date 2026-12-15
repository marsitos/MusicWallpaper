package com.marvincastro.musicwallpaper

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.graphics.Outline
import android.graphics.Typeface
import com.marvincastro.musicwallpaper.Ui.dp
import com.marvincastro.musicwallpaper.Ui.pill
import com.marvincastro.musicwallpaper.Ui.round
import com.marvincastro.musicwallpaper.Ui.style
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationManagerCompat
import java.io.File
import android.service.notification.NotificationListenerService

class MainActivity : ComponentActivity() {

    private lateinit var prefs: Prefs
    private lateinit var accessStatus: TextView

    private val pickHome = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { saveStatic(it, Prefs.FILE_HOME, "Fondo de inicio guardado") }
    }
    private val pickLock = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { saveStatic(it, Prefs.FILE_LOCK, "Fondo de bloqueo guardado") }
    }

    private lateinit var preview: LayoutView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val error = java.io.File(filesDir, "error.txt")
        if (error.exists()) {
            val report = error.readText()
            error.delete()
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report)
            startActivity(Intent.createChooser(send, "Enviar error"))
            return
        }
        prefs = Prefs(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(32))
        }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(Ui.BG)
            fitsSystemWindows = true
            addView(root)
        })

        fun text(parent: LinearLayout, value: String, size: Float, color: Int = Ui.TEXT) = TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (size >= 18f) typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
            setPadding(0, dp(4), 0, dp(6))
        }.also { parent.addView(it) }

        fun add(parent: LinearLayout, v: View, top: Int = 8) =
            parent.addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) })

        fun card(title: String) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = round(Ui.CARD)
            setPadding(dp(18), dp(14), dp(18), dp(18))
            add(root, this, 14)
            text(this, title, 18f)
        }

        text(root, "Music Wallpaper", 32f).gravity = Gravity.CENTER
        text(root, "Tu pantalla cambia al ritmo de lo que escuchas", 15f, Ui.MUTED).gravity = Gravity.CENTER

        // Vista previa en miniatura con la forma de este teléfono
        val dm = resources.displayMetrics
        preview = LayoutView(this, false).apply {
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) = o.setRoundRect(0, 0, v.width, v.height, dp(24).toFloat())
            }
        }
        root.addView(preview, LinearLayout.LayoutParams(dp(170), dp(170) * dm.heightPixels / dm.widthPixels).apply {
            gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(16); bottomMargin = dp(8)
        })
        add(root, pill("Personalizar diseño", true) { startActivity(Intent(this, EditorActivity::class.java)) })

        val access = card("Acceso a notificaciones")
        accessStatus = text(access, "", 14f, Ui.MUTED)
        add(access, pill("Dar acceso", false) { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) })

        val images = card("Imagen sin música")
        add(images, pill("Elegir para inicio", false) { pickHome.launch("image/*") })
        add(images, pill("Elegir para bloqueo (opcional)", false) { pickLock.launch("image/*") })

        val options = card("Mostrar la portada en")
        val choices = listOf("Inicio y bloqueo" to (true to true), "Solo bloqueo" to (false to true), "Solo inicio" to (true to false))
        val buttons = mutableListOf<Button>()
        fun paint() = choices.forEachIndexed { i, (_, v) ->
            style(buttons[i], v == (prefs.musicOnHome to prefs.musicOnLock))
        }
        choices.forEach { (name, v) ->
            val b = pill(name, false) { prefs.musicOnHome = v.first; prefs.musicOnLock = v.second; paint() }
            buttons.add(b)
            add(options, b)
        }
        paint()
        add(options, Switch(this).apply {
            text = "Portada a pantalla completa"
            setTextColor(Ui.TEXT)
            isChecked = prefs.fullBleed
            setOnCheckedChangeListener { _, v -> prefs.fullBleed = v; preview.reload() }
        }, 16)

        add(root, pill("Activar fondo de pantalla", true) { openWallpaperPicker() }, 20)

        // Créditos
        val about = text(root, "Acerca de", 13f, Ui.MUTED)
        about.gravity = Gravity.CENTER
        about.setPadding(0, dp(20), 0, dp(8))
        about.setOnClickListener {
            android.app.AlertDialog.Builder(this)
                .setTitle("Music Wallpaper")
                .setMessage("Creada por Marvin Castro\nContacto: marvin092004@gmail.com")
                .setPositiveButton("Ver mi GitHub") { _, _ ->
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/marsitos")))
                }
                .setNegativeButton("Cerrar", null)
                .show()
        }
    }


    override fun onResume() {
        super.onResume()
        if (!::preview.isInitialized) return
        preview.reload()
        val ok = NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
        accessStatus.text = if (ok) "✅ Acceso concedido" else "❌ Falta conceder el acceso"
        if (ok) {
            NotificationListenerService.requestRebind(
                ComponentName(this, MusicNotificationListener::class.java)
            )
        }
    }

    private fun openWallpaperPicker() {
        val component = ComponentName(this, MusicWallpaperService::class.java)
        val intents = listOf(
            Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component),
            Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)
        )
        for (intent in intents) {
            try {
                startActivity(intent)
                return
            } catch (_: Exception) {
            }
        }
        val supported = packageManager.hasSystemFeature(
            android.content.pm.PackageManager.FEATURE_LIVE_WALLPAPER
        )
        android.app.AlertDialog.Builder(this)
            .setTitle("No se puede activar")
            .setMessage(
                if (supported) "Tu teléfono no permite abrir el selector. Busca \"Fondos animados\" en los ajustes de fondo de pantalla."
                else "Este teléfono no es compatible con fondos de pantalla animados."
            )
            .setPositiveButton("Entendido", null)
            .show()
    }

    /** Copia la imagen elegida a almacenamiento interno, reducida al tamaño de pantalla (ahorra RAM). */
    private fun saveStatic(uri: Uri, fileName: String, okMsg: String) {
        Thread {
            try {
                val dm = resources.displayMetrics
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= dm.widthPixels &&
                    bounds.outHeight / (sample * 2) >= dm.heightPixels) sample *= 2

                var bmp = contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                } ?: throw IllegalStateException("No se pudo leer la imagen")

                val orientation = contentResolver.openInputStream(uri)?.use {
                    ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                } ?: ExifInterface.ORIENTATION_NORMAL
                val degrees = when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
                if (degrees != 0f) {
                    bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(degrees) }, true)
                }

                File(filesDir, fileName).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                runOnUiThread { preview.reload(); Toast.makeText(this, okMsg, Toast.LENGTH_SHORT).show() }
            } catch (e: Exception) {
                runOnUiThread { Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_LONG).show() }
            }
        }.start()
    }
}
