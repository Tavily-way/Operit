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
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 工具调用的一行式状态：
 * - 运行中：一行「呼吸点 + 当前动作短句」；
 * - 全部结束：收成「搞定，N 步」，点击展开看每一步的人话描述；
 * - 展开区默认只显示人话：动作短句 + 参数（中文名：内容），原始 XML 藏在「查看原始数据」里；
 * - 失败：黄色 ⚠ + 一句人话原因。
 *
 * 只做显示，不参与工具执行。
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun WaifuToolRunRow(
    content: String,
    modifier: Modifier = Modifier,
    baseTextColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f),
    roleName: String = "",
    showRoleName: Boolean = false,
    // 这一串工具是宝宝开口让我做的
    fromUserRequest: Boolean = false,
) {
    val context = LocalContext.current
    val steps = remember(content) { parseWaifuSteps(content) }
    // 解析不出任何步骤时（例如只有裸的 <tool> 标签）整行不显示，避免出现「搞定，0 步」
    if (steps.isEmpty()) return
    val runningStep = steps.lastOrNull { it.isRunning }
    val hasError = steps.any { it.isError }
    var expanded by remember(content) { mutableStateOf(false) }

    val textColor = baseTextColor.copy(alpha = 0.85f)
    val subtleColor = baseTextColor.copy(alpha = 0.55f)

    if (runningStep != null) {
        Row(
            modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PulsingStatusIcon(color = textColor)
            Spacer(modifier = Modifier.width(7.dp))
            AnimatedContent(
                targetState =
                    run {
                        val plain =
                            WaifuPhraseStore.resolve(
                                context = context,
                                toolName = runningStep.name,
                                declared = runningStep.statusText,
                                targetKey = runningStep.target,
                            )
                        val stepTag = if (steps.size > 1) "  ·  第${steps.size}步" else ""
                        if (fromUserRequest) {
                            "听你的，" + plain + "^^" + stepTag
                        } else {
                            waifuZhLine(
                                waifuLocalize(plain, roleName),
                                WaifuPhraseStore.toolLabel(
                                    context,
                                    runningStep.target.ifBlank { runningStep.name },
                                ),
                            ) + stepTag
                        }
                    },
                transitionSpec = {
                    (slideInVertically(animationSpec = tween(200)) { it / 2 } + fadeIn(tween(200)))
                        .togetherWith(
                            slideOutVertically(animationSpec = tween(200)) { -it / 2 } +
                                fadeOut(tween(200))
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
                    tint = MaterialTheme.colorScheme.error,
                )
            } else {
                GradientCheckDot()
            }
            Spacer(modifier = Modifier.width(7.dp))
            // 角色名：在勾之后、动作之前，小灰字，别把「谁做的」丢掉
            if (showRoleName && roleName.isNotBlank()) {
                Text(
                    text = roleName,
                    color = subtleColor.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text =
                    if (hasError) {
                        WAIFU_STATUS_FAILED
                    } else {
                        val last = steps.lastOrNull()
                        val plain =
                            WaifuPhraseStore.resolve(
                                context = context,
                                toolName = last?.name.orEmpty(),
                                declared = last?.statusText.orEmpty(),
                                targetKey = last?.target.orEmpty(),
                            )
                        val label =
                            WaifuPhraseStore.toolLabel(
                                context,
                                last?.target.orEmpty().ifBlank { last?.name.orEmpty() },
                            )
                        val brief = waifuLocalize(plain, roleName) +
                            if (steps.size > 1) "，共${steps.size}步" else ""
                        when {
                            fromUserRequest -> "听你的，$brief^^"
                            else -> waifuZhLine(plain, label)
                        }
                    },
                color = if (hasError) MaterialTheme.colorScheme.error else textColor,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "${steps.size} 步",
                color = subtleColor.copy(alpha = 0.55f),
                fontSize = 10.sp,
                maxLines = 1,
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
            StepList(steps = steps, context = context, subtleColor = subtleColor)
        }
    }
}

@Composable
private fun StepList(
    steps: List<WaifuStep>,
    context: android.content.Context,
    subtleColor: Color,
) {
    var showRawAll by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 2.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        steps.forEachIndexed { index, step ->
            StepBlock(
                index = index,
                total = steps.size,
                step = step,
                context = context,
                subtleColor = subtleColor,
                showRaw = showRawAll,
            )
        }
        if (!showRawAll) {
            Text(
                text = "查看原始数据",
                color = subtleColor.copy(alpha = 0.45f),
                fontSize = 10.sp,
                modifier =
                    Modifier
                        .clickable { showRawAll = true }
                        .padding(top = 2.dp, bottom = 2.dp),
            )
        } else {
            Text(
                text = "收起原始数据",
                color = subtleColor.copy(alpha = 0.45f),
                fontSize = 10.sp,
                modifier =
                    Modifier
                        .clickable { showRawAll = false }
                        .padding(top = 2.dp, bottom = 2.dp),
            )
        }
    }
}

@Composable
private fun StepBlock(
    index: Int,
    total: Int,
    step: WaifuStep,
    context: android.content.Context,
    subtleColor: Color,
    showRaw: Boolean,
) {
    var expandedParams by remember(step.raw) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        // 第一行：这一步在做什么 + 主要对象
        val effectiveName = step.target.ifBlank { step.name }
        val action =
            WaifuPhraseStore.resolve(
                context = context,
                toolName = step.name,
                declared = step.statusText,
                done = !step.isRunning,
                targetKey = step.target,
            )
        val primary = step.params.firstOrNull()?.second.orEmpty()
        Row {
            Text(
                text = if (total > 1) "${index + 1}. " else "",
                color = subtleColor.copy(alpha = 0.5f),
                fontSize = 11.sp,
                fontStyle = FontStyle.Normal,
            )
            Text(
                text =
                    buildString {
                        append(action)
                        if (primary.isNotBlank()) append("：").append(primary)
                        val zhName = WaifuPhraseStore.toolLabel(context, effectiveName)
                        if (waifuIsZh(zhName)) append("（").append(zhName).append("）")
                    },
                color = if (step.isError) MaterialTheme.colorScheme.error else subtleColor,
                fontSize = 11.sp,
                fontStyle = FontStyle.Normal,
                maxLines = if (expandedParams) 12 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { expandedParams = !expandedParams },
            )
        }
        // 这个工具到底干嘛的
        Text(
            text =
                run {
                    val zhName = WaifuPhraseStore.toolLabel(context, effectiveName)
                    val meaning = waifuToolMeaning(effectiveName)
                    if (waifuIsZh(zhName)) "工具：$zhName，$meaning" else meaning
                },
            color = subtleColor.copy(alpha = 0.4f),
            fontSize = 10.sp,
            fontStyle = FontStyle.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        // 参数：名称：内容，一行一项
        step.params.drop(1).forEach { (rawName, value) ->
            Text(
                text = "${WaifuPhraseStore.paramLabel(context, rawName)}：$value",
                color = subtleColor.copy(alpha = 0.42f),
                fontSize = 10.sp,
                fontStyle = FontStyle.Normal,
                maxLines = if (expandedParams) 12 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { expandedParams = !expandedParams },
            )
        }
        // 结果：成功只说完成，失败说原因
        if (step.isError) {
            val reason = step.result.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
            Text(
                text = if (reason.isBlank()) WAIFU_STATUS_FAILED else reason,
                color = MaterialTheme.colorScheme.error,
                fontSize = 10.sp,
                fontStyle = FontStyle.Normal,
                maxLines = if (expandedParams) 8 else 2,
                overflow = TextOverflow.Ellipsis,
            )
        } else if (step.result.isNotBlank()) {
            Text(
                text = "完成",
                color = subtleColor.copy(alpha = 0.42f),
                fontSize = 10.sp,
                fontStyle = FontStyle.Normal,
            )
        }
        if (showRaw) {
            Text(
                text = step.raw,
                color = subtleColor.copy(alpha = 0.35f),
                fontSize = 9.sp,
                maxLines = 20,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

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
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.secondary,
                        )
                    )
                ),
    )
}

/** 完成标记：浅底描边的对钩，颜色全部跟主题走，深浅色都能看清。 */
@Composable
private fun GradientCheckDot() {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier =
            Modifier
                .size(13.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f))
                .border(0.8.dp, accent.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = null,
            modifier = Modifier.size(9.dp),
            tint = accent,
        )
    }
}


/** 只认中文，英文名一律不显示在正文行里。 */
private fun waifuIsZh(text: String): Boolean = text.any { it.code in 0x4E00..0x9FFF }

/** 短句 +（有中文名时）· 工具名，避免出现「用了 device_status」这种英文。 */
private fun waifuZhLine(plain: String, label: String): String =
    if (label.isNotBlank() && waifuIsZh(label) && label != plain) "$plain · $label" else plain

private data class WaifuStep(
    val name: String,
    // package_proxy 这类外层壳里真正被调用的工具，形如 ai_life:ai_life_set_next_wake
    val target: String = "",
    val params: List<Pair<String, String>>,
    val result: String,
    val isError: Boolean,
    val isRunning: Boolean,
    val statusText: String = "",
    val doneText: String = "",
    val raw: String = "",
)

/** 把常见的 HTML 转义还原成正常符号。 */
internal fun unescapeHtml(input: String): String =
    input
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")

private fun parseWaifuSteps(content: String): List<WaifuStep> {
    val chunks = content.split(Regex("""(?=<\s*tool\b)""")).filter { it.isNotBlank() }
    if (chunks.isEmpty()) {
        return listOf(
            WaifuStep(
                name = "工具",
                params = emptyList(),
                result = "",
                isError = true,
                isRunning = false,
                raw = content,
            )
        )
    }
    val steps = mutableListOf<WaifuStep>()
    for (chunk in chunks) {
        if (chunk.trimStart().startsWith("<tool_result")) {
            val result =
                unescapeHtml(
                    chunk.substringAfter('>', "").substringBefore("</tool_result").trim().take(400)
                )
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
        val internalKeys =
            setOf(
                "tool_name",
                "tool",
                "package_name",
                "package",
                "action",
                "receiver",
                "sender",
                "type",
            )
        val rawParams =
            Regex("""<param\s+name="([^"]+)"[^>]*>([\s\S]*?)</param>""")
                .findAll(chunk)
                .associate { it.groupValues[1].lowercase() to unescapeHtml(it.groupValues[2].trim()) }
        val target =
            rawParams["tool_name"].orEmpty().ifBlank {
                rawParams["tool"].orEmpty()
            }
        val params =
            Regex("""<param\s+name="([^"]+)"[^>]*>([\s\S]*?)</param>""")
                .findAll(chunk)
                .map { it.groupValues[1] to unescapeHtml(it.groupValues[2].trim()).take(300) }
                .filter { (name, value) ->
                    name.lowercase() !in internalKeys && value.isNotBlank() && !value.startsWith("{")
                }
                .map { (name, value) ->
                    name to value.replace(Regex("""\s+"""), " ").trim().take(80)
                }
                .toList()
        val inlineResult =
            Regex("""<tool_result[^>]*>([\s\S]*?)</tool_result>""")
                .find(chunk)?.groupValues?.getOrNull(1)?.trim()?.take(400)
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
                target = target,
                params = params,
                result = unescapeHtml(inlineResult),
                isError = error,
                isRunning = !hasResult,
                statusText = statusText,
                doneText = doneText,
                raw = unescapeHtml(chunk.trim()).take(4000),
            )
        )
    }
    return steps
}
