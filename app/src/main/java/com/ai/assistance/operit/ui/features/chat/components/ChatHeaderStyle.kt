package com.ai.assistance.operit.ui.features.chat.components

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ai.assistance.operit.ui.theme.liquidGlass

/**
 * 聊天页顶栏的质感与状态符号。
 *
 * 两种材质：
 *  - 玻璃：更透，能看见壁纸，边缘一圈细亮边；
 *  - 磨砂：模糊更厚 + 更实的奶白。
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

private fun Color.luminanceIsDark(): Boolean {
    val r = red * 0.299f + green * 0.587f + blue * 0.114f
    return r < 0.5f
}

/**
 * 玻璃的底色。这里只给色相，浓度由 liquidGlass 自己决定。
 * 以前传的是半透白又在外层 background 了一遍，等于把模糊层整个盖死，看着就是一块奶白塑料。
 */
private fun capsuleBaseColor(style: String, isDark: Boolean): Color {
    return when (style) {
        ChatHeaderStyle.BUBBLE_FROSTED -> if (isDark) Color(0xFFE9ECF2) else Color.White
        else -> Color.White
    }
}

/** 底色只给一点点雾，主要靠面上的光斑和色散撑出玻璃感。 */
private fun capsuleTintBoost(style: String): Float {
    return if (style == ChatHeaderStyle.BUBBLE_FROSTED) 0.46f else 0.12f
}

/**
 * 玻璃的面：左上角柔光，右下角两团极淡的中性反光（不掺青紫，免得看着发绿发紫）。
 * 只靠模糊和描边做出来的是塑料；这层光斑才是玻璃真正被认出来的地方。
 */
private fun Modifier.glassSheen(intensity: Float = 1f): Modifier =
        this.drawWithContent {
                drawContent()
                val corner = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(
                        brush =
                                Brush.radialGradient(
                                        colors =
                                                listOf(
                                                        Color.White.copy(alpha = 0.32f * intensity),
                                                        Color.White.copy(alpha = 0.09f * intensity),
                                                        Color.Transparent
                                                ),
                                        center = Offset(size.width * 0.30f, size.height * 0.02f),
                                        radius = size.height * 1.7f
                                ),
                        cornerRadius = corner,
                        size = size
                )
                drawRoundRect(
                        brush =
                                Brush.radialGradient(
                                        colors =
                                                listOf(
                                                        Color.White.copy(alpha = 0.13f * intensity),
                                                        Color.Transparent
                                                ),
                                        center = Offset(size.width * 0.82f, size.height * 0.88f),
                                        radius = size.height * 0.85f
                                ),
                        cornerRadius = corner,
                        size = size
                )
                drawRoundRect(
                        brush =
                                Brush.radialGradient(
                                        colors =
                                                listOf(
                                                        Color.White.copy(alpha = 0.09f * intensity),
                                                        Color.Transparent
                                                ),
                                        center = Offset(size.width * 0.97f, size.height * 0.30f),
                                        radius = size.height * 0.7f
                                ),
                        cornerRadius = corner,
                        size = size
                )
        }

/**
 * 玻璃边：上沿一条亮白，往下渐隐。
 * 纯色描边四周一样灰，没有折射感，看着像塑料边框。
 */
private fun Modifier.glassEdge(alphaScale: Float = 1f): Modifier =
        this.drawWithContent {
                drawContent()
                val w = 1.1.dp.toPx()
                drawRoundRect(
                        brush =
                                Brush.verticalGradient(
                                        0f to Color.White.copy(alpha = 0.85f * alphaScale),
                                        0.35f to Color.White.copy(alpha = 0.35f * alphaScale),
                                        0.7f to Color.White.copy(alpha = 0.10f * alphaScale),
                                        1f to Color.White.copy(alpha = 0.28f * alphaScale)
                                ),
                        style = Stroke(width = w),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                        size = size
                )
        }

/** 顶栏上的圆形气泡壳（三条杠那颗），玻璃或磨砂。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HeaderBubble(
        style: String,
        size: Dp = 52.dp,
        onClick: (() -> Unit)? = null,
        content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminanceIsDark()
    val baseColor = capsuleBaseColor(style, isDark)
    Box(
            modifier =
                    Modifier.size(size)
                            .shadow(
                                    elevation = 4.dp,
                                    shape = CircleShape,
                                    ambientColor = Color.Black.copy(alpha = 0.10f),
                                    spotColor = Color.Black.copy(alpha = 0.10f)
                            )
                            .clip(CircleShape)
                            .liquidGlass(
                                    enabled = style != ChatHeaderStyle.BUBBLE_NONE,
                                    shape = CircleShape,
                                    containerColor = baseColor,
                                    shadowElevation = 0.dp,
                                    borderWidth = 0.8.dp,
                                    blurRadius = 18.dp,
                                    overlayAlphaBoost = capsuleTintBoost(style),
                                    enableLens = false
                            )
                            .then(
                                    if (style == ChatHeaderStyle.BUBBLE_NONE) Modifier
                                    else Modifier.glassSheen().glassEdge()
                            )
                            .then(
                                    if (onClick != null) {
                                        Modifier.combinedClickable(onClick = onClick)
                                    } else {
                                        Modifier
                                    }
                            ),
            contentAlignment = Alignment.Center,
            content = content
    )
}

/** 顶栏右侧那颗胶囊（三条杠），和左边角色卡同高同材质，只是窄一些。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HeaderPill(
        style: String,
        width: Dp = 58.dp,
        height: Dp = 46.dp,
        onClick: (() -> Unit)? = null,
        content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminanceIsDark()
    val baseColor = capsuleBaseColor(style, isDark)
    val shape = RoundedCornerShape(50)
    Box(
            modifier =
                    Modifier.size(width, height)
                            .shadow(
                                    elevation = 4.dp,
                                    shape = shape,
                                    ambientColor = Color.Black.copy(alpha = 0.10f),
                                    spotColor = Color.Black.copy(alpha = 0.10f)
                            )
                            .clip(shape)
                            .liquidGlass(
                                    enabled = style != ChatHeaderStyle.BUBBLE_NONE,
                                    shape = shape,
                                    containerColor = baseColor,
                                    shadowElevation = 0.dp,
                                    borderWidth = 0.8.dp,
                                    blurRadius = 18.dp,
                                    overlayAlphaBoost = capsuleTintBoost(style),
                                    enableLens = false
                            )
                            .then(
                                    if (style == ChatHeaderStyle.BUBBLE_NONE) Modifier
                                    else Modifier.glassSheen().glassEdge()
                            )
                            .then(
                                    if (onClick != null) {
                                        Modifier.combinedClickable(onClick = onClick)
                                    } else {
                                        Modifier
                                    }
                            ),
            contentAlignment = Alignment.Center,
            content = content
    )
}

/** 顶栏左边那颗胶囊：头像 + 名字/签名两行，玻璃或磨砂。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HeaderCapsule(
        style: String,
        height: Dp = 56.dp,
        maxWidth: Dp = Dp.Unspecified,
        onClick: (() -> Unit)? = null,
        onLongClick: (() -> Unit)? = null,
        content: @Composable RowScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminanceIsDark()
    val baseColor = capsuleBaseColor(style, isDark)
    val shape = RoundedCornerShape(50)
    Row(
            modifier =
                    Modifier
                            .then(
                                    if (maxWidth != Dp.Unspecified) Modifier.widthIn(max = maxWidth)
                                    else Modifier
                            )
                            .height(height)
                            .shadow(
                                    elevation = 4.dp,
                                    shape = shape,
                                    ambientColor = Color.Black.copy(alpha = 0.10f),
                                    spotColor = Color.Black.copy(alpha = 0.10f)
                            )
                            .clip(shape)
                            .liquidGlass(
                                    enabled = style != ChatHeaderStyle.BUBBLE_NONE,
                                    shape = shape,
                                    containerColor = baseColor,
                                    shadowElevation = 0.dp,
                                    borderWidth = 0.8.dp,
                                    blurRadius = 18.dp,
                                    overlayAlphaBoost = capsuleTintBoost(style),
                                    enableLens = false
                            )
                            .then(
                                    if (style == ChatHeaderStyle.BUBBLE_NONE) Modifier
                                    else Modifier.glassSheen().glassEdge()
                            )
                            .then(
                                    if (onClick != null || onLongClick != null) {
                                        Modifier.combinedClickable(
                                                onClick = { onClick?.invoke() },
                                                onLongClick = { onLongClick?.invoke() }
                                        )
                                    } else {
                                        Modifier
                                    }
                            )
                            .padding(start = 7.dp, end = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
    )
}
