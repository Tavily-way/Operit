package com.ai.assistance.operit.ui.features.chat.components.part.waifu

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 工具调用的一行式状态：
 * - 运行中：一行「转圈图标 + 当前动作短句」，切换动作时文字上移淡出、下移淡入（200ms），不新增行；
 * - 全部结束：收成「已完成 N 步」，图标变蓝紫渐变勾，点击展开每一步的名称/参数/返回；
 * - 失败：黄色 ⚠ + 「动作执行失败」，停在原地不消失。
 *
 * 只做显示，不参与任何工具执行逻辑。
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun WaifuToolRunRow(
    content: String,
    modifier: Modifier = Modifier,
    baseTextColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f),
) {
    val context = LocalContext.current
    val steps = remember(content) { parseWaifuSteps(content) }
    val runningStep = steps.lastOrNull { it.isRunning }
    val hasError = steps.any { it.isError }
    var expanded by remember(content) { mutableStateOf(false) }

    val textColor = baseTextColor.copy(alpha = 0.85f)
    val subtleColor = baseTextColor.copy(alpha = 0.5f)

    if (runningStep != null) {
        // 运行中：一行动态状态，不展开、不堆叠
        Row(
            modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PulsingStatusIcon(color = textColor)
            Spacer(modifier = Modifier.width(7.dp))
            AnimatedContent(
                targetState =
                    WaifuPhraseStore.resolve(
                        context = context,
                        toolName = runningStep.name,
                        declared = runningStep.statusText,
                    ),
                transitionSpec = {
                    (slideInVertically(animationSpec = tween(200)) { it / 2 } + fadeIn(tween(200)))
                        .togetherWith(
                            slideOutVertically(animationSpec = tween(200)) { -it / 2 } + fadeOut(tween(200))
                        )
                },
                label = "waifuLiveStatus",
            ) { phrase ->
                Text(
                    text = phrase,
                    color = textColor,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        return
    }

    val arrowRotation by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (expanded) 0f else 180f,
        label = "waifuRunArrow",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hasError) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = Color(0xFFE0A030),
                )
            } else {
                GradientCheckDot()
            }
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text =
                    if (hasError) {
                        WAIFU_STATUS_FAILED
                    } else {
                        WaifuPhraseStore.resolveDone(
                            context = context,
                            toolName = steps.lastOrNull()?.name.orEmpty(),
                            declared = steps.lastOrNull()?.doneText.orEmpty(),
                            steps = steps.size,
                        )
                    },
                color = if (hasError) Color(0xFFE0A030) else textColor,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Default.KeyboardArrowUp,
                contentDescription = null,
                modifier = Modifier.size(14.dp).rotate(arrowRotation),
                tint = subtleColor,
            )
        }

        if (expanded) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 4.dp, top = 2.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                steps.forEachIndexed { index, step ->
                    Column {
                        Text(
                            text = "${index + 1}. ${step.name}" + if (step.isError) "（失败）" else "",
                            color = if (step.isError) Color(0xFFE0A030) else subtleColor,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (step.params.isNotBlank()) {
                            Text(
                                text = "参数 " + step.params,
                                color = subtleColor.copy(alpha = 0.42f),
                                fontSize = 10.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (step.result.isNotBlank()) {
                            Text(
                                text = "返回 " + step.result,
                                color = subtleColor.copy(alpha = 0.42f),
                                fontSize = 10.sp,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 运行中的呼吸点。 */
@Composable
private fun PulsingStatusIcon(color: Color) {
    val transition = rememberInfiniteTransition(label = "waifuPulse")
    val alpha by
        transition.animateFloat(
            initialValue = 0.3f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = 700, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "waifuPulseAlpha",
        )
    Box(
        modifier =
            Modifier
                .size(9.dp)
                .alpha(alpha)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(listOf(Color(0xFF8E8CFF), Color(0xFF54C6F7)))
                ),
    )
}

/** 完成后的蓝紫渐变勾。 */
@Composable
private fun GradientCheckDot() {
    Box(
        modifier =
            Modifier
                .size(13.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF8E8CFF), Color(0xFF54C6F7)))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = null,
            modifier = Modifier.size(9.dp),
            tint = Color.White,
        )
    }
}

private data class WaifuStep(
    val name: String,
    val params: String,
    val result: String,
    val isError: Boolean,
    val isRunning: Boolean,
    val statusText: String = "",
    val doneText: String = "",
)

/** 把一段（可能含多个）工具调用内容拆成步骤列表。 */
private fun parseWaifuSteps(content: String): List<WaifuStep> {
    val chunks = content.split(Regex("""(?=<\s*tool\b)""")).filter { it.isNotBlank() }
    if (chunks.isEmpty()) {
        return listOf(WaifuStep(name = "工具", params = "", result = "", isError = true, isRunning = false))
    }
    val steps = mutableListOf<WaifuStep>()
    for (chunk in chunks) {
        if (chunk.trimStart().startsWith("<tool_result")) {
            // 结果块：挂到上一步
            val result = chunk.substringAfter('>', "").substringBefore("</tool_result").trim().take(240)
            val error = chunk.contains("error", ignoreCase = true) || chunk.contains("\"success\":false")
            val last = steps.lastOrNull()
            if (last != null) {
                steps[steps.lastIndex] =
                    last.copy(
                        result = result.ifBlank { last.result },
                        isError = last.isError || error,
                        isRunning = false,
                    )
            }
            continue
        }
        val name =
            Regex("""name\s*=\s*["']([^"']+)["']""").find(chunk)?.groupValues?.getOrNull(1)
                ?: Regex("""<\s*([a-zA-Z_][\w:.-]*)""").find(chunk)?.groupValues?.getOrNull(1)
                ?: chunk.lineSequence().map { it.replace(Regex("<[^>]*>"), "").trim() }
                    .firstOrNull { it.isNotEmpty() }?.take(20)
                ?: "工具"
        val params =
            Regex("""<param\s+name="([^"]+)"[^>]*>([\s\S]*?)</param>""")
                .findAll(chunk)
                .map { "${it.groupValues[1]}=${it.groupValues[2].trim()}" }
                .joinToString("，")
                .take(180)
        val inlineResult =
            Regex("""<tool_result[^>]*>([\s\S]*?)</tool_result>""")
                .find(chunk)?.groupValues?.getOrNull(1)?.trim()?.take(240)
                .orEmpty()
        val hasResult = chunk.contains("<tool_result")
        val error =
            chunk.contains("\"success\":false") ||
                chunk.contains("<tool_result_error") ||
                Regex("""<tool_result[^>]*\bstatus="error"""").containsMatchIn(chunk)
        val statusText =
            Regex("""status_text\s*=\s*["']([^"']*)["']""").find(chunk)?.groupValues?.getOrNull(1).orEmpty()
        val doneText =
            Regex("""done_text\s*=\s*["']([^"']*)["']""").find(chunk)?.groupValues?.getOrNull(1).orEmpty()
        steps.add(
            WaifuStep(
                name = name,
                params = params,
                result = inlineResult,
                isError = error,
                isRunning = !hasResult,
                statusText = statusText,
                doneText = doneText,
            )
        )
    }
    return steps
}
