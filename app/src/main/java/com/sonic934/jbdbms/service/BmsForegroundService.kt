package com.sonic934.jbdbms.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.sonic934.jbdbms.MainActivity
import com.sonic934.jbdbms.R
import com.sonic934.jbdbms.data.CellSnapshotStore
import com.sonic934.jbdbms.data.CellTelemetryHub

class BmsForegroundService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val recordTick = object : Runnable {
        override fun run() {
            persistLatestSnapshot()
            handler.postDelayed(this, 30_000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        val text = intent?.getStringExtra(EXTRA_TEXT) ?: LiveNotificationState.text
        val wantsLocation = intent?.getBooleanExtra(EXTRA_LOCATION, LiveNotificationState.location)
            ?: LiveNotificationState.location
        val notification = buildNotification(text)
        if (Build.VERSION.SDK_INT >= 29) {
            var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            if (wantsLocation) {
                type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            }
            startForeground(NOTIF_ID, notification, type)
        } else {
            startForeground(NOTIF_ID, notification)
        }
        handler.removeCallbacks(recordTick)
        handler.post(recordTick)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(recordTick)
        persistLatestSnapshot()
        super.onDestroy()
    }

    private fun persistLatestSnapshot() {
        val live = CellTelemetryHub.latest ?: return
        val age = System.currentTimeMillis() - live.snapshot.timestampMs
        if (age > 20_000L) return
        CellSnapshotStore(this).record(live.mac, live.snapshot)
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java)
            mgr.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Мониторинг BMS", NotificationManager.IMPORTANCE_LOW),
            )
            mgr.createNotificationChannel(
                NotificationChannel(ALERT_CHANNEL, "Оповещения BMS", NotificationManager.IMPORTANCE_HIGH),
            )
        }
    }

    private fun buildNotification(text: String): Notification {
        val launch = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("JBD BMS")
            .setContentText(text)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(launch)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "bms_live"
        const val ALERT_CHANNEL = "bms_alerts"
        const val NOTIF_ID = 42
        const val EXTRA_TEXT = "text"
        const val EXTRA_LOCATION = "location"

        fun start(context: Context, text: String, location: Boolean = false) {
            LiveNotificationState.text = text
            LiveNotificationState.location = location
            val intent = Intent(context, BmsForegroundService::class.java)
                .putExtra(EXTRA_TEXT, text)
                .putExtra(EXTRA_LOCATION, location)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun update(context: Context, text: String) {
            LiveNotificationState.text = text
            val mgr = context.getSystemService(NotificationManager::class.java)
            val launch = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setContentTitle("JBD BMS")
                .setContentText(text)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentIntent(launch)
                .setOngoing(true)
                .build()
            mgr.notify(NOTIF_ID, notification)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BmsForegroundService::class.java))
        }

        fun alert(context: Context, message: String, sound: Boolean, vibrate: Boolean) {
            val mgr = context.getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                mgr.createNotificationChannel(
                    NotificationChannel(ALERT_CHANNEL, "Оповещения BMS", NotificationManager.IMPORTANCE_HIGH),
                )
            }
            val builder = NotificationCompat.Builder(context, ALERT_CHANNEL)
                .setContentTitle("JBD BMS")
                .setContentText(message)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setAutoCancel(true)
            if (!sound) builder.setSilent(true)
            if (vibrate) builder.setVibrate(longArrayOf(0, 250, 120, 250))
            mgr.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), builder.build())
        }
    }
}

object LiveNotificationState {
    @Volatile
    var text: String = "Нет соединения"

    @Volatile
    var location: Boolean = false
}
