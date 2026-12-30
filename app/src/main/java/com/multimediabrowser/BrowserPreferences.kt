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
    private val flushPending=java.util.concurrent.atomic.AtomicBoolean(false)
    fun flushCookies() {
        val manager=runCatching { CookieManager.getInstance() }.getOrNull() ?: return
        // Merge pending requests. A request during a write queues one more pass.
        if(!flushPending.compareAndSet(false,true))return
        writer.execute {
            flushPending.set(false)
            runCatching { manager.flush() }
        }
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
        val policy=StoragePanel.policy(a)
        val last=prefs.getLong("lastClean3",0L)
        if(!BrowserRules.cacheDue(policy,a.isFinishing,a.isChangingConfigurations,now,last))return
        val free=if(policy==1)0L else runCatching { a.filesDir.usableSpace }.getOrDefault(0L)
        if (BrowserRules.shouldClean(policy,free,a.isFinishing,
                a.isChangingConfigurations,now,last)) {
            runCatching { web.clearCache(true) }.onSuccess {
                prefs.edit().putLong("lastClean3",now).apply()
            }
        }
    }
    fun options(a: Activity) {
        val prefs=Aurora.prefs(a)
        val levels=arrayOf("Automatic","Lite","Standard")
        val mode=prefs.getInt("performance3",0).coerceIn(0,2)
        val modeLabel=StoragePanel.label(a)
        val history=prefs.getBoolean("recentsOn3",true)
        val labels=arrayOf("Performance · "+levels[mode],
            "Web cache · "+modeLabel,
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
                    1 -> StoragePanel.choose(a) { options(a) }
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
