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
    private const val KEY_STYLE = "call_bar_style"

    /** 材质：玻璃（透壁纸）/ 磨砂 / 纯色。 */
    const val STYLE_GLASS = "glass"
    const val STYLE_FROSTED = "frosted"
    const val STYLE_SOLID = "solid"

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
    val barStyle = MutableStateFlow(STYLE_SOLID)
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val sp = context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        barColor.value = sp.getInt(KEY_COLOR, DEFAULT)
        barStyle.value = sp.getString(KEY_STYLE, STYLE_SOLID) ?: STYLE_SOLID
    }

    fun setBarColor(context: Context, argb: Int) {
        barColor.value = argb
        context.applicationContext
            .getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_COLOR, argb)
            .apply()
    }

    fun setBarStyle(context: Context, value: String) {
        barStyle.value = value
        context.applicationContext
            .getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STYLE, value)
            .apply()
    }

    /** 底色的不透明度：玻璃最透，磨砂半实，纯色最实。 */
    fun fillAlpha(style: String): Float =
        when (style) {
            STYLE_GLASS -> 0.55f
            STYLE_FROSTED -> 0.78f
            else -> 0.96f
        }

    /** 底色上该用什么字色：亮底给深字，暗底给浅字。 */
    fun contentColor(argb: Int): Color {
        val c = Color(argb)
        val lum = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
        return if (lum > 0.62f) Color(0xFF17171A) else Color(0xFFEDEEF1)
    }

    fun dimColor(argb: Int): Color = contentColor(argb).copy(alpha = 0.55f)
}
