package com.ai.assistance.operit.ui.features.chat.components.pet

import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.ai.assistance.operit.ui.theme.LocalThemePreferenceSnapshot
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * 输入框上方来回走动的桌宠：用当前 AI 头像当小人，走到两端会转身。
 * 纯界面元素，不依赖任何系统权限，也不会拦截输入区域的点击。
 */
@Composable
fun ChatDesktopPet(modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val themeSnapshot = LocalThemePreferenceSnapshot.current
    val avatarUri = themeSnapshot.customAiAvatarUri

    val petSize = 34.dp
    var facingRight by remember { mutableStateOf(true) }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth().height(petSize + 10.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        val travelPx = with(density) { (maxWidth - petSize).toPx() }.coerceAtLeast(1f)
        val xFraction = remember { Animatable(0f) }

        LaunchedEffect(travelPx) {
            // 每 48dp 走一秒，整体速度随屏幕宽度自适应
            val durationMs =
                (travelPx / with(density) { 48.dp.toPx() } * 1000f)
                    .toInt()
                    .coerceIn(3000, 9000)
            while (true) {
                facingRight = true
                xFraction.animateTo(1f, tween(durationMs, easing = LinearEasing))
                delay(400)
                facingRight = false
                xFraction.animateTo(0f, tween(durationMs, easing = LinearEasing))
                delay(400)
            }
        }

        val walkBounce = rememberInfiniteTransition(label = "desktopPetWalk")
        val bounceY by
            walkBounce.animateFloat(
                initialValue = 0f,
                targetValue = -3f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse,
                    ),
                label = "desktopPetBounce",
            )
        val squash by
            walkBounce.animateFloat(
                initialValue = 1f,
                targetValue = 0.94f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse,
                    ),
                label = "desktopPetSquash",
            )

        Box(
            modifier =
                Modifier
                    .offset {
                        IntOffset((travelPx * xFraction.value).roundToInt(), bounceY.dp.roundToPx())
                    }
                    .graphicsLayer {
                        scaleX = if (facingRight) 1f else -1f
                        scaleY = squash
                    }
                    .size(petSize)
                    .shadow(elevation = 6.dp, shape = CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (!avatarUri.isNullOrEmpty()) {
                AsyncImage(
                    model = Uri.parse(avatarUri),
                    contentDescription = "桌宠",
                    modifier = Modifier.size(petSize),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Pets,
                    contentDescription = "桌宠",
                    modifier = Modifier.size(petSize * 0.6f),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
