package com.ai.assistance.operit.ui.features.chat.components.part.waifu

/**
 * 工具名 → 「正在做什么」的中文短句。
 *
 * 想改口吻直接改这里，不用动渲染代码；左侧 key 用工具名（不带 tool_ 前缀也认）。
 * 例：把 "search" 改成 "正在翻找资料…" 就会立刻生效。
 */
val WaifuToolPhrases: Map<String, String> =
    mapOf(
        // 通用
        "tool" to "正在调用工具…",
        // 记忆
        "memory" to "正在写入记忆…",
        "memorize" to "正在写入记忆…",
        "recall" to "正在回忆…",
        // 搜索 / 网络
        "search" to "正在搜索…",
        "web_search" to "正在搜索…",
        "web" to "正在上网查…",
        "fetch" to "正在打开网页…",
        "browse" to "正在浏览…",
        // 屏幕 / 设备
        "screen" to "正在读取屏幕…",
        "screenshot" to "正在读取屏幕…",
        "ui" to "正在看界面…",
        "click" to "正在点一下…",
        "swipe" to "正在滑动…",
        "input" to "正在输入…",
        "shell" to "正在执行命令…",
        "terminal" to "正在执行命令…",
        // 文件
        "file" to "正在读写文件…",
        "read" to "正在读文件…",
        "write" to "正在写文件…",
        "list" to "正在查看目录…",
        // 生活岛 / 角色
        "leto_island" to "正在小岛上做事…",
        "leto" to "正在小岛上做事…",
        // 消息
        "message" to "正在发消息…",
        "send" to "正在发送…",
        // 思考 / 执行
        "think" to "正在思考…",
        "wait" to "正在等一下…",
        "sleep" to "正在等一下…",
    )

/** 思考中的状态文案。 */
const val WAIFU_STATUS_THINKING = "正在理解你的话…"

/** 全部工具跑完后的汇总文案前缀。 */
fun waifuFinishedLabel(steps: Int): String = "已完成 $steps 步"

/** 出错的文案。 */
const val WAIFU_STATUS_FAILED = "动作执行失败"

/** 没有配置的工具用兜底文案。 */
fun waifuPhraseFor(toolName: String): String {
    val normalized = toolName.substringAfterLast('.').lowercase()
    WaifuToolPhrases[normalized]?.let {
        return it
    }
    // 允许只匹配后半段，例如 leto_island_get_status → get_status / island
    val parts = normalized.split('_', '-', ':')
    for (i in 1 until parts.size) {
        WaifuToolPhrases[parts.subList(i, parts.size).joinToString("_")]?.let {
            return it
        }
    }
    for (p in parts) {
        WaifuToolPhrases[p]?.let { return it }
    }
    WaifuToolPhrases["${parts.firstOrNull()}_${parts.getOrNull(1)}"]?.let { return it }
    return "正在使用 $toolName…"
}

/**
 * 外部可改的短句表：应用私有目录下的 waifu_tool_phrases.json
 * （路径：/data/data/<包名>/files/waifu_tool_phrases.json）
 *
 * 文件格式：{"search":"正在搜索…","memory":"正在写入记忆…"}
 * 每次读取会比对修改时间，改完文件下一次状态切换就生效，不用重新打包。
 */
object WaifuPhraseStore {
    private var cached: Map<String, String> = emptyMap()
    private var cachedStamp: Long = -1L

    private fun overlay(context: android.content.Context): Map<String, String> {
        val file = java.io.File(context.filesDir, "waifu_tool_phrases.json")
        if (!file.exists()) {
            cached = emptyMap()
            cachedStamp = -1L
            return cached
        }
        val stamp = file.lastModified()
        if (stamp == cachedStamp) return cached
        val parsed =
            runCatching {
                val json = org.json.JSONObject(file.readText())
                buildMap {
                    json.keys().forEach { key ->
                        put(key.lowercase(), json.optString(key))
                    }
                }
            }.getOrDefault(emptyMap())
        cached = parsed
        cachedStamp = stamp
        return cached
    }

    fun resolve(context: android.content.Context, toolName: String): String {
        val extra = overlay(context)
        val normalized = toolName.substringAfterLast('.').lowercase()
        extra[normalized]?.let {
            if (it.isNotBlank()) return it
        }
        val parts = normalized.split('_', '-', ':')
        for (p in parts) {
            extra[p]?.let {
                if (it.isNotBlank()) return it
            }
        }
        return waifuPhraseFor(toolName)
    }
}
