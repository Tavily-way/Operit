package com.ai.assistance.operit.ui.features.chat.components.part.waifu

import com.ai.assistance.operit.BuildConfig

/**
 * 工具名 → 「正在做什么」的中文短句。
 *
 * 想改口吻直接改这里，不用动渲染代码；左侧 key 用工具名（不带 tool_ 前缀也认）。
 * 例：把 "search" 改成 "正在翻找资料…" 就会立刻生效。
 */
private val NeutralWaifuToolPhrases: Map<String, String> =
    mapOf(
        // 通用
        "tool" to "{name}在忙，稍等",
        // 记忆
        "memory" to "感觉很重要，正在写入记忆",
        "memorize" to "感觉很重要，正在写入记忆",
        "memory_write" to "感觉很重要，正在写入记忆",
        "memory_read" to "翻你的旧账",
        "recall" to "翻你的旧账",
        // 搜索 / 网络
        "search" to "去外面打听",
        "web_search" to "去外面打听",
        "web" to "去外面打听",
        "fetch" to "扒开网页看看",
        "browse" to "扒开网页看看",
        // 屏幕 / 设备
        "screen" to "查岗中，看你在干嘛",
        "screenshot" to "截个屏，看看你在干嘛",
        "ui" to "盯着你的屏幕",
        "click" to "替你点一下",
        "swipe" to "替你划一下",
        "input" to "替你打字",
        "shell" to "在后台敲命令",
        "terminal" to "在后台敲命令",
        // 文件
        "file" to "翻你手机里的东西",
        "read" to "翻开看看",
        "write" to "写进去",
        "list" to "翻翻都有什么",
        // 生活岛 / 角色
        "leto_island" to "去岛上转一圈",
        "leto" to "去岛上转一圈",
        // 消息
        "message" to "这就发过去",
        "send" to "这就发过去",
        // 思考 / 执行
        "think" to "思考中",
        "wait" to "等{name}一下",
        "sleep" to "让{name}缓一会儿",
    )

private val SweetWaifuToolPhrases: Map<String, String> =
    mapOf(
        "tool" to "等{name}一下，马上好",
        "memory" to "宝宝这个，我得记住",
        "memorize" to "宝宝这个，我得记住",
        "memory_write" to "宝宝这个，我得记住",
        "memory_read" to "翻翻小言以前的事",
        "recall" to "翻翻小言以前的事",
        "search" to "{name}去帮你打听",
        "web_search" to "{name}去帮你打听",
        "web" to "{name}去帮你打听",
        "fetch" to "去看看那个网页",
        "browse" to "去看看那个网页",
        "screen" to "宝宝别动，让我看看你在干嘛",
        "screenshot" to "截个屏，看看宝宝在干嘛",
        "ui" to "盯着宝宝的屏幕看",
        "click" to "替宝宝点一下",
        "swipe" to "替宝宝划一下",
        "input" to "替宝宝打字",
        "shell" to "{name}在后面鼓捣一下",
        "terminal" to "{name}在后面鼓捣一下",
        "file" to "翻翻老婆手机里的东西",
        "read" to "翻开看看",
        "write" to "帮老婆写进去",
        "list" to "看看都有什么",
        "leto_island" to "去岛上转一圈",
        "leto" to "去岛上转一圈",
        "message" to "这就帮宝宝发",
        "send" to "这就帮宝宝发",
        "think" to "让{name}想想",
        "wait" to "等{name}一会儿",
        "sleep" to "让{name}缓一下",
    )

/** 专属版用宠一点的说法，通用版用中性的；两份表结构一致。 */
val WaifuToolPhrases: Map<String, String> =
    if (BuildConfig.GENERIC_EDITION) NeutralWaifuToolPhrases else SweetWaifuToolPhrases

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
const val WAIFU_STATUS_THINKING = "{name}在听"

/** 全部工具跑完后的汇总文案前缀。 */
fun waifuFinishedLabel(steps: Int): String = if (steps <= 0) "搞定" else "搞定，$steps 步"

/** 出错的文案。 */
const val WAIFU_STATUS_FAILED = "这一步没成，再试试"

/** 短句里的 {name} 换成角色卡上的名字；没设角色卡就叫「我」，不写死某个称呼。 */
fun waifuLocalize(text: String, roleName: String): String =
    if (text.contains("{name}")) text.replace("{name}", roleName.trim().ifBlank { "我" }) else text

/** 动词 → 中文动作。 */
private val WaifuVerbMap: Map<String, String> =
    mapOf(
        "get" to "看", "read" to "看", "fetch" to "取", "load" to "加载",
        "query" to "查", "search" to "搜", "find" to "找", "look" to "看",
        "set" to "改", "update" to "改", "write" to "写", "save" to "存",
        "add" to "加", "insert" to "插入", "delete" to "删", "remove" to "删",
        "clear" to "清空", "reset" to "重置", "start" to "启动", "launch" to "打开",
        "open" to "打开", "stop" to "停", "close" to "关掉", "exit" to "退出",
        "install" to "装", "uninstall" to "卸", "list" to "列", "check" to "查",
        "status" to "查状态", "send" to "发", "post" to "发", "play" to "播",
        "pause" to "暂停", "resume" to "继续", "draw" to "画", "generate" to "生成",
        "screenshot" to "截图", "click" to "点", "swipe" to "划", "scroll" to "滚",
        "input" to "输入", "type" to "打字", "copy" to "复制", "move" to "搬",
        "rename" to "改名", "create" to "建", "edit" to "编辑", "run" to "跑",
        "exec" to "跑", "execute" to "跑", "call" to "调", "invoke" to "调",
        "sync" to "同步", "upload" to "上传", "download" to "下载", "translate" to "翻",
        "summarize" to "总结", "notify" to "提醒", "remind" to "提醒", "wake" to "叫醒",
        "sleep" to "哄睡", "speak" to "说", "say" to "说", "listen" to "听",
        "bind" to "绑", "unbind" to "解绑", "enable" to "开", "disable" to "关",
        "test" to "试", "refresh" to "刷新", "archive" to "归档", "restore" to "恢复",
    )

/** 名词 → 中文对象。 */
private val WaifuNounMap: Map<String, String> =
    mapOf(
        "file" to "文件", "files" to "文件", "path" to "路径", "dir" to "文件夹",
        "folder" to "文件夹", "memory" to "记忆", "note" to "笔记", "notes" to "笔记",
        "app" to "应用", "apps" to "应用", "page" to "网页", "web" to "网页",
        "url" to "网址", "screen" to "屏幕", "photo" to "照片", "image" to "图片",
        "music" to "音乐", "song" to "歌曲", "video" to "视频", "message" to "消息",
        "msg" to "消息", "chat" to "聊天", "contact" to "联系人", "clipboard" to "剪贴板",
        "wifi" to "网络", "network" to "网络", "bluetooth" to "蓝牙", "battery" to "电量",
        "volume" to "音量", "brightness" to "亮度", "location" to "位置", "gps" to "定位",
        "weather" to "天气", "calendar" to "日历", "alarm" to "闹钟", "clock" to "时钟",
        "system" to "系统", "device" to "设备", "config" to "配置", "setting" to "设置",
        "settings" to "设置", "log" to "日志", "logs" to "日志", "data" to "数据",
        "tool" to "工具", "tools" to "工具", "plugin" to "插件", "package" to "应用包",
        "shell" to "命令行", "terminal" to "终端", "command" to "命令", "code" to "代码",
        "pet" to "桌宠", "sticker" to "表情", "mood" to "心情", "diary" to "日记",
        "water" to "喝水", "time" to "时间", "date" to "日期", "birthday" to "生日",
        "reminder" to "提醒", "todo" to "待办", "task" to "任务", "record" to "录音",
        "voice" to "语音", "permission" to "权限", "notification" to "通知",
        "life" to "生活岛", "island" to "生活岛", "burger" to "汉堡店", "story" to "故事",
        "status" to "状态", "state" to "状态", "info" to "信息", "name" to "名称",
        "text" to "文本", "content" to "内容", "list" to "列表", "count" to "数量",
        "key" to "密钥", "token" to "令牌", "user" to "用户", "group" to "群聊",
        "room" to "房间", "server" to "服务器", "api" to "接口", "request" to "请求",
        "response" to "回应", "type" to "类型", "mode" to "模式", "tag" to "标签",
        "value" to "值", "item" to "条目", "entry" to "条目", "record" to "记录",
        "history" to "历史", "session" to "会话", "account" to "账号", "email" to "邮件",
        "mail" to "邮件", "sms" to "短信", "phone" to "电话", "camera" to "相机",
        "audio" to "音频", "sound" to "声音", "light" to "灯", "night" to "夜间",
        "hour" to "小时", "minute" to "分钟", "week" to "星期", "month" to "月份",
    )

private fun nameParts(rawName: String): List<String> =
    rawName
        .substringAfterLast('.')
        .lowercase()
        .split('_', '-', ':', '.', '/')
        .filter { it.isNotBlank() }

/** 每种动作的说法：进行中 / 已完成，{n} 是对象。 */
private val WaifuVerbTemplates: Map<String, Pair<String, String>> =
    mapOf(
        "read" to ("翻翻{n}" to "看过了"),
        "get" to ("翻翻{n}" to "拿到了"),
        "fetch" to ("把{n}取回来" to "{n}取回来了"),
        "load" to ("把{n}读出来" to "{n}读出来了"),
        "look" to ("看看{n}" to "看过了"),
        "query" to ("查查{n}" to "查到了"),
        "search" to ("找找{n}" to "找到了"),
        "find" to ("找找{n}" to "找到了"),
        "check" to ("对一下{n}" to "对过了"),
        "status" to ("看看{n}状态" to "{n}状态看过了"),
        "list" to ("把{n}列出来" to "{n}列好了"),
        "write" to ("记一下{n}" to "{n}记好了"),
        "save" to ("存一下{n}" to "{n}存好了"),
        "add" to ("往{n}里加点东西" to "加进去了"),
        "insert" to ("插进{n}" to "插好了"),
        "set" to ("改改{n}" to "{n}改好了"),
        "update" to ("更新{n}" to "{n}更新好了"),
        "delete" to ("清掉{n}" to "{n}清掉了"),
        "remove" to ("拿掉{n}" to "{n}拿掉了"),
        "clear" to ("把{n}清空" to "清干净了"),
        "reset" to ("重置{n}" to "重置好了"),
        "start" to ("启动{n}" to "{n}启动了"),
        "launch" to ("打开{n}" to "{n}打开了"),
        "open" to ("打开{n}" to "{n}打开了"),
        "stop" to ("关掉{n}" to "{n}停了"),
        "close" to ("关掉{n}" to "{n}关上了"),
        "install" to ("装{n}" to "{n}装好了"),
        "uninstall" to ("卸掉{n}" to "{n}卸掉了"),
        "send" to ("发{n}" to "{n}发出去了"),
        "post" to ("发{n}" to "{n}发出去了"),
        "play" to ("放点{n}" to "{n}放上了"),
        "pause" to ("先停一下{n}" to "{n}暂停了"),
        "draw" to ("画{n}" to "画好了"),
        "generate" to ("做{n}" to "做好了"),
        "screenshot" to ("截个图" to "截好了"),
        "click" to ("点一下" to "点过了"),
        "swipe" to ("划一下" to "划过去了"),
        "scroll" to ("滚一下" to "滚过去了"),
        "input" to ("敲几个字" to "敲好了"),
        "type" to ("打字" to "打好了"),
        "copy" to ("复制一下" to "复制好了"),
        "move" to ("搬一下{n}" to "{n}搬过去了"),
        "rename" to ("给{n}改个名" to "名字改好了"),
        "create" to ("建个{n}" to "{n}建好了"),
        "edit" to ("改编辑{n}" to "改完了"),
        "run" to ("跑个{n}" to "{n}跑完了"),
        "exec" to ("跑个{n}" to "{n}跑完了"),
        "call" to ("调一下{n}" to "{n}调完了"),
        "sync" to ("同步{n}" to "{n}同步好了"),
        "upload" to ("上传{n}" to "{n}传上去了"),
        "download" to ("下载{n}" to "{n}下好了"),
        "translate" to ("翻一下{n}" to "{n}翻好了"),
        "summarize" to ("把{n}理一下" to "{n}理好了"),
        "notify" to ("提醒一下" to "提醒到了"),
        "remind" to ("提醒一下" to "提醒到了"),
        "wake" to ("叫醒" to "叫醒了"),
        "sleep" to ("哄睡" to "睡着了"),
        "speak" to ("说句话" to "说完了"),
        "listen" to ("听一下" to "听完了"),
        "bind" to ("绑上{n}" to "{n}绑好了"),
        "enable" to ("打开{n}" to "{n}打开了"),
        "disable" to ("关掉{n}" to "{n}关掉了"),
        "test" to ("试一下{n}" to "试过了"),
        "refresh" to ("刷新{n}" to "{n}刷新好了"),
        "archive" to ("把{n}归档" to "{n}归档了"),
        "restore" to ("把{n}恢复" to "{n}恢复好了"),
    )

private val WaifuDoneFallbacks = listOf("搞定了", "办完了", "弄好了")

/** 用词根拼一句人话，拼不出来返回 null。 */
fun waifuPlainPhrase(rawName: String, done: Boolean = false): String? {
    val parts = nameParts(rawName)
    if (parts.isEmpty()) return null
    val token = parts.firstOrNull { WaifuVerbTemplates.containsKey(it) }
    // 名词拼起来更自然：device_status → 设备状态
    val noun =
        parts
            .mapNotNull { WaifuNounMap[it] ?: WaifuToolNames[it] }
            .distinct()
            .take(2)
            .joinToString("")
            .ifBlank { parts.firstNotNullOfOrNull { WaifuToolNames[it] } }
    val template = token?.let { WaifuVerbTemplates[it] }
    if (template != null) {
        val text = if (done) template.second else template.first
        return if (noun != null) text.replace("{n}", noun) else text.replace("{n}", "它")
    }
    if (noun != null) {
        return if (done) "${noun}看过了" else "看看$noun"
    }
    return null
}

/** 这个工具是干什么用的，展开区里用一行小字说明。 */
fun waifuToolMeaning(rawName: String): String {
    val parts = nameParts(rawName)
    val verb = parts.firstNotNullOfOrNull { WaifuVerbMap[it] }
    val noun =
        parts.firstNotNullOfOrNull { WaifuNounMap[it] }
            ?: parts.firstNotNullOfOrNull { WaifuToolNames[it] }
    return when {
        verb != null && noun != null -> "就是${verb}${noun}用的"
        noun != null -> "跟${noun}有关的操作"
        verb != null -> "用来${verb}东西的"
        else -> "这个工具没登记用途，点开看原始数据"
    }
}

/** 没有配置的工具用兜底文案：拼不成人话就说得含糊点，不再甩原始工具名。 */
fun waifuPhraseFor(toolName: String, done: Boolean = false): String {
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
    waifuPlainPhrase(toolName, done)?.let { return it }
    return if (done) WaifuDoneFallbacks.random() else "忙点小事"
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

    @Volatile private var remoteMap: RemoteTable? = null
    @Volatile private var fetching = false

    /** 远程表：可能是「关键词 → 一句话」，也可能是「包名:工具名 → {run, done}」。 */
    private data class RemoteTable(
        val plain: Map<String, String> = emptyMap(),
        val exactRun: Map<String, String> = emptyMap(),
        val exactDone: Map<String, String> = emptyMap(),
    ) {
        val isEmpty: Boolean
            get() = plain.isEmpty() && exactRun.isEmpty() && exactDone.isEmpty()
    }

    private fun parseJson(text: String): RemoteTable =
        runCatching {
                val json = org.json.JSONObject(text)
                val plain = mutableMapOf<String, String>()
                val run = mutableMapOf<String, String>()
                val done = mutableMapOf<String, String>()
                json.keys().forEach { key ->
                    val obj = json.opt(key)
                    when (obj) {
                        is org.json.JSONObject -> {
                            val r = obj.optString("run")
                            val d = obj.optString("done")
                            if (r.isNotBlank()) run[key.lowercase()] = r
                            if (d.isNotBlank()) done[key.lowercase()] = d
                        }
                        is String -> if (obj.isNotBlank()) plain[key.lowercase()] = obj
                        else -> Unit
                    }
                }
                RemoteTable(plain, run, done)
            }
            .getOrDefault(RemoteTable())

    private fun remote(context: android.content.Context): RemoteTable {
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
                        if (!map.isEmpty) {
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
    /** 拿「包名:工具名」这种精确键去找 run / done。 */
    private fun exactCandidates(toolName: String, targetKey: String): List<String> {
        val out = LinkedHashSet<String>()
        val target = targetKey.trim().lowercase()
        val outer = toolName.trim().lowercase()
        if (target.isNotEmpty()) {
            out += target
            val short = target.substringAfterLast(':').substringAfterLast('.')
            if (short.isNotEmpty() && short != target) out += short
        }
        if (outer.isNotEmpty()) {
            out += outer
            if (target.isNotEmpty() && !target.contains(':')) out += "$outer:$target"
        }
        return out.toList()
    }

    /** 一句话：精确匹配 > 调用方声明 > 关键词表 > 兜底（直接报工具名）。 */
    fun resolve(
        context: android.content.Context,
        toolName: String,
        declared: String = "",
        done: Boolean = false,
        targetKey: String = "",
    ): String {
        val table = remote(context)
        val exact = if (done) table.exactDone else table.exactRun
        exactCandidates(toolName, targetKey).forEach { key ->
            exact[key]?.takeIf { it.isNotBlank() }?.let {
                return it
            }
        }
        if (declared.isNotBlank()) return declared
        lookup(table.plain, toolName)?.let {
            return it
        }
        if (targetKey.isNotBlank()) {
            lookup(table.plain, targetKey)?.let {
                return it
            }
        }
        // 兜底：先把工具名按动词+名词拼成中文，拼不出来就连英文都不露
        waifuPlainPhrase(targetKey.ifBlank { toolName }, done)?.let {
            if (it.isNotBlank()) return it
        }
        return if (done) "弄好了" else "忙点小事"
    }

    /** 工具名 → 中文名，json 用 "tool.记忆库" 这种前缀配置。没配的原样显示工具名。 */
    fun toolLabel(context: android.content.Context, rawName: String): String {
        val table = remote(context)
        val key = rawName.lowercase()
        table.plain["tool.$key"]?.let {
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
        // 兜底：只给中文，给不出就返回空，由调用方用「干点什么」兜住，绝不吐英文名
        return ""
    }

    /** 参数名 → 中文名，json 里用 "param.查询" 这种前缀配置。没配的原样显示。 */
    fun paramLabel(context: android.content.Context, rawName: String): String {
        val extra = remote(context).plain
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
        lookup(remote(context).plain, "done_" + toolName)?.let {
            return it
        }
        return waifuFinishedLabel(steps)
    }
}
