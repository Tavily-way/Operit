package com.ai.assistance.operit.ui.features.call

import android.content.Context
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 通话浮卡的样子：底色可选，字色跟着底色自动切深/浅。设置页里选，选完立即生效。
 */
object CallBarStyle {
    private const val PREF = "echo_call_ui"
    private const val KEY_COLOR = "call_bar_color"

    /** 预设配色：ARGB 到名字。 */
    val presets: List<Pair<Int, String>> =
        listOf(
            0xFF1B1B1F.toInt() to "墨黑",
            0xFF232326.toInt() to "石墨",
            0xFF26323F.toInt() to "雾蓝",
            0xFF3A2226.toInt() to "酒红",
            0xFF2A3229.toInt() to "墨绿",
            0xFFF3F3F5.toInt() to "奶白",
            0xFFE8DCC8.toInt() to "米金",
        )

    private val DEFAULT = 0xFF232326.toInt()

    val barColor = MutableStateFlow(DEFAULT)
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val sp = context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        barColor.value = sp.getInt(KEY_COLOR, DEFAULT)
    }

    fun setBarColor(context: Context, argb: Int) {
        barColor.value = argb
        context.applicationContext
            .getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_COLOR, argb)
            .apply()
    }

    /** 底色上该用什么字色：亮底给深字，暗底给浅字。 */
    fun contentColor(argb: Int): Color {
        val c = Color(argb)
        val lum = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
        return if (lum > 0.62f) Color(0xFF17171A) else Color(0xFFEDEEF1)
    }

    fun dimColor(argb: Int): Color = contentColor(argb).copy(alpha = 0.55f)
}
