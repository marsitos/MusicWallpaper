package com.marvincastro.musicwallpaper

import android.graphics.Bitmap

data class NowPlaying(
    val title: String,
    val artist: String,
    val album: String,
    val cover: Bitmap?
)

/** Estado compartido entre el lector de notificaciones y el fondo animado (mismo proceso). */
object MusicState {
    /** null = no está sonando nada */
    @Volatile
    var current: NowPlaying? = null
        private set

    private val listeners = LinkedHashSet<() -> Unit>()

    @Synchronized fun addListener(l: () -> Unit) { listeners.add(l) }
    @Synchronized fun removeListener(l: () -> Unit) { listeners.remove(l) }

    fun update(np: NowPlaying?) {
        val old = current
        if (old == null && np == null) return
        if (old != null && np != null &&
            old.title == np.title && old.artist == np.artist && old.album == np.album &&
            sameCover(old.cover, np.cover)
        ) return // misma canción con la misma portada: no hay nada que cambiar
        current = np
        val copy = synchronized(this) { listeners.toList() }
        copy.forEach { it() }
    }

    /** Android entrega una copia nueva de la portada en cada aviso, así que comparamos los píxeles */
    private fun sameCover(a: Bitmap?, b: Bitmap?): Boolean {
        if (a === b) return true
        if (a == null || b == null) return false
        if (a.width != b.width || a.height != b.height) return false
        return try { a.sameAs(b) } catch (_: Exception) { false }
    }
}