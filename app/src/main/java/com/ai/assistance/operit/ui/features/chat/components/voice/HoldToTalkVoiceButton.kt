package com.ai.assistance.operit.ui.features.chat.components.voice

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.core.content.ContextCompat
import com.ai.assistance.operit.api.speech.SpeechServiceFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.math.abs

/** 按住多久之后才进入"按住说话"，短于这个时长按普通点击处理 */
private const val HOLD_TRIGGER_MS = 350L

/** 手指往上滑超过这个距离就进入"松开取消"区域 */
private val CANCEL_DRAG_DISTANCE = 90.dp

/** 松手后最多等这么久让最后一段识别结果落地 */
private const val FINALIZE_TIMEOUT_MS = 1200

/**
 * 把任意一个小按钮变成"按住说话"按钮。
 *
 * - 短按（小于 [HOLD_TRIGGER_MS]）：回调 [onTap]，保持原来的点击行为
 * - 长按：开始录音，屏幕中央浮出波形面板；松手后自动转写成文字回调 [onTranscript]
 * - 长按后手指上滑超过 [CANCEL_DRAG_DISTANCE]：进入取消区域，松手不产生文字
 *
 * 语音识别复用应用里已经配置好的 STT 服务（[SpeechServiceFactory]），
 * 没有麦克风权限时会在长按当下申请一次。
 */
@Composable
fun HoldToTalkVoiceButton(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onTap: () -> Unit = {},
    onTranscript: (String) -> Unit,
    onMessage: (String) -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val cancelThresholdPx = with(density) { CANCEL_DRAG_DISTANCE.toPx() }

    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnTranscript by rememberUpdatedState(onTranscript)
    val currentOnMessage by rememberUpdatedState(onMessage)

    val speechService = remember { SpeechServiceFactory.createSpeechService(context) }

    var isHolding by remember { mutableStateOf(false) }
    var isCancelZone by remember { mutableStateOf(false) }
    var isPreparing by remember { mutableStateOf(false) }
    var partialText by remember { mutableStateOf("") }
    var volume by remember { mutableFloatStateOf(0f) }
    // 本次录音收集到的最新识别文本，松手时以它为准
    var collectedText by remember { mutableStateOf("") }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (!granted) {
                currentOnMessage("需要麦克风权限才能语音输入")
            }
        }

    DisposableEffect(Unit) {
        onDispose { runCatching { speechService.shutdown() } }
    }

    Box(
        modifier =
            modifier.pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)

                    // 先观察一小段时间：这段时间内松手就是普通点击
                    val releasedEarly =
                        withTimeoutOrNull(HOLD_TRIGGER_MS) {
                            var released = false
                            while (!released) {
                                val event = awaitPointerEvent(PointerEventPass.Final)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) released = true
                            }
                            true
                        }
                    if (releasedEarly == true) {
                        currentOnTap()
                        return@awaitEachGesture
                    }

                    // ---- 进入按住说话 ----
                    val hasPermission =
                        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                            PackageManager.PERMISSION_GRANTED
                    if (!hasPermission) {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        currentOnMessage("请先允许麦克风权限，再按住说话")
                        return@awaitEachGesture
                    }

                    isHolding = true
                    isCancelZone = false
                    partialText = ""
                    collectedText = ""
                    volume = 0f
                    val startY = down.position.y

                    // 开始录音并持续收集识别结果
                    val listeningJob =
                        scope.launch {
                            if (!speechService.isInitialized.value) {
                                isPreparing = true
                                val ok = runCatching { speechService.initialize() }.getOrDefault(false)
                                isPreparing = false
                                if (!ok) {
                                    currentOnMessage("语音识别还没准备好，请先到设置里配置语音识别服务")
                                    isHolding = false
                                    return@launch
                                }
                            }
                            // 记住开始前的旧文本，避免把上一次的结果当成这次说的
                            val baseline = speechService.recognitionResultFlow.value.text
                            val started =
                                runCatching {
                                        speechService.startRecognition(
                                            languageCode =
                                                Locale.getDefault().toLanguageTag().ifBlank { "zh-CN" },
                                            continuousMode = false,
                                            partialResults = true,
                                        )
                                    }
                                    .getOrDefault(false)
                            if (!started) {
                                currentOnMessage("没法开始录音，请检查语音识别配置")
                                isHolding = false
                                return@launch
                            }
                            launch {
                                speechService.volumeLevelFlow.collect { level ->
                                    volume = level.coerceIn(0f, 1f)
                                }
                            }
                            speechService.recognitionResultFlow.collect { result ->
                                val text = result.text
                                if (text.isNotBlank() && text != baseline) {
                                    collectedText = text
                                    partialText = text
                                }
                            }
                        }

                    // 跟随手指：上滑进入取消区
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                        val dy = change.position.y - startY
                        isCancelZone = dy < -cancelThresholdPx
                    }

                    // ---- 松手 ----
                    val cancelled = isCancelZone
                    isHolding = false
                    isCancelZone = false

                    if (cancelled) {
                        listeningJob.cancel()
                        scope.launch { runCatching { speechService.cancelRecognition() } }
                        currentOnMessage("已取消")
                    } else {
                        scope.launch {
                            runCatching { speechService.stopRecognition() }
                            // 停止后引擎还会吐一条最终结果，等它落地再取文本
                            var waited = 0
                            while (
                                waited < FINALIZE_TIMEOUT_MS &&
                                    !speechService.recognitionResultFlow.value.isFinal
                            ) {
                                delay(100)
                                waited += 100
                            }
                            delay(120)
                            val text = collectedText.trim()
                            listeningJob.cancel()
                            if (text.isNotEmpty()) {
                                currentOnTranscript(text)
                            } else {
                                currentOnMessage("没听清，再说一次？")
                            }
                        }
                    }
                    partialText = ""
                    volume = 0f
                }
            }
    ) {
        content()

        if (isHolding) {
            Popup(
                alignment = Alignment.Center,
                properties = PopupProperties(focusable = false),
            ) {
                VoiceRecordingOverlay(
                    volume = volume,
                    partialText = partialText,
                    isCancelZone = isCancelZone,
                    isPreparing = isPreparing,
                )
            }
        }
    }
}

@Composable
private fun VoiceRecordingOverlay(
    volume: Float,
    partialText: String,
    isCancelZone: Boolean,
    isPreparing: Boolean,
) {
    val background = if (isCancelZone) Color(0xF0E5484D) else Color(0xF0202124)
    Column(
        modifier =
            Modifier.width(220.dp)
                .background(background, RoundedCornerShape(20.dp))
                .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        VoiceWaveform(volume = volume, color = Color.White)
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text =
                when {
                    isPreparing -> "准备中…"
                    isCancelZone -> "松开取消"
                    else -> "松开发送，上滑取消"
                },
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
        if (partialText.isNotBlank() && !isPreparing) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = partialText,
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 3,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun VoiceWaveform(volume: Float, color: Color) {
    val barCount = 9
    Canvas(modifier = Modifier.width(120.dp).height(34.dp)) {
        val totalGaps = barCount * 2 - 1
        val step = size.width / totalGaps
        val centerY = size.height / 2f
        val level = volume.coerceIn(0f, 1f)
        for (i in 0 until barCount) {
            val distance = abs(i - (barCount - 1) / 2f) / ((barCount - 1) / 2f)
            val factor = (1f - distance * 0.7f) * (0.3f + level * 0.7f)
            val barHeight = (size.height * factor).coerceAtLeast(3f)
            val x = step / 2f + i * step * 2f
            drawLine(
                color = color,
                start = Offset(x, centerY - barHeight / 2f),
                end = Offset(x, centerY + barHeight / 2f),
                strokeWidth = step,
                cap = StrokeCap.Round,
            )
        }
    }
}
