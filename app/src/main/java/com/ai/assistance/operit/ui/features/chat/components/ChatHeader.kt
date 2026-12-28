package com.ai.assistance.operit.ui.features.chat.components

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.ai.assistance.operit.core.call.CallUiState
import com.ai.assistance.operit.data.model.ActivePrompt
import com.ai.assistance.operit.data.preferences.ActivePromptManager
import com.ai.assistance.operit.data.preferences.CharacterCardManager
import com.ai.assistance.operit.data.preferences.UserPreferencesManager
import kotlinx.coroutines.flow.flowOf

private const val CHAT_HEADER_CHARACTER_NAME_MAX_LENGTH = 12
private const val CHAT_HEADER_SIGNATURE_MAX_LENGTH = 16

private fun String.toChatHeaderName(maxLength: Int = CHAT_HEADER_CHARACTER_NAME_MAX_LENGTH): String {
        return if (length <= maxLength) this else take(maxLength) + "…"
}

/** 三条细横线，两头圆，不实心。 */
@Composable
fun MenuLines(color: Color, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier.size(width = 19.dp, height = 11.dp)) {
                val stroke = 1.7.dp.toPx()
                val gap = 4.0.dp.toPx()
                val cy = size.height / 2f
                listOf(cy - gap, cy, cy + gap).forEach { y ->
                        drawLine(
                                color = color,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = stroke,
                                cap = StrokeCap.Round
                        )
                }
        }
}

/**
 * 顶栏左边那一组：头像 + 名字 + 签名，全部浮在壁纸上。
 * 这一组没有背景色带、没有时间；整颗胶囊就是角色卡切换入口。
 */
private const val DEFAULT_STATUS_SYMBOL = ">⊗<"

/** 顶栏左边那一组：头像 + 名字 + 签名，全部浮在壁纸上。 */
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
        onCharacterClick: () -> Unit,
        onCharacterLongClick: (() -> Unit)? = null
) {
        val context = LocalContext.current
        ChatHeaderStyle.ensureLoaded(context)
        val bubbleStyle = ChatHeaderStyle.bubbleStyle.value
        val inCall by CallUiState.visible.collectAsState()
        val capsuleHeight = 46.dp
        val avatarSize = 34.dp
        val maxCapsuleWidth = (LocalConfiguration.current.screenWidthDp * 0.65f).dp

        // 签名：优先用当前角色卡的描述；没有描述就退回自己写的状态符号；通话中临时换成状态
        val cardManager = remember { CharacterCardManager.getInstance(context) }
        val activePromptManager = remember { ActivePromptManager.getInstance(context) }
        val activePrompt by activePromptManager.activePromptFlow.collectAsState(
                initial = ActivePrompt.CharacterCard(CharacterCardManager.DEFAULT_CHARACTER_CARD_ID)
        )
        val activeCardId = (activePrompt as? ActivePrompt.CharacterCard)?.id
        var cardDescription by remember { mutableStateOf("") }
        var cardName by remember { mutableStateOf("") }
        LaunchedEffect(activeCardId) {
                val loaded =
                        runCatching {
                                val id = activeCardId
                                if (id.isNullOrBlank()) null else cardManager.getCharacterCard(id)
                        }.getOrNull()
                cardDescription = loaded?.description.orEmpty()
                cardName = loaded?.name.orEmpty()
        }
        // 头像跟着活跃角色卡走，切换后立刻变
        val userPreferencesManager = remember { UserPreferencesManager.getInstance(context) }
        val avatarFlow =
                remember(activeCardId) {
                        val id = activeCardId
                        if (id.isNullOrBlank()) flowOf(null)
                        else userPreferencesManager.getAiAvatarForCharacterCardFlow(id)
                }
        val cardAvatarUri by avatarFlow.collectAsState(initial = null)
        val displayNameForCard =
                (cardName.ifBlank { activeCharacterName }).toChatHeaderName()
        val displayAvatarUri = cardAvatarUri ?: activeCharacterAvatarUri
        // 她自己写的状态符号（颜文字）优先；没改过才退回角色卡描述。
        // 以前是先看描述，导致她改完签名被描述盖住，改了等于没改。
        val customStatus = ChatHeaderStyle.statusText.value
        val hasCustomStatus =
                customStatus.isNotBlank() && customStatus != DEFAULT_STATUS_SYMBOL
        val signature =
                when {
                        inCall -> "通话中"
                        hasCustomStatus -> customStatus
                        cardDescription.isNotBlank() ->
                                cardDescription.trim().take(CHAT_HEADER_SIGNATURE_MAX_LENGTH)
                        else -> customStatus
                }
        var editingStatus by remember { mutableStateOf(false) }

        Row(
                modifier = modifier.height(capsuleHeight),
                verticalAlignment = Alignment.CenterVertically
        ) {
                HeaderCapsule(
                        style = bubbleStyle,
                        height = capsuleHeight,
                        maxWidth = maxCapsuleWidth,
                        onClick = onCharacterClick,
                        onLongClick = onCharacterLongClick
                ) {
                        // 头像贴着胶囊左边，和胶囊同心
                        Box(
                                modifier =
                                        Modifier.size(avatarSize)
                                                .clip(CircleShape)
                                                .background(
                                                        MaterialTheme.colorScheme.secondaryContainer
                                                                .copy(alpha = 0.6f)
                                                ),
                                contentAlignment = Alignment.Center
                        ) {
                                if (!displayAvatarUri.isNullOrBlank()) {
                                        Image(
                                                painter =
                                                        rememberAsyncImagePainter(
                                                                model = Uri.parse(displayAvatarUri)
                                                        ),
                                                contentDescription = "Character Avatar",
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                        )
                                } else {
                                        Icon(
                                                Icons.Rounded.Person,
                                                contentDescription = "Character Avatar",
                                                modifier = Modifier.size(24.dp)
                                        )
                                }
                        }

                        Spacer(modifier = Modifier.width(9.dp))

                        Column(verticalArrangement = Arrangement.Center) {
                                Text(
                                        text = displayNameForCard,
                                        fontSize = 15.sp,
                                        lineHeight = 17.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface
                                )
                                if (signature.isNotBlank()) {
                                        Text(
                                                text = signature,
                                                fontSize = 11.sp,
                                                lineHeight = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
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
        onCharacterLongClick: (() -> Unit)? = null,
        onOpenDrawer: () -> Unit,
        onHeaderMeasured: (Dp) -> Unit,
        modifier: Modifier = Modifier
) {
        val density = LocalDensity.current
        val rawInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        // 某些机型在这一层拿不到状态栏高度，退回一个安全的 30dp，避免浮标被状态栏压住
        val statusBarHeight = if (rawInset < 8.dp) 30.dp else rawInset
        val fadeColor = MaterialTheme.colorScheme.surface
        Box(modifier = modifier.fillMaxWidth()) {
                // 顶部柔化：不留硬边，约 60dp 缓下去
                Box(
                        modifier =
                                Modifier
                                        .fillMaxWidth()
                                        .height(statusBarHeight + 76.dp + 60.dp)
                                        .background(
                                                Brush.verticalGradient(
                                                        0f to fadeColor.copy(alpha = 0.92f),
                                                        0.55f to fadeColor.copy(alpha = 0.5f),
                                                        1f to Color.Transparent
                                                )
                                        )
                )
                Row(
                        modifier =
                                Modifier
                                        .fillMaxWidth()
                                        .padding(top = statusBarHeight + 8.dp)
                                        .onGloballyPositioned { c ->
                                                onHeaderMeasured(
                                                        with(density) { c.size.height.toDp() }
                                                )
                                        }
                                        .padding(start = 14.dp, end = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                ) {
                        ChatHeader(
                                showChatHistorySelector = false,
                                onToggleChatHistorySelector = {},
                                modifier = Modifier.weight(1f),
                                activeCharacterName = activeCharacterName,
                                activeCharacterAvatarUri = activeCharacterAvatarUri,
                                onCharacterClick = onCharacterClick,
                                onCharacterLongClick = onCharacterLongClick
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        // 两块都是胶囊，同高同材质
                        HeaderPill(
                                style = ChatHeaderStyle.bubbleStyle.value,
                                width = 58.dp,
                                height = 46.dp,
                                onClick = onOpenDrawer
                        ) {
                                MenuLines(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f))
                        }
                }
        }
}
