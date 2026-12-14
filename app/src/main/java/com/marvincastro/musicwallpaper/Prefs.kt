package com.marvincastro.musicwallpaper

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("music_wallpaper", Context.MODE_PRIVATE)

    /** Mostrar la portada en la pantalla de inicio cuando suena música */
    var musicOnHome: Boolean
        get() = sp.getBoolean("music_home", true)
        set(v) = sp.edit().putBoolean("music_home", v).apply()

    /** Mostrar la portada en la pantalla de bloqueo cuando suena música */
    var musicOnLock: Boolean
        get() = sp.getBoolean("music_lock", true)
        set(v) = sp.edit().putBoolean("music_lock", v).apply()

    /** true = portada recortada a pantalla completa; false = fondo difuminado + portada centrada */
    var fullBleed: Boolean
        get() = sp.getBoolean("full_bleed", false)
        set(v) = sp.edit().putBoolean("full_bleed", v).apply()

    fun defaultLayout() = SceneLayout(0.5f, 0.40f, 0.80f, 0.5f, if (fullBleed) 0.80f else 0.64f, 1f)

    /** Cada pantalla y cada modo (recortado o centrado) guarda su propio diseño */
    private fun key(locked: Boolean) = "layout_${if (locked) "lock" else "home"}_${if (fullBleed) "full" else "card"}"

    fun layout(locked: Boolean): SceneLayout {
        val v = sp.getString(key(locked), null)?.split(";")?.mapNotNull { it.toFloatOrNull() }
        return if (v?.size == 6) SceneLayout(v[0], v[1], v[2], v[3], v[4], v[5]) else defaultLayout()
    }

    fun saveLayout(locked: Boolean, l: SceneLayout) = sp.edit().putString(
        key(locked), listOf(l.coverX, l.coverY, l.coverSize, l.textX, l.textY, l.textScale).joinToString(";")
    ).apply()

    companion object {
        const val FILE_HOME = "static_home.jpg"
        const val FILE_LOCK = "static_lock.jpg"
    }
}
