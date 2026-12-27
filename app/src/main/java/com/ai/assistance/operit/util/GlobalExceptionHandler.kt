package com.ai.assistance.operit.util

import android.content.Context
import android.content.Intent
import com.ai.assistance.operit.ui.error.CrashReportActivity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

class GlobalExceptionHandler(private val context: Context) : Thread.UncaughtExceptionHandler {

    override fun uncaughtException(thread: Thread, ex: Throwable) {
        CrashRecoveryState.markPendingCrashReportLaunch(context)
        val stackTrace = ThrowableTextFormatter.format(ex)

        // 先把堆栈落盘，崩溃页万一没起来也能从文件里捞出来
        dumpToFile(stackTrace, thread)

        val intent =
                Intent(context, CrashReportActivity::class.java).apply {
                    putExtra(CrashReportActivity.EXTRA_STACK_TRACE, stackTrace)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
        try {
            context.startActivity(intent)
        } catch (t: Throwable) {
            AppLogger.e("GlobalExceptionHandler", "startActivity for crash report failed: ${t.message}")
        }

        // 给崩溃页一点启动时间，否则进程先死、页面根本来不及出现
        try {
            Thread.sleep(600)
        } catch (ignored: InterruptedException) {
        }

        // 终止当前进程
        exitProcess(1)
    }

    private fun dumpToFile(stackTrace: String, thread: Thread) {
        val stamp =
                SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        val body = "time: $stamp\nthread: ${thread.name}\n\n$stackTrace\n"
        val targets = mutableListOf<File>()
        context.getExternalFilesDir(null)?.let { targets.add(File(it, "crash_last.txt")) }
        targets.add(File(context.filesDir, "crash_last.txt"))
        targets.forEach { file ->
            try {
                file.parentFile?.mkdirs()
                file.writeText(body)
            } catch (t: Throwable) {
                AppLogger.e("GlobalExceptionHandler", "write crash file failed: ${file.path} ${t.message}")
            }
        }
    }
}
