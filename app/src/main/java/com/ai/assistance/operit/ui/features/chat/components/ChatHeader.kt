package com.ai.assistance.operit.ui.features.chat.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.filled.Menu
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.ai.assistance.operit.core.call.CallUiState

private const val CHAT_HEADER_CHARACTER_NAME_MAX_LENGTH = 12

private fun String.toChatHeaderName(maxLength: Int = CHAT_HEADER_CHARACTER_NAME_MAX_LENGTH): String {
        return if (length <= maxLength) this else take(maxLength) + "…"
}

/**
 * 顶栏左边那一组：头像 + 名字 + 状态符号，全部浮在壁纸上。
 * 右边三条杠由外层工具栏负责；这一组没有背景色带、没有时间。
 */
@Composable
fun ChatHeader(
        showChatHistorySelector: Boolean,
        onToggleChatHistorySelector: () -> Unit,
        modifier: Modifier = Modifier,
        onLaunchFloatingWindow: () -> Unit = {},
        isFloatingMode: Boolean = false,
        historyIconColor: Int? = null,
        pipIconColor: Int? = null,
        runningTaskCount: Int = 0,
        activeCharacterName: String,
        activeCharacterAvatarUri: String?,
        onCharacterClick: () -> Unit
) {
        val context = LocalContext.current
        ChatHeaderStyle.ensureLoaded(context)
        val displayCharacterName = activeCharacterName.toChatHeaderName()
        val bubbleStyle = ChatHeaderStyle.bubbleStyle.value
        val inCall by CallUiState.visible.collectAsState()
        val status = if (inCall) "通话中" else ChatHeaderStyle.statusText.value
        var editingStatus by remember { mutableStateOf(false) }

        Row(
                modifier = modifier.height(52.dp),
                verticalAlignment = Alignment.CenterVertically
        ) {
                HeaderCapsule(style = bubbleStyle, onClick = onCharacterClick) {
                        Box(
                                modifier =
                                        Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .clickable(onClick = onCharacterClick),
                                contentAlignment = Alignment.Center
                        ) {
                                if (!activeCharacterAvatarUri.isNullOrBlank()) {
                                        Image(
                                                painter =
                                                        rememberAsyncImagePainter(
                                                                model = Uri.parse(activeCharacterAvatarUri)
                                                        ),
                                                contentDescription = "Character Avatar",
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                        )
                                } else {
                                        Icon(
                                                Icons.Rounded.Person,
                                                contentDescription = "Character Avatar",
                                                modifier = Modifier.size(20.dp)
                                        )
                                }
                        }

                        Spacer(modifier = Modifier.width(9.dp))

                        Column(verticalArrangement = Arrangement.Center) {
                                Text(
                                        text = displayCharacterName,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface
                                )
                                if (status.isNotBlank()) {
                                        Text(
                                                text = status,
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                color =
                                                        MaterialTheme.colorScheme.onSurface.copy(
                                                                alpha = 0.55f
                                                        ),
                                                modifier =
                                                        Modifier
                                                                .clip(CircleShape)
                                                                .clickable {
                                                                        if (!inCall) editingStatus = true
                                                                }
                                                                .padding(vertical = 1.dp)
                                        )
                                }
                        }
                }
        }

        if (editingStatus) {
                var draft by remember { mutableStateOf(ChatHeaderStyle.statusText.value) }
                AlertDialog(
                        onDismissRequest = { editingStatus = false },
                        title = { Text("头像旁边的状态符号", fontSize = 16.sp) },
                        text = {
                                OutlinedTextField(
                                        value = draft,
                                        onValueChange = { if (it.length <= 16) draft = it },
                                        singleLine = true,
                                        placeholder = { Text(">⊗<") }
                                )
                        },
                        confirmButton = {
                                TextButton(
                                        onClick = {
                                                ChatHeaderStyle.setStatusText(
                                                        context,
                                                        draft.ifBlank { ">⊗<" }
                                                )
                                                editingStatus = false
                                        }
                                ) { Text("保存") }
                        },
                        dismissButton = {
                                TextButton(onClick = { editingStatus = false }) { Text("取消") }
                        }
                )
        }
}

/**
 * 浮动顶栏：画在消息之上，背后是自己的一条柔化渐变，消息可以从中穿过。
 * headerHeight 由调用方测量，用于给消息列表留出顶部内边距。
 */
@Composable
fun FloatingChatHeader(
        activeCharacterName: String,
        activeCharacterAvatarUri: String?,
        onCharacterClick: () -> Unit,
        onOpenDrawer: () -> Unit,
        onHeaderMeasured: (Dp) -> Unit,
        modifier: Modifier = Modifier
) {
        val density = LocalDensity.current
        val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val fadeColor = MaterialTheme.colorScheme.surface
        Box(modifier = modifier.fillMaxWidth()) {
                // 顶部柔化：不留硬边，约 60dp 缓下去
                Box(
                        modifier =
                                Modifier
                                        .fillMaxWidth()
                                        .height(statusBarHeight + 52.dp + 60.dp)
                                        .background(
                                                Brush.verticalGradient(
                                                        0f to fadeColor.copy(alpha = 0.92f),
                                                        0.55f to fadeColor.copy(alpha = 0.55f),
                                                        1f to Color.Transparent
                                                )
                                        )
                )
                Row(
                        modifier =
                                Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                        .onGloballyPositioned { c ->
                                                onHeaderMeasured(
                                                        with(density) { c.size.height.toDp() }
                                                )
                                        }
                                        .padding(start = 12.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                ) {
                        ChatHeader(
                                showChatHistorySelector = false,
                                onToggleChatHistorySelector = {},
                                modifier = Modifier.weight(1f),
                                activeCharacterName = activeCharacterName,
                                activeCharacterAvatarUri = activeCharacterAvatarUri,
                                onCharacterClick = onCharacterClick
                        )
                        HeaderBubble(
                                style = ChatHeaderStyle.bubbleStyle.value,
                                size = 38.dp,
                                onClick = onOpenDrawer
                        ) {
                                Icon(
                                        imageVector = Icons.Default.Menu,
                                        contentDescription = "侧栏",
                                        modifier = Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.onSurface
                                )
                        }
                }
        }
}
