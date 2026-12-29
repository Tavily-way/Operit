package com.ai.assistance.operit.ui.features.chat.components.style.bubble

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import com.ai.assistance.operit.util.AppLogger
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Assistant
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenshotMonitor
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.rememberAsyncImagePainter
import com.ai.assistance.operit.R
import com.ai.assistance.operit.data.model.ChatMessage
import com.ai.assistance.operit.data.model.ChatMessageDisplayMode
import com.ai.assistance.operit.data.preferences.CharacterCardManager
import com.ai.assistance.operit.data.preferences.DisplayPreferencesManager
import com.ai.assistance.operit.data.preferences.UserPreferencesManager
import com.ai.assistance.operit.ui.features.chat.components.attachments.AttachmentViewerDialog
import com.ai.assistance.operit.ui.features.chat.components.attachments.ChatAttachment
import com.ai.assistance.operit.ui.features.chat.components.style.common.HiddenUserMessagePlaceholderContent
import com.ai.assistance.operit.ui.features.chat.components.LinkPreviewDialog
import com.ai.assistance.operit.ui.features.chat.components.linkcard.LinkCardExtractor
import com.ai.assistance.operit.ui.features.chat.components.linkcard.LinkCardStrip
import com.ai.assistance.operit.api.chat.llmprovider.MediaLinkParser
import com.ai.assistance.operit.util.ImageBitmapLimiter
import com.ai.assistance.operit.util.ImagePoolManager
import com.ai.assistance.operit.util.ChatMarkupRegex
import com.ai.assistance.operit.ui.theme.applyFontFamilyToTypography
import com.ai.assistance.operit.ui.theme.isLiquidGlassSupported
import com.ai.assistance.operit.ui.theme.isWaterGlassSupported
import com.ai.assistance.operit.ui.theme.LocalThemePreferenceSnapshot
import com.ai.assistance.operit.ui.theme.liquidGlass
import com.ai.assistance.operit.ui.theme.resolveConfiguredFontFamily
import com.ai.assistance.operit.ui.theme.waterGlass
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

@SuppressLint("UnusedBoxWithConstraintsScope")
private const val USE_WIDE_USER_LAYOUT = false

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BubbleUserMessageComposable(
    message: ChatMessage,
    backgroundColor: Color,
    textColor: Color,
    enableLiquidGlass: Boolean = false,
    enableWaterGlass: Boolean = false,
    bubbleImageStyle: BubbleImageStyleConfig? = null,
    bubbleRoundedCornersEnabled: Boolean = true,
    bubbleContentPaddingLeft: Float = 12f,
    bubbleContentPaddingRight: Float = 12f,
    enableDialogs: Boolean = true,
    // 同一次输入被拆成多条时，只有首条显示头像
    showUserHeader: Boolean = true,
    // 组内最后一个气泡：右下加一个小尖角
    showTail: Boolean = false,
    // 气泡左侧的已读/未读小字，像微信那样贴在同一行
    readState: String? = null,
) {
    val context = LocalContext.current
    val isHiddenPlaceholder =
        message.sender == "user" &&
            message.displayMode == ChatMessageDisplayMode.HIDDEN_PLACEHOLDER
    val effectiveBackgroundColor =
        if (isHiddenPlaceholder) {
            Color.Transparent
        } else {
            backgroundColor
        }
    val effectiveTextColor =
        textColor
    val preferencesManager = remember { UserPreferencesManager.getInstance(context) }
    val displayPreferencesManager = remember { DisplayPreferencesManager.getInstance(context) }
    val characterCardManager = remember { CharacterCardManager.getInstance(context) }
    val themeSnapshot = LocalThemePreferenceSnapshot.current
    val bubbleShowAvatar = themeSnapshot.bubbleShowAvatar
    val glassBlur = themeSnapshot.bubbleGlassBlur
    val glassBorder = themeSnapshot.bubbleGlassBorder
    val glassOverlay = themeSnapshot.bubbleGlassOverlay
    val glassElevation = themeSnapshot.bubbleGlassElevation
    val bubbleWideLayoutEnabled = themeSnapshot.bubbleWideLayoutEnabled
    val customUserAvatarUri = themeSnapshot.customUserAvatarUri
    val globalUserAvatarUri by displayPreferencesManager.globalUserAvatarUri.collectAsState(initial = null)
    val globalUserName by displayPreferencesManager.globalUserName.collectAsState(initial = null)
    val showUserName = themeSnapshot.showUserName
    val avatarShapePref = themeSnapshot.avatarShape
    val avatarCornerRadius = themeSnapshot.avatarCornerRadius
    val bubbleUserUseCustomFont = themeSnapshot.bubbleUserUseCustomFont
    val bubbleUserFontType = themeSnapshot.bubbleUserFontType
    val bubbleUserSystemFontName = themeSnapshot.bubbleUserSystemFontName
    val bubbleUserCustomFontPath = themeSnapshot.bubbleUserCustomFontPath
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    // 她写的心声：从正文里剥出来单独放在气泡上方，正文照原样走
    val heartMatch =
        remember(message.content) {
            Regex("〔心声〕([\\s\\S]*?)〔/心声〕").find(message.content)
        }
    val userHeartText = heartMatch?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    val effectiveContent =
        remember(message.content) {
            message.content.replace(Regex("〔心声〕[\\s\\S]*?〔/心声〕\\n?"), "").trim()
        }

    // Parse message content to separate text and attachments
    val parseResult =
        remember(effectiveContent, isHiddenPlaceholder) {
            if (isHiddenPlaceholder) {
                MessageParseResult(processedText = "", trailingAttachments = emptyList())
            } else {
                parseMessageContent(context, effectiveContent)
            }
        }
    val textContent = parseResult.processedText
    // 用户自己发的链接也出卡片（之前只给 AI 消息做了）
    var userLinkPreview by remember { mutableStateOf<String?>(null) }
    userLinkPreview?.let { url ->
        if (enableDialogs) {
            LinkPreviewDialog(url = url, onDismiss = { userLinkPreview = null })
        }
    }
    val trailingAttachments = parseResult.trailingAttachments
    val replyInfo = parseResult.replyInfo
    val imageLinks = parseResult.imageLinks
    // 图片在后台线程从池子里取出来解码，别压组合线程
    val imageLinkIds = remember(imageLinks) { imageLinks.map { it.id } }
    var imageLinkBitmaps by remember(imageLinkIds) { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }
    LaunchedEffect(imageLinkIds) {
        imageLinkBitmaps =
            if (imageLinkIds.isEmpty()) {
                emptyMap()
            } else {
                withContext(Dispatchers.IO) {
                    imageLinkIds
                        .mapNotNull { id ->
                            val data = ImagePoolManager.getImage(id) ?: return@mapNotNull null
                            val bitmap =
                                runCatching {
                                    ImageBitmapLimiter.decodeDownsampledBitmap(
                                        Base64.decode(data.base64, Base64.DEFAULT)
                                    )
                                }.getOrNull()
                            if (bitmap != null) id to bitmap else null
                        }.toMap()
                }
            }
    }
    val proxySenderName = if (isHiddenPlaceholder) null else parseResult.proxySenderName

    val isProxySender = !proxySenderName.isNullOrBlank()
    val proxyAvatarUri by remember(proxySenderName, themeSnapshot.customAiAvatarUri) {
        if (isProxySender) {
            try {
                runBlocking {
                    val characterCard = characterCardManager.findCharacterCardByName(proxySenderName!!)
                    if (characterCard != null) {
                        preferencesManager.getAiAvatarForCharacterCardFlow(characterCard.id)
                    } else {
                        flowOf(themeSnapshot.customAiAvatarUri)
                    }
                }
            } catch (_: Exception) {
                flowOf(themeSnapshot.customAiAvatarUri)
            }
        } else {
            flowOf(themeSnapshot.customAiAvatarUri)
        }
    }.collectAsState(initial = null)

    val avatarUri = remember(customUserAvatarUri, globalUserAvatarUri, proxyAvatarUri, isProxySender) {
        when {
            isProxySender && !proxyAvatarUri.isNullOrEmpty() -> proxyAvatarUri
            isProxySender -> null
            !customUserAvatarUri.isNullOrEmpty() -> customUserAvatarUri
            !globalUserAvatarUri.isNullOrEmpty() -> globalUserAvatarUri
            else -> null
        }
    }
    val avatarShape = remember(avatarShapePref, avatarCornerRadius) {
        if (avatarShapePref == UserPreferencesManager.AVATAR_SHAPE_SQUARE) {
            RoundedCornerShape(avatarCornerRadius.dp)
        } else {
            CircleShape
        }
    }
    val resolvedDisplayName = if (isProxySender) proxySenderName else globalUserName
    val shouldShowResolvedName = !isHiddenPlaceholder && if (isProxySender) true else showUserName
    val shouldShowAvatar = !isHiddenPlaceholder && bubbleShowAvatar && showUserHeader
    // 图片也跟文字气泡停在同一条右竖线上：有头像就让出头像位，没头像就按 44dp 内缩
    // 图片/表情的右端要跟文字气泡右端站在同一条竖线上：
    // Column 的右端就是气泡右端，图片自己再留白就会往左缩，所以这里不额外留
    val imageRightReserve = 0.dp

    // 添加状态控制内容预览
    val showContentPreview = remember { mutableStateOf(false) }
    val selectedChatAttachment = remember { mutableStateOf<ChatAttachment?>(null) }

    // 添加状态控制图片预览
    val showImagePreview = remember { mutableStateOf(false) }
    val selectedImageBitmap = remember { mutableStateOf<Bitmap?>(null) }
    val baseTypography = MaterialTheme.typography
    val bubbleTypography =
        remember(
            context,
            bubbleUserUseCustomFont,
            bubbleUserFontType,
            bubbleUserSystemFontName,
            bubbleUserCustomFontPath,
            baseTypography,
        ) {
            applyFontFamilyToTypography(
                baseTypography = baseTypography,
                fontFamily =
                    resolveConfiguredFontFamily(
                        context = context,
                        useCustomFont = bubbleUserUseCustomFont,
                        fontType = bubbleUserFontType,
                        systemFontName = bubbleUserSystemFontName,
                        customFontPath = bubbleUserCustomFontPath,
                    ),
            )
        }
    val waterGlassEnabled = !isHiddenPlaceholder && enableWaterGlass && isWaterGlassSupported()
    val liquidGlassEnabled =
        !isHiddenPlaceholder && !waterGlassEnabled && enableLiquidGlass && isLiquidGlassSupported()
    val effectiveBubbleImageStyle =
        if (isHiddenPlaceholder || liquidGlassEnabled || waterGlassEnabled) {
            null
        } else {
            bubbleImageStyle
        }

    MaterialTheme(typography = bubbleTypography) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 0.dp, vertical = if (isHiddenPlaceholder) 0.dp else 4.dp)
    ) {
        // Display reply info above attachments if present
        replyInfo?.let { reply ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    modifier = Modifier.padding(start = 32.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp, 8.dp, 2.dp, 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Reply,
                            contentDescription = context.getString(R.string.reply),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                        
                        Spacer(modifier = Modifier.width(4.dp))
                        
                        Text(
                            text = "${reply.sender}: ${reply.content}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Display image links from pool（多图像微信合并发送：叠成一张卡，左右滑）
        // 图片附件和 pool 里的图合并成一条，都按图片显示，不再出「文件名」小条
        // 图片附件在后台线程解码：Base64 + 位图解码放在组合线程里，一发图就卡
        val attachmentKey =
            remember(trailingAttachments) {
                trailingAttachments.joinToString("|") { it.id }
            }
        var attachmentBitmaps by remember(attachmentKey) { mutableStateOf<List<Bitmap?>>(emptyList()) }
        LaunchedEffect(attachmentKey) {
            val images = trailingAttachments.filter { it.type.startsWith("image/", ignoreCase = true) }
            attachmentBitmaps =
                if (images.isEmpty()) {
                    emptyList()
                } else {
                    withContext(Dispatchers.IO) { images.map { decodeAttachmentBitmap(it.content) } }
                }
        }
        // 表情包（从表情面板发的）用小尺寸显示，不按大图铺开
        // 图片开了"直接处理"后会被转成 link 塞进图片池，附件里的 emoji_ 文件名就丢了，
        // 所以还得从原始消息文本里认一次 emoji_ 附件；只有这一张图时才算表情
        val rawHasEmojiImage =
            remember(effectiveContent) {
                Regex("""filename\s*=\s*\\?["']?emoji_""", RegexOption.IGNORE_CASE)
                    .containsMatchIn(effectiveContent)
            }
        val emojiOnly =
            remember(trailingAttachments, imageLinkIds, rawHasEmojiImage) {
                val imgs =
                    trailingAttachments.filter {
                        it.type.startsWith("image/", ignoreCase = true)
                    }
                if (!rawHasEmojiImage) {
                    imgs.isNotEmpty() && imageLinkIds.isEmpty() &&
                        imgs.all { it.filename.startsWith("emoji_") }
                } else {
                    true
                }
            }
        val bitmaps =
            remember(imageLinkBitmaps, attachmentBitmaps) {
                imageLinkIds.map { imageLinkBitmaps[it] } + attachmentBitmaps
            }

        if (bitmaps.isNotEmpty()) {
            if (bitmaps.size == 1) {
                // 单图：不套白卡，直接按原图比例显示
                // 右端必须跟气泡齐，不能在图右边甩出一条空白
                val only = bitmaps.first()
                if (only == null) {
                    // 图确实没了才留个空位，一个字都不写
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(end = imageRightReserve),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(width = 160.dp, height = 200.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black.copy(alpha = 0.06f)),
                        )
                    }
                } else {
                    val bitmap = only
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(end = imageRightReserve),
                        horizontalArrangement = Arrangement.End,
                    ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = context.getString(R.string.user_uploaded_image),
                        modifier =
                            Modifier
                                .then(
                                    if (emojiOnly) {
                                        Modifier.sizeIn(maxWidth = 78.dp, maxHeight = 78.dp)
                                    } else {
                                        Modifier.widthIn(max = 200.dp).heightIn(max = 260.dp)
                                    }
                                )
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = enableDialogs) {
                                    selectedImageBitmap.value = bitmap
                                    showImagePreview.value = true
                                },
                        contentScale = ContentScale.Fit,
                    )
                    }
                }
            } else {
                // 多图：折成一叠照片，旁边一个小「展开 N」；点开就像照片摊在桌上一样错位铺开
                var imagesExpanded by remember(message.content) { mutableStateOf(false) }
                val cover = bitmaps.firstOrNull { it != null } ?: bitmaps.firstOrNull()
                val cardShape = RoundedCornerShape(10.dp)
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp, start = 32.dp, end = imageRightReserve),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!imagesExpanded) {
                        Text(
                            text = "展开 ${bitmaps.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            modifier =
                                Modifier
                                    .clickable(enabled = enableDialogs) { imagesExpanded = true }
                                    .padding(end = 10.dp)
                        )
                    }
                    if (emojiOnly) {
                        // 表情多选：还是一排小表情，不折
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            bitmaps.forEach { bmp ->
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription =
                                            context.getString(R.string.user_uploaded_image),
                                        modifier =
                                            Modifier
                                                .size(78.dp)
                                                .clip(cardShape)
                                                .clickable(enabled = enableDialogs) {
                                                    selectedImageBitmap.value = bmp
                                                    showImagePreview.value = true
                                                },
                                        contentScale = ContentScale.Crop,
                                    )
                                }
                            }
                        }
                    } else if (!imagesExpanded) {
                        // 折叠：一叠照片，底下的只露个边
                        val cardW = 150.dp
                        val cardH = 190.dp
                        Box(modifier = Modifier.size(width = cardW + 10.dp, height = cardH + 10.dp)) {
                            for (k in 2 downTo 1) {
                                Box(
                                    modifier =
                                        Modifier
                                            .padding(start = (k * 5).dp, top = (k * 5).dp)
                                            .size(width = cardW, height = cardH)
                                            .clip(cardShape)
                                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                                )
                            }
                            if (cover != null) {
                                Image(
                                    bitmap = cover.asImageBitmap(),
                                    contentDescription =
                                        context.getString(R.string.user_uploaded_image),
                                    modifier =
                                        Modifier
                                            .size(width = cardW, height = cardH)
                                            .clip(cardShape)
                                            .clickable(enabled = enableDialogs) {
                                                imagesExpanded = true
                                            },
                                    contentScale = ContentScale.Crop,
                                )
                            }
                        }
                    } else {
                        // 展开：一张一行，竖着排下来
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            bitmaps.forEach { bmp ->
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription =
                                            context.getString(R.string.user_uploaded_image),
                                        modifier =
                                            Modifier
                                                .widthIn(max = 200.dp)
                                                .heightIn(max = 260.dp)
                                                .clip(cardShape)
                                                .clickable(enabled = enableDialogs) {
                                                    selectedImageBitmap.value = bmp
                                                    showImagePreview.value = true
                                                },
                                        contentScale = ContentScale.Fit,
                                    )
                                }
                            }
                            Text(
                                text = "收起",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                modifier =
                                    Modifier
                                        .clickable(enabled = enableDialogs) { imagesExpanded = false }
                                        .padding(top = 2.dp),
                            )
                        }
                    }
                }
            }
        }

        // 这条消息里她到底打了字没有：把所有附件标签剥掉再看还剩什么
        val messagePlainText =
            remember(effectiveContent) {
                ChatMarkupRegex.workspaceAttachmentTag
                    .replace(
                        ChatMarkupRegex.attachmentSelfClosingTag.replace(
                            ChatMarkupRegex.attachmentTag.replace(effectiveContent, ""),
                            ""
                        ),
                        ""
                    )
                    .trim()
            }
        // 文件（非图片）单独占一个气泡，像微信那样，不再贴在文字气泡上方当附件条
        val fileAttachments =
            remember(trailingAttachments, messagePlainText) {
                trailingAttachments
                    .filterNot { it.type.startsWith("image/", ignoreCase = true) }
                    // 两条判据：点名的那几个插件文件一定藏；其余只要她这条消息里一个字都没打、
                    // 附件又不是她从选择器里挑的，也当插件塞的藏掉。她打了字就一律照常显示。
                    .filterNot { attachment ->
                        isAutoAttachedFile(attachment) ||
                            (messagePlainText.isEmpty() && !isPickedByUser(attachment))
                    }
            }
        if (fileAttachments.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp, start = 32.dp),
                horizontalAlignment = Alignment.End,
            ) {
                fileAttachments.forEach { attachment ->
                    val onAttachmentClick: () -> Unit = {
                        if (enableDialogs) {
                            selectedChatAttachment.value =
                                ChatAttachment(
                                    id = attachment.id,
                                    filename = attachment.filename,
                                    mimeType = attachment.type,
                                    size = attachment.size,
                                    content = attachment.content
                                )
                            showContentPreview.value = true
                        }
                    }
                    if (isAutoAttachedFile(attachment)) {
                        // 插件/工具自己带进来的：只给一行小标签
                        CompactFileTag(
                            attachment = attachment,
                            enabled = enableDialogs,
                            textColor = effectiveTextColor,
                            containerColor = effectiveBackgroundColor,
                            waterGlassOn = waterGlassEnabled,
                            liquidGlassOn = liquidGlassEnabled,
                            glassElevation = glassElevation,
                            glassBlur = glassBlur,
                            glassOverlay = glassOverlay,
                            glassBorder = glassBorder,
                            onClick = onAttachmentClick,
                        )
                    } else {
                        FileAttachmentBubble(
                            attachment = attachment,
                            enabled = enableDialogs,
                            textColor = effectiveTextColor,
                            shape =
                                if (bubbleRoundedCornersEnabled) {
                                    RoundedCornerShape(14.dp)
                                } else {
                                    RoundedCornerShape(0.dp)
                                },
                            containerColor = effectiveBackgroundColor,
                            waterGlassOn = waterGlassEnabled,
                            liquidGlassOn = liquidGlassEnabled,
                            glassElevation = glassElevation,
                            glassBlur = glassBlur,
                            glassOverlay = glassOverlay,
                            glassBorder = glassBorder,
                            onClick = onAttachmentClick,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }

        // 只发了图片没说字：不留气泡，只留图
        // 没有文字、只有图或文件：不留空气泡（文件卡/图本身就是那条消息）
        val imageOnly =
            textContent.isBlank() &&
                (// 只有心声没有正文：也别留一个空气泡，爪印就是那条消息
                    userHeartText != null ||
                    bitmaps.isNotEmpty() ||
                    fileAttachments.isNotEmpty() ||
                    // 被隐藏掉的插件附件也算「有东西」，不然会留一个空气泡
                    trailingAttachments.any { attachment ->
                        !attachment.type.startsWith("image/", ignoreCase = true) &&
                            (isAutoAttachedFile(attachment) ||
                                (messagePlainText.isEmpty() && !isPickedByUser(attachment)))
                    })

        // Message bubble
        if (bubbleWideLayoutEnabled && USE_WIDE_USER_LAYOUT) {
            // 宽布局也把心声放在气泡上方，别只在窄布局里有
            if (userHeartText != null && !isHiddenPlaceholder) {
                UserHeartBlock(heartText = userHeartText, tint = effectiveTextColor)
            }
            val headerVisible = shouldShowAvatar || (shouldShowResolvedName && !resolvedDisplayName.isNullOrEmpty())

            if (headerVisible) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (shouldShowResolvedName) {
                        resolvedDisplayName?.takeIf { it.isNotEmpty() }?.let { userName ->
                            Text(
                                text = userName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isProxySender) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (shouldShowAvatar) {
                        if (shouldShowResolvedName && !resolvedDisplayName.isNullOrEmpty()) {
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        if (!avatarUri.isNullOrEmpty()) {
                            Image(
                                painter = rememberAsyncImagePainter(model = Uri.parse(avatarUri)),
                                contentDescription = "User Avatar",
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(avatarShape),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            )
                        } else {
                            Icon(
                                imageVector = if (isProxySender) Icons.Default.Assistant else Icons.Default.Person,
                                contentDescription = "User Avatar",
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(avatarShape),
                                tint = if (isProxySender) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val maxBubbleWidth = maxWidth
                val bubbleShape =
                    if (bubbleRoundedCornersEnabled) {
                        RoundedCornerShape(20.dp, 4.dp, 20.dp, 20.dp)
                    } else {
                        RoundedCornerShape(0.dp)
                    }
                val bubbleModifier =
                    Modifier
                        .widthIn(max = if (isHiddenPlaceholder) minOf(maxBubbleWidth, 320.dp) else maxBubbleWidth)
                        .defaultMinSize(minHeight = 32.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 已读小字已按需求去掉

                    if (effectiveBubbleImageStyle != null) {
                        BubbleImageBackgroundSurface(
                            imageStyle = effectiveBubbleImageStyle,
                            shape = bubbleShape,
                            modifier = bubbleModifier,
                            contentPadding =
                                PaddingValues(
                                    start = bubbleContentPaddingLeft.dp,
                                    top = if (isHiddenPlaceholder) 0.dp else 4.dp,
                                    end = bubbleContentPaddingRight.dp,
                                    bottom = if (isHiddenPlaceholder) 0.dp else 4.dp,
                                ),
                        ) {
                            if (isHiddenPlaceholder) {
                                HiddenUserMessagePlaceholderContent(
                                    titleColor = effectiveTextColor,
                                    subtitleColor = effectiveTextColor.copy(alpha = 0.72f),
                                )
                            } else {
                                UserMessageTextWithCards(
                                    text = textContent,
                                    textColor = effectiveTextColor,
                                    enabled = enableDialogs,
                                    glassEnabled = liquidGlassEnabled || waterGlassEnabled,
                                    onOpen = { userLinkPreview = it },
                                )
                            }
                        }
                    } else {
                        Surface(
                            modifier =
                                bubbleModifier
                                    .waterGlass(
                                        enabled = waterGlassEnabled && !imageOnly,
                                        shape = bubbleShape,
                                        containerColor = effectiveBackgroundColor,
                                        shadowElevation = glassElevation.dp,
                                        borderWidth = 0.7.dp,
                                        overlayAlphaBoost = (glassOverlay * 0.8f),
                                        blurRadius = glassBlur.dp,
                                        borderAlpha = glassBorder,
                                    )
                                    .liquidGlass(
                                        enabled = liquidGlassEnabled && !imageOnly,
                                        shape = bubbleShape,
                                        containerColor = effectiveBackgroundColor,
                                        shadowElevation = glassElevation.dp,
                                        borderWidth = 0.28.dp,
                                        blurRadius = glassBlur.dp,
                                        overlayAlphaBoost = glassOverlay,
                                        enableLens = false,
                                    ),
                            shape = bubbleShape,
                            color =
                                if (imageOnly || liquidGlassEnabled || waterGlassEnabled) {
                                    Color.Transparent
                                } else {
                                    effectiveBackgroundColor
                                },
                            tonalElevation =
                                if (imageOnly || liquidGlassEnabled || waterGlassEnabled || isHiddenPlaceholder) {
                                    0.dp
                                } else {
                                    2.dp
                                },
                        ) {
                            if (isHiddenPlaceholder) {
                                Box(
                                    modifier =
                                        Modifier.padding(
                                            start = bubbleContentPaddingLeft.dp,
                                            top = 0.dp,
                                            end = bubbleContentPaddingRight.dp,
                                            bottom = 0.dp,
                                        ),
                                ) {
                                    HiddenUserMessagePlaceholderContent(
                                        titleColor = effectiveTextColor,
                                        subtitleColor = effectiveTextColor.copy(alpha = 0.72f),
                                    )
                                }
                            } else {
                                UserMessageTextWithCards(
                                    text = textContent,
                                    textColor = effectiveTextColor,
                                    enabled = enableDialogs,
                                    glassEnabled = liquidGlassEnabled || waterGlassEnabled,
                                    onOpen = { userLinkPreview = it },
                                    modifier =
                                        Modifier.padding(
                                            start = bubbleContentPaddingLeft.dp,
                                            top = 4.dp,
                                            end = bubbleContentPaddingRight.dp,
                                            bottom = 4.dp,
                                        ),
                                )
                            }
                        }
                    }
                }
            }
        } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.Top
        ) {
            // 使用Column来垂直排列用户名和消息气泡
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(
                        start = 34.dp,
                        // 不显示头像的续条也留出头像列宽度，保证右侧气泡边缘对齐
                        end = if (shouldShowAvatar) 0.dp else 44.dp
                    ),
                horizontalAlignment = Alignment.End
            ) {
                // 显示用户名（如果开启了显示选项并且设置了用户名）
                val displayName = resolvedDisplayName
                val shouldShowName = shouldShowResolvedName
                if (shouldShowName) {
                    displayName?.let { userName ->
                        if (userName.isNotEmpty()) {
                            Text(
                                text = userName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isProxySender) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 3.dp, end = 4.dp)
                            )
                        }
                    }
                }
                
                // 她说给自己的心里话：折叠时只留爪印，点开才摊开小框
                if (userHeartText != null && !isHiddenPlaceholder) {
                    UserHeartBlock(heartText = userHeartText, tint = effectiveTextColor)
                }

                // Message bubble
                BoxWithConstraints {
                    val maxBubbleWidth = maxWidth * 0.85f
                    val bubbleShape =
                        if (bubbleRoundedCornersEnabled) {
                            if (showTail) {
                                RoundedCornerShape(
                                    topStart = 22.dp,
                                    topEnd = 22.dp,
                                    bottomEnd = 6.dp,
                                    bottomStart = 22.dp,
                                )
                            } else {
                                RoundedCornerShape(22.dp)
                            }
                        } else {
                            RoundedCornerShape(0.dp)
                        }
                    val bubbleModifier =
                        Modifier
                            .widthIn(max = if (isHiddenPlaceholder) minOf(maxBubbleWidth, 320.dp) else maxBubbleWidth)
                            .then(if (imageOnly) Modifier else Modifier.defaultMinSize(minHeight = 32.dp))

                    if (effectiveBubbleImageStyle != null) {
                        BubbleImageBackgroundSurface(
                            imageStyle = effectiveBubbleImageStyle,
                            shape = bubbleShape,
                            modifier = bubbleModifier,
                            contentPadding =
                                PaddingValues(
                                    start = bubbleContentPaddingLeft.dp,
                                    top = if (isHiddenPlaceholder) 0.dp else 4.dp,
                                    end = bubbleContentPaddingRight.dp,
                                    bottom = if (isHiddenPlaceholder) 0.dp else 4.dp,
                                ),
                        ) {
                            if (isHiddenPlaceholder) {
                                HiddenUserMessagePlaceholderContent(
                                    titleColor = effectiveTextColor,
                                    subtitleColor = effectiveTextColor.copy(alpha = 0.72f),
                                )
                            } else {
                                UserMessageTextWithCards(
                                    text = textContent,
                                    textColor = effectiveTextColor,
                                    enabled = enableDialogs,
                                    glassEnabled = liquidGlassEnabled || waterGlassEnabled,
                                    onOpen = { userLinkPreview = it },
                                )
                            }
                        }
                    } else {
                        Surface(
                            modifier =
                                bubbleModifier
                                    .waterGlass(
                                        enabled = waterGlassEnabled && !imageOnly,
                                        shape = bubbleShape,
                                        containerColor = effectiveBackgroundColor,
                                        shadowElevation = glassElevation.dp,
                                        borderWidth = 0.7.dp,
                                        overlayAlphaBoost = (glassOverlay * 0.8f),
                                        blurRadius = glassBlur.dp,
                                        borderAlpha = glassBorder,
                                    )
                                    .liquidGlass(
                                        enabled = liquidGlassEnabled && !imageOnly,
                                        shape = bubbleShape,
                                        containerColor = effectiveBackgroundColor,
                                        shadowElevation = glassElevation.dp,
                                        borderWidth = 0.28.dp,
                                        blurRadius = glassBlur.dp,
                                        overlayAlphaBoost = glassOverlay,
                                        enableLens = false,
                                    ),
                            shape = bubbleShape,
                            color =
                                if (imageOnly || liquidGlassEnabled || waterGlassEnabled) {
                                    Color.Transparent
                                } else {
                                    effectiveBackgroundColor
                                },
                            tonalElevation =
                                if (imageOnly || liquidGlassEnabled || waterGlassEnabled || isHiddenPlaceholder) {
                                    0.dp
                                } else {
                                    2.dp
                                }
                        ) {
                            if (isHiddenPlaceholder) {
                                Box(
                                    modifier =
                                        Modifier.padding(
                                            start = bubbleContentPaddingLeft.dp,
                                            top = 0.dp,
                                            end = bubbleContentPaddingRight.dp,
                                            bottom = 0.dp,
                                        ),
                                ) {
                                    HiddenUserMessagePlaceholderContent(
                                        titleColor = effectiveTextColor,
                                        subtitleColor = effectiveTextColor.copy(alpha = 0.72f),
                                    )
                                }
                            } else {
                                UserMessageTextWithCards(
                                    text = textContent,
                                    textColor = effectiveTextColor,
                                    enabled = enableDialogs,
                                    glassEnabled = liquidGlassEnabled || waterGlassEnabled,
                                    onOpen = { userLinkPreview = it },
                                    modifier =
                                        Modifier.padding(
                                            start = bubbleContentPaddingLeft.dp,
                                            top = 4.dp,
                                            end = bubbleContentPaddingRight.dp,
                                            bottom = 4.dp,
                                        ),
                                )
                            }
                        }
                    }
                }
            }
            if (shouldShowAvatar) {
                Spacer(modifier = Modifier.width(8.dp))
                // Avatar
                if (!avatarUri.isNullOrEmpty()) {
                    Image(
                        painter = rememberAsyncImagePainter(model = Uri.parse(avatarUri)),
                        contentDescription = "User Avatar",
                        modifier = Modifier
                            .size(32.dp)
                            .clip(avatarShape),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                } else {
                    Icon(
                        imageVector = if (isProxySender) Icons.Default.Assistant else Icons.Default.Person,
                        contentDescription = "User Avatar",
                        modifier = Modifier
                            .size(32.dp)
                            .clip(avatarShape),
                        tint = if (isProxySender) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        }
    }
    }


    // 内容预览对话框
    if (enableDialogs && showContentPreview.value) {
        AttachmentViewerDialog(
            visible = true,
            attachment = selectedChatAttachment.value,
            onDismiss = { showContentPreview.value = false }
        )
    }

    // 图片预览对话框
    if (enableDialogs && showImagePreview.value && selectedImageBitmap.value != null) {
        Dialog(onDismissRequest = { showImagePreview.value = false }) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // 头部
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.image_preview),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        
                        IconButton(onClick = { showImagePreview.value = false }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.close),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    // 图片显示区域
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 500.dp)
                            .clip(RoundedCornerShape(8.dp))
                    ) {
                        selectedImageBitmap.value?.let { bitmap ->
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.fillMaxWidth(),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }
                }
            }
        }
    }
}

data class MessageParseResult(
    val processedText: String,
    val trailingAttachments: List<AttachmentData>,
    val replyInfo: ReplyInfo? = null,
    val imageLinks: List<ImageLinkData> = emptyList(),
    val proxySenderName: String? = null
)

data class ReplyInfo(
    val sender: String,
    val timestamp: Long,
    val content: String
)

data class ImageLinkData(
    val id: String,
    val bitmap: Bitmap?
)

/**
 * Parses the message content to extract text and attachments Keeps inline attachments as @filename
 * in the text Extracts trailing attachments that appear at the end of the message
 */
private fun parseMessageContent(context: android.content.Context, content: String): MessageParseResult {
    // First, strip out any <memory> tags so they are not displayed in the UI.
    var cleanedContent =
        content.replace(ChatMarkupRegex.memoryTag, "").trim()

    val proxySenderMatch = ChatMarkupRegex.proxySenderTag.find(cleanedContent)
    val proxySenderName = proxySenderMatch?.groupValues?.getOrNull(1)
    if (proxySenderMatch != null) {
        cleanedContent = cleanedContent.replace(proxySenderMatch.value, "").trim()
    }

    // Extract image link tags and load from pool
    // 只收集 id，位图解码交给 UI 在后台做：在主线程 Base64 + 解码，一滚动就卡
    val imageLinks = mutableListOf<ImageLinkData>()
    MediaLinkParser.extractImageLinkIds(cleanedContent).forEach { id ->
        imageLinks.add(ImageLinkData(id, null))
    }
    cleanedContent = MediaLinkParser.removeImageLinks(cleanedContent).trim()

    val mediaLinkAttachments = mutableListOf<AttachmentData>()
    MediaLinkParser.extractMediaLinkTags(cleanedContent).forEach { tag ->
        val filename = when (tag.type) {
            "audio" -> "Audio"
            "video" -> "Video"
            "file" -> tag.fileName.orEmpty()
            else -> tag.type
        }
        val mimeType = when (tag.type) {
            "audio" -> "audio/*"
            "video" -> "video/*"
            "file" -> "application/pdf"
            else -> "application/octet-stream"
        }
        mediaLinkAttachments.add(
            AttachmentData(
                id = "media_pool:${tag.id}",
                filename = filename,
                type = mimeType,
                size = 0L,
                content = ""
            )
        )
    }
    cleanedContent = MediaLinkParser.removeMediaLinks(cleanedContent).trim()

    // Extract reply information
    val replyMatch = ChatMarkupRegex.replyToTag.find(cleanedContent)
    val replyInfo = replyMatch?.let { match ->
        val fullContent = match.groupValues[3]
        // 指示语，用于从回复内容中提取纯净的预览文本
        val instruction = context.getString(R.string.chat_reply_instruction)
        val displayContent = fullContent
            .removePrefix(instruction)
            .trim()
            .removeSurrounding("\"")

        ReplyInfo(
            sender = match.groupValues[1],
            timestamp = match.groupValues[2].toLongOrNull() ?: 0L,
            content = displayContent
        )
    }
    
    // Remove reply tag from content
    cleanedContent = replyMatch?.let { 
        cleanedContent.replace(it.value, "").trim() 
    } ?: cleanedContent

    val workspaceAttachments = mutableListOf<AttachmentData>()
    // Extract workspace context as a special attachment
    val workspaceMatch = ChatMarkupRegex.workspaceAttachmentTag.find(cleanedContent)
    if (workspaceMatch != null) {
        val workspaceContent = workspaceMatch.value
        workspaceAttachments.add(
            AttachmentData(
                id = "workspace_context",
                filename = context.getString(R.string.chat_workspace_status),
                type = "application/vnd.workspace-context+xml",
                size = workspaceContent.length.toLong(),
                content = workspaceContent
            )
        )
        cleanedContent = cleanedContent.replace(workspaceContent, "").trim()
    }

    val attachments = mutableListOf<AttachmentData>()
    val trailingAttachments = mutableListOf<AttachmentData>()
    val messageText = StringBuilder()

    // 先用简单的分割方式检测有没有附件标签
    if (!cleanedContent.contains("<attachment")) {
        return MessageParseResult(
            cleanedContent,
            workspaceAttachments + mediaLinkAttachments,
            replyInfo,
            imageLinks,
            proxySenderName
        )
    }

    try {
        // Enhanced regex pattern to find attachments in both formats:
        // 1. New format (paired tags): <attachment ...>content</attachment>
        // 2. Old format (self-closing): <attachment ... content="..." />
        // 注意：优先匹配新格式（配对标签），回退到旧格式（自闭合标签）
        val pairedTagPattern = ChatMarkupRegex.attachmentDataTag
        val selfClosingPattern = ChatMarkupRegex.attachmentDataSelfClosingTag

        // Try to find matches with both patterns
        val pairedMatches = pairedTagPattern.findAll(cleanedContent).toList()
        val selfClosingMatches = selfClosingPattern.findAll(cleanedContent).toList()
        
        // Combine and sort all matches by position
        val allMatches = (pairedMatches.map { it to true } + selfClosingMatches.map { it to false })
                .sortedBy { it.first.range.first }
        
        // Remove overlapping matches (prefer paired tag format)
        val matches = mutableListOf<Pair<MatchResult, Boolean>>()
        var lastEnd = -1
        allMatches.forEach { (match, isPaired) ->
                if (match.range.first > lastEnd) {
                        matches.add(match to isPaired)
                        lastEnd = match.range.last
                }
        }
        
        if (matches.isEmpty()) {
                return MessageParseResult(
                    cleanedContent,
                    workspaceAttachments + mediaLinkAttachments,
                    replyInfo,
                    imageLinks,
                    proxySenderName
                )
        }

        // Determine which attachments form a contiguous block at the end
        val trailingAttachmentIndices = mutableSetOf<Int>()
        if (matches.isNotEmpty()) {
                val contentAfterLast = cleanedContent.substring(matches.last().first.range.last + 1)
                if (contentAfterLast.isBlank()) {
                        trailingAttachmentIndices.add(matches.size - 1)
                        for (i in matches.size - 2 downTo 0) {
                                val textBetween = cleanedContent.substring(matches[i].first.range.last + 1, matches[i + 1].first.range.first)
                                if (textBetween.isBlank()) {
                                        trailingAttachmentIndices.add(i)
                                } else {
                                        break
                                }
                        }
                }
        }

        // Process all attachments
        var lastIndex = 0
        matches.forEachIndexed { index, (matchResult, isPaired) ->
                // Add text before this attachment
                val startIndex = matchResult.range.first

                // Extract attachment data
                val id = matchResult.groupValues[1]
                val filename = matchResult.groupValues[2]
                val type = matchResult.groupValues[3]
                val size = matchResult.groupValues[4].toLongOrNull() ?: 0L
                // For paired tags, content is in group 5; for self-closing, it's also in group 5
                val attachmentContent = matchResult.groupValues[5]

                // Create attachment data object, including content if available
                val attachment =
                        AttachmentData(
                                id = id,
                                filename = filename,
                                type = type,
                                size = size,
                                content = attachmentContent
                        )

                val isTrailingAttachment = trailingAttachmentIndices.contains(index)

                // 特殊处理屏幕内容附件，始终将其作为trailing attachment
                val isScreenContent =
                        (type == "text/json" && filename == "screen_content.json")

                val shouldBeTrailing = isTrailingAttachment || isScreenContent

                if (startIndex > lastIndex) {
                        val textBefore = cleanedContent.substring(lastIndex, startIndex)
                        // Only append text if it's before an inline attachment,
                        // or if it's before the very first trailing attachment.
                        if (!shouldBeTrailing || (trailingAttachmentIndices.isNotEmpty() && index == trailingAttachmentIndices.minOrNull())) {
                                messageText.append(textBefore)
                        }
                }

                if (shouldBeTrailing) {
                        // This is a trailing attachment, extract it
                        trailingAttachments.add(attachment)
                } else {
                        // This is an inline attachment, keep it in the text as @filename
                        messageText.append("@${filename}")
                        // Also add to general attachments list for reference
                        attachments.add(attachment)
                }

                lastIndex = matchResult.range.last + 1
        }

        // Add any remaining text if the last part of the message was not a trailing attachment
        if (lastIndex < cleanedContent.length) {
                messageText.append(cleanedContent.substring(lastIndex))
        }

        trailingAttachments.addAll(0, mediaLinkAttachments)
        trailingAttachments.addAll(0, workspaceAttachments)
        return MessageParseResult(
            messageText.toString(),
            trailingAttachments,
            replyInfo,
            imageLinks,
            proxySenderName
        )
    } catch (e: Exception) {
        // 如果解析失败，返回原始内容
        com.ai.assistance.operit.util.AppLogger.e("BubbleUserMessageComposable", "Failed to parse message content", e)
        return MessageParseResult(
            cleanedContent,
            workspaceAttachments,
            replyInfo,
            imageLinks,
            proxySenderName
        )
    }
}

/** Data class for attachment information */
data class AttachmentData(
    val id: String,
    val filename: String,
    val type: String,
    val size: Long = 0,
    val content: String = "" // Added content field
)

/** Compact attachment tag component for displaying in user messages */
@Composable
private fun AttachmentTag(
    attachment: AttachmentData,
    textColor: Color,
    backgroundColor: Color,
    enabled: Boolean = true,
    onClick: (AttachmentData) -> Unit = {}
) {
    val context = LocalContext.current
    // 根据附件类型选择图标
    val icon: ImageVector =
        when {
            attachment.type.startsWith("image/") -> Icons.Default.Image
            attachment.type.startsWith("audio/") -> Icons.Default.VolumeUp
            attachment.type.startsWith("video/") -> Icons.Default.PlayArrow
            attachment.type == "text/json" && attachment.filename == "screen_content.json" ->
                Icons.Default.ScreenshotMonitor
            attachment.type == "application/vnd.workspace-context+xml" -> Icons.Default.Code
            else -> Icons.Default.Description
        }

    // 根据附件类型调整显示标签
    val displayLabel =
        when {
            attachment.type == "text/json" && attachment.filename == "screen_content.json" -> context.getString(R.string.screen_content)
            attachment.type == "application/vnd.workspace-context+xml" -> context.getString(R.string.workspace)
            else -> attachment.filename
        }

    Surface(
        modifier =
            Modifier.height(24.dp)
                .padding(vertical = 2.dp)
                .clickable(
                    enabled =
                        enabled &&
                            (
                                attachment.content.isNotEmpty() ||
                                    attachment.id.startsWith("/") ||
                                    attachment.id.startsWith("content://") ||
                                    attachment.id.startsWith("file://") ||
                                    attachment.id.startsWith("media_pool:") ||
                                    attachment.type.startsWith("image/")
                            ),
                    onClick = { onClick(attachment) }
                ),
        shape = RoundedCornerShape(12.dp),
        color = backgroundColor.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = textColor.copy(alpha = 0.8f)
            )

            Spacer(modifier = Modifier.width(4.dp))

            Text(
                text = displayLabel,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = textColor,
                modifier = Modifier.widthIn(max = 120.dp)
            )
        }
    }
}

/** 图片附件里的内容可能是 base64，也可能是本地路径，两种都试。 */
private fun decodeAttachmentBitmap(content: String): Bitmap? {
    val raw = content.trim()
    if (raw.isEmpty()) return null
    return try {
        if (raw.startsWith("/") || raw.startsWith("file://")) {
            val path = raw.removePrefix("file://")
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(path, bounds)
            val opts =
                android.graphics.BitmapFactory.Options().apply {
                    inSampleSize = attachmentSampleSize(bounds.outWidth, bounds.outHeight)
                }
            android.graphics.BitmapFactory.decodeFile(path, opts)
        } else {
            val payload = raw.substringAfter("base64,", raw)
            ImageBitmapLimiter.decodeDownsampledBitmap(Base64.decode(payload, Base64.DEFAULT))
        }
    } catch (e: Exception) {
        null
    }
}

/** 微信式文件卡：左边类型图标（带类型字样），右边文件名 + 「大小 · 类型 文件」。 */
@Composable
private fun FileAttachmentBubble(
    attachment: AttachmentData,
    enabled: Boolean,
    textColor: Color,
    shape: RoundedCornerShape,
    containerColor: Color,
    waterGlassOn: Boolean,
    liquidGlassOn: Boolean,
    glassElevation: Float,
    glassBlur: Float,
    glassOverlay: Float,
    glassBorder: Float,
    onClick: () -> Unit,
) {
    val label = fileTypeLabel(attachment.type, attachment.filename)
    // 材质跟气泡保持一致：气泡是磨砂这就是磨砂，气泡是玻璃这就是玻璃
    Surface(
        modifier =
            Modifier
                .widthIn(max = 264.dp)
                .waterGlass(
                    enabled = waterGlassOn,
                    shape = shape,
                    containerColor = containerColor,
                    shadowElevation = glassElevation.dp,
                    borderWidth = 0.7.dp,
                    overlayAlphaBoost = (glassOverlay * 0.8f),
                    blurRadius = glassBlur.dp,
                    borderAlpha = glassBorder,
                )
                .liquidGlass(
                    enabled = liquidGlassOn,
                    shape = shape,
                    containerColor = containerColor,
                    shadowElevation = glassElevation.dp,
                    borderWidth = 0.28.dp,
                    blurRadius = glassBlur.dp,
                    overlayAlphaBoost = glassOverlay,
                    enableLens = false,
                ),
        shape = shape,
        color =
            if (liquidGlassOn || waterGlassOn) {
                Color.Transparent
            } else {
                containerColor
            },
        tonalElevation = if (liquidGlassOn || waterGlassOn) 0.dp else 2.dp,
    ) {
        Row(
            modifier =
                Modifier
                    .clickable(enabled = enabled) { onClick() }
                    .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier =
                    Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(fileTypeAccent(attachment.type, attachment.filename)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = fileTypeIcon(attachment.type, attachment.filename),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(17.dp),
                )
                Text(
                    text = label,
                    color = Color.White,
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = attachment.filename.ifBlank { "文件" },
                    color = textColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = formatFileSize(attachment.size) + " · " + label + " 文件",
                    color = textColor.copy(alpha = 0.55f),
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * 插件/工具自己塞进对话里的文件：只留一行小标签，跟气泡一个材质，但别占屏幕。
 */
@Composable
private fun CompactFileTag(
    attachment: AttachmentData,
    enabled: Boolean,
    textColor: Color,
    containerColor: Color,
    waterGlassOn: Boolean,
    liquidGlassOn: Boolean,
    glassElevation: Float,
    glassBlur: Float,
    glassOverlay: Float,
    glassBorder: Float,
    onClick: () -> Unit,
) {
    val tagShape = RoundedCornerShape(11.dp)
    Surface(
        modifier =
            Modifier
                .widthIn(max = 190.dp)
                .waterGlass(
                    enabled = waterGlassOn,
                    shape = tagShape,
                    containerColor = containerColor,
                    shadowElevation = (glassElevation * 0.4f).dp,
                    borderWidth = 0.7.dp,
                    overlayAlphaBoost = (glassOverlay * 0.8f),
                    blurRadius = glassBlur.dp,
                    borderAlpha = glassBorder,
                )
                .liquidGlass(
                    enabled = liquidGlassOn,
                    shape = tagShape,
                    containerColor = containerColor,
                    shadowElevation = (glassElevation * 0.4f).dp,
                    borderWidth = 0.28.dp,
                    blurRadius = glassBlur.dp,
                    overlayAlphaBoost = glassOverlay,
                    enableLens = false,
                ),
        shape = tagShape,
        color =
            if (liquidGlassOn || waterGlassOn) {
                Color.Transparent
            } else {
                containerColor.copy(alpha = 0.5f)
            },
        tonalElevation = if (liquidGlassOn || waterGlassOn) 0.dp else 1.dp,
    ) {
        Row(
            modifier =
                Modifier
                    .clickable(enabled = enabled) { onClick() }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = fileTypeIcon(attachment.type, attachment.filename),
                contentDescription = null,
                tint = fileTypeAccent(attachment.type, attachment.filename),
                modifier = Modifier.size(12.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = attachment.filename.ifBlank { "文件" },
                color = textColor.copy(alpha = 0.85f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 这个附件是不是插件/工具自己带进来的。
 * 她在输入框里主动挑的文件，id 一般是 content:// 或 media_pool:，走大卡片；
 * 指向本地绝对路径或 file:// 的，基本都是工作区/插件塞进来的，只给一行小标签。
 */
/** 她通过「+」或相册挑的文件：URI 型来源，一律当她自己发的。 */
private fun isPickedByUser(attachment: AttachmentData): Boolean {
    val id = attachment.id
    return id.startsWith("content://") || id.startsWith("media_pool:")
}

private fun isAutoAttachedFile(attachment: AttachmentData): Boolean {
    val id = attachment.id
    val name = attachment.filename.lowercase()
    // 认名不认路径：插件塞进来的上下文包文件名是固定的，
    // 而她自己从下载/相册/工作区挑的文件路径根本猜不准，按路径判会把她发的也一起藏了。
    if (attachment.type == "application/vnd.workspace-context+xml") return true
    if (attachment.type.contains("workspace_attachment", ignoreCase = true)) return true
    if (attachment.type == "text/json" && name == "screen_content.json") return true
    if (id.startsWith("message_insert_extra_")) return true
    if (name.startsWith("time:")) return true
    // 只认这几个确切的插件文件名，绝不按后缀泛匹配：她自己的 txt 叫什么都得显示
    if (name in AUTO_ATTACHED_EXACT_NAMES) return true
    return false
}

private val AUTO_ATTACHED_EXACT_NAMES =
    setOf(
        "snowluma_bridge_context.txt",
        "extra_info_time.txt",
        "extra_info_battery.txt",
        "extra_info_weather.txt",
        "extra_info_location.txt",
        "extra_info_notifications.txt",
    )

private val FILE_AUDIO_LABELS = setOf("M4A", "MP3", "WAV", "AAC", "FLAC", "OGG", "AMR", "AUDIO")
private val FILE_ARCHIVE_LABELS = setOf("ZIP", "RAR", "7Z", "TAR", "GZ", "APK")
private val FILE_CODE_LABELS = setOf("KT", "JAVA", "PY", "JS", "TS", "JSON", "XML", "HTML", "SH")

private fun fileTypeLabel(mimeType: String, filename: String): String {
    val ext = filename.substringAfterLast('.', "").uppercase()
    if (ext.isNotEmpty() && ext.length <= 4) return ext
    return when {
        mimeType.startsWith("audio/", ignoreCase = true) -> "音频"
        mimeType.startsWith("video/", ignoreCase = true) -> "视频"
        mimeType.contains("pdf", ignoreCase = true) -> "PDF"
        mimeType.contains("zip", ignoreCase = true) -> "ZIP"
        mimeType.startsWith("text/", ignoreCase = true) -> "TXT"
        else -> "文件"
    }
}

private fun fileTypeIcon(mimeType: String, filename: String): ImageVector {
    val label = fileTypeLabel(mimeType, filename)
    return when {
        label in FILE_AUDIO_LABELS || mimeType.startsWith("audio/", ignoreCase = true) -> Icons.Filled.PlayArrow
        label in FILE_CODE_LABELS -> Icons.Filled.Code
        else -> Icons.Filled.Description
    }
}

private fun fileTypeAccent(mimeType: String, filename: String): Color {
    val label = fileTypeLabel(mimeType, filename)
    return when {
        label in FILE_AUDIO_LABELS || mimeType.startsWith("audio/", ignoreCase = true) -> Color(0xFFB07CF0)
        label in FILE_ARCHIVE_LABELS -> Color(0xFFE8A33D)
        label in FILE_CODE_LABELS -> Color(0xFF5FA8F5)
        label == "PDF" -> Color(0xFFE2604E)
        label == "DOC" || label == "DOCX" -> Color(0xFF4A86E8)
        label == "XLS" || label == "XLSX" || label == "CSV" -> Color(0xFF3F9B63)
        label == "PPT" || label == "PPTX" -> Color(0xFFE2763C)
        else -> Color(0xFF8C8C94)
    }
}

private fun formatFileSize(size: Long): String {
    if (size <= 0L) return "未知大小"
    val kb = size / 1024.0
    return when {
        kb < 1 -> "$size B"
        kb < 1024 -> "${kb.toInt()} KB"
        else -> String.format(java.util.Locale.US, "%.1f MB", kb / 1024.0)
    }
}

/** 手边没有下采样工具类时，按目标 720px 自己算个 inSampleSize。 */
private fun attachmentSampleSize(width: Int, height: Int): Int {
    if (width <= 0 || height <= 0) return 1
    var sample = 1
    val longEdge = maxOf(width, height)
    while (longEdge / (sample * 2) >= 720) {
        sample *= 2
    }
    return sample
}


/**
 * 用户气泡里的文字：带链接时在下面挂一条链接卡片，没链接就原样一行字。
 * 保留原来的 textColor / typography，不改变原有排版。
 */
@Composable
private fun UserMessageTextWithCards(
    text: String,
    textColor: Color,
    enabled: Boolean,
    glassEnabled: Boolean,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val urls = remember(text) { LinkCardExtractor.extract(text) }
    if (urls.isEmpty()) {
        Text(
            text = text,
            modifier = modifier,
            color = textColor,
            style = MaterialTheme.typography.bodyMedium,
        )
    } else {
        Column(modifier = modifier) {
            Text(
                text = text,
                color = textColor,
                style = MaterialTheme.typography.bodyMedium,
            )
            LinkCardStrip(
                urls = urls,
                enabled = enabled,
                glassEnabled = glassEnabled,
                onOpen = onOpen,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/**
 * 她的心声：折叠时只有一对爪印和一个小箭头，不带底、不带字；
 * 点开才在她气泡上方摊开一个虚线小框，把心里话原文放进去。
 */
@Composable
private fun UserHeartBlock(heartText: String, tint: Color) {
    var expanded by remember(heartText) { mutableStateOf(false) }
    val heartColor = tint.copy(alpha = 0.62f)

    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp, end = 4.dp),
        horizontalAlignment = Alignment.End,
    ) {
        Row(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Pets,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = heartColor,
            )
            Icon(
                imageVector = Icons.Default.Pets,
                contentDescription = null,
                modifier = Modifier.size(11.dp).padding(start = 1.dp),
                tint = heartColor,
            )
            Icon(
                imageVector =
                    if (expanded) {
                        Icons.Default.KeyboardArrowUp
                    } else {
                        Icons.Default.KeyboardArrowDown
                    },
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = heartColor,
            )
        }

        if (expanded) {
            Box(
                modifier =
                    Modifier
                        .padding(top = 4.dp)
                        .widthIn(max = 260.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(tint.copy(alpha = 0.05f))
                        .drawBehind {
                            drawRoundRect(
                                color = tint.copy(alpha = 0.32f),
                                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                                style =
                                    Stroke(
                                        width = 1.dp.toPx(),
                                        pathEffect =
                                            PathEffect.dashPathEffect(
                                                floatArrayOf(6.dp.toPx(), 5.dp.toPx()),
                                            ),
                                    ),
                            )
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = heartText,
                    color = tint.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
