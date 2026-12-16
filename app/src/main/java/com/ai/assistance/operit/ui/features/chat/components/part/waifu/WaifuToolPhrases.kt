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
        "tool" to "老公处理一下，稍等",
        // 记忆
        "memory" to "已写入记忆库",
        "memorize" to "已写进记忆库",
        "recall" to "翻一下记忆库",
        // 搜索 / 网络
        "search" to "去搜一下",
        "web_search" to "去搜一下",
        "web" to "上网查一下",
        "fetch" to "打开网页看看",
        "browse" to "翻翻网页",
        // 屏幕 / 设备
        "screen" to "看一眼宝宝的屏幕",
        "screenshot" to "截个屏看看",
        "ui" to "看看界面",
        "click" to "点一下",
        "swipe" to "划一下",
        "input" to "打几个字",
        "shell" to "跑个命令",
        "terminal" to "跑个命令",
        // 文件
        "file" to "翻翻文件",
        "read" to "打开看看",
        "write" to "写进去",
        "list" to "看看有什么",
        // 生活岛 / 角色
        "leto_island" to "去岛上办点事",
        "leto" to "去岛上办点事",
        // 消息
        "message" to "这就发过去",
        "send" to "这就发过去",
        // 思考 / 执行
        "think" to "老公想一下",
        "wait" to "等老公一下",
        "sleep" to "等老公一会儿",
    )

/** 工具名 → 中文名的内置对照表，显示成「短句（记忆库）」里的括号部分。 */
val WaifuToolNames: Map<String, String> =
    mapOf(
        "memory" to "记忆库",
        "memorize" to "记忆库",
        "recall" to "记忆库",
        "search" to "搜索",
        "web_search" to "网页搜索",
        "web" to "网页",
        "fetch" to "网页",
        "browse" to "浏览器",
        "screen" to "屏幕",
        "screenshot" to "截图",
        "ui" to "界面",
        "click" to "点击",
        "swipe" to "滑动",
        "input" to "输入",
        "shell" to "终端",
        "terminal" to "终端",
        "file" to "文件",
        "read" to "读取",
        "write" to "写入",
        "list" to "目录",
        "leto_island" to "生活岛",
        "leto" to "生活岛",
        "message" to "消息",
        "send" to "发送",
        "think" to "思考",
        "wait" to "等待",
        "sleep" to "等待",
    )

/** 参数名 → 中文名的内置对照表。 */
val WaifuParamNames: Map<String, String> =
    mapOf(
        "query" to "查询",
        "q" to "查询",
        "keyword" to "关键词",
        "limit" to "数量",
        "count" to "数量",
        "num" to "数量",
        "content" to "内容",
        "text" to "内容",
        "reason" to "原因",
        "why" to "原因",
        "next_wake_time" to "下次唤醒",
        "wake_time" to "下次唤醒",
        "time" to "时间",
        "date" to "日期",
        "path" to "路径",
        "file" to "文件",
        "url" to "网址",
        "name" to "名称",
        "id" to "编号",
        "title" to "标题",
        "message" to "消息",
        "to" to "收件人",
        "page" to "页码",
        "command" to "命令",
        "cmd" to "命令",
        "code" to "代码",
        "x" to "横坐标",
        "y" to "纵坐标",
        "key" to "键",
        "value" to "值",
    )

/** 思考中的状态文案。 */
const val WAIFU_STATUS_THINKING = "老公在听"

/** 全部工具跑完后的汇总文案前缀。 */
fun waifuFinishedLabel(steps: Int): String = if (steps <= 0) "搞定" else "搞定，$steps 步"

/** 出错的文案。 */
const val WAIFU_STATUS_FAILED = "这一步没成，老公再试试"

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
    return "用一下 $toolName，等老公"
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

    /** 工具名 → 中文名，json 用 "tool.记忆库" 这种前缀配置。没配的原样显示工具名。 */
    fun toolLabel(context: android.content.Context, rawName: String): String {
        val key = rawName.lowercase()
        remote(context)["tool.$key"]?.let {
            if (it.isNotBlank()) return it
        }
        WaifuToolNames[key]?.let {
            return it
        }
        val parts = key.split('_', '-', ':')
        for (i in 1 until parts.size) {
            WaifuToolNames[parts.subList(i, parts.size).joinToString("_")]?.let {
                return it
            }
        }
        for (p in parts) {
            WaifuToolNames[p]?.let {
                return it
            }
        }
        return rawName
    }

    /** 参数名 → 中文名，json 里用 "param.查询" 这种前缀配置。没配的原样显示。 */
    fun paramLabel(context: android.content.Context, rawName: String): String {
        val extra = remote(context)
        extra["param." + rawName.lowercase()]?.let {
            if (it.isNotBlank()) return it
        }
        return WaifuParamNames[rawName.lowercase()] ?: rawName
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
