package com.ai.assistance.operit.ui.features.chat.components.linkcard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ai.assistance.operit.ui.theme.appGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 气泡下方的链接卡片。抓不到 Open Graph 时退化成“域名 + 链接”，不会留空。
 */
@Composable
fun LinkCardStrip(
    urls: List<String>,
    enabled: Boolean,
    glassEnabled: Boolean,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (enabled && urls.isNotEmpty()) {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            urls.forEach { url ->
                LinkCardItem(url = url, glassEnabled = glassEnabled, onOpen = onOpen)
            }
        }
    }
}

@Composable
private fun LinkCardItem(
    url: String,
    glassEnabled: Boolean,
    onOpen: (String) -> Unit,
) {
    var data by remember(url) { mutableStateOf(LinkCardFetcher.cached(url)) }
    LaunchedEffect(url) {
        if (data == null) {
            val loaded = withContext(Dispatchers.IO) { LinkCardFetcher.fetch(url) }
            if (loaded != null) data = loaded
        }
    }

    val info = data
    val host = remember(url) { LinkCardExtractor.hostOf(url) }
    val title = info?.title?.takeIf { it.isNotBlank() } ?: host.ifBlank { url }
    val description = info?.description.orEmpty()
    val imageUrl = info?.imageUrl.orEmpty()
    val site = info?.site?.takeIf { it.isNotBlank() } ?: host

    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier =
            Modifier
                .widthIn(max = 264.dp)
                .appGlass(
                    enabled = glassEnabled,
                    shape = shape,
                    tint = MaterialTheme.colorScheme.surface,
                    elevation = 4.dp,
                )
                .clip(shape)
                .clickable { onOpen(url) }
                .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (imageUrl.isNotBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)),
            )
            Spacer(Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f, fill = false)) {
            Text(
                text = title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (description.isNotBlank()) {
                Text(
                    text = description,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 10.5f.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = site,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 10f.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            )
        }
    }
}
