package com.ai.assistance.operit.data.preferences

/**
 * 他自己记事用的两个标记：
 *   [[day:01-08|她的生日|09]]  记一个（月-日 | 称呼 | 几点提醒，第三段可省）
 *   [[dayoff:她的生日]]        删掉一个
 * 标记不该出现在聊天里，聊天层负责剥离，这里只负责落库。
 */
object SpecialDayMarkup {
    private val addRegex =
        Regex(
            "\\[\\[\\s*day\\s*[:：]\\s*(\\d{1,2})\\s*[-/月.]\\s*(\\d{1,2})\\s*\\|\\s*([^|\\]]{1,40})(?:\\|\\s*(\\d{1,2})\\s*)?\\]\\]"
        )

    private val offRegex = Regex("\\[\\[\\s*dayoff\\s*[:：]\\s*([^\\]]{1,40})\\]\\]")

    fun apply(prefs: SpecialDayPreferences, text: String) {
        if (text.isBlank()) return
        try {
            addRegex.findAll(text).forEach { m ->
                val month = m.groupValues.getOrNull(1)?.toIntOrNull() ?: return@forEach
                val day = m.groupValues.getOrNull(2)?.toIntOrNull() ?: return@forEach
                val label = m.groupValues.getOrNull(3).orEmpty().trim()
                val hour = m.groupValues.getOrNull(4)?.toIntOrNull() ?: 9
                prefs.add(label = label, month = month, day = day, hour = hour)
            }
            offRegex.findAll(text).forEach { m ->
                prefs.removeByLabel(m.groupValues.getOrNull(1).orEmpty().trim())
            }
        } catch (e: Exception) {
            // 标记写歪了不该影响聊天本身
        }
    }
}
