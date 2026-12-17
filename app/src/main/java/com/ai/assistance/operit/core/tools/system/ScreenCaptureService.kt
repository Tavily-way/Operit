package com.ai.assistance.operit.core.tools.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.ai.assistance.operit.R
import com.ai.assistance.operit.core.screenshare.ScreenShareManager
import com.ai.assistance.operit.util.AppLogger

/**
 * A dedicated foreground service to satisfy Android 14+ MediaProjection requirements.
 * This service must be running before MediaProjection is requested and while it is active.
 */
class ScreenCaptureService : Service() {

    companion object {
        private const val TAG = "ScreenCaptureService"
        private const val CHANNEL_ID = "ScreenCaptureChannel"
        private const val NOTIFICATION_ID = 2001
        private const val ACTION_START = "com.ai.assistance.operit.action.SCREEN_CAPTURE_FGS_START"
        private const val ACTION_PAUSE = "com.ai.assistance.operit.action.SCREEN_SHARE_PAUSE"
        private const val ACTION_RESUME = "com.ai.assistance.operit.action.SCREEN_SHARE_RESUME"
        private const val ACTION_STOP = "com.ai.assistance.operit.action.SCREEN_SHARE_STOP"

        @Volatile
        var isMediaProjectionForegroundReady: Boolean = false
            private set
        
        fun start(context: Context) {
            isMediaProjectionForegroundReady = false
            val intent = Intent(context, ScreenCaptureService::class.java).apply {
                action = ACTION_START
            }
            try {
                context.startService(intent)
            } catch (_: IllegalStateException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            isMediaProjectionForegroundReady = false
            val intent = Intent(context, ScreenCaptureService::class.java)
            context.stopService(intent)
        }

        /** 通知栏 / 面板上的暂停、恢复、结束。 */
        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, ScreenCaptureService::class.java).apply { this.action = action }
            runCatching { context.startService(intent) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        AppLogger.d(TAG, "ScreenCaptureService created")
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        AppLogger.d(TAG, "ScreenCaptureService started")
        when (intent?.action) {
            ACTION_START -> {
                startForegroundService()
                refreshNotification()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                ScreenShareManager.pause()
                refreshNotification()
                return START_NOT_STICKY
            }
            ACTION_RESUME -> {
                ScreenShareManager.resume(this)
                refreshNotification()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                ScreenShareManager.stop(this)
                stopSelf()
                return START_NOT_STICKY
            }
        }

        stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        isMediaProjectionForegroundReady = false
        // 服务被系统回收或用户结束：共享状态必须回正，不能留下「以为还在共享」
        if (ScreenShareManager.isSharing.value) {
            ScreenShareManager.onHostDestroyed()
        }
        AppLogger.d(TAG, "ScreenCaptureService destroyed")
    }

    private fun startForegroundService() {
        try {
            val notification = createNotification()
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                }
                startForeground(NOTIFICATION_ID, notification, serviceType)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }

            isMediaProjectionForegroundReady = true
        } catch (e: Exception) {
            AppLogger.e(TAG, "Error starting foreground service", e)
        }
    }

    private fun createNotification(): Notification {
        val paused = ScreenShareManager.isPaused.value
        val assist = ScreenShareManager.mode.value == ScreenShareManager.Mode.ASSIST
        val title = if (paused) "屏幕共享已暂停" else "屏幕共享中"
        val text =
            when {
                paused -> "暂停期间不采集新画面"
                assist -> "辅助操作模式 · Agent 可以在你授权范围内操作"
                else -> "观察模式 · Agent 只看画面，不会操作"
            }
        val builder =
            NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(title)
                .setContentText(text)
                .setSmallIcon(R.drawable.ic_stat_echo)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(true)
                .setShowWhen(false)
                .addAction(
                    0,
                    if (paused) "恢复共享" else "暂停共享",
                    actionIntent(if (paused) ACTION_RESUME else ACTION_PAUSE, 1),
                )
                .addAction(0, "结束共享", actionIntent(ACTION_STOP, 2))
        packageManager.getLaunchIntentForPackage(packageName)?.let { launch ->
            val pending =
                android.app.PendingIntent.getActivity(
                    this,
                    0,
                    launch,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                        android.app.PendingIntent.FLAG_IMMUTABLE,
                )
            builder.setContentIntent(pending)
        }
        return builder.build()
    }

    private fun actionIntent(action: String, code: Int): android.app.PendingIntent {
        val intent = Intent(this, ScreenCaptureService::class.java).apply { this.action = action }
        return android.app.PendingIntent.getService(
            this,
            code,
            intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** 暂停/恢复/模式变化时刷新通知文案，避免用户以为还在采。 */
    private fun refreshNotification() {
        runCatching {
            val manager = getSystemService(NotificationManager::class.java)
            manager.notify(NOTIFICATION_ID, createNotification())
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "Screen Capture Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
        }
    }
}
