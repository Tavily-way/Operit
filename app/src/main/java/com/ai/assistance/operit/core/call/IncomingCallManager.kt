package com.ai.assistance.operit.core.call

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 他主动打来：响铃 + 全屏通知 + 来电界面。
 *
 * 前台时直接弹界面（状态流），后台时靠全屏通知把 App 拉起来。
 * Android 14 起全屏通知需要系统「允许全屏提醒」，国产 ROM 还要给「后台弹出界面」权限。
 */
object IncomingCallManager {
    data class Incoming(val peerName: String, val reason: String)

    private const val CHANNEL_ID = "echo_incoming_call"
    private const val NOTIFY_ID = 4301

    /** 当前有没有人在打来。 */
    val incoming = MutableStateFlow<Incoming?>(null)

    private var ringtone: Ringtone? = null

    fun ring(context: Context, peerName: String, reason: String = "想听你的声音") {
        incoming.value = Incoming(peerName, reason)
        startRingtone(context)
        postNotification(context, peerName)
    }

    /** 接通：进通话页，计语音通话。 */
    fun accept(context: Context) {
        val cur = incoming.value ?: return
        stopEverything(context)
        CallStateManager.begin(CallStateManager.Kind.VOICE, cur.peerName)
        CallUiState.open()
    }

    /** 拒接 / 挂掉来电。 */
    fun decline(context: Context) {
        stopEverything(context)
    }

    private fun stopEverything(context: Context) {
        incoming.value = null
        runCatching { ringtone?.stop() }
        ringtone = null
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(NOTIFY_ID)
        }
    }

    private fun startRingtone(context: Context) {
        runCatching {
            ringtone?.stop()
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE) ?: return
            ringtone =
                RingtoneManager.getRingtone(context.applicationContext, uri)?.apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isLooping = true
                    play()
                }
        }
    }

    private fun postNotification(context: Context, peerName: String) {
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel =
                    NotificationChannel(CHANNEL_ID, "来电", NotificationManager.IMPORTANCE_HIGH)
                        .apply {
                            description = "他打来电话"
                            setSound(null, null)
                            enableVibration(true)
                        }
                nm.createNotificationChannel(channel)
            }

            val launch =
                context.packageManager.getLaunchIntentForPackage(context.packageName)
                    ?: Intent(Intent.ACTION_MAIN).setPackage(context.packageName)
            launch.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            val pi =
                PendingIntent.getActivity(
                    context,
                    0,
                    launch,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

            val notification =
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(context.applicationInfo.icon)
                    .setContentTitle(peerName)
                    .setContentText("打来电话了")
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_CALL)
                    .setFullScreenIntent(pi, true)
                    .setContentIntent(pi)
                    .setOngoing(true)
                    .setAutoCancel(true)
                    .build()
            nm.notify(NOTIFY_ID, notification)
        }
    }
}
