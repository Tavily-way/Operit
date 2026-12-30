package com.ai.assistance.operit.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 全 App 统一的材质档位，对应设置里的「关 / 清透玻璃 / 磨砂」。 */
enum class AppGlassStyle {
    OFF,
    GLASS,
    FROSTED;

    companion object {
        fun fromKey(key: String?): AppGlassStyle =
            when (key?.trim()?.lowercase()) {
                "off", "none", "0" -> OFF
                "glass", "clear" -> GLASS
                "frosted", "matte", "blur" -> FROSTED
                else -> GLASS
            }

        fun toKey(style: AppGlassStyle): String =
            when (style) {
                OFF -> "off"
                GLASS -> "glass"
                FROSTED -> "frosted"
            }
    }
}

val LocalAppGlassStyle = compositionLocalOf { AppGlassStyle.FROSTED }

/**
 * 全 App 唯一材质入口：清透玻璃走小半径模糊 + 透镜折射，磨砂走大半径模糊 + 高浓度。
 * 所有页面都只调这里，改参数或加档位只需要动这一个函数。
 */
@Composable
fun Modifier.appGlass(
    shape: CornerBasedShape = RoundedCornerShape(20.dp),
    tint: Color = Color.White,
    elevation: Dp = 10.dp,
    enabled: Boolean = true,
    styleOverride: AppGlassStyle? = null,
): Modifier {
    val style = styleOverride ?: LocalAppGlassStyle.current
    if (!enabled || style == AppGlassStyle.OFF) return this
    return when (style) {
        AppGlassStyle.GLASS ->
            liquidGlass(
                enabled = true,
                shape = shape,
                containerColor = tint,
                shadowElevation = elevation,
                // 与改动前设置页完全一致的那套玻璃，别动
                blurRadius = 8.dp,
                overlayAlphaBoost = 0f,
                enableLens = true,
            )
        AppGlassStyle.FROSTED ->
            liquidGlass(
                enabled = true,
                shape = shape,
                containerColor = tint,
                shadowElevation = elevation,
                blurRadius = 18.dp,
                overlayAlphaBoost = 0.12f,
                enableLens = false,
            )
        AppGlassStyle.OFF -> this
    }
}
