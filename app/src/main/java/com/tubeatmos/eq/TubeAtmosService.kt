package com.tubeatmos.eq

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

/**
 * Foreground mediaPlayback service that keeps TubeAtmos EQ active
 * while YouTube, Spotify, or VLC plays in the background.
 */
class TubeAtmosService : Service() {

    companion object {
        const val CHANNEL_ID = "tubeatmos_eq_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_APPLY = "com.tubeatmos.eq.ACTION_APPLY"
        const val ACTION_STOP = "com.tubeatmos.eq.ACTION_STOP"
    }

    private val engine = TubeAtmosEngine()

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        engine.init()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            val (_, currentPreset) = PresetRepository.loadActiveState(this)
            engine.apply(false, currentPreset)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val (enabled, preset) = PresetRepository.loadActiveState(this)
        engine.apply(enabled, preset)

        val notification = buildNotification(if (enabled) "Active: ${preset.name}" else "Bypassed")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        return START_STICKY
    }

    override fun onDestroy() {
        engine.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val mgr = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "TubeAtmos EQ Engine",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps the 10-band equalizer and spatial audio active in the background."
        }
        mgr.createNotificationChannel(channel)
    }

    private fun buildNotification(subtitle: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, TubeAtmosService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_eq_launcher)
            .setContentTitle("TubeAtmos EQ")
            .setContentText(subtitle)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "Turn Off", stopIntent)
            .build()
    }
}
