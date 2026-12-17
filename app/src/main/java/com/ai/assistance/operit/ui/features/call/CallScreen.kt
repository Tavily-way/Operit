package com.ai.assistance.operit.ui.features.call

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ai.assistance.operit.core.call.CallStateManager
import com.ai.assistance.operit.core.call.CallUiState
import com.ai.assistance.operit.data.model.ChatMessage
import kotlinx.coroutines.delay

/**
 * 通话页：全屏深色、顶部计时与名字、中间左右字幕、底部六键。
 * 这一版是「文字通话」——打字发出去，回复以字幕气泡回来，走的是同一条聊天链路。
 */
@Composable
fun CallScreen(
    peerName: String,
    messages: List<ChatMessage>,
    onSendText: (String) -> Unit,
) {
    val callState by CallStateManager.state.collectAsState()
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var input by remember { mutableStateOf("") }
    var keyboardOpen by remember { mutableStateOf(false) }
    var subtitlesOn by remember { mutableStateOf(true) }
    var speakerOn by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var lastSent by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L)
        }
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    val duration =
        if (callState.startedAt > 0L) {
            val total = ((now - callState.startedAt) / 1000L).coerceAtLeast(0L)
            "%02d:%02d".format(total / 60, total % 60)
        } else "00:00"

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color(0xFF141416))
                .imePadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable { CallUiState.close() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "收起",
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Box(
                    modifier =
                        Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable { showInfo = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("ⓘ", color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp)
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = duration,
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 15.sp,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = peerName, color = Color.White, fontSize = 26.sp)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (muted) "文字通话 · 已静音" else "文字通话 · 未接入语音",
                    color = Color.White.copy(alpha = 0.45f),
                    fontSize = 12.sp,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 字幕
            if (subtitlesOn) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(messages.takeLast(60)) { msg ->
                        val mine = msg.sender == "user"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement =
                                if (mine) Arrangement.End else Arrangement.Start,
                        ) {
                            val text = cleanForCall(msg.content)
                            if (text.isNotBlank()) {
                                Text(
                                    text = text,
                                    color = if (mine) Color(0xFF101114) else Color.White,
                                    fontSize = 14.sp,
                                    modifier =
                                        Modifier
                                            .widthIn(max = 280.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(
                                                if (mine) Color(0xFFF2F3F5)
                                                else Color.White.copy(alpha = 0.13f)
                                            )
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            // 输入框
            if (keyboardOpen) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.White.copy(alpha = 0.10f))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        if (input.isEmpty()) {
                            Text("打字说话…", color = Color.White.copy(alpha = 0.35f), fontSize = 14.sp)
                        }
                        BasicTextField(
                            value = input,
                            onValueChange = { input = it },
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = Color.White,
                                fontSize = 14.sp,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier =
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.White)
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
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "发送",
                            tint = Color(0xFF101114),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            // 六键
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp, top = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 26.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    CallKey(
                        label = "免提",
                        symbol = "🔊",
                        active = speakerOn,
                        onClick = { speakerOn = !speakerOn },
                    )
                    CallKey(
                        label = "字幕",
                        symbol = "💬",
                        active = subtitlesOn,
                        onClick = { subtitlesOn = !subtitlesOn },
                    )
                    CallKey(
                        label = "静音",
                        symbol = "🎙",
                        active = muted,
                        onClick = { muted = !muted },
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 26.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    CallKey(
                        label = "重答",
                        symbol = "↻",
                        onClick = {
                            if (lastSent.isNotBlank()) onSendText(lastSent)
                        },
                    )
                    CallKey(
                        label = "结束",
                        symbol = "📞",
                        danger = true,
                        onClick = {
                            CallStateManager.end()
                            CallUiState.close()
                        },
                    )
                    CallKey(
                        label = "键盘",
                        symbol = "⌨",
                        active = keyboardOpen,
                        onClick = { keyboardOpen = !keyboardOpen },
                    )
                }
            }
        }

        if (showInfo) {
            AlertDialog(
                onDismissRequest = { showInfo = false },
                title = { Text("通话信息") },
                text = {
                    Text(
                        "对方：$peerName\n时长：$duration\n模式：文字通话（未接入语音）\n字幕：${if (subtitlesOn) "开" else "关"}"
                    )
                },
                confirmButton = { TextButton(onClick = { showInfo = false }) { Text("知道了") } },
            )
        }
    }
}

@Composable
private fun CallKey(
    label: String,
    symbol: String,
    active: Boolean = false,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val bg =
        when {
            danger -> Color(0xFFE5484D)
            active -> Color.White
            else -> Color.White.copy(alpha = 0.10f)
        }
    val fg = if (active) Color(0xFF101114) else Color.White
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier =
                Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(bg)
                    .clickable { onClick() },
            contentAlignment = Alignment.Center,
        ) {
            Text(text = symbol, fontSize = 20.sp, color = fg, textAlign = TextAlign.Center)
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(text = label, color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
    }
}

/** 通话字幕里去掉思考块、工具标记和多余空白。 */
private fun cleanForCall(raw: String): String {
    var s = raw
    s = s.replace(Regex("""(?is)<think[\s\S]*?</think>"""), "")
    s = s.replace(Regex("""(?is)<tool[\s\S]*?</tool>"""), "")
    s = s.replace(Regex("""(?is)<!--[\s\S]*?-->"""), "")
    s = s.replace(Regex("""<[^>]{1,80}>"""), "")
    return s.trim()
}

/**
 * 聊天页右上角的通话入口小胶囊。
 */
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
            Text("📞", fontSize = 12.sp)
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "通话",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
