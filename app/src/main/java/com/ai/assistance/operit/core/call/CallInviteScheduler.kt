package com.ai.assistance.operit.core.call

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 他主动打来的开关与节奏。
 *
 * 规则（都在设置里说明）：允许打来 → 你安静 12 分钟以上他才会打；
 * 两次之间至少隔 30 分钟；23:00–08:00 不打；每天最多 3 次。
 */
object CallInviteScheduler {
    private const val PREF = "echo_call_ui"
    private const val KEY_ENABLED = "incoming_enabled"
    private const val KEY_DAILY = "incoming_daily_count"

    private const val IDLE_MINUTES = 12L
    private const val MIN_GAP_MS = 30L * 60 * 1000
    private const val MAX_PER_DAY = 3

    val enabled = MutableStateFlow(false)
    private var loaded = false
    private var lastInviteAt = 0L

    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val sp = context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        enabled.value = sp.getBoolean(KEY_ENABLED, false)
    }

    fun setEnabled(context: Context, value: Boolean) {
        enabled.value = value
        context.applicationContext
            .getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, value)
            .apply()
    }

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis()))

    private fun todayCount(context: Context): Int {
        val sp = context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val raw = sp.getString(KEY_DAILY, "") ?: ""
        val parts = raw.split(":")
        if (parts.size == 2 && parts[0] == todayKey()) {
            return parts[1].toIntOrNull() ?: 0
        }
        return 0
    }

    private fun markInvited(context: Context) {
        lastInviteAt = System.currentTimeMillis()
        val next = todayCount(context) + 1
        context.applicationContext
            .getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DAILY, "${todayKey()}:$next")
            .apply()
    }

    /** 每分钟问一次：该不该打来。 */
    fun tick(
        context: Context,
        peerName: String,
        lastMessageAt: Long,
        alreadyCalling: Boolean,
    ) {
        ensureLoaded(context)
        if (!enabled.value) return
        if (alreadyCalling || IncomingCallManager.incoming.value != null) return
        if (CallUiState.visible.value) return

        val nowMs = System.currentTimeMillis()
        val hour = (SimpleDateFormat("H", Locale.US).format(Date(nowMs))).toIntOrNull() ?: 12
        if (hour >= 23 || hour < 8) return
        if (nowMs - lastInviteAt < MIN_GAP_MS) return
        if (todayCount(context) >= MAX_PER_DAY) return

        val idleLimitMs = IDLE_MINUTES * 60 * 1000
        val base = if (lastMessageAt > 0L) lastMessageAt else 0L
        if (base == 0L) return
        if (nowMs - base < idleLimitMs) return

        markInvited(context)
        IncomingCallManager.ring(context, peerName, "想听你的声音")
    }
}
