package com.ai.assistance.operit.ui.features.chat.share

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ai.assistance.operit.core.screenshare.ScreenShareManager
import com.ai.assistance.operit.core.tools.system.ScreenCaptureService
import com.ai.assistance.operit.ui.theme.waterGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val ACTION_PAUSE = "com.ai.assistance.operit.action.SCREEN_SHARE_PAUSE"
private const val ACTION_RESUME = "com.ai.assistance.operit.action.SCREEN_SHARE_RESUME"
private const val ACTION_STOP = "com.ai.assistance.operit.action.SCREEN_SHARE_STOP"

/**
 * 聊天页里的实时屏幕预览窗 + 共享控制。
 *
 * 预览只负责给人看；Agent 用的是 ScreenShareManager 里的原始帧，不截这个窗。
 * 拖动范围被限制在内容区，不会盖住输入框。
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

    var hidden by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var offset by remember { mutableStateOf(Offset(0f, 0f)) }
    var assistConfirm by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }

    // 可拖动范围：往上能到顶，往下最多到输入框上方，左右不出屏
    val limitY = (config.screenHeightDp * density(context) * 0.52f)
    val limitX = (config.screenWidthDp * density(context) * 0.55f)

    if (!sharing) {
        GlassPill(modifier = modifier, onClick = { ScreenShareManager.requestStart(context) }) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text("共享屏幕", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val shape = RoundedCornerShape(18.dp)
    val width by animateDpAsState(
        targetValue = if (expanded) 212.dp else 118.dp,
        animationSpec = tween(220),
        label = "shareWidth",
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
                    detectDragGestures { change, drag ->
                        change.consume()
                        offset =
                            Offset(
                                (offset.x + drag.x).coerceIn(-limitX, 0f),
                                (offset.y + drag.y).coerceIn(0f, limitY),
                            )
                    }
                }
                .clip(shape)
                .waterGlass(
                    enabled = true,
                    shape = shape,
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                    shadowElevation = 12.dp,
                    borderWidth = 0.7.dp,
                ),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(6.dp)) {
            // 顶部一行：头像 + 名字
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 5.dp, start = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(18.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = peerName.take(1),
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = peerName,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    modifier = Modifier.weight(1f),
                )
                LiveDot(paused = paused)
            }

            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(if (info.width > 0) info.width.toFloat() / info.height else 9f / 19f)
                        .clip(RoundedCornerShape(13.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                        .clickable { expanded = !expanded },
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
                preview.value?.let {
                    Image(
                        bitmap = it,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )
                }
                Row(
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.35f))
                                .padding(horizontal = 5.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = if (paused) "PAUSED" else "LIVE",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (paused) Color.White.copy(alpha = 0.7f) else Color(0xFFFF5A5F),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 免提 / 麦克风：真语音接进来之前只做状态记录
                GlassTextButton(icon = if (speakerOn) "🔊" else "🔈", onClick = { speakerOn = !speakerOn })
                GlassTextButton(icon = if (muted) "🔇" else "🎙", onClick = { muted = !muted })
                GlassTextButton(
                    icon = "⌨",
                    onClick = {
                        com.ai.assistance.operit.core.call.CallStateManager.begin(
                            com.ai.assistance.operit.core.call.CallStateManager.Kind.TEXT,
                            peerName
                        )
                        com.ai.assistance.operit.core.call.CallUiState.open()
                    },
                )
                GlassTextButton(icon = if (expanded) "▾" else "…", onClick = { expanded = !expanded })
                GlassTextButton(
                    icon = "📞",
                    danger = true,
                    onClick = { ScreenCaptureService.sendAction(context, ACTION_STOP) },
                )
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Chip(
                        text = if (paused) "恢复" else "暂停",
                        selected = paused,
                        onClick = {
                            ScreenCaptureService.sendAction(
                                context,
                                if (paused) ACTION_RESUME else ACTION_PAUSE
                            )
                        },
                    )
                    Chip(text = "隐藏预览", selected = false, onClick = { hidden = true })
                }
                Spacer(modifier = Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (mode == ScreenShareManager.Mode.ASSIST) "辅助操作模式" else "观察模式",
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        modifier = Modifier.weight(1f),
                    )
                    if (paused) {
                        Text(
                            text = "已暂停",
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                        )
                    } else if (isStatic) {
                        Text(
                            text = "画面静止",
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        )
                    }
                }
                if (info.hasFrame) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${info.width}×${info.height} · 每 ${"%.1f".format(info.intervalMs / 1000f)} 秒一帧",
                        fontSize = 8.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Chip(
                        text = "只看",
                        selected = mode == ScreenShareManager.Mode.OBSERVE,
                        onClick = { ScreenShareManager.setMode(ScreenShareManager.Mode.OBSERVE) },
                    )
                    Chip(
                        text = "辅助",
                        selected = mode == ScreenShareManager.Mode.ASSIST,
                        onClick = { assistConfirm = true },
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Chip(
                        text = "自动",
                        selected = quality == ScreenShareManager.Quality.AUTO,
                        onClick = { ScreenShareManager.setQuality(context, ScreenShareManager.Quality.AUTO) },
                    )
                    Chip(
                        text = "省电",
                        selected = quality == ScreenShareManager.Quality.LOW_POWER,
                        onClick = {
                            ScreenShareManager.setQuality(context, ScreenShareManager.Quality.LOW_POWER)
                        },
                    )
                    Chip(
                        text = "清晰",
                        selected = quality == ScreenShareManager.Quality.SHARP,
                        onClick = { ScreenShareManager.setQuality(context, ScreenShareManager.Quality.SHARP) },
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "分辨率",
                        fontSize = 8.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    )
                    Chip(text = "720", selected = longSide == 720, onClick = { ScreenShareManager.setLongSide(context, 720) })
                    Chip(text = "900", selected = longSide == 900, onClick = { ScreenShareManager.setLongSide(context, 900) })
                    Chip(text = "1080", selected = longSide == 1080, onClick = { ScreenShareManager.setLongSide(context, 1080) })
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "帧率",
                        fontSize = 8.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    )
                    Chip(text = "慢", selected = interval >= 2000L, onClick = { ScreenShareManager.setIntervalMs(context, 2200L) })
                    Chip(text = "中", selected = interval in 1000L..1999L, onClick = { ScreenShareManager.setIntervalMs(context, 1200L) })
                    Chip(text = "快", selected = interval < 1000L, onClick = { ScreenShareManager.setIntervalMs(context, 650L) })
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "压缩",
                        fontSize = 8.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    )
                    Chip(text = "小", selected = jpeg <= 52, onClick = { ScreenShareManager.setJpegQuality(context, 48) })
                    Chip(text = "中", selected = jpeg in 53..70, onClick = { ScreenShareManager.setJpegQuality(context, 62) })
                    Chip(text = "高", selected = jpeg > 70, onClick = { ScreenShareManager.setJpegQuality(context, 80) })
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
                .waterGlass(
                    enabled = true,
                    shape = RoundedCornerShape(50),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                    shadowElevation = 6.dp,
                    borderWidth = 0.7.dp,
                )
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
                .size(7.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    if (paused) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    else Color(0xFFFF5A5F)
                ),
    )
}

@Composable
private fun GlassIconButton(icon: ImageVector, onClick: () -> Unit) {
    Box(
        modifier =
            Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(13.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GlassTextButton(icon: String, onClick: () -> Unit, danger: Boolean = false) {
    Box(
        modifier =
            Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    if (danger) Color(0xFFE5484D)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                )
                .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = icon,
            fontSize = 10.sp,
            color = if (danger) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val bg =
        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(50))
                .background(bg)
                .clickable { onClick() }
                .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            fontSize = 9.sp,
            color =
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        )
    }
}
