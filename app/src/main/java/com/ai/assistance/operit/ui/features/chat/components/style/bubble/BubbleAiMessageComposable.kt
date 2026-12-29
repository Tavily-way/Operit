package com.ai.assistance.operit.ui.features.chat.components.style.bubble

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assistant
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ai.assistance.operit.data.model.ChatMessage
import com.ai.assistance.operit.ui.common.markdown.StreamMarkdownRenderer
import com.ai.assistance.operit.ui.common.markdown.StreamMarkdownRendererState
import com.ai.assistance.operit.ui.features.chat.components.ChatMessageHeightMemory
import com.ai.assistance.operit.ui.features.chat.components.rememberRevisableTextStream
import com.ai.assistance.operit.ui.features.chat.components.part.CustomXmlRenderer
import com.ai.assistance.operit.ui.features.chat.components.part.ThinkToolsXmlNodeGrouper
import com.ai.assistance.operit.ui.features.chat.components.part.WaifuToolStepRow
import com.ai.assistance.operit.ui.features.chat.components.part.waifu.WaifuToolRunRow
import com.ai.assistance.operit.ui.features.chat.components.LinkPreviewDialog
import com.ai.assistance.operit.ui.features.chat.components.linkcard.LinkCardExtractor
import com.ai.assistance.operit.ui.features.chat.components.linkcard.LinkCardStrip
import com.ai.assistance.operit.util.markdown.toCharStream
import com.ai.assistance.operit.data.preferences.UserPreferencesManager
import com.ai.assistance.operit.data.preferences.DisplayPreferencesManager
import com.ai.assistance.operit.data.preferences.CharacterCardManager
import com.ai.assistance.operit.data.preferences.ToolCollapseMode
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import coil.compose.AsyncImage
import coil.compose.rememberAsyncImagePainter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.ai.assistance.operit.util.markdown.MarkdownProcessorType
import com.ai.assistance.operit.ui.theme.ProvideAiMarkdownTextLayoutSettings
import com.ai.assistance.operit.ui.theme.applyFontFamilyToTypography
import com.ai.assistance.operit.ui.theme.isLiquidGlassSupported
import com.ai.assistance.operit.ui.theme.isWaterGlassSupported
import com.ai.assistance.operit.ui.theme.LocalThemePreferenceSnapshot
import com.ai.assistance.operit.ui.theme.liquidGlass
import com.ai.assistance.operit.ui.theme.resolveConfiguredFontFamily
import com.ai.assistance.operit.ui.theme.waterGlass
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking

private val ExpandedBubbleLayoutNodeTypes =
    setOf(
        MarkdownProcessorType.CODE_BLOCK,
        MarkdownProcessorType.TABLE,
        MarkdownProcessorType.XML_BLOCK,
        MarkdownProcessorType.IMAGE,
        MarkdownProcessorType.BLOCK_LATEX,
    )

@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BubbleAiMessageComposable(
    message: ChatMessage,
    backgroundColor: Color,
    textColor: Color,
    enableLiquidGlass: Boolean = false,
    enableWaterGlass: Boolean = false,
    bubbleImageStyle: BubbleImageStyleConfig? = null,
    bubbleRoundedCornersEnabled: Boolean = true,
    bubbleContentPaddingLeft: Float = 12f,
    bubbleContentPaddingRight: Float = 12f,
    initialThinkingExpanded: Boolean = false,
    allowExpandedThinkingFullHeight: Boolean = false,
    expandThinkToolsGroups: Boolean = false,
    forceShowThinkingProcess: Boolean = false,
    onLinkClick: ((String) -> Unit)? = null,
    isHidden: Boolean = false,
    heightMemory: ChatMessageHeightMemory? = null,
    enableDialogs: Boolean = true,
    onAvatarLongPressMention: ((String) -> Unit)? = null,
    // 双击 AI 头像＝拍一拍它
    onAvatarDoubleTap: (() -> Unit)? = null,
    // 同一轮回复的连续分段只在首条显示头像与角色名
    showHeader: Boolean = true,
    // 头像每条正文都有，但角色名/模型信息只在组首显示
    showNameOnly: Boolean = true,
    // 组内最后一个气泡：左下加一个小尖角
    showTail: Boolean = false,
    // 工具行/思考行前面要不要带角色名
    showInlineRoleName: Boolean = false,
    // 这次工具调用是宝宝提的要求
    fromUserRequest: Boolean = false,
) {
    // 结构块解析：把 think / tool / tool_result 全部剥掉，看剩下有没有真正的正文。
    // waifu 模式的分段消息常常是「<think>…</think> + <tool>…</tool>」混在一起，
    // 只判断 startsWith("<tool") 会漏掉，于是又套上了气泡。
    val strippedStructured =
        remember(message.content) {
            message.content
                .replace(Regex("(?is)<\\s*think[^>]*>[\\s\\S]*?</\\s*think(?:ing)?\\s*>"), "")
                .replace(Regex("(?s)<tool_result[\\s\\S]*?</tool_result>"), "")
                .replace(Regex("(?s)<tool[\\s\\S]*?</tool>"), "")
                .replace(Regex("<tool_result[^>]*/>"), "")
                .replace(Regex("<tool[^>]*/>"), "")
                // 流式过程中标签还没闭合：也一起剔掉，否则整条被判成普通消息，
                // 工具块就会掉回气泡里的老式卡片（露出英文工具名）
                .replace(Regex("(?s)<tool_result\\b[^>]*>.*$"), "")
                .replace(Regex("(?s)<tool\\b[^>]*>.*$"), "")
                // 模型自己吐的 DSML 文本调用也剥掉，否则整段竖线标记会露在气泡里
                .replace(Regex("(?s)<\\s*[|｜]{0,3}\\s*DSML[\\s\\S]*$"), "")
                .trim()
        }
    val hasToolBlock =
        remember(message.content) {
            message.content.contains("<tool") ||
                message.content.contains("DSML", ignoreCase = true)
        }
    val hasThinkBlock =
        remember(message.content) { message.content.contains("<think", ignoreCase = true) }
    // 正文被吞进思考块时（模型只写了 think、外面一个字没留，或者流式里 <think> 忘了闭合），
    // 这一条以前会被判成“纯思考消息”，只显示成一行折叠的思考摘要，外面看起来就是个空气泡。
    // 这里把思考块里的文字取出来兜底当正文，宁可摘要和正文重复，也不让气泡空着。
    val thinkFallbackText =
        remember(message.content, strippedStructured) {
            if (strippedStructured.isNotEmpty() || !hasThinkBlock) {
                ""
            } else {
                Regex("(?is)<\\s*think(?:ing)?[^>]*>([\\s\\S]*?)(?:</\\s*think(?:ing)?\\s*>|$)")
                    .findAll(message.content)
                    .map { it.groupValues[1].trim() }
                    .filter { it.isNotEmpty() }
                    .joinToString("\n")
                    .replace(Regex("(?i)</?\\s*think(?:ing)?\\s*[^>]{0,80}>"), "")
                    .trim()
            }
        }
    val isOnlyStructuredBlocks =
        strippedStructured.isEmpty() && (hasToolBlock || hasThinkBlock)
    // 纯思考消息（整条内容只有 think/thinking 块）不画气泡背景，只留紧凑的一行
    val isThinkingOnlyMessage = isOnlyStructuredBlocks && !hasToolBlock
    // 思考内容不许当正文铺进气泡：以前那条“思考块里有字就兜底成正文”的逻辑会让她
    // 看到整段内心独白被当成回复气泡展示。思考只走折叠行，点开看全文。
    val isThinkFallbackBody = false
    // 纯工具步骤消息（含 think + tool 混合分段）同样不套气泡
    val isToolStepByMode =
        message.displayMode == com.ai.assistance.operit.data.model.ChatMessageDisplayMode.TOOL_STEP
    val isToolOnlyMessage = isToolStepByMode || (isOnlyStructuredBlocks && hasToolBlock)
    // 心声消息保持“无气泡”的紧凑内联样式；
    // 工具调用改成独立的“头像 + 深色半透明气泡”结构，见下面的 isToolStepMessage 分支
    val isToolStepMessage = isToolOnlyMessage
    // 正文里夹着工具调用或思考块（非 waifu 分段的情况）：把它们剥出来单独一行放在气泡外面，
    // 正文照常进气泡。思考与工具都不许被当成正文铺进气泡。
    val closedThinkRegex =
        remember { Regex("(?is)<think(?:ing)?\\b[^>]*>[\\s\\S]*?</think(?:ing)?\\s*>") }
    val inlineToolBlocks =
        remember(message.content) {
            Regex("(?is)<tool_result\\b[^>]*>[\\s\\S]*?</tool_result\\s*>")
                .findAll(message.content).joinToString("\n") { it.value } +
                Regex("(?is)<tool\\b[^>]*>[\\s\\S]*?</tool\\s*>")
                    .findAll(message.content).joinToString("\n") { it.value }
        }
    val inlineThinkBlocks =
        remember(message.content) {
            closedThinkRegex.findAll(message.content).joinToString("\n") { it.value }
        }
    val inlineBodyText =
        remember(message.content) {
            message.content
                .replace(Regex("(?is)<tool_result\\b[^>]*>[\\s\\S]*?</tool_result\\s*>"), "")
                .replace(Regex("(?is)<tool\\b[^>]*>[\\s\\S]*?</tool\\s*>"), "")
                .replace(closedThinkRegex, "")
                .replace(Regex("(?s)<tool_result\\b[^>]*>.*$"), "")
                .replace(Regex("(?s)<tool\\b[^>]*>.*$"), "")
                .trim()
        }
    val hasInlineStructuredInBubble =
        (inlineToolBlocks.isNotEmpty() || inlineThinkBlocks.isNotEmpty()) &&
            inlineBodyText.isNotEmpty() &&
            !isToolStepMessage &&
            !isThinkingOnlyMessage
    val isInlineOnlyMessage = isThinkingOnlyMessage && !isThinkFallbackBody
    val showBubbleHeader = showHeader || isToolStepMessage
    val context = LocalContext.current
    val preferencesManager = remember { UserPreferencesManager.getInstance(context) }
    val displayPreferencesManager = remember { DisplayPreferencesManager.getInstance(context) }
    val characterCardManager = remember { CharacterCardManager.getInstance(context) }
    val themeSnapshot = LocalThemePreferenceSnapshot.current
    val bubbleShowAvatar = themeSnapshot.bubbleShowAvatar
    // 她开了「每条消息都显示头像」时，别再被总开关挡掉，不然非 waifu 模式下一条头像都没有
    val avatarEnabled = bubbleShowAvatar || themeSnapshot.bubbleAvatarEveryMessage
    // 开关管「每段正文都带」还是「整组只带一个」；开关默认开着，
    // 工具行和思考摘要行不带头像（她不要）
    val avatarEveryRow = avatarEnabled && themeSnapshot.bubbleAvatarEveryMessage
    // 工具调用行和思考摘要行不带头像（她明确不要），头像只落在真正的气泡上
    val mixedAvatarOnToolRow = false
    val mixedAvatarOnThinkRow = false
    val glassBlur = themeSnapshot.bubbleGlassBlur
    val glassBorder = themeSnapshot.bubbleGlassBorder
    val glassOverlay = themeSnapshot.bubbleGlassOverlay
    val glassElevation = themeSnapshot.bubbleGlassElevation
    val bubbleWideLayoutEnabled = themeSnapshot.bubbleWideLayoutEnabled
    val showThinkingProcess = themeSnapshot.showThinkingProcess
    val showStatusTags = themeSnapshot.showStatusTags
    val effectiveShowThinkingProcess = if (forceShowThinkingProcess) true else showThinkingProcess
    val avatarShapePref = themeSnapshot.avatarShape
    val avatarCornerRadius = themeSnapshot.avatarCornerRadius
    val bubbleAiUseCustomFont = themeSnapshot.bubbleAiUseCustomFont
    val bubbleAiFontType = themeSnapshot.bubbleAiFontType
    val bubbleAiSystemFontName = themeSnapshot.bubbleAiSystemFontName
    val bubbleAiCustomFontPath = themeSnapshot.bubbleAiCustomFontPath
    
    val showModelProvider = themeSnapshot.showModelProvider
    val showModelName = themeSnapshot.showModelName
    val showRoleName = themeSnapshot.showRoleName
    val toolCollapseMode by displayPreferencesManager.toolCollapseMode.collectAsState(initial = ToolCollapseMode.ALL)
    
    // 根据角色名获取头像
    val aiAvatarUri by remember(message.roleName, themeSnapshot.customAiAvatarUri) {
        if (message.roleName != null) {
            try {
                runBlocking {
                    val characterCard = characterCardManager.findCharacterCardByName(message.roleName)
                    if (characterCard != null) {
                        preferencesManager.getAiAvatarForCharacterCardFlow(characterCard.id)
                    } else {
                        flowOf(themeSnapshot.customAiAvatarUri)
                    }
                }
            } catch (e: Exception) {
                flowOf(themeSnapshot.customAiAvatarUri)
            }
        } else {
            flowOf(themeSnapshot.customAiAvatarUri)
        }
    }.collectAsState(initial = null)

    val avatarShape = remember(avatarShapePref, avatarCornerRadius) {
        if (avatarShapePref == UserPreferencesManager.AVATAR_SHAPE_SQUARE) {
            RoundedCornerShape(avatarCornerRadius.dp)
        } else {
            CircleShape
        }
    }
    val roleNameText = if (showRoleName && message.roleName.isNotEmpty()) message.roleName else ""
    val metadataText = buildString {
        if (showModelName && message.modelName.isNotEmpty()) {
            append(message.modelName)
        }

        if (showModelProvider && message.provider.isNotEmpty()) {
            if (showModelName && message.modelName.isNotEmpty()) {
                append(" by ")
            } else if (isNotEmpty()) {
                append(" | ")
            }
            append(message.provider)
        }
    }

    // 链接预览弹窗状态
    var showLinkDialog by remember { mutableStateOf(false) }
    var linkToPreview by remember { mutableStateOf("") }
    
    // 创建并保存StreamMarkdownRenderer的状态，使用message.timestamp作为key确保同一条消息共享状态
    val rendererState = remember(message.timestamp) { StreamMarkdownRendererState() }

    val xmlRenderer = remember(
        effectiveShowThinkingProcess,
        showStatusTags,
        initialThinkingExpanded,
        allowExpandedThinkingFullHeight,
        enableDialogs,
        enableWaterGlass,
        enableLiquidGlass
    ) {
        CustomXmlRenderer(
            showThinkingProcess = effectiveShowThinkingProcess,
            showStatusTags = showStatusTags,
            initialThinkingExpanded = initialThinkingExpanded,
            allowExpandedThinkingFullHeight = allowExpandedThinkingFullHeight,
            enableDialogs = enableDialogs,
            bubbleGlassWater = enableWaterGlass && isWaterGlassSupported(),
            bubbleGlassLiquid =
                !(enableWaterGlass && isWaterGlassSupported()) &&
                    enableLiquidGlass && isLiquidGlassSupported()
        )
    }

    val nodeGrouper = remember(effectiveShowThinkingProcess, toolCollapseMode, expandThinkToolsGroups) {
        ThinkToolsXmlNodeGrouper(
            showThinkingProcess = effectiveShowThinkingProcess,
            forceExpandGroups = expandThinkToolsGroups,
            toolCollapseMode = toolCollapseMode
        )
    }
    val rememberedOnLinkClick = remember(context, onLinkClick, enableDialogs) {
        if (!enableDialogs) {
            { _: String -> }
        } else {
            onLinkClick ?: { url ->
                linkToPreview = url
                showLinkDialog = true
            }
        }
    }

    val targetAlpha = if (isHidden) 0f else 1f
    val targetOffsetY = if (isHidden) 100f else 0f

    val alpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = 300)
    )
    val offsetY by animateFloatAsState(
        targetValue = targetOffsetY,
        animationSpec = tween(durationMillis = 300)
    )

    val imageUrl = remember(message.content, message.contentStream) {
        if (message.contentStream == null) {
            val regex = """^\s*!\[[^\]]*\]\(([^)]+)\)\s*$""".toRegex()
            regex.find(message.content)?.groups?.get(1)?.value
        } else {
            null
        }
    }
    val shouldUseExpandedBubbleLayout =
        !isInlineOnlyMessage &&
            rendererState.renderNodes.any { node -> node.type in ExpandedBubbleLayoutNodeTypes }
    val sizeTrackingModifier =
        if (isHidden) {
            Modifier
        } else {
            Modifier.onSizeChanged { size ->
                heightMemory?.updateMeasured(message.timestamp, size.height)
            }
        }
    val baseTypography = MaterialTheme.typography
    val bubbleTypography =
        remember(
            context,
            bubbleAiUseCustomFont,
            bubbleAiFontType,
            bubbleAiSystemFontName,
            bubbleAiCustomFontPath,
            baseTypography,
        ) {
            applyFontFamilyToTypography(
                baseTypography = baseTypography,
                fontFamily =
                    resolveConfiguredFontFamily(
                        context = context,
                        useCustomFont = bubbleAiUseCustomFont,
                        fontType = bubbleAiFontType,
                        systemFontName = bubbleAiSystemFontName,
                        customFontPath = bubbleAiCustomFontPath,
                    ),
            )
        }
    val waterGlassEnabled = enableWaterGlass && isWaterGlassSupported()
    val liquidGlassEnabled =
        !waterGlassEnabled && enableLiquidGlass && isLiquidGlassSupported()
    val effectiveBubbleImageStyle =
        if (liquidGlassEnabled || waterGlassEnabled) {
            null
        } else {
            bubbleImageStyle
        }

    MaterialTheme(typography = bubbleTypography) {
        ProvideAiMarkdownTextLayoutSettings {
        if (isThinkingOnlyMessage && !isThinkFallbackBody) {
            // 心声：头像与思考摘要标题同一行对齐，正文起点与标题一致，展开/折叠时头像不动
            val thinkAvatarModifier =
                Modifier
                    .size(32.dp)
                    .clip(avatarShape)
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 10.dp, top = 1.dp, bottom = 1.dp)
                        .then(sizeTrackingModifier)
                        .alpha(alpha)
                        .offset(y = offsetY.dp),
                verticalAlignment = Alignment.Top,
            ) {
                if (showHeader) {
                    if (!aiAvatarUri.isNullOrEmpty()) {
                        Image(
                            painter = rememberAsyncImagePainter(model = Uri.parse(aiAvatarUri)),
                            contentDescription = "AI Avatar",
                            modifier = thinkAvatarModifier,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Assistant,
                            contentDescription = "AI Avatar",
                            modifier = thinkAvatarModifier,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                } else {
                    // 同一轮里后续的心声不再重复头像，只缩进到正文起点
                    Spacer(modifier = Modifier.width(44.dp))
                }
                Box(modifier = Modifier.weight(1f, fill = false)) {
                    key(message.timestamp) {
                        val stream = rememberRevisableTextStream(message.contentStream)
                        if (stream != null) {
                            val charStream = remember(stream) { stream.toCharStream() }
                            StreamMarkdownRenderer(
                                markdownStream = charStream,
                                textColor = textColor,
                                backgroundColor = backgroundColor,
                                onLinkClick = rememberedOnLinkClick,
                                xmlRenderer = xmlRenderer,
                                nodeGrouper = nodeGrouper,
                                enableDialogs = enableDialogs,
                                modifier = Modifier.padding(start = 0.dp, top = 4.dp, end = 2.dp, bottom = 2.dp),
                                state = rendererState,
                            )
                        } else {
                            StreamMarkdownRenderer(
                                content = message.content,
                                textColor = textColor,
                                backgroundColor = backgroundColor,
                                onLinkClick = rememberedOnLinkClick,
                                xmlRenderer = xmlRenderer,
                                nodeGrouper = nodeGrouper,
                                enableDialogs = enableDialogs,
                                modifier = Modifier.padding(start = 0.dp, top = 4.dp, end = 2.dp, bottom = 2.dp),
                                state = rendererState,
                            )
                        }
                    }
                }
            }
        } else if (hasInlineStructuredInBubble) {
            // 工具调用挪到气泡外面单独一行，正文照常出气泡（跟 waifu 模式看到的一样）
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 10.dp, top = 1.dp, bottom = 1.dp)
                            .alpha(alpha),
                    verticalAlignment = Alignment.Top,
                ) {
                    if (mixedAvatarOnToolRow) {
                        // 工具行和正文分开摆了，头像落在这一组的第一行上，正文不再光秃秃
                        val mixedAvatarModifier =
                            Modifier
                                .size(32.dp)
                                .clip(avatarShape)
                                .combinedClickable(
                                    onClick = { onAvatarDoubleTap?.invoke() },
                                    onLongClick = {
                                        val roleName = message.roleName.trim()
                                        if (roleName.isNotEmpty()) {
                                            onAvatarLongPressMention?.invoke(roleName)
                                        }
                                    },
                                )
                        if (!aiAvatarUri.isNullOrEmpty()) {
                            Image(
                                painter = rememberAsyncImagePainter(model = Uri.parse(aiAvatarUri)),
                                contentDescription = "AI Avatar",
                                modifier = mixedAvatarModifier,
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Assistant,
                                contentDescription = "AI Avatar",
                                modifier = mixedAvatarModifier,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Spacer(modifier = Modifier.width(44.dp))
                    }
                    Box(modifier = Modifier.weight(1f, fill = false)) {
                        WaifuToolRunRow(
                            content = inlineToolBlocks,
                            baseTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f),
                            roleName = message.roleName,
                            showRoleName = showInlineRoleName,
                            fromUserRequest = fromUserRequest,
                        )
                    }
                }
                if (inlineThinkBlocks.isNotEmpty() && effectiveShowThinkingProcess) {
                    // 思考链同样挂在气泡外面，只显示折叠行，点开还是底部面板
                    val inlineThinkState = remember(message.timestamp) { StreamMarkdownRendererState() }
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 4.dp, end = 10.dp, top = 1.dp, bottom = 1.dp)
                                .alpha(alpha),
                        verticalAlignment = Alignment.Top,
                    ) {
                        if (mixedAvatarOnThinkRow) {
                            // 只有思考块没有工具块时，头像落在思考行上
                            val mixedThinkAvatarModifier =
                                Modifier
                                    .size(32.dp)
                                    .clip(avatarShape)
                                    .combinedClickable(
                                        onClick = { onAvatarDoubleTap?.invoke() },
                                        onLongClick = {
                                            val roleName = message.roleName.trim()
                                            if (roleName.isNotEmpty()) {
                                                onAvatarLongPressMention?.invoke(roleName)
                                            }
                                        },
                                    )
                            if (!aiAvatarUri.isNullOrEmpty()) {
                                Image(
                                    painter = rememberAsyncImagePainter(model = Uri.parse(aiAvatarUri)),
                                    contentDescription = "AI Avatar",
                                    modifier = mixedThinkAvatarModifier,
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Assistant,
                                    contentDescription = "AI Avatar",
                                    modifier = mixedThinkAvatarModifier,
                                    tint = MaterialTheme.colorScheme.secondary,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Spacer(modifier = Modifier.width(44.dp))
                        }
                        Box(modifier = Modifier.weight(1f, fill = false)) {
                            StreamMarkdownRenderer(
                                content = inlineThinkBlocks,
                                textColor = textColor,
                                backgroundColor = Color.Transparent,
                                onLinkClick = onLinkClick,
                                xmlRenderer = xmlRenderer,
                                nodeGrouper = nodeGrouper,
                                enableDialogs = enableDialogs,
                                modifier = Modifier.padding(start = 0.dp, top = 4.dp, end = 2.dp, bottom = 2.dp),
                                state = inlineThinkState,
                            )
                        }
                    }
                }
                BubbleAiMessageComposable(
                    message =
                        message.copy(
                            content = inlineBodyText,
                            contentStream = null,
                            displayMode =
                                com.ai.assistance.operit.data.model.ChatMessageDisplayMode.NORMAL,
                        ),
                    backgroundColor = backgroundColor,
                    textColor = textColor,
                    enableLiquidGlass = enableLiquidGlass,
                    enableWaterGlass = enableWaterGlass,
                    bubbleImageStyle = bubbleImageStyle,
                    bubbleRoundedCornersEnabled = bubbleRoundedCornersEnabled,
                    bubbleContentPaddingLeft = bubbleContentPaddingLeft,
                    bubbleContentPaddingRight = bubbleContentPaddingRight,
                    initialThinkingExpanded = initialThinkingExpanded,
                    allowExpandedThinkingFullHeight = allowExpandedThinkingFullHeight,
                    expandThinkToolsGroups = expandThinkToolsGroups,
                    forceShowThinkingProcess = forceShowThinkingProcess,
                    onLinkClick = onLinkClick,
                    isHidden = isHidden,
                    heightMemory = null,
                    enableDialogs = enableDialogs,
                    onAvatarLongPressMention = onAvatarLongPressMention,
                    onAvatarDoubleTap = onAvatarDoubleTap,
                    // 头像已经在上面那一行画过了，正文不再重复
                    showHeader = false,
                    showNameOnly = showNameOnly,
                    showTail = showTail,
                    showInlineRoleName = showInlineRoleName,
                    fromUserRequest = fromUserRequest,
                )
            }
        } else if (isToolStepMessage || (hasToolBlock && isOnlyStructuredBlocks)) {
            // 工具调用：一行式小字，无卡片背景/边框/阴影，和气泡左缘对齐，点击展开细节
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 10.dp, top = 1.dp, bottom = 1.dp)
                        .then(sizeTrackingModifier)
                        .alpha(alpha)
                        .offset(y = offsetY.dp),
                verticalAlignment = Alignment.Top,
            ) {
                if (false) {
                    // 工具步骤行不带头像，只留位置让正文气泡对得齐
                    val toolAvatarModifier =
                        Modifier
                            .size(32.dp)
                            .clip(avatarShape)
                    if (!aiAvatarUri.isNullOrEmpty()) {
                        Image(
                            painter = rememberAsyncImagePainter(model = Uri.parse(aiAvatarUri)),
                            contentDescription = "AI Avatar",
                            modifier = toolAvatarModifier,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Assistant,
                            contentDescription = "AI Avatar",
                            modifier = toolAvatarModifier,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                } else {
                    Spacer(modifier = Modifier.width(44.dp))
                }
                Box(modifier = Modifier.weight(1f, fill = false)) {
                    WaifuToolRunRow(
                        content = message.content,
                        baseTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f),
                        roleName = message.roleName,
                        showRoleName = showInlineRoleName,
                        fromUserRequest = fromUserRequest,
                    )
                }
            }
        } else if (bubbleWideLayoutEnabled) {
        val headerVisible =
            showBubbleHeader && (bubbleShowAvatar || roleNameText.isNotEmpty() || metadataText.isNotEmpty())
        val avatarModifier = Modifier
            .size(32.dp)
            .clip(avatarShape)
            .combinedClickable(
                onClick = { onAvatarDoubleTap?.invoke() },
                onLongClick = {
                    val roleName = message.roleName.trim()
                    if (roleName.isNotEmpty()) {
                        onAvatarLongPressMention?.invoke(roleName)
                    }
                },
            )

        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 10.dp, top = 2.dp, bottom = 2.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .then(sizeTrackingModifier)
                        .alpha(alpha)
                        .offset(y = offsetY.dp),
                verticalAlignment = Alignment.Top,
            ) {
            if (avatarEnabled) {
                if (!showHeader) {
                    Spacer(modifier = Modifier.width(44.dp))
                } else {
                Box(modifier = avatarModifier) {
                    if (!aiAvatarUri.isNullOrEmpty()) {
                        Image(
                            painter = rememberAsyncImagePainter(model = Uri.parse(aiAvatarUri)),
                            contentDescription = "AI Avatar",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Assistant,
                            contentDescription = "AI Avatar",
                            modifier = Modifier.fillMaxSize(),
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                }
            }

            Column(modifier = Modifier.weight(1f)) {
            // 昵称放在头像右侧的第一行，头像顶部与这一行对齐，视觉上才是一组的开头
            if (headerVisible && showNameOnly && (roleNameText.isNotEmpty() || metadataText.isNotEmpty())) {
                if (roleNameText.isNotEmpty()) {
                    Text(
                        text = roleNameText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
                if (metadataText.isNotEmpty()) {
                    Text(
                        text = metadataText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val maxBubbleWidth = maxWidth
                if (imageUrl != null) {
                    // 纯图片消息：不套气泡、不撑满宽度，按图片自身尺寸显示
                    AsyncImage(
                        model = Uri.parse(imageUrl),
                        contentDescription = "Image from AI",
                        modifier = Modifier
                            .widthIn(max = maxBubbleWidth)
                            .heightIn(max = 220.dp)
                            .clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Fit,
                    )
                } else {
                    val bubbleShape =
                        if (bubbleRoundedCornersEnabled) {
                            if (showTail) {
                                RoundedCornerShape(
                                    topStart = 22.dp,
                                    topEnd = 22.dp,
                                    bottomEnd = 22.dp,
                                    bottomStart = 6.dp,
                                )
                            } else {
                                RoundedCornerShape(22.dp)
                            }
                        } else {
                            RoundedCornerShape(0.dp)
                        }
                    val bubbleModifier =
                        Modifier
                            .widthIn(max = maxBubbleWidth)
                            .defaultMinSize(minHeight = 32.dp)
                    // 内联消息（心声/工具步骤）不套气泡，内边距压到最小
                    val widePadStart = if (isInlineOnlyMessage) 0.dp else bubbleContentPaddingLeft.dp
                    val widePadEnd = if (isInlineOnlyMessage) 0.dp else bubbleContentPaddingRight.dp
                    val widePadTop = if (isInlineOnlyMessage) 1.dp else 2.dp
                    val widePadBottom = if (isInlineOnlyMessage) 1.dp else 2.dp
                    val renderContent: @Composable () -> Unit = {
                        key(message.timestamp) {
                            val rawStream = rememberRevisableTextStream(message.contentStream)
                            // 正文被吞进思考块的那条不走流式，直接用兜底文字画
                            val stream = if (isThinkFallbackBody) null else rawStream
                            if (stream != null) {
                                val charStream = remember(stream) { stream.toCharStream() }
                                StreamMarkdownRenderer(
                                    markdownStream = charStream,
                                    textColor = textColor,
                                    backgroundColor = backgroundColor,
                                    onLinkClick = rememberedOnLinkClick,
                                    xmlRenderer = xmlRenderer,
                                    nodeGrouper = nodeGrouper,
                                    enableDialogs = enableDialogs,
                                    modifier =
                                        Modifier.padding(
                                            start = widePadStart,
                                            top = widePadTop,
                                            end = widePadEnd,
                                            bottom = widePadBottom,
                                    ),
                                    state = rendererState,
                                    fillMaxWidth = shouldUseExpandedBubbleLayout,
                                )
                            } else {
                                StreamMarkdownRenderer(
                                    content = if (isThinkFallbackBody) thinkFallbackText else message.content,
                                    textColor = textColor,
                                    backgroundColor = backgroundColor,
                                    onLinkClick = rememberedOnLinkClick,
                                    xmlRenderer = xmlRenderer,
                                    nodeGrouper = nodeGrouper,
                                    enableDialogs = enableDialogs,
                                    modifier =
                                        Modifier.padding(
                                            start = widePadStart,
                                            top = widePadTop,
                                            end = widePadEnd,
                                            bottom = widePadBottom,
                                    ),
                                    state = rendererState,
                                    fillMaxWidth = shouldUseExpandedBubbleLayout,
                                )
                            }
                        }
                    }

                    if (isInlineOnlyMessage) {
                        // 心声/工具步骤：不画气泡，直接内联显示
                        renderContent()
                    } else if (effectiveBubbleImageStyle != null) {
                        BubbleImageBackgroundSurface(
                            imageStyle = effectiveBubbleImageStyle,
                            shape = bubbleShape,
                            modifier = bubbleModifier,
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            Box(modifier = Modifier.wrapContentHeight(Alignment.CenterVertically)) {
                                renderContent()
                            }
                        }
                    } else {
                        Surface(
                            modifier =
                                bubbleModifier
                                    .waterGlass(
                                        enabled = waterGlassEnabled,
                                        shape = bubbleShape,
                                        containerColor = backgroundColor,
                                        shadowElevation = glassElevation.dp,
                                        borderWidth = 0.7.dp,
                                        overlayAlphaBoost = (glassOverlay * 0.8f),
                                        blurRadius = glassBlur.dp,
                                        borderAlpha = glassBorder,
                                    )
                                    .liquidGlass(
                                        enabled = liquidGlassEnabled,
                                        shape = bubbleShape,
                                        containerColor = backgroundColor,
                                        shadowElevation = glassElevation.dp,
                                        borderWidth = 0.28.dp,
                                        blurRadius = glassBlur.dp,
                                        overlayAlphaBoost = glassOverlay,
                                        enableLens = false,
                                    ),
                            shape = bubbleShape,
                            color =
                                if (liquidGlassEnabled || waterGlassEnabled) {
                                    Color.Transparent
                                } else {
                                    backgroundColor
                                },
                            tonalElevation =
                                if (liquidGlassEnabled || waterGlassEnabled) {
                                    0.dp
                                } else {
                                    2.dp
                                },
                        ) {
                            // 气泡有最小高度，单行短句会在里面贴着上沿，看起来像往上飘；
                            // wrapContentHeight 让内容在最小高度里垂直居中。
                            Box(modifier = Modifier.wrapContentHeight(Alignment.CenterVertically)) {
                                renderContent()
                            }
                        }
                    }
                }
            }
            }
            }
        }
    } else {
    Row(
        modifier = Modifier
            .padding(horizontal = 0.dp, vertical = if (showBubbleHeader) 2.dp else 1.dp)
            .then(sizeTrackingModifier)
            .alpha(alpha)
            .offset(y = offsetY.dp),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (avatarEnabled && (showBubbleHeader || avatarEveryRow)) {
            // 昵称那两行在气泡上方，头像得往下让，才跟气泡顶齐平
            val nameHeaderOffset =
                if (showBubbleHeader && showNameOnly) {
                    ((if (roleNameText.isNotEmpty()) 17 else 0) +
                        (if (metadataText.isNotEmpty()) 17 else 0)).dp
                } else {
                    0.dp
                }
            val avatarModifier = Modifier
                .padding(top = nameHeaderOffset)
                .size(32.dp)
                .clip(avatarShape)
                .combinedClickable(
                    onClick = { onAvatarDoubleTap?.invoke() },
                    onLongClick = {
                        val roleName = message.roleName.trim()
                        if (roleName.isNotEmpty()) {
                            onAvatarLongPressMention?.invoke(roleName)
                        }
                    }
                )
            // Avatar
            if (!aiAvatarUri.isNullOrEmpty()) {
                Image(
                    painter = rememberAsyncImagePainter(model = Uri.parse(aiAvatarUri)),
                    contentDescription = "AI Avatar",
                    modifier = avatarModifier,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Assistant,
                    contentDescription = "AI Avatar",
                    modifier = avatarModifier,
                    tint = MaterialTheme.colorScheme.secondary
                )
            }
            // 头像与气泡之间保持 8dp，跟其他分支统一
            Spacer(modifier = Modifier.width(8.dp))
        } else if (avatarEnabled) {
            // 同一轮回复的后续分段：留出与头像等宽的空位，保证气泡左边缘与头像右边缘对齐
            Spacer(modifier = Modifier.width(32.dp))
        }

        // 使用Column来垂直排列名称和消息气泡
        Column(
            modifier = Modifier
                .padding(
                    start = if (avatarEnabled) 0.dp else 8.dp,
                    end = 0.dp
                )
                .weight(1f, fill = false)
        ) {
            // 根据用户设置显示角色名称、模型名称和供应商信息
            val displayText = buildString {
                // 根据用户设置添加角色名称
                if (showRoleName && message.roleName.isNotEmpty()) {
                    append(message.roleName)
                }
                
                // 根据用户设置添加模型名称
                if (showModelName && message.modelName.isNotEmpty()) {
                    if (isNotEmpty()) append(" | ")
                    append(message.modelName)
                }
                
                // 根据用户设置添加供应商
                if (showModelProvider && message.provider.isNotEmpty()) {
                    if (showModelName && message.modelName.isNotEmpty()) {
                        append(" by ")
                    } else if (isNotEmpty()) {
                        append(" | ")
                    }
                    append(message.provider)
                }
            }
            
            if (displayText.isNotEmpty() && showBubbleHeader) {
                Text(
                    text = displayText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp, start = 4.dp)
                )
            }
            
            BoxWithConstraints {
                val maxBubbleWidth = maxWidth * 0.85f
                if (imageUrl != null) {
                    AsyncImage(
                        model = Uri.parse(imageUrl),
                        contentDescription = "Image from AI",
                        modifier = Modifier
                            .widthIn(max = maxBubbleWidth)
                            .heightIn(max = 80.dp)
                            .clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    // Message bubble
                    val bubbleShape =
                        if (bubbleRoundedCornersEnabled) {
                            if (showTail) {
                                RoundedCornerShape(
                                    topStart = 22.dp,
                                    topEnd = 22.dp,
                                    bottomEnd = 22.dp,
                                    bottomStart = 6.dp,
                                )
                            } else {
                                RoundedCornerShape(22.dp)
                            }
                        } else {
                            RoundedCornerShape(0.dp)
                        }
                    val bubbleModifier =
                        Modifier
                            .widthIn(max = maxBubbleWidth)
                            .then(
                                if (isInlineOnlyMessage) {
                                    Modifier
                                } else {
                                    Modifier.defaultMinSize(minHeight = 32.dp)
                                }
                            )
                    // 纯思考消息不带气泡，内边距压到最小，视觉上只是一行思考摘要
                    // 上下内边距跟用户气泡对齐（4dp），AI 气泡不再比用户的高一截
                    val contentPadTop = if (isInlineOnlyMessage) 2.dp else 4.dp
                    val contentPadBottom = if (isInlineOnlyMessage) 2.dp else 4.dp
                    val contentPadStart =
                        if (isInlineOnlyMessage) 2.dp else bubbleContentPaddingLeft.dp
                    val contentPadEnd =
                        if (isInlineOnlyMessage) 2.dp else bubbleContentPaddingRight.dp
                    val renderContent: @Composable () -> Unit = {
                        // 使用 message.timestamp 作为 key，确保在重组期间，
                        // 只要是同一条消息，StreamMarkdownRenderer就不会被销毁和重建。
                        key(message.timestamp) {
                            val rawStream = rememberRevisableTextStream(message.contentStream)
                            // 正文被吞进思考块的那条不走流式，直接用兜底文字画
                            val stream = if (isThinkFallbackBody) null else rawStream
                            if (stream != null) {
                                val charStream = remember(stream) { stream.toCharStream() }
                                StreamMarkdownRenderer(
                                    markdownStream = charStream,
                                    textColor = textColor,
                                    backgroundColor = backgroundColor,
                                    onLinkClick = rememberedOnLinkClick,
                                    xmlRenderer = xmlRenderer,
                                    nodeGrouper = nodeGrouper,
                                    enableDialogs = enableDialogs,
                                    modifier =
                                        Modifier.padding(
                                            start = contentPadStart,
                                            top = contentPadTop,
                                            end = contentPadEnd,
                                            bottom = contentPadBottom,
                                    ),
                                    state = rendererState,
                                    fillMaxWidth = shouldUseExpandedBubbleLayout,
                                )
                            } else {
                                // 对于已完成的静态消息，使用 content 参数的渲染器以支持Markdown
                                // 共享相同的state，避免重新计算nodes等状态
                                StreamMarkdownRenderer(
                                    content = if (isThinkFallbackBody) thinkFallbackText else message.content,
                                    textColor = textColor,
                                    backgroundColor = backgroundColor,
                                    onLinkClick = rememberedOnLinkClick,
                                    xmlRenderer = xmlRenderer,
                                    nodeGrouper = nodeGrouper,
                                    enableDialogs = enableDialogs,
                                    modifier =
                                        Modifier.padding(
                                            start = contentPadStart,
                                            top = contentPadTop,
                                            end = contentPadEnd,
                                            bottom = contentPadBottom,
                                    ),
                                    state = rendererState,
                                    fillMaxWidth = shouldUseExpandedBubbleLayout,
                                )
                            }
                        }
                    }

                    val renderWithCards: @Composable () -> Unit = {
                        val cardUrls =
                            remember(message.content) {
                                LinkCardExtractor.extract(message.content)
                            }
                        if (cardUrls.isEmpty()) {
                            renderContent()
                        } else {
                            Column {
                                renderContent()
                                LinkCardStrip(
                                    urls = cardUrls,
                                    enabled = enableDialogs,
                                    glassEnabled = liquidGlassEnabled || waterGlassEnabled,
                                    onOpen = rememberedOnLinkClick,
                                    modifier =
                                        Modifier.padding(
                                            start = contentPadStart,
                                            end = contentPadEnd,
                                            bottom = contentPadBottom,
                                        ),
                                )
                            }
                        }
                    }
                    if (isInlineOnlyMessage) {
                        // 纯思考消息不画气泡背景，避免出现一个占满宽度的大对话框
                        renderWithCards()
                    } else if (effectiveBubbleImageStyle != null) {
                        BubbleImageBackgroundSurface(
                            imageStyle = effectiveBubbleImageStyle,
                            shape = bubbleShape,
                            modifier = bubbleModifier,
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            Box(modifier = Modifier.wrapContentHeight(Alignment.CenterVertically)) {
                                renderWithCards()
                            }
                        }
                    } else {
                        Surface(
                            modifier =
                                bubbleModifier
                                    .waterGlass(
                                        enabled = waterGlassEnabled,
                                        shape = bubbleShape,
                                        containerColor = backgroundColor,
                                        shadowElevation = glassElevation.dp,
                                        borderWidth = 0.7.dp,
                                        overlayAlphaBoost = (glassOverlay * 0.8f),
                                        blurRadius = glassBlur.dp,
                                        borderAlpha = glassBorder,
                                    )
                                    .liquidGlass(
                                        enabled = liquidGlassEnabled,
                                        shape = bubbleShape,
                                        containerColor = backgroundColor,
                                        shadowElevation = glassElevation.dp,
                                        borderWidth = 0.28.dp,
                                        blurRadius = glassBlur.dp,
                                        overlayAlphaBoost = glassOverlay,
                                        enableLens = false,
                                    ),
                            shape = bubbleShape,
                            color =
                                if (liquidGlassEnabled || waterGlassEnabled) {
                                    Color.Transparent
                                } else {
                                    backgroundColor
                                },
                            tonalElevation =
                                if (liquidGlassEnabled || waterGlassEnabled) {
                                    0.dp
                                } else {
                                    2.dp
                                }
                        ) {
                            Box(modifier = Modifier.wrapContentHeight(Alignment.CenterVertically)) {
                                renderWithCards()
                            }
                        }
                    }
                }
            }
        }
        }
    }
    }
    }

    // 链接预览弹窗
    if (showLinkDialog && linkToPreview.isNotEmpty() && enableDialogs) {
        LinkPreviewDialog(
            url = linkToPreview,
            onDismiss = {
                showLinkDialog = false
                linkToPreview = ""
            }
        )
    }
}
