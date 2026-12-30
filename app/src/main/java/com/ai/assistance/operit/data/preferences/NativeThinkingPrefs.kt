package com.ai.assistance.operit.data.preferences

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 思考摘要那一行的来源：默认只显示插件让 AI 自己写的中文 <thinking>，
 * 服务商的原始推理（多半英文）不展示。想看她可以随时打开，真实推理就会重新流进那一行。
 */
object NativeThinkingPrefs {
    private const val PREFS_NAME = "native_thinking_prefs"
    private const val KEY_ENABLED = "show_native_thinking"

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled

    /** Provider 那层每段内容都要判一次，只能读内存，不能读磁盘。 */
    val isOn: Boolean
        get() = _enabled.value

    fun ensureLoaded(context: Context) {
        _enabled.value =
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_ENABLED, false)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
        _enabled.value = enabled
    }
}
