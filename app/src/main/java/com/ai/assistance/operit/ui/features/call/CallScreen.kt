package com.ai.assistance.operit.ui.features.call

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import kotlin.math.roundToInt
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.compose.ui.layout.ContentScale
import android.net.Uri
import coil.compose.rememberAsyncImagePainter
import com.ai.assistance.operit.data.model.ActivePrompt
import com.ai.assistance.operit.data.preferences.ActivePromptManager
import com.ai.assistance.operit.data.preferences.CharacterCardManager
import com.ai.assistance.operit.data.preferences.UserPreferencesManager
import kotlinx.coroutines.flow.flowOf
import com.ai.assistance.operit.core.call.CallStateManager
import com.ai.assistance.operit.core.call.CallUiState
import com.ai.assistance.operit.ui.theme.liquidGlass
import com.ai.assistance.operit.data.model.ChatMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope

private val CallBg = Color(0xFF1C1C1E)
private val CallText = Color(0xFFEDEEF1)
private val CallDim = Color(0xFF8A8D95)
private val CallBubbleIn = Color(0xFF2D2D2F)
private val CallBubbleOut = Color(0xFFF5F5F7)
private val CallDanger = Color(0xFFE5484D)

/**
 * 通话页：整屏覆盖（连顶栏和输入栏一起盖住），顶部计时与名字，中间左右字幕，底部六键。
 * 这一版是文字通话——打字发出去，回复以字幕气泡回来，走的是同一条聊天链路。
 */
@Composable
fun CallScreen(
    peerName: String,
    messages: List<ChatMessage>,
    onSendText: (String) -> Unit,
    onMinimize: () -> Unit = {},
    onEnded: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val callState by CallStateManager.state.collectAsState()
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var input by remember { mutableStateOf("") }
    var keyboardOpen by remember { mutableStateOf(false) }
    var subtitlesOn by remember { mutableStateOf(true) }
    var speakerOn by remember { mutableStateOf(true) }
    var muted by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var lastSent by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    // 通话页是深色的，状态栏图标得反过来
    val view = LocalView.current
    DisposableEffect(Unit) {
        val window = context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val light = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = false
        onDispose {
            if (controller != null && light != null) controller.isAppearanceLightStatusBars = light
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L)
        }
    }

    // 打字和回复都进来，滚到最后
    LaunchedEffect(messages.size, messages.lastOrNull()?.content?.length) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    val currentDuration =
        if (callState.startedAt > 0L) {
            val total = ((now - callState.startedAt) / 1000L).coerceAtLeast(0L)
            "%02d:%02d".format(total / 60, total % 60)
        } else "00:00"
    val duration = currentDuration

    // 他说话就出声：只播新来的 AI 消息，免提/静音关掉就不播
    val speaker by rememberUpdatedState(speakerOn && !muted)
    val voiceRef =
        remember {
            mutableStateOf<com.ai.assistance.operit.api.voice.VoiceService?>(null)
        }
    var spokenUntil by remember { mutableStateOf(messages.maxOfOrNull { it.timestamp } ?: 0L) }
    // 语音服务没配好时说一声，别让人以为坏了
    var ttsIssue by remember { mutableStateOf<String?>(null) }

    // 播报队列：一条一条排着播，互相不打断
    val speakQueue = remember { Channel<String>(Channel.UNLIMITED) }

    LaunchedEffect(Unit) {
        speakQueue.consumeEach { line ->
            if (!speaker) return@consumeEach
            try {
                val vs =
                    voiceRef.value
                        ?: com.ai.assistance.operit.api.voice.VoiceServiceFactory
                            .getInstance(context)
                            .also { voiceRef.value = it }
                if (!vs.isInitialized) {
                    val ok = vs.initialize()
                    if (!ok) {
                        ttsIssue = "语音服务没接上"
                        return@consumeEach
                    }
                }
                var failed = false
                line.split(Regex("(?<=[。！？!?；;\n])"))
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .forEach { sentence ->
                        if (!vs.speak(sentence, interrupt = false)) failed = true
                    }
                ttsIssue = if (failed) "语音服务没接上" else null
            } catch (_: Throwable) {
                ttsIssue = "语音服务没接上"
            }
        }
    }

    // 他只说新来的话：每来一条新回复就排进队列
    LaunchedEffect(messages.lastOrNull()?.timestamp) {
        val fresh = messages.filter { it.sender == "ai" && it.timestamp > spokenUntil }
        if (fresh.isEmpty()) return@LaunchedEffect
        spokenUntil = maxOf(spokenUntil, fresh.maxOf { it.timestamp })
        fresh.mapNotNull { it.toCallLine() }.forEach { speakQueue.trySend(it.text) }
    }

    // 关掉出声就立刻停
    LaunchedEffect(speaker) {
        if (!speaker) {
            runCatching { voiceRef.value?.stop() }
        }
    }

    // 等他回话的那几秒，先应一声，别让通话死着
    val latestMessages by rememberUpdatedState(messages)
    var lastFillerAt by remember { mutableStateOf(0L) }
    LaunchedEffect(messages.lastOrNull()?.timestamp) {
        val last = messages.lastOrNull() ?: return@LaunchedEffect
        if (last.sender != "user" || !speaker) return@LaunchedEffect
        delay(3000L)
        if (!speaker) return@LaunchedEffect
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastFillerAt < 12000L) return@LaunchedEffect
        val still = latestMessages.lastOrNull()
        if (still == null || still.sender != "user" || still.timestamp != last.timestamp) {
            return@LaunchedEffect
        }
        lastFillerAt = nowMs
        val filler = listOf("嗯……", "哦。", "我在听。", "嗯哼。").random()
        speakQueue.trySend(filler)
    }

    // 挂断时把声音也掐掉
    DisposableEffect(Unit) {
        onDispose {
            val vs = voiceRef.value
            if (vs != null) {
                CoroutineScope(Dispatchers.Main).launch { runCatching { vs.stop() } }
            }
        }
    }

    val lines = remember(messages) { messages.mapNotNull { it.toCallLine() }.takeLast(80) }

    Box(modifier = Modifier.fillMaxSize().background(CallBg)) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            // 左上收成浮卡，右上通话信息
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(38.dp).clip(CircleShape).clickable { onMinimize() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "收起成浮卡",
                        tint = CallText.copy(alpha = 0.55f),
                        modifier = Modifier.size(22.dp),
                    )
                }
                Box(
                    modifier = Modifier.size(38.dp).clip(CircleShape).clickable { showInfo = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "通话信息",
                        tint = CallText.copy(alpha = 0.5f),
                        modifier = Modifier.size(17.dp),
                    )
                }
            }

            // 计时 / 名字 / 状态
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 34.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(text = duration, color = CallText.copy(alpha = 0.55f), fontSize = 28.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = peerName, color = CallText, fontSize = 40.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(modifier = Modifier.height(7.dp))
                Text(
                    text =
                        when {
                            ttsIssue != null -> "通话中 · $ttsIssue，只有字幕"
                            muted -> "通话中 · 已静音"
                            speakerOn -> "通话中 · 外放"
                            else -> "通话中 · 声音关着"
                        },
                    color = CallDim.copy(alpha = 0.9f),
                    fontSize = 13.sp,
                )
            }

            // 字幕
            if (subtitlesOn && lines.isEmpty()) {
                // 刚接通还没说话，别给一片黑
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier =
                                Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(CallText.copy(alpha = 0.28f)),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("还没说话", color = CallDim.copy(alpha = 0.7f), fontSize = 13.sp)
                    }
                }
            } else if (subtitlesOn) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    items(lines) { line ->
                        val mine = line.mine
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
                        ) {
                            Text(
                                text = line.text,
                                color = if (mine) Color(0xFF111216) else CallText,
                                fontSize = 15.sp,
                                lineHeight = 23.sp,
                                modifier =
                                    Modifier
                                        .widthIn(max = 300.dp)
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = 22.dp,
                                                topEnd = 22.dp,
                                                bottomStart = if (mine) 22.dp else 8.dp,
                                                bottomEnd = if (mine) 8.dp else 22.dp,
                                            )
                                        )
                                        .background(if (mine) CallBubbleOut else CallBubbleIn)
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }
                    item { Spacer(modifier = Modifier.height(4.dp)) }
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            // 打字框
            if (keyboardOpen) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color.White.copy(alpha = 0.07f))
                                .border(0.6.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        if (input.isEmpty()) {
                            Text("打字说话…", color = CallDim.copy(alpha = 0.75f), fontSize = 14.sp)
                        }
                        BasicTextField(
                            value = input,
                            onValueChange = { input = it },
                            textStyle = TextStyle(color = CallText, fontSize = 14.sp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions =
                                KeyboardActions(
                                    onSend = {
                                        val text = input.trim()
                                        if (text.isNotEmpty()) {
                                            lastSent = text
                                            input = ""
                                            onSendText(text)
                                        }
                                    }
                                ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier =
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (input.isBlank()) Color.White.copy(alpha = 0.10f) else CallBubbleOut)
                                .clickable {
                                    val text = input.trim()
                                    if (text.isNotEmpty()) {
                                        lastSent = text
                                        input = ""
                                        onSendText(text)
                                    }
                                },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Send,
                            contentDescription = "发送",
                            tint = if (input.isBlank()) CallDim else Color(0xFF111216),
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }

            // 六键：两排三列
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    CallKey(
                        icon = if (speakerOn) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        label = "外放",
                        active = speakerOn,
                        onClick = {
                            speakerOn = !speakerOn
                            if (speakerOn) muted = false
                        },
                    )
                    CallKey(
                        icon = Icons.Default.ClosedCaption,
                        label = "字幕",
                        active = subtitlesOn,
                        onClick = { subtitlesOn = !subtitlesOn },
                    )
                    CallKey(
                        icon = if (muted) Icons.Default.MicOff else Icons.Default.Mic,
                        label = "静音",
                        active = muted,
                        onClick = {
                            muted = !muted
                            if (muted) speakerOn = false
                        },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    CallKey(
                        icon = Icons.Default.Replay,
                        label = "重答",
                        onClick = {
                            if (lastSent.isNotBlank()) onSendText(lastSent)
                        },
                    )
                    CallKey(
                        icon = Icons.Default.CallEnd,
                        label = "结束",
                        danger = true,
                        onClick = {
                            CallStateManager.end()
                            CallUiState.close()
                            onEnded(currentDuration)
                        },
                    )
                    CallKey(
                        icon = Icons.Default.Keyboard,
                        label = "键盘",
                        active = keyboardOpen,
                        onClick = { keyboardOpen = !keyboardOpen },
                    )
                }
            }
        }
    }

    if (showInfo) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text("通话信息") },
            text = {
                Text(
                    "对方：$peerName\n时长：$duration\n模式：文字通话（语音还没接）\n字幕：${if (subtitlesOn) "开" else "关"}"
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showInfo = false }) { Text("知道了") }
            },
        )
    }
}

@Composable
private fun CallKey(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val bg =
        when {
            danger -> CallDanger
            active -> CallBubbleOut
            else -> Color.White.copy(alpha = 0.07f)
        }
    val fg = if (active) Color(0xFF111216) else if (danger) Color.White else CallText.copy(alpha = 0.9f)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(64.dp).clip(CircleShape).background(bg).clickable { onClick() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = fg, modifier = Modifier.size(24.dp))
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(text = label, color = CallText.copy(alpha = 0.72f), fontSize = 11.sp)
    }
}

private data class CallLine(val text: String, val mine: Boolean, val key: Long)

/** 把聊天消息整理成一行通话字幕；工具结果、空内容直接不要。 */
private fun ChatMessage.toCallLine(): CallLine? {
    val mine = sender == "user"
    if (looksLikeInjectedContext(content)) return null
    val text = cleanForCall(content)
    if (text.isBlank()) return null
    if (!mine && looksLikeToolNoise(text)) return null
    return CallLine(text = if (text.length > 600) text.take(600) + "…" else text, mine = mine, key = timestamp)
}

private fun looksLikeToolNoise(text: String): Boolean {
    val t = text.trim()
    if (t.startsWith("{") && (t.contains("\"success\"") || t.contains("\"data\"") || t.contains("\"message\"")))
        return true
    if (t.contains("<tool") || t.contains("tool_call")) return true
    return false
}

/** 通话里只留"他说的话"和"我说的话"，工具调用、步骤、标签一律不要。 */
private fun cleanForCall(raw: String): String {
    var s = raw
    listOf(
            "(?is)<think[\\s\\S]*?</think>",
            "(?is)```think[\\s\\S]*?```",
            "(?is)<tool[\\s\\S]*?</tool>",
            "(?is)<tool_result[\\s\\S]*?</tool_result>",
            "(?is)<link[\\s\\S]*?</link>",
            "(?is)<!--[\\s\\S]*?-->",
        )
        .forEach { s = s.replace(Regex(it), "") }
    s = s.replace(Regex("(?is)<attachment[^>]*>"), "")
    s = s.replace(Regex("(?is)!!\\([^)]*\\)\\([^)]*\\)"), "")
    s = s.replace(Regex("(?is)!!\\[[^\\]]{0,16}\\]"), "")
    s = s.replace(Regex("(?is)!!\\([^)]{0,16}\\)"), "")
    s = s.replace(Regex("(?is)\\(file://[^)]*\\)"), "")
    s = s.replace(Regex("(?is)<link[^>]*>"), "")
    s = s.replace(Regex("(?is)<tool[^>]*>"), "")
    s = s.replace("&quot;", "\"").replace("&amp;", "&").replace("&#39;", "'")
    s = s.replace("&lt;", "<").replace("&gt;", ">")
    s = s.replace(Regex("(?is)<[^>]{1,120}>"), "")
    s =
        s.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filterNot { it.isCallMeta() }
            .joinToString("\n")
    return s.trim()
}

/** 系统塞进去的提示词与实时信息（天气/位置/时间），不是两个人说的话，通话里不出现。 */
private fun looksLikeInjectedContext(raw: String): Boolean {
    val t = raw
    listOf("【当前天气】", "【当前时间】", "【当前日期】", "【当前位置】", "【当前地点】", "【系统提示】", "【注入】")
        .forEach { if (t.contains(it)) return true }
    val kv =
        Regex("""(?m)^\s*(地点|经纬度|坐标|天气|温度|体感|湿度|风速|来源|星期|日期|时区)\s*[:：]""")
            .findAll(t)
            .count()
    if (kv >= 2) return true
    return false
}

/** 明显是过程信息而不是一句人话的行，通话里不显示。 */
private fun String.isCallMeta(): Boolean {
    val t = trim()
    if (t.isEmpty()) return true
    if (t.contains("✦")) return true
    if (t.startsWith("✓") || t.startsWith("[") && t.endsWith("]")) return true
    if (t.contains("思考摘要") || t.contains("思考过程")) return true
    if (Regex("""^[\w.\-]+:[\w.\-]+$""").matches(t)) return true // ai_life:ai_life_set_next_wake
    if ((t.startsWith("{") || t.startsWith("[")) && t.contains("\"")) return true // JSON 参数/结果
    if (t.contains("\"success\":")) return true
    if (Regex("""通话中\s*·""").containsMatchIn(t)) return true
    if (Regex("""^第\s*\d+\s*步""").matches(t)) return true
    if (Regex("""^(地点|经纬度|坐标|天气|温度|体感|湿度|风速|来源|星期|日期|时区)\s*[:：]""").containsMatchIn(t)) return true
    if (t.startsWith("【") && t.endsWith("】") && t.length <= 12) return true
    return false
}

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/** 聊天页左上角的通话入口小胶囊。 */
@Composable
fun CallEntryPill(modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
                .clickable {
                    CallStateManager.begin(CallStateManager.Kind.TEXT)
                    CallUiState.open()
                }
                .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Mic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(12.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text("通话", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * 收起后的通话浮卡：一条贴在聊天页上的小药丸，实时计时，点开回全屏，右边能直接挂断。
 * 通话本身不中断，只是界面变小。
 */
@Composable
fun CallMiniBar(peerName: String, modifier: Modifier = Modifier, onEnded: (String) -> Unit = {}) {
    val context = LocalContext.current
    val callState by CallStateManager.state.collectAsState()
    var now by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val duration =
        if (callState.startedAt > 0L) {
            val total = ((now - callState.startedAt) / 1000L).coerceAtLeast(0L)
            "%02d:%02d".format(total / 60, total % 60)
        } else "00:00"

    // 头像跟着当前角色卡走
    val activePromptManager = remember { ActivePromptManager.getInstance(context) }
    val activePrompt by
        activePromptManager.activePromptFlow.collectAsState(
            initial = ActivePrompt.CharacterCard(CharacterCardManager.DEFAULT_CHARACTER_CARD_ID)
        )
    val cardId = (activePrompt as? ActivePrompt.CharacterCard)?.id
    val prefs = remember { UserPreferencesManager.getInstance(context) }
    val avatarFlow =
        remember(cardId) {
            if (cardId.isNullOrBlank()) flowOf(null)
            else prefs.getAiAvatarForCharacterCardFlow(cardId)
        }
    val avatarUri by avatarFlow.collectAsState(initial = null)

    // 底色（设置里选）
    CallBarStyle.ensureLoaded(context)
    val barColor by CallBarStyle.barColor.collectAsState()
    val barStyle by CallBarStyle.barStyle.collectAsState()
    val fillAlpha = CallBarStyle.fillAlpha(barStyle)
    val fgMain = CallBarStyle.contentColor(barColor)
    val fgDim = CallBarStyle.dimColor(barColor)
    val barShape = RoundedCornerShape(50)
    val isGlass = barStyle == CallBarStyle.STYLE_GLASS
    val isGlassLike = barStyle != CallBarStyle.STYLE_SOLID

    // 可拖动：按住能拖到任意位置，轻点才回全屏
    val density = LocalDensity.current
    val cfg = LocalConfiguration.current
    val widthPx = with(density) { cfg.screenWidthDp.dp.toPx() }
    val heightPx = with(density) { cfg.screenHeightDp.dp.toPx() }
    var offset by remember { mutableStateOf(IntOffset.Zero) }

    Row(
        modifier =
            modifier
                .offset { offset }
                .shadow(
                    elevation = 10.dp,
                    shape = barShape,
                    ambientColor = Color.Black.copy(alpha = 0.18f),
                    spotColor = Color.Black.copy(alpha = 0.18f)
                )
                .clip(barShape)
                .liquidGlass(
                    enabled = isGlassLike,
                    shape = barShape,
                    containerColor = Color(barColor).copy(alpha = fillAlpha),
                    shadowElevation = 0.dp,
                    borderWidth = 0.8.dp,
                    blurRadius = 18.dp,
                    overlayAlphaBoost = 0.03f,
                    enableLens = false
                )
                .background(Color(barColor).copy(alpha = fillAlpha))
                .then(
                    if (isGlassLike)
                        Modifier.border(
                            width = 0.8.dp,
                            color = Color.White.copy(alpha = if (isGlass) 0.5f else 0.32f),
                            shape = barShape
                        )
                    else Modifier
                )
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var traveled = 0f
                        var isDrag = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                break
                            }
                            val dx = change.positionChange().x
                            val dy = change.positionChange().y
                            traveled += kotlin.math.abs(dx) + kotlin.math.abs(dy)
                            if (!isDrag && traveled > viewConfiguration.touchSlop) isDrag = true
                            if (isDrag) {
                                change.consume()
                                val nx =
                                    (offset.x + dx).coerceIn(-widthPx * 0.42f, widthPx * 0.42f)
                                val ny =
                                    (offset.y + dy).coerceIn(-heightPx * 0.45f, heightPx * 0.45f)
                                offset = IntOffset(nx.roundToInt(), ny.roundToInt())
                            }
                        }
                        if (!isDrag) CallUiState.expand()
                    }
                }
                .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier.size(36.dp)
                    .clip(CircleShape)
                    .background(fgMain.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center,
        ) {
            if (!avatarUri.isNullOrBlank()) {
                Image(
                    painter = rememberAsyncImagePainter(model = Uri.parse(avatarUri)),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(Icons.Default.Mic, contentDescription = null, tint = fgDim, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(modifier = Modifier.width(9.dp))
        Column {
            Text(
                text = peerName,
                color = fgMain,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$duration · 通话中",
                color = fgDim,
                fontSize = 10.sp,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Box(
            modifier =
                Modifier.size(34.dp)
                    .clip(CircleShape)
                    .background(CallDanger)
                    .clickable {
                        CallStateManager.end()
                        CallUiState.close()
                        onEnded(duration)
                    },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.CallEnd,
                contentDescription = "挂断",
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
    }
}
