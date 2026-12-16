package com.ai.assistance.operit.core.workflow

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import com.ai.assistance.operit.R
import com.ai.assistance.operit.data.repository.WorkflowRepository
import com.ai.assistance.operit.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 常驻实时执行服务。
 *
 * WorkManager 的周期任务最短只能 15 分钟一次，中继那套「挂 25 秒长轮询」的玩法用不上。
 * 这个前台服务绕开它：一轮跑完立刻再跑下一轮，工作流内部的拉取节点自己会挂长轮询，
 * 于是消息一进来就能立刻走到 AI 回复。
 */
class WorkflowKeepAliveService : Service() {

    companion object {
        private const val TAG = "WorkflowKeepAlive"
        private const val CHANNEL_ID = "workflow_keep_alive"
        private const val NOTIFICATION_ID = 7301

        const val ACTION_START = "com.ai.assistance.operit.KEEP_ALIVE_START"
        const val ACTION_STOP = "com.ai.assistance.operit.KEEP_ALIVE_STOP"
        const val EXTRA_WORKFLOW_ID = "workflow_id"

        private const val PREFS = "workflow_keep_alive"
        private const val KEY_ID = "workflow_id"

        @Volatile
        var runningWorkflowId: String = ""
            private set

        fun targetWorkflowId(context: Context): String =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_ID, "")
                .orEmpty()

        fun setTargetWorkflowId(context: Context, id: String) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ID, id)
                .apply()
        }

        fun start(context: Context, workflowId: String) {
            setTargetWorkflowId(context, workflowId)
            val intent =
                Intent(context, WorkflowKeepAliveService::class.java).apply {
                    action = ACTION_START
                    putExtra(EXTRA_WORKFLOW_ID, workflowId)
                }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent =
                Intent(context, WorkflowKeepAliveService::class.java).apply {
                    action = ACTION_STOP
                }
            runCatching { context.startService(intent) }
            setTargetWorkflowId(context, "")
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loopJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopLoop()
            stopSelf()
            return START_NOT_STICKY
        }

        val workflowId =
            intent?.getStringExtra(EXTRA_WORKFLOW_ID)?.takeIf { it.isNotBlank() }
                ?: targetWorkflowId(this)

        if (workflowId.isBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }

        setTargetWorkflowId(this, workflowId)
        startForegroundSafely(workflowId)
        startLoop(workflowId)
        return START_STICKY
    }

    override fun onDestroy() {
        stopLoop()
        scope.cancel()
        super.onDestroy()
    }

    private fun startLoop(workflowId: String) {
        if (loopJob?.isActive == true && runningWorkflowId == workflowId) return
        stopLoop()
        runningWorkflowId = workflowId
        loopJob =
            scope.launch {
                val repository = WorkflowRepository(applicationContext)
                while (isActive) {
                    // 服务被关掉（用户关开关）就自然退出
                    if (targetWorkflowId(this@WorkflowKeepAliveService) != workflowId) break
                    val ok =
                        runCatching { repository.triggerWorkflow(workflowId) }
                            .fold(
                                onSuccess = { inner ->
                                    AppLogger.d(TAG, "keep-alive round done: ${inner.getOrNull()}")
                                    inner.isSuccess
                                },
                                onFailure = { e ->
                                    AppLogger.d(TAG, "keep-alive round failed: ${e.message}")
                                    false
                                },
                            )
                    // 上一轮是长轮询，正常会挂很久；秒回时留点喘气，失败就慢一点，别打满 CPU
                    delay(if (ok) 800L else 3000L)
                }
                runningWorkflowId = ""
            }
    }

    private fun stopLoop() {
        loopJob?.cancel()
        loopJob = null
        runningWorkflowId = ""
    }

    private fun startForegroundSafely(workflowId: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel =
                NotificationChannel(
                        CHANNEL_ID,
                        "实时消息",
                        NotificationManager.IMPORTANCE_LOW,
                    )
                    .apply { setShowBadge(false) }
            manager.createNotificationChannel(channel)
        }
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val contentIntent =
            launchIntent?.let {
                PendingIntent.getActivity(
                    this,
                    0,
                    it,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }
        val notification =
            Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("正在等消息")
                .setContentText("实时通道挂着，收到消息马上回你")
                .setSmallIcon(R.drawable.ic_stat_echo)
                .setOngoing(true)
                .setShowWhen(false)
                .apply { contentIntent?.let { setContentIntent(it) } }
                .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        AppLogger.d(TAG, "foreground started for workflow $workflowId")
    }
}
