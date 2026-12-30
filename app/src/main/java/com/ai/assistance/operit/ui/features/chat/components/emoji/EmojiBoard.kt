package com.ai.assistance.operit.ui.features.chat.components.emoji

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.documentfile.provider.DocumentFile
import com.ai.assistance.operit.ui.theme.LocalThemePreferenceSnapshot
import com.ai.assistance.operit.ui.theme.liquidGlass
import com.ai.assistance.operit.ui.theme.waterGlass
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 表情包板：跟输入框的「+」并排放的一个入口。
 *
 * 目录结构就是分类（标签）：
 *   根目录/
 *     ├─ 开心/xxx.gif
 *     ├─ 委屈/yyy.png
 *     └─ 未分类/zzz.jpg
 * 每个子文件夹名就是标签，点进去就是那一组表情。
 * 根目录自己挑一次（SAF 目录授权），之后一直记住。
 */
private const val EMOJI_PREFS = "echo_emoji_board"
private const val KEY_TREE_URI = "tree_uri"
private const val UNCATEGORIZED = "未分类"

object EmojiBoardPrefs {
    fun treeUri(context: Context): Uri? {
        val raw = context.getSharedPreferences(EMOJI_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_TREE_URI, null) ?: return null
        return runCatching { Uri.parse(raw) }.getOrNull()
    }

    fun setTreeUri(context: Context, uri: Uri?) {
        context.getSharedPreferences(EMOJI_PREFS, Context.MODE_PRIVATE)
            .edit()
            .apply {
                if (uri == null) remove(KEY_TREE_URI) else putString(KEY_TREE_URI, uri.toString())
            }
            .apply()
    }
}

private fun mimeForName(name: String?): String {
    val n = name?.lowercase() ?: ""
    return when {
        n.endsWith(".gif") -> "image/gif"
        n.endsWith(".webp") -> "image/webp"
        n.endsWith(".jpg") || n.endsWith(".jpeg") -> "image/jpeg"
        n.endsWith(".bmp") -> "image/bmp"
        n.endsWith(".heic") -> "image/heic"
        else -> "image/png"
    }
}

private fun isImage(name: String?): Boolean {
    val n = name?.lowercase() ?: return false
    return n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg") ||
        n.endsWith(".gif") || n.endsWith(".webp") || n.endsWith(".bmp") || n.endsWith(".heic")
}

/** 把 SAF 里的表情复制到缓存，返回一个真实文件路径，给附件链路用。 */
private suspend fun copyToCache(context: Context, doc: DocumentFile): String? =
    withContext(Dispatchers.IO) {
        runCatching {
            val rawName = doc.name ?: "emoji_${System.currentTimeMillis()}.png"
            val base = rawName.substringBeforeLast('.', rawName).ifBlank { "emoji" }
            val ext = rawName.substringAfterLast('.', "png").lowercase()
            val outDir = File(context.cacheDir, "emoji_out").apply { mkdirs() }

            // 动图不重压，保住动画；文件名保留她原来的中文名字，模型能直接读出这是哪一类表情
            if (ext == "gif") {
                val out = File(outDir, "emoji_$base.gif")
                context.contentResolver.openInputStream(doc.uri)?.use { input ->
                    out.outputStream().use { output -> input.copyTo(output) }
                } ?: return@runCatching null
                return@runCatching out.absolutePath
            }

            // 静态图压一压：长边缩到 512 再存 PNG，1MB 多的图能掉到几十 KB
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            // 注意：inJustDecodeBounds 模式下 decodeStream 一定返回 null，
            // 这里只能用它读宽高，不能把返回值当成成败判断，否则每张都判失败
            context.contentResolver.openInputStream(doc.uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
                Unit
            } ?: return@runCatching null
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1024) sample *= 2
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = context.contentResolver.openInputStream(doc.uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@runCatching null

            val maxSide = maxOf(decoded.width, decoded.height)
            val scaled =
                if (maxSide > 512) {
                    val ratio = 512f / maxSide
                    Bitmap.createScaledBitmap(
                        decoded,
                        (decoded.width * ratio).toInt().coerceAtLeast(1),
                        (decoded.height * ratio).toInt().coerceAtLeast(1),
                        true
                    )
                } else {
                    decoded
                }

            // PNG 100 基本等于没压，直接 WEBP 82，长边 512 → 体积掉一个量级
            val out = File(outDir, "emoji_$base.webp")
            val fmt =
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    Bitmap.CompressFormat.WEBP
                }
            out.outputStream().use { scaled.compress(fmt, 82, it) }
            if (scaled !== decoded) decoded.recycle()
            scaled.recycle()
            out.absolutePath
        }.getOrNull()
    }

private fun queryDisplayName(context: Context, uri: Uri): String? =
    runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
        }
    }.getOrNull()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmojiBoardPanel(
    visible: Boolean,
    onDismiss: () -> Unit,
    onPick: (filePath: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var treeUri by remember { mutableStateOf(EmojiBoardPrefs.treeUri(context)) }
    var root by remember { mutableStateOf<DocumentFile?>(null) }
    var tags by remember { mutableStateOf<List<DocumentFile>>(emptyList()) }
    var currentTag by remember { mutableStateOf<DocumentFile?>(null) }
    var images by remember { mutableStateOf<List<DocumentFile>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }

    val dirPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            EmojiBoardPrefs.setTreeUri(context, uri)
            treeUri = uri
        }
    }

    // 从相册加图：选完就复制进当前标签目录
    val mediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val target = currentTag ?: root ?: return@rememberLauncherForActivityResult
        scope.launch {
            loading = true
            var ok = 0
            withContext(Dispatchers.IO) {
                uris.forEach { src ->
                    runCatching {
                        val name = queryDisplayName(context, src)
                            ?: "emoji_${System.currentTimeMillis()}.png"
                        val mime = mimeForName(name)
                        val dest = target.createFile(mime, name)
                        if (dest != null) {
                            context.contentResolver.openInputStream(src)?.use { input ->
                                context.contentResolver.openOutputStream(dest.uri)?.use { output ->
                                    input.copyTo(output)
                                }
                            }
                            ok++
                        }
                    }
                }
            }
            loading = false
            hint = if (ok > 0) "已加入 ${ok} 张到「${target.name ?: UNCATEGORIZED}」" else "加图失败，检查目录授权"
            // 刷新
            images = withContext(Dispatchers.IO) {
                (currentTag ?: root)?.listFiles()?.filter { it.isFile && isImage(it.name) }
                    ?.sortedByDescending { it.lastModified() } ?: emptyList()
            }
        }
    }

    LaunchedEffect(treeUri) {
        loading = true
        val doc = treeUri?.let { DocumentFile.fromTreeUri(context, it) }
        root = doc
        if (doc != null && doc.isDirectory) {
            val subs = withContext(Dispatchers.IO) {
                doc.listFiles().filter { it.isDirectory && !it.name.isNullOrBlank() }
                    .sortedBy { it.name?.lowercase() }
            }
            // 没有子文件夹的平铺目录（她把图直接丢在一个文件夹里）也要能用：根目录当成唯一标签
            tags = subs.ifEmpty { listOf(doc) }
            val first = subs.firstOrNull() ?: doc
            currentTag = first
            images = withContext(Dispatchers.IO) {
                first.listFiles().filter { it.isFile && isImage(it.name) }
                    .sortedByDescending { it.lastModified() }
            }
        } else {
            tags = emptyList()
            currentTag = null
            images = emptyList()
        }
        loading = false
    }

    // 磨砂/玻璃跟气泡走：气泡是哪种材质，这块面板就是哪种
    val themeSnapshot = LocalThemePreferenceSnapshot.current
    val glassWater = themeSnapshot.bubbleAiBubbleWaterGlass
    val glassLiquid = themeSnapshot.bubbleAiBubbleLiquidGlass
    val glassOn = glassWater || glassLiquid
    val panelShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)

    AnimatedVisibility(
        visible = visible,
        enter =
            expandVertically(animationSpec = tween(200), expandFrom = Alignment.Bottom) +
                fadeIn(),
        exit =
            shrinkVertically(animationSpec = tween(200), shrinkTowards = Alignment.Bottom) +
                fadeOut()
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .waterGlass(
                        enabled = glassWater,
                        shape = panelShape,
                        containerColor = MaterialTheme.colorScheme.surface,
                        shadowElevation = 12.dp,
                    )
                    .liquidGlass(
                        enabled = glassLiquid,
                        shape = panelShape,
                        containerColor = MaterialTheme.colorScheme.surface,
                        shadowElevation = 12.dp,
                        enableLens = false,
                    )
                    .clip(panelShape)
                    .background(
                        if (glassOn) Color.Transparent else MaterialTheme.colorScheme.surface
                    )
        ) {
            Column(modifier = Modifier.fillMaxWidth().height(360.dp)) {
                // 顶部指示条，跟附件面板一个样子
                Box(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier =
                            Modifier
                                .width(32.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
                    )
                }
                // 顶栏
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "表情包",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(onClick = { dirPicker.launch(null) }) {
                        Icon(
                            Icons.Outlined.FolderOpen,
                            contentDescription = "选择表情文件夹",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            if (root == null) {
                                hint = "先选一个文件夹当表情库"
                            } else {
                                mediaPicker.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            }
                        }
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "从相册添加",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "关闭",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 标签栏
                if (tags.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(tags, key = { it.uri.toString() }) { tag ->
                            val selected = tag.uri == currentTag?.uri
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color =
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.clickable {
                                    currentTag = tag
                                    scope.launch {
                                        loading = true
                                        images = withContext(Dispatchers.IO) {
                                            tag.listFiles()
                                                .filter { it.isFile && isImage(it.name) }
                                                .sortedByDescending { it.lastModified() }
                                        }
                                        loading = false
                                    }
                                }
                            ) {
                                Text(
                                    text = tag.name ?: UNCATEGORIZED,
                                    style = MaterialTheme.typography.labelLarge,
                                    color =
                                        if (selected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                hint?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                }

                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    when {
                        root == null ->
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "还没选表情库",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(onClick = { dirPicker.launch(null) }) {
                                    Text("选择收藏表情的文件夹")
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "每个子文件夹就是一个标签",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                        images.isEmpty() && !loading ->
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "这个标签下还没有图片",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                TextButton(
                                    onClick = {
                                        mediaPicker.launch(
                                            PickVisualMediaRequest(
                                                ActivityResultContracts.PickVisualMedia.ImageOnly
                                            )
                                        )
                                    }
                                ) { Text("从相册加几张") }
                            }

                        else ->
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(images, key = { it.uri.toString() }) { img ->
                                    Box(
                                        modifier = Modifier
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                            .clickable {
                                                scope.launch {
                                                    val path = copyToCache(context, img)
                                                    if (path == null) {
                                                        hint = "这张发不出来，换一张试试"
                                                    } else {
                                                        onPick(path)
                                                    }
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AsyncImage(
                                            model = img.uri,
                                            contentDescription = img.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                    }

                    if (loading) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(28.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }
            }
        }
    }
}
