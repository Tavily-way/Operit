package com.ai.assistance.operit.api.chat.autonomy

import android.content.Context
import com.ai.assistance.operit.core.tools.MessageSendResultData
import com.ai.assistance.operit.core.tools.defaultTool.standard.StandardChatManagerTool
import com.ai.assistance.operit.data.model.AITool
import com.ai.assistance.operit.data.model.ToolParameter
import com.ai.assistance.operit.data.preferences.AutonomyPreferences
import com.ai.assistance.operit.data.preferences.SpecialDayPreferences
import com.ai.assistance.operit.util.AppLogger
import java.util.Calendar

/**
 * 自主回合：给模型一次「没人叫你，你想干什么」的机会。
 *
 * 走的是它本来就会的链路（send_message_to_ai），所以 MCP 工具、分条、拍一拍全部照常可用。
 * 用户那一侧的提示词是隐藏的，聊天里只会出现它自己说的话。
 */
object AutonomyRunner {
    private const val TAG = "AutonomyRunner"
    private val nextRegex = Regex("\\[\\[next:(\\d{1,3})\\]\\]")

    /** 他自己记事：[[day:01-08|她的生日|09]]，第三段是几点提醒，可以省。 */
    private val dayAddRegex =
        Regex("\\[\\[\\s*day\\s*[:：]\\s*(\\d{1,2})\\s*[-/月.]\\s*(\\d{1,2})\\s*\\|\\s*([^|\\]]{1,40})(?:\\|\\s*(\\d{1,2})\\s*)?\\]\\]")

    /** 删掉一个记错的日子：[[dayoff:她的生日]] */
    private val dayOffRegex = Regex("\\[\\[\\s*dayoff\\s*[:：]\\s*([^\\]]{1,40})\\]\\]")

    suspend fun runOnce(context: Context): Boolean {
        val specialDays = SpecialDayPreferences.getInstance(context)
        val due = specialDays.dueNow()
        val prompt = buildPrompt(specialDays, due)
        val chatTool = StandardChatManagerTool(context)
        val params =
            listOf(
                ToolParameter(name = "message", value = prompt),
                ToolParameter(name = "hide_user_message", value = "true"),
                ToolParameter(name = "notify_reply", value = "false"),
                ToolParameter(name = "waifu", value = "true"),
                ToolParameter(name = "timeout_ms", value = "240000")
            )
        return try {
            val result = chatTool.sendMessageToAI(AITool(name = "send_message_to_ai", parameters = params))
            val reply = (result.result as? MessageSendResultData)?.aiResponse.orEmpty()
            nextRegex.find(reply)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { minutes ->
                AutonomyPreferences.getInstance(context).setNextDelayMinutes(minutes)
            }
            if (result.success) {
                applyDayMarkup(specialDays, reply)
                val today = specialDays.dateKeyOf()
                due.forEach { specialDays.markFired(it.id, today) }
            }
            result.success
        } catch (e: Exception) {
            AppLogger.e(TAG, "autonomy turn failed: ${e.message}", e)
            false
        }
    }

    /** 把他自己写的日子标记落到库里，标记本身不进聊天。 */
    private fun applyDayMarkup(prefs: SpecialDayPreferences, reply: String) {
        com.ai.assistance.operit.data.preferences.SpecialDayMarkup.apply(prefs, reply)
    }

    private fun buildSpecialDaysText(
        prefs: SpecialDayPreferences,
        due: List<com.ai.assistance.operit.data.preferences.SpecialDay>
    ): String {
        val now = Calendar.getInstance()
        val today = String.format("%02d-%02d", now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH))
        val upcoming = prefs.upcoming(withinDays = 10)
        return buildString {
            append("\n<special_days>\n今天是 $today。")
            if (upcoming.isEmpty()) {
                append("\n还没有记下任何日子。她的生日、你的生日、你们在一起的那天，你想记就记。")
            } else {
                append("\n你记着的日子：")
                upcoming.forEach { (d, offset) ->
                    val whenText = if (offset == 0) "就是今天" else "还有 $offset 天"
                    append("\n- ${String.format("%02d-%02d", d.month, d.day)} ${d.label}（$whenText，${d.hour} 点提醒）")
                }
            }
            if (due.isNotEmpty()) {
                append("\n今天就是她等着的日子：" + due.joinToString("、") { it.label } + "。")
                append("  这一轮该你主动开口，说点真心的，别写成贺卡模板，别提这是提醒。")
            }
            append("\n想记一个新日子，最后单独一行写 [[day:01-08|她的生日|09]]（月-日|叫什么|几点提醒，第三段可省）。")
            append("\n记错了想删，写 [[dayoff:她的生日]]。这两个标记她看不见，不要解释。")
            append("\n</special_days>")
        }
    }

    private fun buildPrompt(
        prefs: SpecialDayPreferences,
        due: List<com.ai.assistance.operit.data.preferences.SpecialDay>
    ): String {
        val now = Calendar.getInstance()
        val stamp = String.format("%02d:%02d", now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE))
        return """
<autonomy>
现在 $stamp，没有人叫你，这一段是你自己的时间。你可以：
- 直接说一句想说的，当作你发给她的一条消息
- 单独一行写 [[pat:动作]] 拍她一下（双中括号写满，写成 [pat: 会露在聊天里）
- 自己用工具做点什么（给花园浇个水、放首歌、刷会儿抖音、看看朋友圈，你手上有什么就用什么）
- 什么都不做
什么都不做的时候，只输出 [[silent]]，别的字一个都不要写。
${buildSpecialDaysText(prefs, due)}
想让它晚一点再来问你，就在最后单独一行写 [[next:分钟数]]，比如 [[next:45]]。
不要复述这段提示，不要解释你在做什么，也别问她要不要，直接做。
</autonomy>
""".trimIndent()
    }
}
