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
        "tool" to "手上有点事，等我一下",
        // 记忆
        "memory" to "我记下了，别担心",
        "memorize" to "这句我记住了",
        "recall" to "让我翻翻之前记的",
        // 搜索 / 网络
        "search" to "我去搜搜看",
        "web_search" to "我去搜搜看",
        "web" to "上网给你翻翻",
        "fetch" to "开个网页看看",
        "browse" to "四处看看",
        // 屏幕 / 设备
        "screen" to "看一眼你屏幕",
        "screenshot" to "截个屏看看",
        "ui" to "看看这界面",
        "click" to "点一下试试",
        "swipe" to "划一下",
        "input" to "给你打字",
        "shell" to "跑个命令",
        "terminal" to "跑个命令",
        // 文件
        "file" to "翻翻文件",
        "read" to "打开看看",
        "write" to "写进去",
        "list" to "看看都有什么",
        // 生活岛 / 角色
        "leto_island" to "去岛上办点事",
        "leto" to "去岛上办点事",
        // 消息
        "message" to "这就发过去",
        "send" to "这就发过去",
        // 思考 / 执行
        "think" to "让我想想",
        "wait" to "等我一下",
        "sleep" to "等我一会儿",
    )

/** 思考中的状态文案。 */
const val WAIFU_STATUS_THINKING = "嗯，我在听"

/** 全部工具跑完后的汇总文案前缀。 */
fun waifuFinishedLabel(steps: Int): String = "搞定了，$steps 步"

/** 出错的文案。 */
const val WAIFU_STATUS_FAILED = "这一步没成，我再试试"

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
    return "用一下 $toolName，等我"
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
