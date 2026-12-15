package com.ai.assistance.operit.ui.features.chat.components.pet

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.math.sin

private const val PET_SIZE_DP = 46
private const val PET_WALK_STEP_PX = 1.3f
private const val PREF_NAME = "echo_desktop_pet"
private const val KEY_IMAGE = "pet_image_uri"
private const val KEY_X = "pet_x"

/**
 * 桌面宠物：可在聊天区域自由拖动，平时自己左右来回走。
 * - 单击：跳一下，并把「被摸了摸」这件事交给聊天页处理（让角色感知到）
 * - 长按：选一张图当它的形象（会持久化）
 */
@Composable
fun ChatDesktopPet(
    modifier: Modifier = Modifier,
    onPetTapped: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val prefs = remember { context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE) }
    val petSizePx = with(density) { PET_SIZE_DP.dp.toPx() }

    var petImageUri by remember { mutableStateOf(prefs.getString(KEY_IMAGE, null)) }
    var areaSize by remember { mutableStateOf(IntSize.Zero) }
    var posX by remember { mutableFloatStateOf(Float.NaN) }
    var posY by remember { mutableFloatStateOf(Float.NaN) }
    var dragging by remember { mutableStateOf(false) }
    var dir by remember { mutableIntStateOf(-1) }
    var pauseUntilMs by remember { mutableLongStateOf(0L) }
    var walkPhase by remember { mutableFloatStateOf(0f) }
    var hopTarget by remember { mutableFloatStateOf(0f) }
    val hopY by animateFloatAsState(
        targetValue = hopTarget,
        animationSpec = spring(dampingRatio = 0.32f),
        label = "petHop",
    )
    LaunchedEffect(hopTarget) {
        if (hopTarget != 0f) {
            delay(200)
            hopTarget = 0f
        }
    }

    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            uri ?: return@rememberLauncherForActivityResult
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            petImageUri = uri.toString()
            prefs.edit().putString(KEY_IMAGE, uri.toString()).apply()
        }

    // 自动走动
    LaunchedEffect(areaSize) {
        if (areaSize.width <= 0) return@LaunchedEffect
        if (posX.isNaN()) {
            posX =
                prefs.getFloat(KEY_X, -1f)
                    .takeIf { it >= 0f }
                    ?: (areaSize.width - petSizePx - 16f)
            posY = areaSize.height - petSizePx - 6f
        }
        var tick = 0
        while (true) {
            delay(32)
            tick++
            if (dragging) continue
            if (System.currentTimeMillis() < pauseUntilMs) continue
            // 走三秒歇一秒，看起来有节奏
            if (tick % 125 > 96) continue
            val maxX = (areaSize.width - petSizePx).coerceAtLeast(0f)
            var next = posX + dir * PET_WALK_STEP_PX
            if (next <= 0f) {
                next = 0f
                dir = 1
            }
            if (next >= maxX) {
                next = maxX
                dir = -1
            }
            posX = next
            walkPhase += 0.32f
        }
    }

    val safeX = if (posX.isNaN()) 0f else posX
    val safeY = if (posY.isNaN()) 0f else posY
    val bob = sin(walkPhase) * 1.6f

    Box(modifier = modifier.fillMaxSize().onSizeChanged { areaSize = it }) {
        Box(
            modifier =
                Modifier
                    .offset {
                        IntOffset(safeX.roundToInt(), (safeY + hopY + bob).roundToInt())
                    }
                    .size(PET_SIZE_DP.dp)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f))
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { dragging = true },
                            onDragEnd = {
                                dragging = false
                                prefs.edit().putFloat(KEY_X, posX).apply()
                            },
                            onDragCancel = { dragging = false },
                        ) { change, dragAmount ->
                            change.consume()
                            val maxX = (areaSize.width - petSizePx).coerceAtLeast(0f)
                            val maxY = (areaSize.height - petSizePx).coerceAtLeast(0f)
                            posX = (posX + dragAmount.x).coerceIn(0f, maxX)
                            posY = (posY + dragAmount.y).coerceIn(0f, maxY)
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                hopTarget = -9f
                                pauseUntilMs = System.currentTimeMillis() + 1_500L
                                onPetTapped?.invoke()
                            },
                            onLongPress = { picker.launch("image/*") },
                        )
                    },
            contentAlignment = Alignment.Center,
        ) {
            val imageUri = petImageUri
            if (!imageUri.isNullOrEmpty()) {
                AsyncImage(
                    model = imageUri,
                    contentDescription = "桌宠",
                    modifier = Modifier.size(PET_SIZE_DP.dp),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Pets,
                    contentDescription = "桌宠",
                    modifier = Modifier.size(26.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
