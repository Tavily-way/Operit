package com.ai.assistance.operit.ui.features.chat.share

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ai.assistance.operit.core.screenshare.ScreenShareManager
import com.ai.assistance.operit.core.tools.system.ScreenCaptureService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val ACTION_PAUSE = "com.ai.assistance.operit.action.SCREEN_SHARE_PAUSE"
private const val ACTION_RESUME = "com.ai.assistance.operit.action.SCREEN_SHARE_RESUME"
private const val ACTION_STOP = "com.ai.assistance.operit.action.SCREEN_SHARE_STOP"

private val GlassBg = Color(0xFF16171B).copy(alpha = 0.92f)
private val GlassLine = Color.White.copy(alpha = 0.07f)
private val InkMain = Color(0xFFE9EAEE)
private val InkDim = Color(0xFF8B8E96)
private val LiveRed = Color(0xFFFF5A5F)
private val HangRed = Color(0xFFE5484D)

/**
 * 聊天页里的实时屏幕预览窗。
 *
 * 收起时只剩屏幕右侧一条细把手，往左一划（或点一下）重新展开；
 * 展开后往右划同样收回。预览只给人看，Agent 取的是 ScreenShareManager 里的原始帧。
 */
@Composable
fun ScreenShareOverlay(modifier: Modifier = Modifier, peerName: String = "他") {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val sharing by ScreenShareManager.isSharing.collectAsState()
    val paused by ScreenShareManager.isPaused.collectAsState()
    val info by ScreenShareManager.frameInfo.collectAsState()
    val mode by ScreenShareManager.mode.collectAsState()
    val quality by ScreenShareManager.quality.collectAsState()
    val isStatic by ScreenShareManager.frameStatic.collectAsState()
    val longSide by ScreenShareManager.targetLongSide.collectAsState()
    val interval by ScreenShareManager.targetIntervalMs.collectAsState()
    val jpeg by ScreenShareManager.jpegQuality.collectAsState()

    // 侧边栏状态：收起后只留一条把手
    var docked by remember { mutableStateOf(false) }
    // 手动完全隐藏预览（只留「共享中」胶囊，不停采集）
    var hidden by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var offset by remember { mutableStateOf(Offset(0f, 0f)) }
    var assistConfirm by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }

    val limitY = (config.screenHeightDp * density(context) * 0.5f)
    val limitX = (config.screenWidthDp * density(context) * 0.5f)

    if (!sharing) {
        GlassPill(modifier = modifier, onClick = { ScreenShareManager.requestStart(context) }) {
            Box(modifier = Modifier.size(6.dp).clip(RoundedCornerShape(50)).background(LiveRed))
            Spacer(modifier = Modifier.width(6.dp))
            Text("共享屏幕", fontSize = 11.sp, color = InkDim)
        }
        return
    }

    if (hidden) {
        GlassPill(modifier = modifier, onClick = { hidden = false }) {
            LiveDot(paused = paused)
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (paused) "共享已暂停" else "共享中",
                fontSize = 11.sp,
                color = InkDim,
            )
        }
        return
    }

    // 收进侧边栏：一条贴着右边缘的把手，左滑或点击展开
    if (docked) {
        Box(
            modifier =
                modifier
                    .offset {
                        IntOffset(
                            0,
                            offset.y.coerceIn(0f, limitY).roundToInt(),
                        )
                    }
                    .width(22.dp)
                    .height(78.dp)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            if (dragAmount < -3f) docked = false
                        }
                    }
                    .clickable { docked = false },
            contentAlignment = Alignment.CenterEnd,
        ) {
            Box(
                modifier =
                    Modifier
                        .width(7.dp)
                        .height(70.dp)
                        .clip(RoundedCornerShape(topStart = 5.dp, bottomStart = 5.dp))
                        .background(GlassBg)
                        .clickable { docked = false },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier =
                        Modifier
                            .width(3.dp)
                            .height(26.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (paused) InkDim.copy(alpha = 0.5f) else LiveRed.copy(alpha = 0.85f)),
                )
            }
        }
        return
    }

    val shape = RoundedCornerShape(20.dp)
    val width by animateDpAsState(
        targetValue = if (expanded) 196.dp else 172.dp,
        animationSpec = tween(200),
        label = "shareWidth",
    )
    val previewHeight by animateDpAsState(
        targetValue = if (expanded) 168.dp else 146.dp,
        animationSpec = tween(200),
        label = "sharePreview",
    )

    Box(
        modifier =
            modifier
                .offset {
                    IntOffset(
                        offset.x.coerceIn(-limitX, 0f).roundToInt(),
                        offset.y.coerceIn(0f, limitY).roundToInt(),
                    )
                }
                .width(width)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        // 往右划走收进侧边栏，往左划走只是挪位置
                        if (dragAmount > 6f && offset.x > -24f) {
                            docked = true
                        } else {
                            offset = Offset((offset.x + dragAmount).coerceIn(-limitX, 0f), offset.y)
                        }
                    }
                }
                .clip(shape)
                .background(GlassBg),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
            // 头像 + 名字 + LIVE
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 7.dp, start = 1.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.09f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = peerName.take(1), fontSize = 10.sp, color = InkMain)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = peerName,
                    fontSize = 11.sp,
                    color = InkMain.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (paused) "已暂停" else "LIVE",
                    fontSize = 8.sp,
                    letterSpacing = 0.6.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (paused) InkDim else LiveRed,
                )
                Spacer(modifier = Modifier.width(4.dp))
                LiveDot(paused = paused)
            }

            // 预览
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(previewHeight)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable { expanded = !expanded },
                contentAlignment = Alignment.Center,
            ) {
                val preview = remember(info.sequence) { mutableStateOf<ImageBitmap?>(null) }
                LaunchedEffect(info.sequence, info.path) {
                    if (info.path.isBlank()) return@LaunchedEffect
                    val bitmap =
                        withContext(Dispatchers.IO) {
                            runCatching { BitmapFactory.decodeFile(info.path)?.asImageBitmap() }.getOrNull()
                        }
                    if (bitmap != null) preview.value = bitmap
                }
                val bmp = preview.value
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize().padding(3.dp).clip(RoundedCornerShape(11.dp)),
                        contentScale = ContentScale.Fit,
                    )
                } else {
                    Text("等待画面", fontSize = 9.sp, color = InkDim.copy(alpha = 0.6f))
                }
            }

            Spacer(modifier = Modifier.height(9.dp))

            // 五键
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MiniKey(
                    icon = if (speakerOn) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                    label = "免提",
                    active = speakerOn,
                    onClick = { speakerOn = !speakerOn },
                )
                MiniKey(
                    icon = if (muted) Icons.Default.MicOff else Icons.Default.Mic,
                    label = "麦克风",
                    active = muted,
                    onClick = { muted = !muted },
                )
                MiniKey(
                    icon = Icons.Default.Keyboard,
                    label = "打字",
                    onClick = {
                        com.ai.assistance.operit.core.call.CallStateManager.begin(
                            com.ai.assistance.operit.core.call.CallStateManager.Kind.TEXT,
                            peerName
                        )
                        com.ai.assistance.operit.core.call.CallUiState.open()
                    },
                )
                MiniKey(
                    icon = Icons.Default.MoreHoriz,
                    label = "更多",
                    active = expanded,
                    onClick = { expanded = !expanded },
                )
                MiniKey(
                    icon = Icons.Default.CallEnd,
                    label = "结束",
                    danger = true,
                    onClick = { ScreenCaptureService.sendAction(context, ACTION_STOP) },
                )
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LightChip(
                        text = if (paused) "恢复" else "暂停",
                        selected = paused,
                        onClick = {
                            ScreenCaptureService.sendAction(
                                context,
                                if (paused) ACTION_RESUME else ACTION_PAUSE
                            )
                        },
                    )
                    LightChip(text = "收进侧边", selected = false, onClick = { docked = true })
                    LightChip(text = "隐藏", selected = false, onClick = { hidden = true })
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text =
                        buildString {
                            append(if (mode == ScreenShareManager.Mode.ASSIST) "辅助操作" else "只看画面")
                            if (info.hasFrame) append(" · ${info.width}×${info.height}")
                            append(" · 每 ${"%.1f".format(info.intervalMs / 1000f)} 秒")
                        },
                    fontSize = 9.sp,
                    color = InkDim.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isStatic && !paused) {
                    Text("画面没动", fontSize = 9.sp, color = InkDim.copy(alpha = 0.55f))
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    LightChip(
                        text = "只看",
                        selected = mode == ScreenShareManager.Mode.OBSERVE,
                        onClick = { ScreenShareManager.setMode(ScreenShareManager.Mode.OBSERVE) },
                    )
                    LightChip(
                        text = "辅助",
                        selected = mode == ScreenShareManager.Mode.ASSIST,
                        onClick = { assistConfirm = true },
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    LightChip(
                        text = "自动",
                        selected = quality == ScreenShareManager.Quality.AUTO,
                        onClick = { ScreenShareManager.setQuality(context, ScreenShareManager.Quality.AUTO) },
                    )
                    LightChip(
                        text = "省电",
                        selected = quality == ScreenShareManager.Quality.LOW_POWER,
                        onClick = {
                            ScreenShareManager.setQuality(context, ScreenShareManager.Quality.LOW_POWER)
                        },
                    )
                    LightChip(
                        text = "清晰",
                        selected = quality == ScreenShareManager.Quality.SHARP,
                        onClick = { ScreenShareManager.setQuality(context, ScreenShareManager.Quality.SHARP) },
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    LightChip(text = "720", selected = longSide == 720, onClick = { ScreenShareManager.setLongSide(context, 720) })
                    LightChip(text = "900", selected = longSide == 900, onClick = { ScreenShareManager.setLongSide(context, 900) })
                    LightChip(text = "1080", selected = longSide == 1080, onClick = { ScreenShareManager.setLongSide(context, 1080) })
                }
                Spacer(modifier = Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    LightChip(text = "慢", selected = interval >= 2000L, onClick = { ScreenShareManager.setIntervalMs(context, 2200L) })
                    LightChip(text = "中", selected = interval in 1000L..1999L, onClick = { ScreenShareManager.setIntervalMs(context, 1200L) })
                    LightChip(text = "快", selected = interval < 1000L, onClick = { ScreenShareManager.setIntervalMs(context, 650L) })
                }
            }
        }
    }

    if (assistConfirm) {
        AlertDialog(
            onDismissRequest = { assistConfirm = false },
            title = { Text("允许 Agent 辅助操作？") },
            text = {
                Text("开启后，Agent 才能通过无障碍自动化能力在你授权范围内点击和输入；重要操作仍会再问你一次。只看画面请保持观察模式。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        ScreenShareManager.setMode(ScreenShareManager.Mode.ASSIST)
                        assistConfirm = false
                    },
                ) { Text("允许") }
            },
            dismissButton = {
                TextButton(onClick = { assistConfirm = false }) { Text("还是只看") }
            },
        )
    }
}

private fun density(context: android.content.Context): Float = context.resources.displayMetrics.density

@Composable
private fun GlassPill(modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(50))
                .background(GlassBg)
                .clickable { onClick() }
                .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) { content() }
    }
}

@Composable
private fun LiveDot(paused: Boolean) {
    Box(
        modifier =
            Modifier
                .size(6.dp)
                .clip(RoundedCornerShape(50))
                .background(if (paused) InkDim.copy(alpha = 0.4f) else LiveRed),
    )
}

@Composable
private fun MiniKey(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val bg =
        when {
            danger -> HangRed
            active -> Color.White.copy(alpha = 0.9f)
            else -> Color.White.copy(alpha = 0.08f)
        }
    val fg = if (active) Color(0xFF121316) else if (danger) Color.White else InkMain.copy(alpha = 0.85f)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(50)).background(bg).clickable { onClick() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = fg, modifier = Modifier.size(15.dp))
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(text = label, fontSize = 8.5.sp, color = InkDim.copy(alpha = 0.85f), maxLines = 1)
    }
}

@Composable
private fun LightChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(50))
                .background(if (selected) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f))
                .clickable { onClick() }
                .padding(horizontal = 8.dp, vertical = 3.5.dp),
    ) {
        Text(
            text = text,
            fontSize = 9.sp,
            color = if (selected) InkMain else InkDim.copy(alpha = 0.85f),
        )
    }
}
