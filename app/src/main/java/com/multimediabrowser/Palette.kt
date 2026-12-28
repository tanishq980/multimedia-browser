package com.multimediabrowser

import android.app.Activity
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.ImageView
import android.widget.TextView

internal object Palette {
    private val surfaces = listOf("#0A2026", "#282039", "#382326", "#122B42")
    fun bar(host: Activity): Int {
        val index = Aurora.prefs(host).getInt("accentIndex", 0).coerceIn(0, 3)
        return Color.parseColor(surfaces[index])
    }

    fun home(host: Activity, index: Int, accent: Int) {
        val base = Color.parseColor(listOf("#050C10", "#100C1A", "#170F10", "#06121F")[index])
        host.findViewById<View>(R.id.auroraRoot).setBackgroundColor(base)
        val art = host.findViewById<ImageView>(R.id.auroraArt)
        if (index == 0) art.clearColorFilter()
        else art.setColorFilter((accent and 0xffffff) or 0x42000000, PorterDuff.Mode.SRC_ATOP)
        host.findViewById<TextView>(R.id.wordmark).setTextColor(if (index == 0) Color.parseColor("#FFF6E6") else accent)
        val dock = host.findViewById<View>(R.id.auroraDock)
        val scale = host.resources.displayMetrics.density
        val padding = dock.paddingTop
        dock.background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(bar(host), base)).apply {
            cornerRadius = 24f * scale
            setStroke(scale.toInt().coerceAtLeast(1), (accent and 0xffffff) or 0x48000000)
        }
        dock.setPadding(padding, padding, padding, padding)
    }
}
