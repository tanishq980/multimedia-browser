package com.multimediabrowser

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.TextView
import android.content.res.ColorStateList

internal object Studio20 {
    private val presets = listOf("#A0F3CC","#D2B7FF","#FFB591","#9EE0FF")
    fun accent(host:Activity):Int {
        val p=Aurora.prefs(host)
        val hex=presets.getOrNull(p.getInt("accentIndex",0)) ?: p.getString("customAccent","#A0F3CC")
        return runCatching { Color.parseColor(hex ?: presets.first()) }.getOrDefault(0xFFA0F3CC.toInt())
    }
    fun title(v:TextView) {
        v.typeface=Typeface.create("serif",Typeface.ITALIC)
        v.setTextColor(0xFFFFEBD2.toInt())
    }
    fun glass(v:View, tone:Int, warm:Boolean=false){
        val density=v.resources.displayMetrics.density
        val top=if(warm) 0xFF493120.toInt() else Color.rgb(Color.red(tone)/6,Color.green(tone)/6,Color.blue(tone)/6)
        val bottom=if(warm) 0xFF1B120E.toInt() else 0xFF081416.toInt()
        val pad=intArrayOf(v.paddingLeft,v.paddingTop,v.paddingRight,v.paddingBottom)
        v.background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(top,bottom)).apply {
            cornerRadius=28*density
            setStroke(density.toInt().coerceAtLeast(1),(tone and 0xffffff) or 0x59000000)
        }
        v.setPadding(pad[0],pad[1],pad[2],pad[3])
    }
    fun primary(v:TextView, tone:Int){
        v.setBackgroundResource(R.drawable.mint19)
        v.backgroundTintList=ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_focused),intArrayOf(android.R.attr.state_pressed),intArrayOf()),
            intArrayOf(Color.WHITE,0xFFFFE2AF.toInt(),tone))
        v.setTextColor(0xFF091B19.toInt())
    }
}
