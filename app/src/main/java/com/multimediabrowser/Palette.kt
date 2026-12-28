package com.multimediabrowser

import android.app.Activity
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.ImageView
import android.widget.TextView

internal object Palette {
    private val surfaces = listOf("#091322", "#282039", "#382326", "#122B42")
    fun bar(host: Activity): Int {
        val index = Aurora.prefs(host).getInt("accentIndex", 0).coerceIn(0, 4)
        if (index == 4) return shade(Color.parseColor(Aurora.prefs(host).getString("customAccent", "#8DF0CA") ?: "#8DF0CA"), 5)
        return Color.parseColor(surfaces[index])
    }

    private fun shade(c: Int, factor: Int) = Color.rgb(Color.red(c)/factor,Color.green(c)/factor,Color.blue(c)/factor)

    fun home(host: Activity, index: Int, accent: Int) {
        val base = if (index == 4) shade(accent, 12) else Color.parseColor(listOf("#030915", "#100C1A", "#170F10", "#06121F")[index])
        host.findViewById<View>(R.id.auroraRoot).setBackgroundColor(base)
        val art = host.findViewById<ImageView>(R.id.auroraArt)
        if (index == 0) art.clearColorFilter()
        else art.setColorFilter((accent and 0xffffff) or 0x42000000, PorterDuff.Mode.SRC_ATOP)
        host.findViewById<TextView>(R.id.wordmark).setTextColor(if (index == 0) Color.parseColor("#FFF6E6") else accent)
        val dock = host.findViewById<View>(R.id.auroraDock)
        if (index==0) {
            host.findViewById<View>(R.id.auroraRoot).setBackgroundResource(R.drawable.sg_surface)
            dock.setBackgroundResource(R.drawable.sg_glass)
            return
        }
        val scale = host.resources.displayMetrics.density
        val padding = dock.paddingTop
        dock.background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(bar(host), base)).apply {
            cornerRadius = 36f * scale
            setStroke(scale.toInt().coerceAtLeast(1), (accent and 0xffffff) or 0x48000000)
        }
        dock.setPadding(padding, padding, padding, padding)
    }
}
