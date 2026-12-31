package com.multimediabrowser

import android.app.Activity
import android.app.AlertDialog
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import com.multimediabrowser.browser.BrowserActivity
import java.lang.ref.WeakReference

class TimerWakeReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: android.content.Context, intent: android.content.Intent) {
        SleepTimer.check()
    }
}

internal object SleepTimer {
    private var fallback: android.app.PendingIntent? = null
    private var manager: android.app.AlarmManager? = null
    private fun cancelFallback() {
        fallback?.let { task -> runCatching { manager?.cancel(task) } }
        fallback = null
    }
    private fun scheduleFallback(host: Activity) {
        cancelFallback()
        if (deadline == 0L) return
        runCatching {
            val app = host.applicationContext
            val service = app.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
            manager = service
            val task = android.app.PendingIntent.getBroadcast(app, 2802,
                android.content.Intent(app, TimerWakeReceiver::class.java), android.app.PendingIntent.FLAG_IMMUTABLE)
            fallback = task
            service.setAndAllowWhileIdle(android.app.AlarmManager.ELAPSED_REALTIME_WAKEUP, deadline, task)
        }.onFailure { android.util.Log.w("SoundTimer","Using handler only",it) }
    }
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
        cancelFallback()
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
            cancelFallback()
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
        scheduleFallback(host)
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
