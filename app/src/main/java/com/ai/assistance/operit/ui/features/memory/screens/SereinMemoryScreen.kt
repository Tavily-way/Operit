package com.ai.assistance.operit.ui.features.memory.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ai.assistance.operit.data.remote.SereinWakeClient
import kotlinx.coroutines.launch

private const val PAGE_SIZE = 50

/**
 * Serein 记忆库页面：读走 9000 网关的只读接口（卡片分页 + 单卡正文 + 原话检索），
 * 写仍然由 AI 调 MCP 的 write_scene 完成。
 */
@Composable
fun SereinMemoryScreen(onOpenLocal: () -> Unit = {}) {
    val scope = rememberCoroutineScope()

    var cards by remember { mutableStateOf(emptyList<SereinWakeClient.Card>()) }
    var offset by remember { mutableStateOf(0) }
    var hasMore by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var previews by remember { mutableStateOf(mapOf<String, String>()) }
    var error by remember { mutableStateOf<String?>(null) }

    var query by remember { mutableStateOf("") }
    var showingRaw by remember { mutableStateOf(false) }
    var rawHits by remember { mutableStateOf(emptyList<SereinWakeClient.RawHit>()) }

    var detail by remember { mutableStateOf<SereinWakeClient.CardDetail?>(null) }
    var detailLoading by remember { mutableStateOf(false) }

    val loadMore: () -> Unit = {
        if (!loading && hasMore) {
            loading = true
            scope.launch {
                val page = SereinWakeClient.cards(PAGE_SIZE, offset)
                if (page == null) {
                    error = "连不上 Serein 网关（9000）"
                } else {
                    val fresh = page.items
                    cards = cards + fresh
                    offset = offset + fresh.size
                    hasMore = fresh.isNotEmpty()
                    error = null
                    loading = false
                    return@launch
                }
                loading = false
            }
        }
    }

    val runSearch: () -> Unit = {
        val q = query.trim()
        if (q.isEmpty()) {
            showingRaw = false
            rawHits = emptyList()
        } else {
            loading = true
            scope.launch {
                val page = SereinWakeClient.rawSearch(q, "-", 30)
                rawHits = page?.items ?: emptyList()
                showingRaw = true
                error = if (page == null) "连不上 Serein 网关（9000）" else null
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { loadMore() }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
    ) {
        // 顶部：标题 + 切回本地库
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "记忆库", fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "已加载 ${cards.size} 张 · Serein",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onOpenLocal) { Text("本地库", fontSize = 12.sp) }
        }

        // 搜索框：输关键词查原话，清空回到卡片
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                if (it.isBlank()) {
                    showingRaw = false
                    rawHits = emptyList()
                }
            },
            placeholder = { Text("搜原话，或留空看卡片", fontSize = 13.sp) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { runSearch() }),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )

        error?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (showingRaw) {
                if (rawHits.isEmpty() && !loading) {
                    EmptyHint(text = "原话里没搜到「$query」")
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(rawHits) { hit ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = if (hit.role == "user") "我" else "他",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(text = hit.text, fontSize = 13.sp, lineHeight = 20.sp)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = hit.at.replace("T", " ").take(16),
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(12.dp)) }
                    }
                }
            } else {
                if (cards.isEmpty() && !loading) {
                    EmptyHint(text = "还没有卡片")
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(cards) { card ->
                            // 只在卡片真的出现在屏幕上时才拉正文摘要，不预先拉一堆
                            LaunchedEffect(card.id) {
                                if (previews[card.id] == null) {
                                    val d = SereinWakeClient.card(card.id)
                                    val t = d?.text?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
                                    if (t.isNotEmpty()) {
                                        val line = if (t.length > 64) t.take(64) + "…" else t
                                        previews = previews + (card.id to line)
                                    }
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(14.dp),
                                modifier =
                                    Modifier.fillMaxWidth().clickable {
                                        detailLoading = true
                                        scope.launch {
                                            detail = SereinWakeClient.card(card.id)
                                            detailLoading = false
                                        }
                                    },
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = card.title.ifBlank { "（无标题）" },
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    previews[card.id]?.let { p ->
                                        Text(
                                            text = p,
                                            fontSize = 12.sp,
                                            lineHeight = 18.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                    }
                                    Text(
                                        text = "${card.date} · ${card.chars} 字",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (loading) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                } else if (hasMore) {
                                    // 滚到底就自动接下一页，不用手点
                                    LaunchedEffect(cards.size) { loadMore() }
                                    TextButton(onClick = loadMore) { Text("加载更多", fontSize = 12.sp) }
                                } else {
                                    Text(
                                        text = "到底了",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (loading && cards.isEmpty() && !showingRaw) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                }
            }
        }
    }

    // 单卡正文
    detail?.let { d ->
        AlertDialog(
            onDismissRequest = { detail = null },
            title = {
                Text(
                    text = d.title.ifBlank { "记忆" },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            text = {
                Column(
                    modifier =
                        Modifier
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = d.date,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(text = d.text, fontSize = 14.sp, lineHeight = 23.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { detail = null }) { Text("关掉") }
            },
        )
    }

    if (detailLoading) {
        Box(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        }
    }
}

@Composable
private fun EmptyHint(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
