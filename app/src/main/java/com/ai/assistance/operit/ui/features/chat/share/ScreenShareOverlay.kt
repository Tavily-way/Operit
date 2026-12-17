package com.ai.assistance.operit.ui.features.chat.share

import android.graphics.BitmapFactory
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ai.assistance.operit.core.screenshare.ScreenShareManager
import com.ai.assistance.operit.core.tools.system.ScreenCaptureActivity
import com.ai.assistance.operit.core.tools.system.ScreenCaptureService
import com.ai.assistance.operit.ui.theme.waterGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * 聊天界面里的实时屏幕预览窗 + 屏幕共享控制。
 *
 * 预览只负责「给你看画面」；Agent 用的是 ScreenShareManager 里的原始帧。
 * 拖动、展开、隐藏、暂停、结束都在这里。没共享时只显示一个小小的入口胶囊。
 */
@Composable
fun ScreenShareOverlay(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val sharing by ScreenShareManager.isSharing.collectAsState()
    val paused by ScreenShareManager.isPaused.collectAsState()
    val info by ScreenShareManager.frameInfo.collectAsState()
    val mode by ScreenShareManager.mode.collectAsState()
    val quality by ScreenShareManager.quality.collectAsState()

    var hidden by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var offset by remember { mutableStateOf(Offset(0f, 0f)) }
    var assistConfirm by remember { mutableStateOf(false) }

    if (!sharing) {
        // 未共享：只留一个入口，点一下走系统授权
        Box(
            modifier =
                modifier
                    .clip(RoundedCornerShape(50))
                    .waterGlass(
                        enabled = true,
                        shape = RoundedCornerShape(50),
                        containerColor =
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                        shadowElevation = 6.dp,
                        borderWidth = 0.7.dp,
                    )
                    .clickable { ScreenShareManager.requestStart(context) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "共享屏幕",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    if (hidden) {
        Box(
            modifier =
                modifier
                    .clip(RoundedCornerShape(50))
                    .waterGlass(
                        enabled = true,
                        shape = RoundedCornerShape(50),
                        containerColor =
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                        shadowElevation = 6.dp,
                        borderWidth = 0.7.dp,
                    )
                    .clickable { hidden = false }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiveDot(paused = paused)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "屏幕共享中",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    val shape = RoundedCornerShape(18.dp)
    val panelWidth = if (expanded) 208.dp else 116.dp

    Box(
        modifier =
            modifier
                .offset { IntOffset(offset.x.roundToInt(), offset.y.roundToInt()) }
                .width(panelWidth)
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        offset += drag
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
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(if (info.width > 0) info.width.toFloat() / info.height else 9f / 19f)
                        .clip(RoundedCornerShape(13.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                        .clickable { expanded = !expanded },
            ) {
                val preview =
                    remember(info.version) {
                        mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
                    }
                LaunchedEffect(info.version, info.path) {
                    if (info.path.isBlank()) return@LaunchedEffect
                    val bitmap =
                        withContext(Dispatchers.IO) {
                            runCatching {
                                    BitmapFactory.decodeFile(info.path)?.asImageBitmap()
                                }
                                .getOrNull()
                        }
                    preview.value = bitmap
                }
                preview.value?.let {
                    Image(
                        bitmap = it,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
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
                GlassTextButton(
                    icon = if (paused) "▶" else "❚❚",
                    onClick = {
                        if (paused) {
                            ScreenCaptureService.sendAction(
                                context,
                                "com.ai.assistance.operit.action.SCREEN_SHARE_RESUME",
                            )
                        } else {
                            ScreenCaptureService.sendAction(
                                context,
                                "com.ai.assistance.operit.action.SCREEN_SHARE_PAUSE",
                            )
                        }
                    },
                )
                GlassTextButton(
                    icon = "－",
                    onClick = { hidden = true },
                )
                GlassIconButton(
                    icon = Icons.Default.Close,
                    onClick = {
                        ScreenCaptureService.sendAction(
                            context,
                            "com.ai.assistance.operit.action.SCREEN_SHARE_STOP",
                        )
                    },
                )
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (mode == ScreenShareManager.Mode.ASSIST) "辅助操作模式" else "观察模式",
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ModeChip(
                        text = "只看",
                        selected = mode == ScreenShareManager.Mode.OBSERVE,
                        onClick = { ScreenShareManager.setMode(ScreenShareManager.Mode.OBSERVE) },
                    )
                    ModeChip(
                        text = "辅助",
                        selected = mode == ScreenShareManager.Mode.ASSIST,
                        onClick = { assistConfirm = true },
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ModeChip(
                        text = "自动",
                        selected = quality == ScreenShareManager.Quality.AUTO,
                        onClick = { ScreenShareManager.setQuality(context, ScreenShareManager.Quality.AUTO) },
                    )
                    ModeChip(
                        text = "省电",
                        selected = quality == ScreenShareManager.Quality.LOW_POWER,
                        onClick = {
                            ScreenShareManager.setQuality(context, ScreenShareManager.Quality.LOW_POWER)
                        },
                    )
                    ModeChip(
                        text = "清晰",
                        selected = quality == ScreenShareManager.Quality.SHARP,
                        onClick = { ScreenShareManager.setQuality(context, ScreenShareManager.Quality.SHARP) },
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text =
                        if (info.width > 0) {
                            "${info.width}×${info.height} · ${"%.1f".format(info.fps)} fps"
                        } else "等待第一帧…",
                    fontSize = 8.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                )
            }
        }
    }

    if (assistConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { assistConfirm = false },
            title = { Text("允许 Agent 辅助操作？") },
            text = {
                Text("辅助操作模式下，Agent 才能在你授权的范围内通过无障碍能力点击和输入。只看画面请保持观察模式。")
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        ScreenShareManager.setMode(ScreenShareManager.Mode.ASSIST)
                        assistConfirm = false
                    },
                ) { Text("允许") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { assistConfirm = false }) {
                    Text("还是只看")
                }
            },
        )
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
private fun GlassIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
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
private fun GlassTextButton(icon: String, onClick: () -> Unit) {
    Box(
        modifier =
            Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = icon,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ModeChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val bg =
        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(50))
                .background(bg)
                .clickable { onClick() }
                .padding(horizontal = 8.dp, vertical = 3.dp),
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
