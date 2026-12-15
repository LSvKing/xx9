package com.xx9.app.cast

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.xx9.app.MainActivity
import com.xx9.app.R
import com.xx9.app.Xx9App
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 投屏会话前台服务：息屏后不被 cached-app freezer 冻结、不被 Doze 断网，
 * 保证 TV 能一直从本机 CastProxy 拉流。
 */
class CastKeepAliveService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "投屏保活", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "投屏期间保持局域网代理可用"
                    setShowBadge(false)
                },
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            (application as? Xx9App)?.let { app ->
                CoroutineScope(Dispatchers.Main.immediate).launch { app.castManager.stop() }
            }
            return START_NOT_STICKY
        }
        val device = intent?.getStringExtra(EXTRA_DEVICE).orEmpty()
        val notif = buildNotification(device)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notif)
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(device: String): android.app.Notification {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, CastKeepAliveService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_cast_notify)
            .setContentTitle(if (device.isNotEmpty()) "正在投屏至 $device" else "正在投屏")
            .setContentText("息屏继续播放；点此回到 App")
            .setOngoing(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open)
            .addAction(0, "停止投屏", stop)
            .build()
    }

    companion object {
        const val ACTION_STOP = "com.xx9.app.cast.STOP"
        const val EXTRA_DEVICE = "device"
        private const val CHANNEL_ID = "xx9_cast_keepalive"
        private const val NOTIF_ID = 9001
    }
}
