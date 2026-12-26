package com.ai.assistance.operit.ui.features.chat.components.linkcard

import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** 一条链接卡片的展示数据 */
data class LinkCardData(
    val url: String,
    val title: String,
    val description: String,
    val imageUrl: String,
    val site: String,
)

/** 从消息正文里挑出值得做卡片的链接 */
object LinkCardExtractor {

    private val URL_PATTERN =
        Regex("""https?://[A-Za-z0-9\-._~:/?#\[\]@!$&'()*+,;=%]+""")

    private val TRAILING = charArrayOf(
        '.', ',', ';', ':', '!', '?', ')', ']', '}', '"', '\'',
        '。', '，', '、', '；', '：', '！', '？', '）', '】', '》', '」', '』',
    )

    /** 最多取 [limit] 条，按出现顺序去重 */
    fun extract(text: String, limit: Int = 2): List<String> {
        if (text.isEmpty()) return emptyList()
        val result = LinkedHashSet<String>()
        for (match in URL_PATTERN.findAll(text)) {
            val url = match.value.trimEnd(*TRAILING)
            if (!url.startsWith("http://") && !url.startsWith("https://")) continue
            if (url.length < 16) continue
            result.add(url)
            if (result.size >= limit) break
        }
        return result.toList()
    }

    fun hostOf(url: String): String =
        try {
            (URI(url).host ?: "").removePrefix("www.")
        } catch (t: Throwable) {
            ""
        }
}

/**
 * 抓网页的 Open Graph 信息来拼卡片。
 * 只做读，不执行页面脚本；失败一律返回 null，让界面退化成“域名 + 链接”的小卡。
 */
object LinkCardFetcher {

    private const val MAX_HTML_CHARS = 400_000
    private const val RETRY_COOLDOWN_MS = 10 * 60 * 1000L

    private const val MOBILE_UA =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 " +
            "(KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private val cache = ConcurrentHashMap<String, LinkCardData>()
    private val failedAt = ConcurrentHashMap<String, Long>()

    fun cached(url: String): LinkCardData? = cache[url]

    fun fetch(url: String): LinkCardData? {
        cache[url]?.let { return it }
        val lastFail = failedAt[url]
        if (lastFail != null && System.currentTimeMillis() - lastFail < RETRY_COOLDOWN_MS) {
            return null
        }

        val host = LinkCardExtractor.hostOf(url)
        val data: LinkCardData? =
            try {
                val request =
                    Request.Builder()
                        .url(url)
                        .header("User-Agent", MOBILE_UA)
                        .header(
                            "Accept",
                            "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                        )
                        .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                        .build()
                client.newCall(request).execute().use { response ->
                    val body = response.body
                    if (!response.isSuccessful || body == null) {
                        null
                    } else {
                        val raw = body.string()
                        val html =
                            if (raw.length > MAX_HTML_CHARS) raw.substring(0, MAX_HTML_CHARS) else raw
                        buildCard(url, response.request.url.toString(), host, html)
                    }
                }
            } catch (t: Throwable) {
                null
            }

        if (data == null) {
            failedAt[url] = System.currentTimeMillis()
        } else {
            cache[url] = data
            failedAt.remove(url)
        }
        return data
    }

    private fun buildCard(
        requestedUrl: String,
        finalUrl: String,
        host: String,
        html: String,
    ): LinkCardData {
        val ogTitle = meta(html, "og:title") ?: meta(html, "twitter:title")
        val htmlTitle =
            Regex("(?is)<title[^>]*>(.*?)</title>")
                .find(html)
                ?.groupValues
                ?.get(1)
                ?.let { unescape(it.replace(Regex("(?is)<[^>]+>"), " ")) }
                ?.trim()
        val title = (ogTitle ?: htmlTitle).orEmpty()
        val description =
            (meta(html, "og:description")
                    ?: meta(html, "description")
                    ?: meta(html, "twitter:description"))
                .orEmpty()
        val image =
            absolutize(meta(html, "og:image") ?: meta(html, "twitter:image"), finalUrl)
        val site = meta(html, "og:site_name").orEmpty().trim().ifBlank { host }
        return LinkCardData(
            url = requestedUrl,
            title = title,
            description = description,
            imageUrl = image,
            site = site,
        )
    }

    private val META_TAG = Regex("(?is)<meta\\b[^>]*>")
    private val META_CONTENT = Regex("(?is)content\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')")

    private fun meta(html: String, key: String): String? {
        for (tag in META_TAG.findAll(html)) {
            val value = tag.value
            if (!value.contains(key, ignoreCase = true)) continue
            val matcher = META_CONTENT.find(value) ?: continue
            val content = matcher.groupValues[1].ifEmpty { matcher.groupValues[2] }.trim()
            if (content.isNotEmpty()) return unescape(content)
        }
        return null
    }

    private fun absolutize(image: String?, base: String): String {
        if (image.isNullOrBlank()) return ""
        val trimmed = image.trim()
        return when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("//") -> "https:$trimmed"
            else ->
                try {
                    URI(base).resolve(trimmed).toString()
                } catch (t: Throwable) {
                    ""
                }
        }
    }

    private fun unescape(text: String): String =
        text.replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
