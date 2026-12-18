package com.ai.assistance.operit.ui.features.chat.components

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter

private const val CHAT_HEADER_CHARACTER_NAME_MAX_LENGTH = 12

private fun String.toChatHeaderName(maxLength: Int = CHAT_HEADER_CHARACTER_NAME_MAX_LENGTH): String {
        return if (length <= maxLength) this else take(maxLength) + "…"
}

/**
 * 顶栏只剩两样：左边紧挨三条杠的头像，和正中间的角色名。
 * 历史、画中画、终端、Web 开发、上下文占用都挪进了侧栏的 AI 功能分组。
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
        val displayCharacterName = activeCharacterName.toChatHeaderName(14)

        Box(modifier = modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                // 头像靠左，紧挨三条杠，点它等于切换角色卡
                Box(
                        modifier =
                                Modifier
                                        .align(Alignment.CenterStart)
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondaryContainer)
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
                                        modifier = Modifier.padding(4.dp)
                                )
                        }
                }

                // 名字压在整行正中
                Row(
                        modifier =
                                Modifier
                                        .align(Alignment.Center)
                                        .offset(x = (-24).dp)
                                        .widthIn(max = 220.dp)
                                        .clip(CircleShape)
                                        .clickable(onClick = onCharacterClick)
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                ) {
                        Text(
                                text = displayCharacterName,
                                fontSize = 17.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface
                        )
                }
        }
}
