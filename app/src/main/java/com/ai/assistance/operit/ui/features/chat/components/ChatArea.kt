package com.ai.assistance.operit.ui.features.chat.components

import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.ai.assistance.operit.ui.features.chat.components.pet.PetController
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import com.ai.assistance.operit.data.preferences.AiReadReceiptPrefs
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ai.assistance.operit.R
import com.ai.assistance.operit.data.model.AiReference
import com.ai.assistance.operit.data.model.ChatMessage
import com.ai.assistance.operit.data.model.ChatMessageDisplayMode
import com.ai.assistance.operit.data.model.ChatMessageLocatorPreview

import androidx.compose.ui.window.PopupProperties

import androidx.compose.material.icons.filled.AutoFixHigh

import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.ui.draw.alpha
import com.ai.assistance.operit.api.chat.llmprovider.MediaLinkParser
import com.ai.assistance.operit.plugins.chatmessage.ChatMessageMenuDialogRequest
import com.ai.assistance.operit.plugins.chatmessage.ChatMessageMenuItemDefinition
import com.ai.assistance.operit.plugins.chatmessage.ChatMessageMenuItemParams
import com.ai.assistance.operit.plugins.chatmessage.ChatMessageMenuItemRegistry
import com.ai.assistance.operit.ui.common.composedsl.ToolPkgComposeDslDialogHost
import com.ai.assistance.operit.ui.common.icons.MaterialIconNameResolver
import com.ai.assistance.operit.ui.common.markdown.markdownToPlainTextForCopy
import com.ai.assistance.operit.ui.features.chat.components.style.cursor.CursorStyleChatMessage
import com.ai.assistance.operit.ui.features.chat.components.style.bubble.BubbleImageStyleConfig
import com.ai.assistance.operit.ui.features.chat.components.style.bubble.BubbleStyleChatMessage
import com.ai.assistance.operit.ui.theme.LocalThemePreferenceSnapshot
import com.ai.assistance.operit.util.AppLogger
import com.ai.assistance.operit.util.ChatMarkupRegex
import com.ai.assistance.operit.util.LatexMathMlConverter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 清理复制文本中的内部标记，保留Markdown格式和纯文本内容
 */
internal fun cleanMessageContentForCopy(content: String): String {
    return content
        // Provider元数据必须保留在消息中供后续轮次使用，但不能暴露在复制内容中
        .let(ChatMarkupRegex::removeGeminiThoughtSignatureMeta)
        .let(ChatMarkupRegex::removeOpenAiResponsesProtocolMeta)
        // 移除状态标签
        .replace(ChatMarkupRegex.statusTag, "")
        .replace(ChatMarkupRegex.statusSelfClosingTag, "")
        // 移除思考标签（包括 <think> 和 <thinking>）
        .replace(ChatMarkupRegex.thinkTag, "")
        .replace(ChatMarkupRegex.thinkSelfClosingTag, "")
        // 移除搜索来源标签
        .replace(ChatMarkupRegex.searchTag, "")
        .replace(ChatMarkupRegex.searchSelfClosingTag, "")
        // 移除工具标签
        .replace(ChatMarkupRegex.toolTag, "")
        .replace(ChatMarkupRegex.toolSelfClosingTag, "")
        // 移除工具结果标签
        .replace(ChatMarkupRegex.toolResultTag, "")
        .replace(ChatMarkupRegex.toolResultSelfClosingTag, "")
        // 移除emotion标签
        .replace(ChatMarkupRegex.emotionTag, "")
        // 移除附件与工作区上下文
        .replace(ChatMarkupRegex.workspaceAttachmentTag, "")
        .replace(ChatMarkupRegex.attachmentTag, "")
        .replace(ChatMarkupRegex.attachmentSelfClosingTag, "")
        // 移除多媒体链接标签
        .let(MediaLinkParser::removeImageLinks)
        .let(MediaLinkParser::removeMediaLinks)
        .trim()
}

/** 保留结构化标记用于复制，同时移除供应商协议元数据。 */
internal fun cleanMessageContentForXmlCopy(content: String): String {
    return content
        .let(ChatMarkupRegex::removeGeminiThoughtSignatureMeta)
        .let(ChatMarkupRegex::removeOpenAiResponsesProtocolMeta)
        .trim()
}

internal data class MessageCopyContent(
    val markdownSource: String,
    val xmlSource: String,
)

internal suspend fun buildSelectedMessagesPlainText(
    messages: List<ChatMessage>,
    markdownToPlainText: suspend (String) -> String,
): String {
    return messages
        .filter { message -> message.sender == "user" || message.sender == "ai" }
        .filterNot(::isHiddenUserPlaceholder)
        .mapNotNull { message ->
            markdownToPlainText(cleanMessageContentForCopy(message.content))
                .trim()
                .takeIf(String::isNotEmpty)
        }
        .joinToString("\n\n")
}

private fun isHiddenUserPlaceholder(message: ChatMessage): Boolean {
    return message.sender == "user" &&
        message.displayMode == ChatMessageDisplayMode.HIDDEN_PLACEHOLDER
}

enum class ChatStyle {
    CURSOR,
    BUBBLE
}

@Composable
fun ChatArea(
    chatHistory: List<ChatMessage>,
    currentChatId: String,
    scrollState: ScrollState,
    aiReferences: List<AiReference> = emptyList(),
    isLoading: Boolean,
    enableDialogs: Boolean = true,
    userMessageColor: Color,
    aiMessageColor: Color,
    userTextColor: Color,
    aiTextColor: Color,
    systemMessageColor: Color,
    systemTextColor: Color,
    thinkingBackgroundColor: Color,
    thinkingTextColor: Color,
    hasBackgroundImage: Boolean = false,
    modifier: Modifier = Modifier,
    onSelectMessageToEdit: ((Int, ChatMessage, String) -> Unit)? = null,
    onCopyMessage: ((ChatMessage) -> Unit)? = null,
    onDeleteMessage: ((Int) -> Unit)? = null,
    onDeleteCurrentMessageVariant: ((Int) -> Unit)? = null,
    onDeleteMessagesFrom: ((Int) -> Unit)? = null,
    onRollbackToMessage: ((Int) -> Unit)? = null, // 回滚到指定消息的回调
    onRegenerateMessage: ((Int) -> Unit)? = null,
    onSwitchMessageVariant: ((Int, Int) -> Unit)? = null,
    onSpeakMessage: ((String) -> Unit)? = null, // 添加朗读回调参数
    onAutoReadMessage: ((String) -> Unit)? = null, // 添加自动朗读回调参数
    onReplyToMessage: ((ChatMessage) -> Unit)? = null, // 添加回复回调参数
    onToggleFavoriteMessage: ((Long, Boolean) -> Unit)? = null,
    onCreateBranch: ((Long) -> Unit)? = null, // 添加创建分支回调参数
    onInsertSummary: ((ChatMessage) -> Unit)? = null, // 添加插入总结回调参数
    onAppendPat: ((String) -> Unit)? = null, // 双击 AI 头像＝拍一拍
    onMentionRoleFromAvatar: ((String) -> Unit)? = null, // 长按角色头像提及
    autoScrollToBottom: Boolean = true,
    onAutoScrollToBottomChange: ((Boolean) -> Unit)? = null,
    hasOlderDisplayHistory: Boolean = false,
    hasNewerDisplayHistory: Boolean = false,
    isLoadingDisplayWindow: Boolean = false,
    onLoadOlderDisplayWindow: (() -> Unit)? = null,
    onLoadNewerDisplayWindow: (() -> Unit)? = null,
    onShowLatestDisplayWindow: (() -> Unit)? = null,
    loadMessageLocatorEntries: (suspend (String, String) -> List<ChatMessageLocatorPreview>)? = null,
    onRevealMessageForLocator: (suspend (Long) -> Boolean)? = null,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    chatStyle: ChatStyle = ChatStyle.CURSOR, // 新增参数，默认为CURSOR风格
    cursorUserBubbleLiquidGlass: Boolean = false,
    cursorUserBubbleWaterGlass: Boolean = false,
    bubbleUserBubbleLiquidGlass: Boolean = false,
    bubbleUserBubbleWaterGlass: Boolean = false,
    bubbleAiBubbleLiquidGlass: Boolean = false,
    bubbleAiBubbleWaterGlass: Boolean = false,
    isMultiSelectMode: Boolean = false, // 是否处于多选模式
    selectedMessageIndices: Set<Int> = emptySet(), // 已选中的消息索引集合
    onToggleMultiSelectMode: ((Int?) -> Unit)? = null, // 切换多选模式的回调，可传入要初始选中的消息索引
    onToggleMessageSelection: ((Int) -> Unit)? = null, // 切换消息选中状态的回调
    horizontalPadding: Dp = 16.dp, // 水平内边距，可自定义
    bubbleUserImageStyle: BubbleImageStyleConfig? = null,
    bubbleAiImageStyle: BubbleImageStyleConfig? = null,
    bubbleUserRoundedCornersEnabled: Boolean = true,
    bubbleAiRoundedCornersEnabled: Boolean = true,
    bubbleUserContentPaddingLeft: Float = 12f,
    bubbleUserContentPaddingRight: Float = 12f,
    bubbleAiContentPaddingLeft: Float = 12f,
    bubbleAiContentPaddingRight: Float = 12f,
    showChatFloatingDotsAnimation: Boolean = true,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val themeSnapshot = LocalThemePreferenceSnapshot.current
    val showMessageTokenStats = themeSnapshot.showMessageTokenStats
    val showMessageTimingStats = themeSnapshot.showMessageTimingStats
    val showMessageTokenSpeed = themeSnapshot.showMessageTokenSpeed
    val showMessageTimestamp = themeSnapshot.showMessageTimestamp
    val showAvatarEveryMessage = themeSnapshot.bubbleAvatarEveryMessage
    var viewportHeightPx by remember { mutableStateOf(0) }
    val messageAnchors = remember(currentChatId) { mutableStateMapOf<Long, ChatScrollMessageAnchor>() }
    var pendingJumpToMessageTimestamp by remember(currentChatId) { mutableStateOf<Long?>(null) }
    // true = pending jump was scheduled by streaming auto-follow (not by an explicit user jump)
    var pendingJumpIsAutoFollow by remember(currentChatId) { mutableStateOf(false) }
    val isUserDragging by scrollState.interactionSource.collectIsDraggedAsState()
    val latestAutoScrollToBottom by rememberUpdatedState(autoScrollToBottom)
    LaunchedEffect(isUserDragging) {
        // A drag gesture always wins over a queued auto-follow jump; otherwise the queued
        // jump fires right after the finger is lifted and snaps the list back to bottom.
        if (isUserDragging && pendingJumpIsAutoFollow) {
            pendingJumpToMessageTimestamp = null
            pendingJumpIsAutoFollow = false
        }
    }
    val lastMessage = chatHistory.lastOrNull()
    val pendingTargetAnchor =
        pendingJumpToMessageTimestamp?.let { targetTimestamp -> messageAnchors[targetTimestamp] }
    var hasLastAiMessageStartedStreaming by remember(lastMessage?.timestamp) {
        mutableStateOf(lastMessage?.run { sender == "ai" && content.isNotBlank() } == true)
    }

    val messagesCount = chatHistory.size
    LaunchedEffect(currentChatId, chatHistory.isEmpty()) {
        if (chatHistory.isEmpty()) {
            pendingJumpToMessageTimestamp = null
            pendingJumpIsAutoFollow = false
        }
    }

    val lastMessageContentLength = lastMessage?.content?.length
    LaunchedEffect(
        autoScrollToBottom,
        messagesCount,
        hasNewerDisplayHistory,
        isLoadingDisplayWindow,
        lastMessageContentLength,
    ) {
        if (
            autoScrollToBottom &&
                hasNewerDisplayHistory &&
                !isLoadingDisplayWindow &&
                onShowLatestDisplayWindow != null
        ) {
            onShowLatestDisplayWindow.invoke()
        } else if (autoScrollToBottom && messagesCount > 0 && !isUserDragging) {
            pendingJumpIsAutoFollow = true
            pendingJumpToMessageTimestamp = lastMessage?.timestamp
        }
    }

    LaunchedEffect(
        pendingJumpToMessageTimestamp,
        messagesCount,
        chatHistory.firstOrNull()?.timestamp,
        chatHistory.lastOrNull()?.timestamp,
        pendingTargetAnchor,
        scrollState.maxValue,
    ) {
        val targetTimestamp = pendingJumpToMessageTimestamp ?: return@LaunchedEffect
        val targetIndex = chatHistory.indexOfFirst { it.timestamp == targetTimestamp }
        if (targetIndex < 0) {
            return@LaunchedEffect
        }

        val targetAnchor = pendingTargetAnchor ?: return@LaunchedEffect
        if (pendingJumpIsAutoFollow) {
            if (!latestAutoScrollToBottom || isUserDragging) {
                // User scrolled away (or is holding the list): drop the stale follow jump
                pendingJumpToMessageTimestamp = null
                pendingJumpIsAutoFollow = false
                return@LaunchedEffect
            }
        } else {
            val isActualLatestMessage =
                targetIndex == messagesCount - 1 && !hasNewerDisplayHistory
            onAutoScrollToBottomChange?.invoke(isActualLatestMessage)
        }

        if (targetIndex == messagesCount - 1) {
            scrollState.animateScrollTo(scrollState.maxValue)
        } else {
            val targetOffset =
                targetAnchor.absoluteTopPx.roundToInt().coerceIn(0, scrollState.maxValue)
            scrollState.animateScrollTo(targetOffset)
        }
        pendingJumpToMessageTimestamp = null
        pendingJumpIsAutoFollow = false
    }

    LaunchedEffect(lastMessage?.timestamp, lastMessage?.contentStream) {
        val lastAiMessageHasStaticContent =
            lastMessage?.let { it.sender == "ai" && it.content.isNotBlank() } == true
        hasLastAiMessageStartedStreaming = lastAiMessageHasStaticContent

        val shouldAwaitFirstChunk =
            lastMessage?.let {
                it.sender == "ai" && it.content.isBlank() && it.contentStream != null
            } == true
        val stream = lastMessage?.contentStream

        if (!lastAiMessageHasStaticContent && shouldAwaitFirstChunk && stream != null) {
            stream.collect { chunk ->
                if (!hasLastAiMessageStartedStreaming && chunk.isNotEmpty()) {
                    hasLastAiMessageStartedStreaming = true
                }
            }
        }
    }

    LaunchedEffect(
        messagesCount,
        chatHistory.firstOrNull()?.timestamp,
        chatHistory.lastOrNull()?.timestamp,
    ) {
        val visibleTimestamps = chatHistory.mapTo(mutableSetOf()) { it.timestamp }
        messageAnchors.keys
            .toList()
            .filterNot { it in visibleTimestamps }
            .forEach(messageAnchors::remove)
    }

    val isLatestMessageVisible = messagesCount > 0 && !hasNewerDisplayHistory
    val showLoadingIndicator =
        isLatestMessageVisible &&
            isLoading &&
            (
                lastMessage?.sender == "user" ||
                    lastMessage?.let {
                        it.sender == "ai" &&
                            it.content.isBlank() &&
                            !hasLastAiMessageStartedStreaming
                    } == true
            )
    val shouldHideLastAiMessage =
        isLatestMessageVisible &&
            showLoadingIndicator &&
            chatStyle == ChatStyle.BUBBLE &&
            lastMessage?.sender == "ai"
    Box(
        modifier =
            modifier
                .background(Color.Transparent)
                .onGloballyPositioned { coordinates ->
                    viewportHeightPx = coordinates.size.height
                },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding)
                    .verticalScroll(scrollState)
                    .background(Color.Transparent)
                    .padding(top = topPadding, bottom = bottomPadding),
        ) {
            if (hasOlderDisplayHistory) {
                Text(
                    text = stringResource(id = R.string.load_more_history),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                onAutoScrollToBottomChange?.invoke(false)
                                if (!isLoadingDisplayWindow) {
                                    onLoadOlderDisplayWindow?.invoke()
                                }
                            }
                            .padding(vertical = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            val timestampKeyOccurrences = mutableMapOf<Long, Int>()
            val latestAiTimestmp =
                chatHistory.lastOrNull { it.sender == "ai" && !it.content.trimStart().startsWith("[[pat") }?.timestamp
                    ?: 0L
            val latestAiIndex = chatHistory.indexOfLast { it.sender == "ai" }
            val contextForRead = LocalContext.current
            var aiReadTs by remember(currentChatId) {
                mutableStateOf(AiReadReceiptPrefs.lastRead(contextForRead, currentChatId))
            }
            LaunchedEffect(currentChatId, latestAiTimestmp) {
                if (latestAiTimestmp > aiReadTs) {
                    AiReadReceiptPrefs.markRead(contextForRead, currentChatId, latestAiTimestmp)
                    aiReadTs = latestAiTimestmp
                }
            }
            val lastUserMessageIndex = chatHistory.indexOfLast { it.sender == "user" }
            val patActorName =
                chatHistory.lastOrNull { it.sender == "ai" && it.roleName.isNotBlank() }?.roleName
                    ?: "他"
            chatHistory.forEachIndexed { actualIndex, message ->
                // 摘要以前被整条跳过，手动插入的也一起消失了。
                // 现在渲染成一行可折叠的卡片：默认不占地方，想看的时候点开就是全文。
                // 自主回合的提示词不是她说的话，不显示
                if (message.sender == "user" &&
                    message.displayMode == ChatMessageDisplayMode.HIDDEN_PLACEHOLDER &&
                    message.content.contains("<autonomy>", ignoreCase = true)
                ) {
                    return@forEachIndexed
                }
                // 它自己决定这一次什么都不说
                if (message.sender == "ai") {
                    val whole = message.content.trim()
                    if (SilentMarkup.matchEntire(whole) != null ||
                        NextMarkup.matchEntire(whole) != null
                    ) {
                        return@forEachIndexed
                    }
                }
                if (message.sender == "summary") {
                    var summaryExpanded by remember(message.timestamp) { mutableStateOf(false) }
                    val summaryLabelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                    Column(
                            modifier =
                                    Modifier.fillMaxWidth()
                                            .padding(vertical = 10.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(
                                                    MaterialTheme.colorScheme.surface.copy(
                                                            alpha = 0.55f
                                                    )
                                            )
                    ) {
                        Row(
                                modifier =
                                        Modifier.fillMaxWidth()
                                                .clickable { summaryExpanded = !summaryExpanded }
                                                .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                    imageVector = Icons.Default.Summarize,
                                    contentDescription = null,
                                    tint = summaryLabelColor,
                                    modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                    text = "对话摘要",
                                    fontSize = 12.sp,
                                    color = summaryLabelColor
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                    text = if (summaryExpanded) "收起" else "展开",
                                    fontSize = 11.sp,
                                    color = summaryLabelColor.copy(alpha = 0.7f)
                            )
                        }
                        if (summaryExpanded) {
                            Text(
                                    text = message.content,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp)
                            )
                        }
                    }
                    return@forEachIndexed
                }
                val prevEmptyPat = chatHistory.getOrNull(actualIndex - 1)?.let { isEmptyPatMessage(it) } ?: false

                // 她双击他头像拍的：整条只有 [[patback:后缀]] 时渲染成居中的一行
                val patBackWholeMatch =
                    PatBackLenientMarkup.matchEntire(message.content.trim())
                if (message.sender == "ai" && patBackWholeMatch != null) {
                    val suffix = patBackWholeMatch.groupValues[1].trim()
                    if (suffix.isEmpty() && prevEmptyPat) return@forEachIndexed
                    Text(
                        text =
                            if (suffix.isEmpty()) "你 拍了拍" + patActorName else "你 " + suffix,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                        textAlign = TextAlign.Center,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp, horizontal = 12.dp),
                    )
                    return@forEachIndexed
                }
                // 拍一拍：整条消息就是一个 [[pat:后缀]] 标记时，渲染成居中的一行，不画气泡
                val patWholeMatch = PatLenientMarkup.matchEntire(message.content.trim())
                if (message.sender == "ai" && patWholeMatch != null) {
                    val suffix = patWholeMatch.groupValues[1].trim()
                    if (suffix.isEmpty() && prevEmptyPat) return@forEachIndexed
                    Text(
                        text =
                            patActorName +
                                if (suffix.isEmpty()) " 拍了拍你" else " " + suffix,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                        textAlign = TextAlign.Center,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp, horizontal = 12.dp),
                    )
                    return@forEachIndexed
                }

                val isLastAiMessage = actualIndex == messagesCount - 1 && message.sender == "ai"
                val shouldHide = shouldHideLastAiMessage && isLastAiMessage
                val timestampKeyOccurrence = timestampKeyOccurrences[message.timestamp] ?: 0
                timestampKeyOccurrences[message.timestamp] = timestampKeyOccurrence + 1

                // 同一轮的 waifu 分段消息共享 sentAt，按"显示组"合并：
                // 组内只在首条显示头像与角色名，只在组末显示时间/统计信息
                val prevMessage = chatHistory.getOrNull(actualIndex - 1)
                val nextMessage = chatHistory.getOrNull(actualIndex + 1)
                val isGroupStart =
                    prevMessage == null || !isSameDisplayGroup(prevMessage, message)

                // 连续的工具调用合成一个状态块，只由这一串的第一条渲染
                val isToolStep = message.sender == "ai" && isToolStepMessage(message.content)
                if (isToolStep && prevMessage != null && isToolStepMessage(prevMessage.content)) {
                    return@forEachIndexed
                }
                var renderMessage =
                    if (isToolStep) message.copy(content = mergedToolStepContent(chatHistory, actualIndex))
                    else message
                // 首尾的空行会让气泡之间凭空拉开一大段，渲染前先切掉
                renderMessage = renderMessage.copy(content = renderMessage.content.trim('\n'))

                // 拍一拍、下次时间这类标记不许和正文或表情包挤在同一个气泡里
                var patLine: String? = null
                if (renderMessage.sender == "ai") {
                    val whole = renderMessage.content
                    val backHit = PatBackLenientMarkup.find(whole)
                    if (backHit != null) {
                        val suffix = backHit.groupValues[1].trim()
                        patLine =
                            if (suffix.isEmpty()) "你 拍了拍" + patActorName else "你 " + suffix
                        val rest = whole.removeRange(backHit.range).trim()
                        renderMessage = renderMessage.copy(content = rest)
                        if (rest.isEmpty()) {
                            Text(
                                text = patLine!!,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                                textAlign = TextAlign.Center,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp, horizontal = 12.dp),
                            )
                            return@forEachIndexed
                        }
                    }
                    val hit = PatLenientMarkup.find(renderMessage.content)
                    if (hit != null) {
                        val suffix = hit.groupValues[1].trim()
                        patLine =
                            patActorName +
                                if (suffix.isEmpty()) " 拍了拍你" else " " + suffix
                        val rest = whole.removeRange(hit.range).trim()
                        renderMessage = renderMessage.copy(content = rest)
                        if (rest.isEmpty()) {
                            Text(
                                text = patLine!!,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                                textAlign = TextAlign.Center,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp, horizontal = 12.dp),
                            )
                            return@forEachIndexed
                        }
                    }
                    val strippedNext =
                        renderMessage.content
                            .replace(NextMarkup, "")
                            .replace(SilentMarkup, "")
                            .replace(DayMarkup, "")
                            .trim()
                    if (strippedNext != renderMessage.content) {
                        renderMessage = renderMessage.copy(content = strippedNext)
                    }
                }

                val isGroupEnd =
                    nextMessage == null || !isSameDisplayGroup(message, nextMessage)

                // 正文每条都带头像；思考摘要和工具调用这两类内联行不带头像
                val isThinkOnlyNow =
                    message.sender == "ai" &&
                        message.content.trimStart().startsWith("<think", ignoreCase = true)
                val isInlineRow = isToolStep || isThinkOnlyNow
                val fromUserRequest = prevMessage?.sender == "user"
                // 一组的第一条常常是思考/工具行（不带头像），头像要落在这一组的第一条正文上                // 头像要落在这一组的「第一条正文」上：往前扫同组消息，
                // 只要前面出现过正文就说明已经有头像了；前面全是思考/工具行则这里就是第一条正文
                var hasTextBefore = false
                var k = actualIndex - 1
                while (k >= 0) {
                    val prev = chatHistory[k]
                    if (prev.sender != "ai" || !isSameDisplayGroup(prev, message)) break
                    val prevInline =
                        isToolStepMessage(prev.content) ||
                            prev.content.trimStart().startsWith("<think", ignoreCase = true)
                    if (!prevInline) {
                        hasTextBefore = true
                        break
                    }
                    k--
                }
                val isFirstTextInGroup = !hasTextBefore
                val showAiAvatarHere =
                    // 开了「每条消息都显示头像」就每条都带，工具行、思考行也不例外
                    if (showAvatarEveryMessage) true
                    else isFirstTextInGroup && !isInlineRow

                // 同一轮里不再重复打时间：只有下一条隔了两分钟以上才显示
                val showTimestampHere =
                    isGroupEnd &&
                        (
                            nextMessage == null ||
                                nextMessage.sentAt <= 0L ||
                                message.sentAt <= 0L ||
                                nextMessage.sentAt - message.sentAt >= 120_000L
                        )

                val displayMessage =
                    if (message.sender == "ai") {
                        val cleaned =
                            PetController.stripMarkers(
                                message.content.replace("<!--SUMMARY-->", "").trimEnd()
                            )
                        val withoutPat =
                            cleaned
                                .replace(PatMarkup, "")
                                .replace(NextMarkup, "")
                                .replace(SilentMarkup, "")
                            .replace(DayMarkup, "")
                                .trim()
                        if (withoutPat != message.content) message.copy(content = withoutPat) else message
                    } else {
                        message
                    }

                // 模型写 <pet:happy/> 这类标记时，让桌宠动一下/说一句（每条消息只处理一次）
                // 他写 [[day:...]] 记日子时顺手落库（渲染时这个标记会被抹掉）
                if (message.sender == "ai" && message.content.contains("[[day", ignoreCase = true)) {
                    LaunchedEffect(message.timestamp, message.content.length) {
                        com.ai.assistance.operit.data.preferences.SpecialDayMarkup.apply(
                            com.ai.assistance.operit.data.preferences.SpecialDayPreferences
                                .getInstance(contextForRead),
                            message.content
                        )
                    }
                }

                if (message.sender == "ai" && message.content.contains("<pet:", ignoreCase = true)) {
                    LaunchedEffect(message.timestamp, message.content.length) {
                        PetController.consumeMarkers(message.content)
                    }
                }

                key(message.timestamp, timestampKeyOccurrence) {
                    Box(
                        modifier =
                            Modifier.onGloballyPositioned { coordinates ->
                                messageAnchors[message.timestamp] =
                                    ChatScrollMessageAnchor(
                                        absoluteTopPx = coordinates.positionInParent().y,
                                        heightPx = coordinates.size.height,
                                    )
                            },
                    ) {
                        val userReadState =
                            if (message.sender == "user" && actualIndex == lastUserMessageIndex) {
                                val replied =
                                    chatHistory.subList(actualIndex + 1, chatHistory.size)
                                        .any { it.sender == "ai" }
                                if (replied) "已读" else "未读"
                            } else {
                                null
                            }
                        MessageItem(
                            aiReadState =
                                if (message.sender == "ai" &&
                                    actualIndex == latestAiIndex
                                ) {
                                    if (message.timestamp <= aiReadTs) "已读" else "未读"
                                } else {
                                    null
                                },
                            userReadState = userReadState,
                            aiPatLine = patLine,
                            index = actualIndex,
                            currentChatId = currentChatId,
                            message = renderMessage,
                            enableDialogs = enableDialogs,
                            userMessageColor = userMessageColor,
                            aiMessageColor = aiMessageColor,
                            userTextColor = userTextColor,
                            aiTextColor = aiTextColor,
                            systemMessageColor = systemMessageColor,
                            systemTextColor = systemTextColor,
                            thinkingBackgroundColor = thinkingBackgroundColor,
                            thinkingTextColor = thinkingTextColor,
                            onSelectMessageToEdit = onSelectMessageToEdit,
                            onCopyMessage = onCopyMessage,
                            onDeleteMessage = onDeleteMessage,
                            onDeleteCurrentMessageVariant = onDeleteCurrentMessageVariant,
                            onDeleteMessagesFrom = onDeleteMessagesFrom,
                            onRollbackToMessage = onRollbackToMessage,
                            onRegenerateMessage = onRegenerateMessage,
                            onSwitchMessageVariant = onSwitchMessageVariant,
                            onSpeakMessage = onSpeakMessage,
                            onReplyToMessage = onReplyToMessage,
                            onToggleFavoriteMessage = onToggleFavoriteMessage,
                            onCreateBranch = onCreateBranch,
                            onInsertSummary = onInsertSummary,
                            onAppendPat = onAppendPat,
                            onMentionRoleFromAvatar = onMentionRoleFromAvatar,
                            chatStyle = chatStyle,
                            showMessageTokenStats = showMessageTokenStats,
                            showMessageTimingStats = showMessageTimingStats,
                            showMessageTokenSpeed = showMessageTokenSpeed,
                            showMessageTimestamp = showMessageTimestamp && showTimestampHere,
                            cursorUserBubbleLiquidGlass = cursorUserBubbleLiquidGlass,
                            cursorUserBubbleWaterGlass = cursorUserBubbleWaterGlass,
                            bubbleUserBubbleLiquidGlass = bubbleUserBubbleLiquidGlass,
                            bubbleUserBubbleWaterGlass = bubbleUserBubbleWaterGlass,
                            bubbleAiBubbleLiquidGlass = bubbleAiBubbleLiquidGlass,
                            bubbleAiBubbleWaterGlass = bubbleAiBubbleWaterGlass,
                            isHidden = shouldHide,
                            isMultiSelectMode = isMultiSelectMode,
                            isSelected = selectedMessageIndices.contains(actualIndex),
                            onToggleSelection = { onToggleMessageSelection?.invoke(actualIndex) },
                            onToggleMultiSelectMode = onToggleMultiSelectMode,
                            messageIndex = actualIndex,
                            bubbleUserImageStyle = bubbleUserImageStyle,
                            bubbleAiImageStyle = bubbleAiImageStyle,
                            bubbleUserRoundedCornersEnabled = bubbleUserRoundedCornersEnabled,
                            bubbleAiRoundedCornersEnabled = bubbleAiRoundedCornersEnabled,
                            bubbleUserContentPaddingLeft = bubbleUserContentPaddingLeft,
                            bubbleUserContentPaddingRight = bubbleUserContentPaddingRight,
                            bubbleAiContentPaddingLeft = bubbleAiContentPaddingLeft,
                            bubbleAiContentPaddingRight = bubbleAiContentPaddingRight,
                            isGroupStart = isGroupStart,
                            isGroupEnd = isGroupEnd,
                            showAiAvatar = showAiAvatarHere,
                            showAiName = isFirstTextInGroup,
                            showInlineRoleName = isGroupStart,
                            avatarEveryMessage = showAvatarEveryMessage,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (isGroupEnd) 14.dp else 3.dp))
            }

            if (hasNewerDisplayHistory) {
                Text(
                    text = stringResource(id = R.string.load_newer_history),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (!isLoadingDisplayWindow) {
                                    onLoadNewerDisplayWindow?.invoke()
                                }
                            }
                            .padding(vertical = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            if (showLoadingIndicator) {
                when (chatStyle) {
                    ChatStyle.BUBBLE -> {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 0.dp)
                                    .offset(y = (-24).dp),
                        ) {
                            Box(modifier = Modifier.padding(start = 16.dp)) {
                                if (showChatFloatingDotsAnimation) {
                                    LoadingDotsIndicator(aiTextColor)
                                }
                            }
                        }
                    }

                    ChatStyle.CURSOR -> {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 0.dp),
                        ) {
                            Box(modifier = Modifier.padding(start = 16.dp)) {
                                if (showChatFloatingDotsAnimation) {
                                    LoadingDotsIndicator(aiTextColor)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        ChatScrollNavigator(
            chatHistory = chatHistory,
            currentChatId = currentChatId,
            scrollState = scrollState,
            messageAnchors = messageAnchors,
            viewportHeightPx = viewportHeightPx,
            autoScrollToBottom = autoScrollToBottom,
            hasNewerDisplayHistory = hasNewerDisplayHistory,
            loadLocatorEntries = loadMessageLocatorEntries,
            onRequestLatestMessages = onShowLatestDisplayWindow,
            onAutoScrollToBottomChange = onAutoScrollToBottomChange,
            onToggleFavoriteMessage = onToggleFavoriteMessage,
            onJumpToMessageTimestamp = { targetTimestamp ->
                pendingJumpIsAutoFollow = false
                pendingJumpToMessageTimestamp = targetTimestamp
                val targetIndex = chatHistory.indexOfFirst { it.timestamp == targetTimestamp }
                if (targetIndex >= 0) {
                    val isActualLatestMessage =
                        targetIndex == messagesCount - 1 && !hasNewerDisplayHistory
                    onAutoScrollToBottomChange?.invoke(isActualLatestMessage)
                } else if (onRevealMessageForLocator != null) {
                    onAutoScrollToBottomChange?.invoke(false)
                    coroutineScope.launch {
                        val didReveal = onRevealMessageForLocator.invoke(targetTimestamp)
                        if (
                            !didReveal &&
                            pendingJumpToMessageTimestamp == targetTimestamp &&
                            chatHistory.none { it.timestamp == targetTimestamp }
                        ) {
                            pendingJumpToMessageTimestamp = null
                        }
                    }
                } else {
                    pendingJumpToMessageTimestamp = null
                }
            },
            onJumpToMessage = { targetIndex ->
                chatHistory.getOrNull(targetIndex)?.let { targetMessage ->
                    val isActualLatestMessage =
                        targetIndex == messagesCount - 1 && !hasNewerDisplayHistory
                    onAutoScrollToBottomChange?.invoke(isActualLatestMessage)
                    pendingJumpIsAutoFollow = false
                    pendingJumpToMessageTimestamp = targetMessage.timestamp
                }
            },
            modifier =
                Modifier
                    .align(Alignment.CenterEnd)
                    .offset(y = (-56).dp)
                    .padding(end = 10.dp),
        )
    }
}

/** 单个消息项组件 将消息渲染逻辑提取到单独的组件，减少重组范围 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageItem(
    userReadState: String? = null,
    aiReadState: String? = null,
    aiPatLine: String? = null,
    index: Int,
    currentChatId: String,
    message: ChatMessage,
    enableDialogs: Boolean,
    userMessageColor: Color,
    aiMessageColor: Color,
    userTextColor: Color,
    aiTextColor: Color,
    systemMessageColor: Color,
    systemTextColor: Color,
    thinkingBackgroundColor: Color,
    thinkingTextColor: Color,
    onSelectMessageToEdit: ((Int, ChatMessage, String) -> Unit)?,
    onCopyMessage: ((ChatMessage) -> Unit)?,
    onDeleteMessage: ((Int) -> Unit)?,
    onDeleteCurrentMessageVariant: ((Int) -> Unit)?,
    onDeleteMessagesFrom: ((Int) -> Unit)?,
    onRollbackToMessage: ((Int) -> Unit)? = null, // 回滚到指定消息的回调
    onRegenerateMessage: ((Int) -> Unit)? = null,
    onSwitchMessageVariant: ((Int, Int) -> Unit)? = null,
    onSpeakMessage: ((String) -> Unit)? = null, // 添加朗读回调
    onReplyToMessage: ((ChatMessage) -> Unit)? = null, // 添加回复回调
    onToggleFavoriteMessage: ((Long, Boolean) -> Unit)? = null,
    onCreateBranch: ((Long) -> Unit)? = null, // 添加创建分支回调
    onInsertSummary: ((ChatMessage) -> Unit)? = null, // 添加插入总结回调
    onAppendPat: ((String) -> Unit)? = null, // 双击 AI 头像＝拍一拍
    onMentionRoleFromAvatar: ((String) -> Unit)? = null, // 长按角色头像提及
    chatStyle: ChatStyle, // 新增参数
    showMessageTokenStats: Boolean = false,
    showMessageTimingStats: Boolean = false,
    showMessageTokenSpeed: Boolean = false,
    showMessageTimestamp: Boolean = false,
    cursorUserBubbleLiquidGlass: Boolean = false,
    cursorUserBubbleWaterGlass: Boolean = false,
    bubbleUserBubbleLiquidGlass: Boolean = false,
    bubbleUserBubbleWaterGlass: Boolean = false,
    bubbleAiBubbleLiquidGlass: Boolean = false,
    bubbleAiBubbleWaterGlass: Boolean = false,
    isHidden: Boolean = false, // 新增参数控制隐藏
    isMultiSelectMode: Boolean = false, // 是否处于多选模式
    isSelected: Boolean = false, // 是否被选中
    onToggleSelection: (() -> Unit)? = null, // 切换选中状态的回调
    onToggleMultiSelectMode: ((Int?) -> Unit)? = null, // 切换多选模式的回调，可传入要初始选中的消息索引
    messageIndex: Int, // 消息索引，用于进入多选时自动选中
    bubbleUserImageStyle: BubbleImageStyleConfig? = null,
    bubbleAiImageStyle: BubbleImageStyleConfig? = null,
    bubbleUserRoundedCornersEnabled: Boolean = true,
    bubbleAiRoundedCornersEnabled: Boolean = true,
    bubbleUserContentPaddingLeft: Float = 12f,
    bubbleUserContentPaddingRight: Float = 12f,
    bubbleAiContentPaddingLeft: Float = 12f,
    bubbleAiContentPaddingRight: Float = 12f,
    isGroupStart: Boolean = true,
    isGroupEnd: Boolean = true,
    showAiAvatar: Boolean = true,
    showAiName: Boolean = false,
    showInlineRoleName: Boolean = false,
    showTail: Boolean = false,
    fromUserRequest: Boolean = false,
    avatarEveryMessage: Boolean = false,
) {
    var showContextMenu by remember { mutableStateOf(false) }
    var showMessageInfoDialog by remember { mutableStateOf(false) }
    var showHiddenUserMessageDialog by remember { mutableStateOf(false) }
    var showDeleteMessageConfirmDialog by remember { mutableStateOf(false) }
    var copyPreviewContent by remember { mutableStateOf<MessageCopyContent?>(null) }
    var toolPkgDialogRequest by remember(currentChatId, message.timestamp) {
        mutableStateOf<ChatMessageMenuDialogRequest?>(null)
    }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val messageInteractionSource = remember { MutableInteractionSource() }

    // 只有用户和AI的消息才能被操作
    val isActionable = message.sender == "user" || message.sender == "ai"
    val isHiddenUserMessage = isHiddenUserPlaceholder(message)
    var pluginMenuItems by remember(currentChatId, message.timestamp) {
        mutableStateOf<List<ChatMessageMenuItemDefinition>>(emptyList())
    }

    fun buildPluginMenuItemParams(): ChatMessageMenuItemParams =
        ChatMessageMenuItemParams(
            context = context,
            chatId = currentChatId,
            messageIndex = messageIndex,
            message = message
        )

    Box(
        modifier =
        Modifier
            .alpha(if (isHidden) 0f else 1f)
            .then(
                if (isSelected) {
                    Modifier.background(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp)
                    )
                } else Modifier
            )
            .combinedClickable(
                interactionSource = messageInteractionSource,
                indication = null,
                onClick = {
                    if (isMultiSelectMode && isActionable) {
                        onToggleSelection?.invoke()
                    } else if (!isMultiSelectMode && enableDialogs && isHiddenUserMessage) {
                        showHiddenUserMessageDialog = true
                    }
                },
                onLongClick = { 
                    if (!isMultiSelectMode && isActionable) {
                        pluginMenuItems =
                            if (!isHiddenUserMessage) {
                                ChatMessageMenuItemRegistry.createMenuItems(
                                    buildPluginMenuItemParams()
                                )
                            } else {
                                emptyList()
                            }
                        showContextMenu = true
                    }
                },
            ),
    ) {
        Column {
            if (aiPatLine != null && aiPatLine.isNotBlank()) {
                Text(
                    text = aiPatLine,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    textAlign = TextAlign.Center,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 2.dp, start = 12.dp, end = 12.dp),
                )
            }
            when (chatStyle) {
                ChatStyle.CURSOR -> {
                    CursorStyleChatMessage(
                        message = message,
                        userMessageColor = userMessageColor,
                        userMessageLiquidGlassEnabled = cursorUserBubbleLiquidGlass,
                        userMessageWaterGlassEnabled = cursorUserBubbleWaterGlass,
                        aiMessageColor = aiMessageColor,
                        userTextColor = userTextColor,
                        aiTextColor = aiTextColor,
                        systemMessageColor = systemMessageColor,
                        systemTextColor = systemTextColor,
                        thinkingBackgroundColor = thinkingBackgroundColor,
                        thinkingTextColor = thinkingTextColor,
                        supportToolMarkup = true,
                        initialThinkingExpanded = false,
                        onDeleteMessage = onDeleteMessage,
                        index = index,
                        enableDialogs = enableDialogs,
                        onEditSummary = { summaryMessage ->
                            onSelectMessageToEdit?.invoke(index, summaryMessage, "summary")
                        }
                    )
                }

                ChatStyle.BUBBLE -> {
                    BubbleStyleChatMessage(
                        message = message,
                        userMessageColor = userMessageColor,
                        aiMessageColor = aiMessageColor,
                        userTextColor = userTextColor,
                        aiTextColor = aiTextColor,
                        systemMessageColor = systemMessageColor,
                        systemTextColor = systemTextColor,
                        userMessageLiquidGlassEnabled = bubbleUserBubbleLiquidGlass,
                        userMessageWaterGlassEnabled = bubbleUserBubbleWaterGlass,
                        aiMessageLiquidGlassEnabled = bubbleAiBubbleLiquidGlass,
                        aiMessageWaterGlassEnabled = bubbleAiBubbleWaterGlass,
                        userBubbleImageStyle = bubbleUserImageStyle,
                        aiBubbleImageStyle = bubbleAiImageStyle,
                        bubbleUserRoundedCornersEnabled = bubbleUserRoundedCornersEnabled,
                        bubbleAiRoundedCornersEnabled = bubbleAiRoundedCornersEnabled,
                        bubbleUserContentPaddingLeft = bubbleUserContentPaddingLeft,
                        bubbleUserContentPaddingRight = bubbleUserContentPaddingRight,
                        bubbleAiContentPaddingLeft = bubbleAiContentPaddingLeft,
                        bubbleAiContentPaddingRight = bubbleAiContentPaddingRight,
                        isHidden = isHidden,
                        onDeleteMessage = onDeleteMessage,
                        index = index,
                        enableDialogs = enableDialogs,
                        showAiHeader = showAiAvatar || avatarEveryMessage,
                        showAiName = showAiName,
                        showInlineRoleName = showInlineRoleName,
                        showUserHeader = isGroupStart || avatarEveryMessage,
                        showTail = showTail,
                        fromUserRequest = fromUserRequest,
                        onRoleAvatarLongPress = onMentionRoleFromAvatar,
                        onAiAvatarDoubleTap = { onAppendPat?.invoke("") },
                        userReadState = userReadState,
                        onEditSummary = { summaryMessage ->
                            onSelectMessageToEdit?.invoke(index, summaryMessage, "summary")
                        }
                    )
                }
            }

            if (message.sender == "ai" &&
                (
                    message.variantCount > 1 ||
                        (showMessageTokenStats && hasDisplayableTokenStats(message)) ||
                        (showMessageTimingStats && hasDisplayableTimingStats(message)) ||
                        (showMessageTokenSpeed && hasDisplayableTokenSpeedStats(message)) ||
                        (showMessageTimestamp && isGroupEnd && hasDisplayableMessageTimestamp(message))
                )
            ) {
                MessageFooterBar(
                    message = message,
                    showMessageTokenStats = showMessageTokenStats,
                    showMessageTimingStats = showMessageTimingStats,
                    showMessageTokenSpeed = showMessageTokenSpeed,
                    showMessageTimestamp = showMessageTimestamp && isGroupEnd,
                    onSelectVariant = { targetVariantIndex ->
                        onSwitchMessageVariant?.invoke(index, targetVariantIndex)
                    },
                )
            }
        }

        DropdownMenu(
            expanded = showContextMenu,
            onDismissRequest = { showContextMenu = false },
            modifier = Modifier
                .width(180.dp)
                .background(MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(6.dp)),
            properties = PopupProperties(
                focusable = true,
                dismissOnBackPress = true,
                dismissOnClickOutside = true
            )
        ) {
            if (!isHiddenUserMessage) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(id = R.string.copy_message),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.sp
                        )
                    },
                    onClick = {
                        copyPreviewContent = MessageCopyContent(
                            markdownSource = cleanMessageContentForCopy(message.content),
                            xmlSource = cleanMessageContentForXmlCopy(message.content),
                        )
                        onCopyMessage?.invoke(message)
                        showContextMenu = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = stringResource(id = R.string.copy_message),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.height(36.dp)
                )

                // 朗读消息选项
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(R.string.read_message),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.sp
                        )
                    },
                    onClick = {
                        onSpeakMessage?.invoke(message.content)
                        showContextMenu = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = stringResource(R.string.read_message),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.height(36.dp)
                )
            }

            if (isActionable && !isHiddenUserMessage && pluginMenuItems.isNotEmpty()) {
                pluginMenuItems.forEach { pluginMenuItem ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                pluginMenuItem.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 13.sp
                            )
                        },
                        onClick = {
                            val clickParams = buildPluginMenuItemParams()
                            showContextMenu = false
                            coroutineScope.launch {
                                try {
                                    val result = pluginMenuItem.onClick(clickParams)
                                    val dialogRequest = result?.dialog
                                    if (dialogRequest != null && enableDialogs) {
                                        toolPkgDialogRequest = dialogRequest
                                    }
                                } catch (error: Exception) {
                                    AppLogger.e(
                                        "ChatArea",
                                        "chat message menu item failed: ${pluginMenuItem.id}",
                                        error
                                    )
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.operation_failed),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector =
                                    MaterialIconNameResolver.resolveOrDefault(
                                        pluginMenuItem.icon,
                                        Icons.Default.Extension
                                    ),
                                contentDescription = pluginMenuItem.title,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.height(36.dp)
                    )
                }
            }

            // 根据消息发送者显示不同的操作
            if (message.sender == "user") {
                if (!isHiddenUserMessage) {
                    // 编辑并重发选项
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(id = R.string.edit_and_resend),
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 13.sp
                            )
                        },
                        onClick = {
                            onSelectMessageToEdit?.invoke(index, message, "user")
                            showContextMenu = false
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = stringResource(id = R.string.edit_and_resend),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.height(36.dp)
                    )
                }
                // 回滚到此处
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(id = R.string.rollback_to_here),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.sp
                        )
                    },
                    onClick = {
                        onRollbackToMessage?.invoke(index)
                        showContextMenu = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = stringResource(id = R.string.rollback_to_here),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.height(36.dp)
                )
            } else if (message.sender == "ai") {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(id = R.string.chat_regenerate_single),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.sp
                        )
                    },
                    onClick = {
                        onRegenerateMessage?.invoke(index)
                        showContextMenu = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(id = R.string.chat_regenerate_single),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.height(36.dp)
                )
                // 修改记忆选项
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(id = R.string.modify_memory),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.sp
                        )
                    },
                    onClick = {
                        onSelectMessageToEdit?.invoke(index, message, "ai")
                        showContextMenu = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.AutoFixHigh,
                            contentDescription = stringResource(id = R.string.modify_memory),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.height(36.dp)
                )
            }

            if (message.sender == "ai" && message.variantCount > 1) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(id = R.string.chat_delete_single_variant),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.sp,
                        )
                    },
                    onClick = {
                        onDeleteCurrentMessageVariant?.invoke(index)
                        showContextMenu = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(id = R.string.chat_delete_single_variant),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.height(36.dp),
                )
            }

            // 删除
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(id = R.string.delete),
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 13.sp
                    )
                },
                onClick = {
                    showContextMenu = false
                    showDeleteMessageConfirmDialog = true
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(id = R.string.delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.height(36.dp)
            )

            // 回复选项
            if (message.sender == "ai") {
                DropdownMenuItem(
                text = {
                        Text(
                            stringResource(R.string.reply_message),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.sp
                       )
                },
                onClick = {
                        onReplyToMessage?.invoke(message)
                        showContextMenu = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Reply,
                            contentDescription = stringResource(R.string.reply_message),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.height(36.dp)
                )
            }

            if (message.sender == "user" || message.sender == "ai") {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(id = R.string.insert_summary),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.sp
                        )
                    },
                    onClick = {
                        onInsertSummary?.invoke(message)
                        showContextMenu = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Summarize,
                            contentDescription = stringResource(id = R.string.insert_summary),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.height(36.dp)
                )
            }

            // 创建分支
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(id = R.string.create_branch),
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 13.sp
                    )
                },
                onClick = {
                    onCreateBranch?.invoke(message.timestamp)
                    showContextMenu = false
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.AccountTree,
                        contentDescription = stringResource(id = R.string.create_branch),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.height(36.dp)
            )

            // 信息
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(id = R.string.info),
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 13.sp
                    )
                },
                onClick = {
                    showContextMenu = false
                    showMessageInfoDialog = true
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = stringResource(id = R.string.info),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.height(36.dp)
            )

            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(id = R.string.multi_select),
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 13.sp
                    )
                },
                onClick = {
                    onToggleMultiSelectMode?.invoke(messageIndex) // 传入消息索引
                    showContextMenu = false
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = stringResource(id = R.string.multi_select),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.height(36.dp)
            )
        }

        if (enableDialogs && isHiddenUserMessage && showHiddenUserMessageDialog) {
            AlertDialog(
                onDismissRequest = { showHiddenUserMessageDialog = false },
                title = { Text(text = stringResource(R.string.chat_hidden_user_message_badge)) },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showHiddenUserMessageDialog = false }) {
                        Text(text = stringResource(R.string.floating_close))
                    }
                },
            )
        }

        if (showMessageInfoDialog) {
            MessageInfoDialog(
                message = message,
                onDismiss = { showMessageInfoDialog = false }
            )
        }

        if (showDeleteMessageConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteMessageConfirmDialog = false },
                title = { Text(text = stringResource(R.string.confirm_delete)) },
                text = { Text(text = stringResource(R.string.chat_delete_message_confirm_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onDeleteMessage?.invoke(index)
                            showDeleteMessageConfirmDialog = false
                        }
                    ) {
                        Text(text = stringResource(R.string.confirm_delete_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteMessageConfirmDialog = false }) {
                        Text(text = stringResource(R.string.cancel))
                    }
                },
            )
        }

        copyPreviewContent?.let { previewContent ->
            MessageCopyPreviewBottomSheet(
                content = previewContent,
                onDismiss = { copyPreviewContent = null }
            )
        }

        toolPkgDialogRequest?.let { dialogRequest ->
            ToolPkgComposeDslDialogHost(
                request = dialogRequest,
                onDismiss = { toolPkgDialogRequest = null }
            )
        }
    }
}

private enum class MessageCopyMode {
    PLAIN_TEXT,
    MARKDOWN_SOURCE,
    XML_SOURCE,
}

private const val COPY_PREVIEW_SHEET_HEIGHT_FRACTION = 0.7f

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun MessageCopyPreviewBottomSheet(
    content: MessageCopyContent,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.dp
    val sheetMaxHeight =
        remember(screenHeightDp) {
            (screenHeightDp * COPY_PREVIEW_SHEET_HEIGHT_FRACTION).coerceIn(200.dp, 720.dp)
        }
    var copyMode by remember(content) { mutableStateOf(MessageCopyMode.PLAIN_TEXT) }
    var plainText by remember(content.markdownSource) { mutableStateOf<String?>(null) }
    LaunchedEffect(content.markdownSource, context) {
        plainText =
            withContext(Dispatchers.Default) {
                markdownToPlainTextForCopy(content.markdownSource) { formulas ->
                    LatexMathMlConverter.convertAll(context, formulas)
                }
            }
    }
    val displayedText = when (copyMode) {
        MessageCopyMode.PLAIN_TEXT -> plainText.orEmpty()
        MessageCopyMode.MARKDOWN_SOURCE -> content.markdownSource
        MessageCopyMode.XML_SOURCE -> content.xmlSource
    }
    val copyButtonText = when (copyMode) {
        MessageCopyMode.PLAIN_TEXT -> stringResource(R.string.copy_plain_text)
        MessageCopyMode.MARKDOWN_SOURCE -> stringResource(R.string.copy_markdown_source)
        MessageCopyMode.XML_SOURCE -> stringResource(R.string.copy_xml_source)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = sheetMaxHeight)
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp)
        ) {
            Text(
                text = stringResource(id = R.string.copy_message),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                FilterChip(
                    selected = copyMode == MessageCopyMode.PLAIN_TEXT,
                    onClick = { copyMode = MessageCopyMode.PLAIN_TEXT },
                    label = { Text(stringResource(R.string.plain_text)) }
                )
                FilterChip(
                    selected = copyMode == MessageCopyMode.MARKDOWN_SOURCE,
                    onClick = { copyMode = MessageCopyMode.MARKDOWN_SOURCE },
                    label = { Text(stringResource(R.string.markdown_source)) }
                )
                FilterChip(
                    selected = copyMode == MessageCopyMode.XML_SOURCE,
                    onClick = { copyMode = MessageCopyMode.XML_SOURCE },
                    label = { Text(stringResource(R.string.xml_source)) }
                )
            }
            if (copyMode == MessageCopyMode.PLAIN_TEXT && plainText == null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .padding(bottom = 12.dp)
                ) {
                    CircularProgressIndicator()
                }
            } else {
                BasicTextField(
                    value = displayedText,
                    onValueChange = {},
                    readOnly = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    // BasicTextField owns selection dragging, so it scrolls itself while a
                    // handle is dragged past an edge and keeps the selection in sync.
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    enabled = copyMode != MessageCopyMode.PLAIN_TEXT || plainText != null,
                    onClick = {
                        clipboardManager.setText(AnnotatedString(displayedText))
                        Toast.makeText(
                            context,
                            context.getString(R.string.message_copied_to_clipboard),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                ) {
                    Text(text = copyButtonText)
                }
            }
        }
    }
}

private fun hasDisplayableTokenStats(message: ChatMessage): Boolean {
    return message.inputTokens > 0 || message.cachedInputTokens > 0 || message.outputTokens > 0
}

internal fun calculateMessageTokenSpeed(outputTokens: Long, outputDurationMs: Long): Double? {
    if (outputTokens <= 0L || outputDurationMs <= 0L) return null
    return outputTokens.toDouble() * 1000.0 / outputDurationMs.toDouble()
}

private fun hasDisplayableTokenSpeedStats(message: ChatMessage): Boolean {
    return calculateMessageTokenSpeed(message.outputTokens, message.outputDurationMs) != null
}

private fun hasDisplayableTimingStats(message: ChatMessage): Boolean {
    return message.waitDurationMs > 0L || message.outputDurationMs > 0L
}

private fun hasDisplayableMessageTimestamp(message: ChatMessage): Boolean {
    return message.completedAt > 0L
}

private fun formatCompactDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "0ms"
    return if (durationMs >= 1000L) {
        if (durationMs >= 10_000L) {
            String.format(Locale.getDefault(), "%.0fs", durationMs / 1000f)
        } else {
            String.format(Locale.getDefault(), "%.1fs", durationMs / 1000f)
        }
    } else {
        "${durationMs}ms"
    }
}

private fun formatCompactTokenSpeed(tokenSpeed: Double): String {
    return String.format(Locale.getDefault(), "%.1f", tokenSpeed)
}

private fun formatCompactTimestamp(completedAt: Long): String {
    if (completedAt <= 0L) return ""
    val now = java.util.Calendar.getInstance()
    val then = java.util.Calendar.getInstance().apply { timeInMillis = completedAt }
    val sameDay =
        now.get(java.util.Calendar.YEAR) == then.get(java.util.Calendar.YEAR) &&
            now.get(java.util.Calendar.DAY_OF_YEAR) == then.get(java.util.Calendar.DAY_OF_YEAR)
    val pattern = if (sameDay) "HH:mm" else "M月d日 HH:mm"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(completedAt))
}

@Composable
private fun MessageFooterBar(
    message: ChatMessage,
    showMessageTokenStats: Boolean,
    showMessageTimingStats: Boolean,
    showMessageTokenSpeed: Boolean,
    showMessageTimestamp: Boolean,
    onSelectVariant: (Int) -> Unit,
) {
    val hasPrevious = message.selectedVariantIndex > 0
    val hasNext = message.selectedVariantIndex < message.variantCount - 1
    val context = LocalContext.current
    val tokenSummary =
        remember(message.inputTokens, message.cachedInputTokens, message.outputTokens) {
            val totalTokens = message.inputTokens + message.outputTokens
            context.getString(
                R.string.chat_message_token_stats_compact,
                totalTokens,
                message.cachedInputTokens,
                message.inputTokens,
                message.outputTokens,
                formatCacheHitRate(message.cachedInputTokens, message.inputTokens),
            )
        }
    val timeSummary =
        remember(message.waitDurationMs, message.outputDurationMs) {
            val totalDuration = (message.waitDurationMs + message.outputDurationMs).coerceAtLeast(0L)
            context.getString(
                R.string.chat_message_timing_stats_compact,
                formatCompactDuration(totalDuration),
                formatCompactDuration(message.waitDurationMs),
                formatCompactDuration(message.outputDurationMs),
            )
        }
    val tokenSpeedSummary =
        remember(message.outputTokens, message.outputDurationMs) {
            calculateMessageTokenSpeed(
                message.outputTokens,
                message.outputDurationMs,
            )?.let { tokenSpeed ->
                context.getString(
                    R.string.chat_message_token_speed_compact,
                    formatCompactTokenSpeed(tokenSpeed),
                )
            }
        }
    val messageTimeSummary =
        remember(message.completedAt) {
            context.getString(
                R.string.chat_message_timestamp_compact,
                formatCompactTimestamp(message.completedAt),
            )
        }
    val statsTextColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)

    Column(
        modifier = Modifier.padding(start = 48.dp, top = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (message.variantCount > 1) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.chat_previous_variant),
                    tint =
                        if (hasPrevious) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        },
                    modifier =
                        Modifier
                            .size(16.dp)
                            .clickable(enabled = hasPrevious) {
                                onSelectVariant(message.selectedVariantIndex - 1)
                            },
                )
                Text(
                    text =
                        stringResource(
                            R.string.chat_message_variant_counter,
                            message.selectedVariantIndex + 1,
                            message.variantCount,
                        ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = stringResource(R.string.chat_next_variant),
                    tint =
                        if (hasNext) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        },
                    modifier =
                        Modifier
                            .size(16.dp)
                            .clickable(enabled = hasNext) {
                                onSelectVariant(message.selectedVariantIndex + 1)
                            },
                )
            }
        }

        if (showMessageTokenStats && hasDisplayableTokenStats(message)) {
            Text(
                text = tokenSummary,
                style = MaterialTheme.typography.labelSmall,
                color = statsTextColor,
            )
        }

        if (showMessageTimingStats && hasDisplayableTimingStats(message)) {
            Text(
                text = timeSummary,
                style = MaterialTheme.typography.labelSmall,
                color = statsTextColor,
            )
        }

        if (showMessageTokenSpeed && tokenSpeedSummary != null) {
            Text(
                text = tokenSpeedSummary,
                style = MaterialTheme.typography.labelSmall,
                color = statsTextColor,
            )
        }

        if (showMessageTimestamp && hasDisplayableMessageTimestamp(message)) {
            Text(
                text = messageTimeSummary,
                style = MaterialTheme.typography.labelSmall,
                color = statsTextColor,
            )
        }
    }
}

@Composable
private fun LoadingDotsIndicator(textColor: Color) {
    val infiniteTransition = rememberInfiniteTransition()

    Row(
        modifier = Modifier.padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val jumpHeight = -5f
        val animationDelay = 160

        (0..2).forEach { index ->
            val offsetY by
            infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = jumpHeight,
                animationSpec =
                infiniteRepeatable(
                    animation =
                    keyframes {
                        durationMillis = 600
                        0f at 0
                        jumpHeight * 0.4f at 100
                        jumpHeight * 0.8f at 200
                        jumpHeight at 300
                        jumpHeight * 0.8f at 400
                        jumpHeight * 0.4f at 500
                        0f at 600
                    },
                    repeatMode = RepeatMode.Restart,
                    initialStartOffset = StartOffset(index * animationDelay),
                ),
                label = "",
            )

            Box(
                modifier =
                Modifier
                    .size(6.dp)
                    .offset(y = offsetY.dp)
                    .background(
                        color = textColor.copy(alpha = 0.6f),
                        shape = CircleShape,
                    ),
            )
        }
    }
}

/**
 * 判断两条 AI 消息是否属于同一次回复的连续分段。
 *
 * waifu 模式下一次回复会被切成多条消息，它们共享同一个 sentAt（请求发出时间）与角色名；
 * 普通单条回复的 sentAt 各不相同。据此把连续分段折叠成一个显示组：
 * 组内只在首条显示头像与角色名，只在组末显示时间与统计信息。
 */
/** waifu 模式下工具调用分段：内容以 <tool 开头。 */
private fun isToolStepMessage(content: String): Boolean {
    val trimmed = content.trimStart()
    if (!trimmed.startsWith("<tool", ignoreCase = true) || trimmed.length <= 5) return false
    // 工具块里还夹着正文（工具 + 思考 + 正文一条发过来）就不算纯工具步骤：
    // 这种得按正文消息渲染，头像也要落在它身上
    val bodyText =
        trimmed
            .replace(Regex("(?is)<\\s*think[^>]*>[\\s\\S]*?</\\s*think(?:ing)?\\s*>"), "")
            .replace(Regex("(?s)<tool_result\\b[^>]*>[\\s\\S]*?</tool_result\\s*>"), "")
            .replace(Regex("(?s)<tool\\b[^>]*>[\\s\\S]*?</tool\\s*>"), "")
            .replace(Regex("(?s)<tool_result\\b[^>]*>.*$"), "")
            .replace(Regex("(?s)<tool\\b[^>]*>.*$"), "")
            .trim()
    return bodyText.isEmpty()
}

/** 把从 index 开始的一串连续工具调用拼成一段内容，交给同一个工具行展示。 */
private fun mergedToolStepContent(messages: List<ChatMessage>, index: Int): String {
    val builder = StringBuilder()
    var i = index
    while (i < messages.size) {
        val candidate = messages[i]
        if (candidate.sender != "ai" || !isToolStepMessage(candidate.content)) break
        if (builder.isNotEmpty()) builder.append('\n')
        builder.append(candidate.content)
        i++
    }
    return builder.toString()
}

private fun isSameDisplayGroup(previous: ChatMessage, current: ChatMessage): Boolean {
    if (previous.sender != "ai" || current.sender != "ai") return false
    if (previous.roleName != current.roleName) return false
    // 同一次请求发出的分段共享 sentAt
    if (previous.sentAt > 0L && previous.sentAt == current.sentAt) return true
    // 兜底：同一次回复被拆出来的多条（思考/工具/正文）发出时间只差几秒，
    // 按 90 秒窗口归为同一显示组，避免每条都重复头像和时间戳；
    // 不同轮次之间间隔通常在分钟级，不会被误合并。
    if (previous.sentAt <= 0L || current.sentAt <= 0L) return false
    val gap = current.sentAt - previous.sentAt
    return gap in 0L..90_000L
}

/** 拍一拍标记：[[pat:后缀]]，后缀可为空。 */
private val PatMarkup = Regex("\\[\\[pat:([^\\]]*)\\]\\]")

/** 只有标记、没写动作的那种「干拍」，连着来好几次时只留一条。 */
private fun isEmptyPatMessage(msg: ChatMessage): Boolean {
    if (msg.sender != "ai") return false
    val text = msg.content.trim()
    PatBackLenientMarkup.matchEntire(text)?.let { return it.groupValues[1].trim().isEmpty() }
    PatLenientMarkup.matchEntire(text)?.let { return it.groupValues[1].trim().isEmpty() }
    return false
}

/** 她自己双击头像拍的：[[patback:后缀]]，方向是她拍他。 */
private val PatBackLenientMarkup =
    Regex("\\[{1,2}\\s*patback\\s*[:：]\\s*([^\\]\\n]{0,120})\\]{0,2}", RegexOption.IGNORE_CASE)

/** 容错版：模型经常少写或漏写一层括号，整条只有一个拍一拍时也要认出来。 */
private val PatLenientMarkup =
    Regex("\\[{1,2}\\s*pat\\s*[:：]\\s*([^\\]\\n]{0,120})\\]{0,2}", RegexOption.IGNORE_CASE)

/** 自主模式里它排的下次时间：[[next:45]]，只是给服务的信号，不给人看。 */
private val NextMarkup =
    Regex("\\[{1,2}\\s*next\\s*[:：]\\s*(\\d{1,4})\\]{0,2}", RegexOption.IGNORE_CASE)

/** 它这一轮决定不说话。 */
private val SilentMarkup =
    Regex("\\[{1,2}\\s*silent\\s*\\]{0,2}", RegexOption.IGNORE_CASE)

/** 他自己记事用的：[[day:01-08|她的生日|09]] / [[dayoff:她的生日]]，不该露在聊天里。 */
private val DayMarkup =
    Regex("\\[\\[\\s*day(?:off)?\\s*[:：][^\\]]{0,60}\\]{0,2}", RegexOption.IGNORE_CASE)
