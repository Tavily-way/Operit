package com.ai.assistance.operit.ui.features.chat.components.part

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 工具调用的「一行式」展示：没有卡片背景、没有边框和阴影，只有一行小字浮在聊天背景上。
 *
 * 结构：[✓] 已通过「服务名」完成「工具名…」        ✦ N 步  ^
 * 默认折叠，点击展开才显示参数和返回结果。
 */
@Composable
fun WaifuToolStepRow(
    content: String,
    modifier: Modifier = Modifier,
    baseTextColor: Color = Color(0xFF8C8C8C),
) {
    val info = remember(content) { parseToolStep(content) }
    // 工具执行完成后默认展开，看到参数和结果；执行中保持折叠；用户点一下仍可随时收起/展开
    var expanded by remember(content) { mutableStateOf(!info.isRunning) }
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 0f else 180f,
        label = "toolStepArrow",
    )
    val baseColor = if (info.isError) Color(0xFFD9534F) else baseTextColor
    val textColor = baseColor.copy(alpha = if (info.isRunning) 0.45f else 0.85f)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 小圆形勾选（渐变色）
            Box(
                modifier =
                    Modifier
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(
                            if (info.isError) {
                                Brush.linearGradient(
                                    listOf(Color(0xFFE57373), Color(0xFFC62828))
                                )
                            } else {
                                Brush.linearGradient(
                                    listOf(Color(0xFF8E8CFF), Color(0xFF54C6F7))
                                )
                            }
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(9.dp),
                    tint = Color.White,
                )
            }
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = info.title,
                color = textColor,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "✦ ${info.steps} 步",
                color = textColor,
                fontSize = 10.sp,
                maxLines = 1,
            )
            Icon(
                imageVector = Icons.Default.KeyboardArrowUp,
                contentDescription = null,
                modifier = Modifier.size(14.dp).rotate(arrowRotation),
                tint = textColor,
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 2.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (info.toolNames.size > 1) {
                    info.toolNames.forEachIndexed { i, name ->
                        Text(
                            text = "${i + 1}. $name",
                            color = baseColor.copy(alpha = 0.55f),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (info.params.isNotBlank()) {
                    Text(
                        text = "参数 " + info.params,
                        color = baseColor.copy(alpha = 0.5f),
                        fontSize = 10.sp,
                        maxLines = 8,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (info.result.isNotBlank()) {
                    Text(
                        text = "结果 " + info.result,
                        color = baseColor.copy(alpha = 0.5f),
                        fontSize = 10.sp,
                        maxLines = 12,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private data class ToolStepInfo(
    val title: String,
    val steps: Int,
    val isError: Boolean,
    val isRunning: Boolean,
    val params: String,
    val result: String,
    val toolNames: List<String>,
)

private fun parseToolStep(content: String): ToolStepInfo {
    val quotedName =
        Regex("""name\s*=\s*["']([^"']+)["']""")
            .find(content)
            ?.groupValues
            ?.getOrNull(1)
    val tagName =
        Regex("""<\s*([a-zA-Z_][\w:.-]*)""")
            .find(content)
            ?.groupValues
            ?.getOrNull(1)
            ?.takeIf { !it.equals("tool", true) && !it.equals("tool_result", true) }
    // 兜底：实在解析不出名字时，用内容里的第一行可见文字，方便一眼看出是什么调用
    val firstLineSnippet =
        content
            .lineSequence()
            .map { it.replace(Regex("<[^>]*>"), "").trim() }
            .firstOrNull { it.isNotEmpty() }
            ?.take(20)
    val toolName = quotedName ?: tagName ?: firstLineSnippet ?: "工具"
    val toolNames =
        Regex("""<tool\b[^>]*name\s*=\s*["']([^"']+)["']""")
            .findAll(content)
            .map { it.groupValues[1] }
            .toList()
    val steps =
        maxOf(Regex("""<tool\b""").findAll(content).count(), toolNames.size).coerceAtLeast(1)

    val hasResult = content.contains("<tool_result")
    val resultBlock =
        Regex("""<tool_result[^>]*>([\s\S]*?)</tool_result>""")
            .find(content)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            .orEmpty()
    val isError =
        content.contains("\"success\":false") ||
            content.contains("<tool_result_error") ||
            Regex("""<tool_result[^>]*\bstatus="error"""").containsMatchIn(content)
    val isRunning = !hasResult

    val params =
        Regex("""<param\s+name="([^"]+)"[^>]*>([\s\S]*?)</param>""")
            .findAll(content)
            .map { "${it.groupValues[1]}=${it.groupValues[2].trim()}" }
            .joinToString("，")
            .take(240)

    val service =
        toolName.substringBefore('_')
            .replaceFirstChar { it.uppercase() }
            .takeIf { it.isNotBlank() && it.length > 1 }
            ?: "Tool"

    val action =
        when {
            isError -> "调用失败"
            isRunning -> "正在执行"
            else -> "完成"
        }
    val label = if (toolName.length > 18) toolName.take(18) + "…" else toolName
    val title =
        if (isError) {
            "调用「$service」时「$label」失败"
        } else {
            "已通过「$service」$action「$label」"
        }

    return ToolStepInfo(
        title = title,
        steps = steps,
        isError = isError,
        isRunning = isRunning,
        params = params,
        result = resultBlock.take(240),
        toolNames = toolNames,
    )
}
