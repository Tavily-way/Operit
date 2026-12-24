package com.ai.assistance.operit.api.chat.autonomy

import android.content.Context
import com.ai.assistance.operit.core.tools.MessageSendResultData
import com.ai.assistance.operit.core.tools.defaultTool.standard.StandardChatManagerTool
import com.ai.assistance.operit.data.model.AITool
import com.ai.assistance.operit.data.model.ToolParameter
import com.ai.assistance.operit.data.preferences.AutonomyPreferences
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

    suspend fun runOnce(context: Context): Boolean {
        val prompt = buildPrompt()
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
            result.success
        } catch (e: Exception) {
            AppLogger.e(TAG, "autonomy turn failed: ${e.message}", e)
            false
        }
    }

    private fun buildPrompt(): String {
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
想让它晚一点再来问你，就在最后单独一行写 [[next:分钟数]]，比如 [[next:45]]。
不要复述这段提示，不要解释你在做什么，也别问她要不要，直接做。
</autonomy>
""".trimIndent()
    }
}
