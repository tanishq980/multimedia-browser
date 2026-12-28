package com.multimediabrowser

import android.app.Activity
import android.app.AlertDialog
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import com.multimediabrowser.browser.BrowserActivity
import java.lang.ref.WeakReference

internal object SleepTimer {
    private val handler = Handler(Looper.getMainLooper())
    private var browser: WeakReference<BrowserActivity>? = null
    private var music: WeakReference<LocalMusicActivity>? = null
    fun attach(activity: LocalMusicActivity) { music = WeakReference(activity) }
    fun detach(activity: LocalMusicActivity) { if (music?.get() === activity) music = null }
    private var deadline = 0L
    private val alarm = Runnable { check() }

    fun attach(activity: BrowserActivity) { browser = WeakReference(activity) }
    fun detach(activity: BrowserActivity) {
        if (browser?.get() === activity) browser = null
    }

    fun remaining(): Long = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
    fun cancelNight() {
        deadline = 0L
        handler.removeCallbacks(alarm)
    }
    fun check() {
        handler.removeCallbacks(alarm)
        if (deadline == 0L) return
        val left = deadline - SystemClock.elapsedRealtime()
        if (left > 0) handler.postDelayed(alarm, left)
        else {
            deadline = 0
            browser?.get()?.expire()
            music?.get()?.sleepNow()
        }
    }

    fun label(): String {
        val left = deadline - SystemClock.elapsedRealtime()
        return if (left <= 0) "Off" else "${(left + 59999) / 60000} min left"
    }

    fun set(host: Activity, minutes: Int) {
        if (minutes !in 0..180) {
            Toast.makeText(host, "Choose 1 to 180 minutes", Toast.LENGTH_SHORT).show()
            return
        }
        deadline = if (minutes == 0) 0L else SystemClock.elapsedRealtime() + minutes * 60000L
        check()
        Toast.makeText(host, "Sleep timer · " + label(), Toast.LENGTH_SHORT).show()
    }

    fun choose(host: Activity) {
        val values = listOf(1, 15, 30, 45, 60, 90, 0)
        AlertDialog.Builder(host).setTitle("Sleep timer · " + label())
            .setItems(values.map { if (it == 0) "Turn off" else "In $it min" }.toTypedArray()) { _, i ->
                set(host, values[i])
            }.setNegativeButton("Cancel", null).show()
    }
}
