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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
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
private const val SPRITE_SIZE_DP = 62f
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

    // 桌宠动作与说话
    val petSpeech by PetController.speech.collectAsState()
    val petAction by PetController.action.collectAsState()
    var speechVisible by remember { mutableStateOf(false) }
    val summaryTick by PetController.summaryTick.collectAsState()
    var showSummaryDot by remember { mutableStateOf(false) }
    var frameIndex by remember { mutableIntStateOf(0) }
    var facingTilt by remember { mutableFloatStateOf(0f) }
    var petScale by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(petSpeech?.id) {
        val current = petSpeech ?: return@LaunchedEffect
        speechVisible = true
        delay(current.durationMs)
        speechVisible = false
    }

    val frameCounts =
        remember {
            mapOf(
                "idle" to 6,
                "happy" to 4,
                "shy" to 6,
                "think" to 6,
                "nod" to 6,
                "sleep" to 9,
                "alert" to 8,
                "sad" to 4,
                "error" to 4,
                "listen" to 4,
                "search" to 8,
                "type" to 8,
            )
        }
    val spriteName =
        when (val act = petAction.second) {
            "wave" -> "happy"
            "idle" -> "idle"
            in frameCounts -> act
            else -> "idle"
        }
    val frameTotal = frameCounts[spriteName] ?: 1

    LaunchedEffect(spriteName) {
        frameIndex = 0
        while (true) {
            delay(130)
            frameIndex = (frameIndex + 1) % frameTotal
        }
    }

    LaunchedEffect(summaryTick) {
        if (summaryTick <= 0L) return@LaunchedEffect
        showSummaryDot = true
        delay(3_500)
        showSummaryDot = false
    }

    LaunchedEffect(petAction.first) {
        when (petAction.second) {
            "happy" -> {
                repeat(2) {
                    facingTilt = 8f
                    petScale = 1.12f
                    delay(140)
                    facingTilt = -8f
                    petScale = 1f
                    delay(140)
                }
                facingTilt = 0f
            }
            "nod" -> {
                repeat(2) {
                    facingTilt = 6f
                    delay(120)
                    facingTilt = -4f
                    delay(120)
                }
                facingTilt = 0f
            }
            "think" -> {
                facingTilt = -10f
                delay(900)
                facingTilt = 0f
            }
            "shy" -> {
                facingTilt = 12f
                delay(700)
                facingTilt = 0f
            }
            "wave" -> {
                repeat(4) {
                    facingTilt = 10f
                    delay(110)
                    facingTilt = -10f
                    delay(110)
                }
                facingTilt = 0f
            }
            "sleep" -> {
                petScale = 0.92f
                delay(1_200)
                petScale = 1f
            }
            "alert" -> {
                petScale = 1.18f
                delay(220)
                petScale = 1f
            }
            "sad" -> {
                petScale = 0.95f
                delay(900)
                petScale = 1f
            }
            else -> Unit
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
            posY = areaSize.height - petSizePx - 30f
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
        if (showSummaryDot) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.dp, end = 10.dp)
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.75f))
            )
        }
        Column(
            modifier =
                Modifier
                    .offset {
                        IntOffset(safeX.roundToInt(), (safeY + hopY + bob).roundToInt())
                    },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
        if (speechVisible && petSpeech != null) {
            Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                tonalElevation = 2.dp,
                modifier = Modifier.padding(bottom = 4.dp).widthIn(max = 190.dp),
            ) {
                Text(
                    text = petSpeech?.text.orEmpty(),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                )
            }
        }
        Box(
            modifier =
                Modifier
                    .graphicsLayer {
                        rotationZ = facingTilt
                        scaleX = petScale
                        scaleY = petScale
                    }
                    .size(if (petImageUri.isNullOrEmpty()) SPRITE_SIZE_DP.dp else PET_SIZE_DP.dp)
                    .then(
                        if (petImageUri.isNullOrEmpty()) Modifier
                        else
                            Modifier
                                .shadow(6.dp, CircleShape)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f))
                    )
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { dragging = true },
                            onDragEnd = {
                                dragging = false
                                // 松手后吸附到输入框上方那条线上
                                val barY = (areaSize.height - petSizePx - 30f).coerceAtLeast(0f)
                                if (posY > barY - 24f) {
                                    posY = barY
                                }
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
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                AsyncImage(
                    model = "file:///android_asset/pet/${spriteName}_$frameIndex.png",
                    contentDescription = "桌宠",
                    modifier = Modifier.fillMaxSize().padding(1.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }
        }
    }
}
