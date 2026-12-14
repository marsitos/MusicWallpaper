package com.marvincastro.musicwallpaper

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.util.Log

/**
 * Lee las sesiones de medios activas (las que muestran la tarjeta de música en las notificaciones).
 * No dibuja nada ni consume batería: solo reacciona a eventos.
 */
class MusicNotificationListener : NotificationListenerService() {

    private val handler = Handler(Looper.getMainLooper())
    private var manager: MediaSessionManager? = null
    private var controllers: List<MediaController> = emptyList()

    private val component by lazy { ComponentName(this, MusicNotificationListener::class.java) }

    // Estados en los que consideramos que la música "sigue activa" (incluye cambios de canción)
    private val activeStates = setOf(
        PlaybackState.STATE_PLAYING,
        PlaybackState.STATE_BUFFERING,
        PlaybackState.STATE_CONNECTING,
        PlaybackState.STATE_SKIPPING_TO_NEXT,
        PlaybackState.STATE_SKIPPING_TO_PREVIOUS
    )

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        refresh(list)
    }

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = scheduleEvaluate()
        override fun onMetadataChanged(metadata: MediaMetadata?) = scheduleEvaluate()
        override fun onSessionDestroyed() {
            manager?.let { m ->
                try { refresh(m.getActiveSessions(component)) } catch (_: SecurityException) {}
            }
        }
    }

    // Al pausar esperamos 3 s antes de volver a la imagen estática (evita parpadeos entre canciones)
    private val clearRunnable = Runnable { MusicState.update(null) }

    // Al cambiar de canción, la portada nueva a veces llega un instante después del texto.
    // Esperamos un poco antes de aceptar "sin portada" para no mostrar la imagen estática.
    private val noCoverRunnable = Runnable { evaluate(allowNoCover = true) }

    // Spotify manda varios avisos seguidos al cambiar de canción: los agrupamos en uno solo
    private val evalRunnable = Runnable { evaluate() }
    private fun scheduleEvaluate() {
        handler.removeCallbacks(evalRunnable)
        handler.postDelayed(evalRunnable, 150)
    }

    override fun onListenerConnected() {
        Log.d("MusicWP", "LISTENER CONECTADO")
        val m = getSystemService(MediaSessionManager::class.java)
        manager = m
        try {
            m.addOnActiveSessionsChangedListener(sessionsListener, component)
            refresh(m.getActiveSessions(component))
        } catch (e: SecurityException) {
            Log.e("MusicWP", "sin permiso para leer sesiones", e)
        }
    }

    override fun onListenerDisconnected() {
        manager?.removeOnActiveSessionsChangedListener(sessionsListener)
        controllers.forEach { it.unregisterCallback(callback) }
        controllers = emptyList()
        handler.removeCallbacks(clearRunnable)
        handler.removeCallbacks(noCoverRunnable)
        handler.removeCallbacks(evalRunnable)
        MusicState.update(null)
    }

    private fun refresh(list: List<MediaController>?) {
        controllers.forEach { it.unregisterCallback(callback) }
        controllers = list ?: emptyList()
        controllers.forEach { it.registerCallback(callback) }
        scheduleEvaluate()
    }

    private fun evaluate(allowNoCover: Boolean = false) {
        val playing = controllers.firstOrNull {
            activeStates.contains(it.playbackState?.state ?: -1) && it.metadata != null
        }
        if (playing == null) {
            handler.removeCallbacks(noCoverRunnable)
            handler.removeCallbacks(clearRunnable)
            if (MusicState.current != null) handler.postDelayed(clearRunnable, 3000)
            return
        }
        handler.removeCallbacks(clearRunnable)

        val meta = playing.metadata ?: return
        val cover = loadCover(meta)
        if (cover == null && !allowNoCover && MusicState.current != null) {
            handler.removeCallbacks(noCoverRunnable)
            handler.postDelayed(noCoverRunnable, 1500)
            return
        }
        handler.removeCallbacks(noCoverRunnable)

        val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: ""
        val artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
        val album = meta.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
        MusicState.update(NowPlaying(title, artist, album, cover))
    }

    private fun loadCover(m: MediaMetadata): Bitmap? {
        listOf(
            MediaMetadata.METADATA_KEY_ALBUM_ART,
            MediaMetadata.METADATA_KEY_ART,
            MediaMetadata.METADATA_KEY_DISPLAY_ICON
        ).forEach { key -> m.getBitmap(key)?.let { return it } }

        listOf(
            MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
            MediaMetadata.METADATA_KEY_ART_URI,
            MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI
        ).forEach { key ->
            val s = m.getString(key) ?: return@forEach
            try {
                contentResolver.openInputStream(Uri.parse(s))?.use { BitmapFactory.decodeStream(it) }
                    ?.let { return it }
            } catch (_: Exception) {
            }
        }
        return null
    }
}