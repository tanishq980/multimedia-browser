package com.multimediabrowser

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.media.session.MediaSession
import android.os.Build
import android.os.IBinder

// Current-track mode. Activity owns the player and ends playback on close.
// All owner changes and service callbacks run on the main thread.
@Suppress("DEPRECATION")
class LocalPlaybackService : Service() {
    companion object {
        private const val CHANNEL = "sound_local_playback"
        private const val ID = 2801
        private var owner: MediaSession? = null
        fun begin(host: Activity, session: MediaSession) {
            check(owner == null || owner === session)
            owner = session
            // Called while the activity is resumed, never from onStop/onPause.
            check(host.startService(Intent(host, LocalPlaybackService::class.java)) != null)
        }
        fun end(host: Activity, session: MediaSession) {
            if (owner !== session) return
            owner = null
            host.stopService(Intent(host, LocalPlaybackService::class.java))
        }
    }
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val session = owner
        if (session == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (intent?.action == "sound.local.PAUSE") {
            session.controller.transportControls.pause()
            return START_NOT_STICKY
        }
        try {
            val builder = if (Build.VERSION.SDK_INT >= 26) {
                val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                manager.createNotificationChannel(NotificationChannel(CHANNEL, "Local music", NotificationManager.IMPORTANCE_LOW))
                Notification.Builder(this, CHANNEL)
            } else Notification.Builder(this)
            val pause = PendingIntent.getService(this, ID,
                Intent(this, LocalPlaybackService::class.java).setAction("sound.local.PAUSE"),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val notification = builder.setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("Sound").setContentText("Local music")
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
                .addAction(android.R.drawable.ic_media_pause, "Pause", pause)
                .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0))
                .build()
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else startForeground(ID, notification)
        } catch (e: RuntimeException) {
            android.util.Log.w("SoundLocal", "Foreground playback unavailable", e)
            session.controller.transportControls.pause()
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }
    override fun onTaskRemoved(rootIntent: Intent?) {
        owner?.controller?.transportControls?.pause()
        stopSelf()
    }
}
