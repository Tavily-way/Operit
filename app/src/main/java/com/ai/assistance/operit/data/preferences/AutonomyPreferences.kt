package com.ai.assistance.operit.data.preferences

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 自主模式：让它在没人找它的时候也有机会自己动一下。
 *
 * 存的只是节奏参数，不存行为。真正的决定权在模型那边：每到一个间隔就给它一次机会，
 * 它可以说话、可以拍一下、可以自己玩工具，也可以什么都不说。
 */
class AutonomyPreferences private constructor(context: Context) {
    private val prefs =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _enabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, false))
    val enabled: StateFlow<Boolean> = _enabled

    private val _intervalMinutes = MutableStateFlow(prefs.getInt(KEY_INTERVAL, DEFAULT_INTERVAL))
    val intervalMinutes: StateFlow<Int> = _intervalMinutes

    fun setEnabled(value: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, value).apply()
        _enabled.value = value
    }

    fun setIntervalMinutes(minutes: Int) {
        val v = minutes.coerceIn(5, 240)
        prefs.edit().putInt(KEY_INTERVAL, v).apply()
        _intervalMinutes.value = v
    }

    /** 它自己排的下次间隔（分钟）；0 表示按默认间隔。 */
    fun takeNextDelayMinutes(): Int {
        val v = prefs.getInt(KEY_NEXT_DELAY, 0)
        if (v > 0) prefs.edit().putInt(KEY_NEXT_DELAY, 0).apply()
        return v
    }

    fun setNextDelayMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_NEXT_DELAY, minutes.coerceIn(1, 720)).apply()
    }

    /** 她本人刚说过话：自主回合要等她自己安静下来，别在她等着回话时插一句。 */
    fun markUserSpoke() {
        prefs.edit().putLong(KEY_LAST_USER_AT, System.currentTimeMillis()).apply()
    }

    fun millisSinceUserSpoke(): Long =
        System.currentTimeMillis() - prefs.getLong(KEY_LAST_USER_AT, 0L)

    /** 夜里不打扰：23:00 - 08:00。 */
    fun isQuietNow(hourOfDay: Int): Boolean = hourOfDay >= QUIET_START || hourOfDay < QUIET_END

    fun effectiveIntervalMinutes(): Int {
        val next = takeNextDelayMinutes()
        return if (next > 0) next else _intervalMinutes.value
    }

    companion object {
        private const val PREFS = "autonomy_prefs"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_INTERVAL = "interval_minutes"
        private const val KEY_NEXT_DELAY = "next_delay_minutes"
        private const val KEY_LAST_USER_AT = "last_user_spoke_at"
        private const val DEFAULT_INTERVAL = 20
        private const val QUIET_START = 23
        private const val QUIET_END = 8

        @Volatile private var instance: AutonomyPreferences? = null

        fun getInstance(context: Context): AutonomyPreferences =
            instance ?: synchronized(this) {
                instance ?: AutonomyPreferences(context.applicationContext).also { instance = it }
            }
    }
}
