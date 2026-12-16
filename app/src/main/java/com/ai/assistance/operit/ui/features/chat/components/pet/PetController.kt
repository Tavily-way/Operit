package com.ai.assistance.operit.ui.features.chat.components.pet

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 桌宠控制入口：谁都能让它动一下、说一句。
 *
 * - 模型在回复里写 <pet:happy/>、<pet:think/> 等标记，聊天页会解析后调用 [play]；
 * - 模型写 <pet:say 我记住啦/> 可以让它冒一个气泡说话；
 * - 后台压缩完成后也用它做个点头动作。
 */
object PetController {

    data class PetSpeech(val id: Long, val text: String, val durationMs: Long)

    private val _speech = MutableStateFlow<PetSpeech?>(null)
    val speech: StateFlow<PetSpeech?> = _speech.asStateFlow()

    private val _action = MutableStateFlow<Pair<Long, String>>(0L to "idle")
    val action: StateFlow<Pair<Long, String>> = _action.asStateFlow()

    private val _summaryTick = MutableStateFlow(0L)
    val summaryTick: StateFlow<Long> = _summaryTick.asStateFlow()

    /** 后台压缩完成（角落只亮一个小点）。 */
    fun notifySummaryDone() {
        _summaryTick.value = System.currentTimeMillis()
    }

    /** 让它说一句（气泡形式，自动消失）。 */
    fun speak(text: String, durationMs: Long = 4_200L) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        _speech.value = PetSpeech(System.currentTimeMillis(), trimmed.take(80), durationMs)
    }

    /** 播放一个动作：happy / think / shy / nod / wave / sleep / alert / sad。 */
    fun play(name: String) {
        _action.value = System.currentTimeMillis() to name.lowercase()
    }

    /** 从一段 AI 文本里抽出 <pet:xxx/> 与 <pet:say 内容/> 并执行。 */
    fun consumeMarkers(text: String) {
        if (!text.contains("<pet:", ignoreCase = true)) return
        Regex("""<pet:say\s+([^/>]*)""", RegexOption.IGNORE_CASE)
            .findAll(text)
            .forEach { speak(it.groupValues[1]) }
        Regex("""<pet:([a-zA-Z_]+)\s*/?>""", RegexOption.IGNORE_CASE)
            .findAll(text)
            .forEach { match ->
                val name = match.groupValues[1].lowercase()
                if (name != "say") play(name)
            }
    }

    /** 把标记从展示文本里抹掉。 */
    fun stripMarkers(text: String): String {
        if (!text.contains("<pet:", ignoreCase = true)) return text
        return text.replace(Regex("""<pet:[^/>]*/?>""", RegexOption.IGNORE_CASE), "").trimEnd()
    }
}
