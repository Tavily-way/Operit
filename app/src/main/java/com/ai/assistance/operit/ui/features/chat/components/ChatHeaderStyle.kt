package com.ai.assistance.operit.ui.features.chat.components

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.ai.assistance.operit.ui.theme.liquidGlass

/**
 * 聊天页顶栏的质感与状态符号。
 *
 * 气泡底只有两种可选：玻璃（liquidGlass，能透出壁纸）和磨砂（不透明感+细描边）。
 * 状态符号就是头像旁边那串「>⊗<」，点一下能改，存在本地。
 */
object ChatHeaderStyle {
    private const val PREF = "echo_chat_ui"
    private const val KEY_BUBBLE = "header_bubble_style"
    private const val KEY_STATUS = "header_status_text"

    const val BUBBLE_GLASS = "glass"
    const val BUBBLE_FROSTED = "frosted"
    const val BUBBLE_NONE = "none"

    val bubbleStyle = mutableStateOf(BUBBLE_GLASS)
    val statusText = mutableStateOf(">⊗<")

    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        val sp = context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        bubbleStyle.value = sp.getString(KEY_BUBBLE, BUBBLE_GLASS) ?: BUBBLE_GLASS
        statusText.value = sp.getString(KEY_STATUS, ">⊗<") ?: ">⊗<"
        loaded = true
    }

    fun setBubbleStyle(context: Context, value: String) {
        val sp = context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        sp.edit().putString(KEY_BUBBLE, value).apply()
        bubbleStyle.value = value
    }

    fun setStatusText(context: Context, value: String) {
        val sp = context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        sp.edit().putString(KEY_STATUS, value).apply()
        statusText.value = value
    }
}

/** 顶栏上的圆形气泡壳，玻璃或磨砂。 */
@Composable
fun HeaderBubble(
        style: String,
        size: Dp = 40.dp,
        onClick: (() -> Unit)? = null,
        content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminanceIsDark()
    val baseColor =
            if (style == ChatHeaderStyle.BUBBLE_FROSTED) {
                if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.78f)
            } else {
                if (isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.30f)
            }
    Box(
            modifier =
                    Modifier
                            .size(size)
                            .clip(CircleShape)
                            .liquidGlass(
                                    enabled = style == ChatHeaderStyle.BUBBLE_GLASS,
                                    shape = CircleShape,
                                    containerColor = baseColor,
                                    shadowElevation = 2.dp,
                                    borderWidth = 0.8.dp,
                                    blurRadius = 14.dp,
                                    overlayAlphaBoost = 0.03f,
                                    enableLens = false
                            )
                            .then(
                                    if (style == ChatHeaderStyle.BUBBLE_FROSTED) {
                                        Modifier.background(baseColor)
                                    } else {
                                        Modifier
                                    }
                            )
                            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
            contentAlignment = Alignment.Center,
            content = content
    )
}

private fun Color.luminanceIsDark(): Boolean {
    val r = red * 0.299f + green * 0.587f + blue * 0.114f
    return r < 0.5f
}

/** 顶栏左边那颗胶囊：头像 + 名字/状态两行，玻璃或磨砂。 */
@Composable
fun HeaderCapsule(
        style: String,
        onClick: (() -> Unit)? = null,
        content: @Composable RowScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminanceIsDark()
    val baseColor =
            if (style == ChatHeaderStyle.BUBBLE_FROSTED) {
                if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.80f)
            } else {
                if (isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.34f)
            }
    Row(
            modifier =
                    Modifier
                            .clip(RoundedCornerShape(50))
                            .liquidGlass(
                                    enabled = style == ChatHeaderStyle.BUBBLE_GLASS,
                                    shape = RoundedCornerShape(50),
                                    containerColor = baseColor,
                                    shadowElevation = 2.dp,
                                    borderWidth = 0.8.dp,
                                    blurRadius = 16.dp,
                                    overlayAlphaBoost = 0.03f,
                                    enableLens = false
                            )
                            .then(
                                    if (style == ChatHeaderStyle.BUBBLE_FROSTED) {
                                        Modifier.background(baseColor)
                                    } else {
                                        Modifier
                                    }
                            )
                            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                            .padding(start = 4.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
    )
}
