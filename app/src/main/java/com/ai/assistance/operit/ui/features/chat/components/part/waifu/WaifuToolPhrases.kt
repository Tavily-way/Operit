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
 * 短句来源优先级（高 → 低）：
 * 1. 工具/插件自己在调用标签里声明的 status_text / done_text；
 * 2. 仓库根目录 waifu_tool_phrases.json（远程热更新，改完重新打开应用就生效，不用重新打包）；
 * 3. 上面的内置表 WaifuToolPhrases；
 * 4. 兜底「正在使用 工具名…」。
 */
object WaifuPhraseStore {
    private const val PREFS = "waifu_tool_phrases"
    private const val KEY_JSON = "remote_json"
    private const val KEY_TIME = "remote_time"
    private const val REMOTE_URL =
        "https://raw.githubusercontent.com/Tavily-way/Operit/main/waifu_tool_phrases.json"
    private const val REFRESH_MS = 10 * 60 * 1000L

    @Volatile private var remoteMap: Map<String, String>? = null
    @Volatile private var fetching = false

    private fun parseJson(text: String): Map<String, String> =
        runCatching {
                val json = org.json.JSONObject(text)
                buildMap {
                    json.keys().forEach { key ->
                        val value = json.optString(key)
                        if (value.isNotBlank()) put(key.lowercase(), value)
                    }
                }
            }
            .getOrDefault(emptyMap())

    private fun remote(context: android.content.Context): Map<String, String> {
        remoteMap?.let {
            return it
        }
        val prefs = context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
        val cached = parseJson(prefs.getString(KEY_JSON, null).orEmpty())
        remoteMap = cached
        val age = System.currentTimeMillis() - prefs.getLong(KEY_TIME, 0L)
        if (age > REFRESH_MS && !fetching) {
            fetching = true
            Thread {
                    runCatching {
                        val conn =
                            (java.net.URL(REMOTE_URL).openConnection() as
                                java.net.HttpURLConnection)
                        conn.connectTimeout = 5000
                        conn.readTimeout = 5000
                        val text = conn.inputStream.bufferedReader().use { it.readText() }
                        val map = parseJson(text)
                        if (map.isNotEmpty()) {
                            remoteMap = map
                            prefs
                                .edit()
                                .putString(KEY_JSON, text)
                                .putLong(KEY_TIME, System.currentTimeMillis())
                                .apply()
                        }
                    }
                    fetching = false
                }
                .start()
        }
        return cached
    }

    private fun lookup(map: Map<String, String>, toolName: String): String? {
        val normalized = toolName.substringAfterLast('.').lowercase()
        map[normalized]?.let {
            if (it.isNotBlank()) return it
        }
        val parts = normalized.split('_', '-', ':')
        for (i in 1 until parts.size) {
            map[parts.subList(i, parts.size).joinToString("_")]?.let {
                if (it.isNotBlank()) return it
            }
        }
        for (p in parts) {
            map[p]?.let {
                if (it.isNotBlank()) return it
            }
        }
        return null
    }

    /** 运行中的短句：插件声明 > 远程 json > 内置表 > 兜底。 */
    fun resolve(context: android.content.Context, toolName: String, declared: String = ""): String {
        if (declared.isNotBlank()) return declared
        lookup(remote(context), toolName)?.let {
            return it
        }
        return waifuPhraseFor(toolName)
    }

    /** 完成后的汇总文案：插件声明 > 远程 json 里的 done_<工具名> > 默认「已完成 N 步」。 */
    fun resolveDone(
        context: android.content.Context,
        toolName: String,
        declared: String,
        steps: Int,
    ): String {
        if (declared.isNotBlank()) return declared
        lookup(remote(context), "done_" + toolName)?.let {
            return it
        }
        return waifuFinishedLabel(steps)
    }
}
