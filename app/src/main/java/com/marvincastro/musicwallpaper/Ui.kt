package com.marvincastro.musicwallpaper

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.widget.Button

object Ui {
    val BG = Color.parseColor("#14101F")
    val CARD = Color.parseColor("#231C36")
    val TEXT = Color.parseColor("#FFF7FB")
    val MUTED = Color.parseColor("#B9AECF")
    val PINK = Color.parseColor("#FF5C8A")
    val AMBER = Color.parseColor("#FFB86B")

    fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    fun Context.round(color: Int, radius: Int = 20) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }

    /** primary = degradado llamativo; si no, botón discreto */
    fun Context.pill(text: String, primary: Boolean, onClick: () -> Unit) = Button(this).apply {
        this.text = text
        isAllCaps = false
        textSize = 15f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        stateListAnimator = null
        style(this, primary)
        setPadding(dp(16), dp(12), dp(16), dp(12))
        setOnClickListener { onClick() }
    }

    fun Context.style(b: Button, primary: Boolean) {
        b.background = if (primary)
            GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(PINK, AMBER)).apply { cornerRadius = dp(28).toFloat() }
        else round(Color.parseColor("#372D52"), 28)
        b.setTextColor(if (primary) BG else TEXT)
        b.backgroundTintList = null as ColorStateList?
    }
}
