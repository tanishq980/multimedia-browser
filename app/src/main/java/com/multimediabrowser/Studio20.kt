package com.multimediabrowser

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.view.View
import android.widget.TextView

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
        Liquid29.surface(v,if(warm) 0xffffcd92.toInt() else tone)
    }
    fun primary(v:TextView, tone:Int){
        Liquid29.surface(v,tone,light=true)
        v.setTextColor(0xFF061819.toInt())
    }
}
