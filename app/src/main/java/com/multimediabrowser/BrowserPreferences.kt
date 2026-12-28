package com.multimediabrowser

import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebView
import java.util.concurrent.Executors

internal object BrowserPreferences {
    private val writer = Executors.newSingleThreadExecutor()
    fun flushCookies() {
        val manager=CookieManager.getInstance()
        writer.execute { runCatching { manager.flush() } }
    }
    fun lite(a: Activity): Boolean {
        val manager=a.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info=ActivityManager.MemoryInfo()
        manager.getMemoryInfo(info)
        return BrowserRules.lite(Aurora.prefs(a).getInt("performance3",0),manager.isLowRamDevice,info.totalMem)
    }
    fun cleanup(a: Activity, web: WebView) {
        val prefs=Aurora.prefs(a)
        val now=System.currentTimeMillis()
        if (BrowserRules.clearOnExit(prefs.getBoolean("clean3",false),a.isFinishing,
                a.isChangingConfigurations,now,prefs.getLong("lastClean3",0))) {
            runCatching { web.clearCache(true) }.onSuccess {
                prefs.edit().putLong("lastClean3",now).apply()
            }
        }
    }
    fun options(a: Activity) {
        val prefs=Aurora.prefs(a)
        val levels=arrayOf("Automatic","Lite","Standard")
        val mode=prefs.getInt("performance3",0).coerceIn(0,2)
        val auto=prefs.getBoolean("clean3",false)
        val history=prefs.getBoolean("recentsOn3",true)
        val labels=arrayOf("Performance · "+levels[mode],
            "Daily cache cleanup · "+if(auto) "On" else "Off",
            "Remember recent platforms · "+if(history) "On" else "Off",
            "Clear recent platforms")
        fun forget() {
            prefs.edit().remove("recents3").remove("lastPlatform56").apply()
        }
        AlertDialog.Builder(a).setTitle("Browser preferences")
            .setItems(labels) { _,i ->
                when(i) {
                    0 -> AlertDialog.Builder(a).setTitle("Motion and effects")
                        .setSingleChoiceItems(levels,mode) { d,choice ->
                            prefs.edit().putInt("performance3",choice).remove("musicLite").apply()
                            d.dismiss()
                            options(a)
                        }.setNegativeButton("Cancel",null).show()
                    1 -> AlertDialog.Builder(a).setTitle("Daily cache cleanup")
                        .setMessage("Clear shared WebView resources when you close the built-in player, at most once every 24 hours. Websites may use more data next time. This does not request deletion of cookies or playlists.")
                        .setPositiveButton(if(auto) "Turn off" else "Turn on") { _,_ ->
                            prefs.edit().putBoolean("clean3",!auto).apply()
                            options(a)
                        }.setNegativeButton("Cancel",null).show()
                    2 -> {
                        prefs.edit().putBoolean("recentsOn3",!history).apply()
                        if(history) forget()
                        options(a)
                    }
                    3 -> { forget(); Platforms.note(a,"Recents cleared. Current platform retained.") }
                }
            }.setNegativeButton("Close",null).show()
    }
}
