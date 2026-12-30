package com.ai.assistance.operit.data.preferences

import android.content.Context

/**
 * 记录「她读到哪条 AI 消息了」。
 *
 * 只存一个时间戳：她真正看到过的、最新的一条 AI 消息的时间。渲染时比较
 * 消息时间戳就能得出已读/未读，不用给每条消息加字段，也不动数据库。
 */
object AiReadReceiptPrefs {
    private const val PREFS = "ai_read_receipt"
    private const val KEY_PREFIX = "last_read_"

    fun lastRead(context: Context, chatId: String): Long {
        if (chatId.isBlank()) return 0L
        return prefs(context).getLong(KEY_PREFIX + chatId, 0L)
    }

    fun markRead(context: Context, chatId: String, timestamp: Long) {
        if (chatId.isBlank() || timestamp <= 0L) return
        val current = lastRead(context, chatId)
        if (timestamp <= current) return
        prefs(context).edit().putLong(KEY_PREFIX + chatId, timestamp).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
