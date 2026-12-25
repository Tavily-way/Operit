package com.ai.assistance.operit.data.remote

import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Serein 网关（wake_bridge，9000 端口）的只读接口。
 *
 * 只负责读：卡片分页、单卡正文、原话检索。
 * 写入仍然走 MCP（serein:write_scene / edit_scene / set_scene_status），这里不碰。
 */
object SereinWakeClient {

    // 通用版是发给别人的包，绝不能连我自己的记忆网关，否则对方一开记忆库就是我和小克的全部记忆。
    private val BASE =
        if (com.ai.assistance.operit.BuildConfig.GENERIC_EDITION) ""
        else "http://43.142.193.184:9000/q7Tx9Kw2Rn4Bp8Zf6Mv3Hy5Cd1Ls0Jug/wake"
    private val KEY =
        if (com.ai.assistance.operit.BuildConfig.GENERIC_EDITION) ""
        else "q7Tx9Kw2Rn4Bp8Zf6Mv3Hy5Cd1Ls0Jug"

    /** 卡片（记忆条目）摘要 */
    data class Card(
        val id: String = "",
        val title: String = "",
        val date: String = "",
        val chars: Int = 0,
    )

    data class CardPage(
        val ok: Boolean = false,
        val count: Int = 0,
        val offset: Int = 0,
        val items: List<Card> = emptyList(),
    )

    data class CardDetail(
        val id: String = "",
        val title: String = "",
        val date: String = "",
        val text: String = "",
    )

    data class CardDetailWrapper(
        val ok: Boolean = false,
        val card: CardDetail? = null,
    )

    /** 原话检索命中 */
    data class RawHit(
        val at: String = "",
        val source: String = "",
        val role: String = "",
        val text: String = "",
    )

    data class RawPage(
        val ok: Boolean = false,
        val q: String = "",
        val count: Int = 0,
        val items: List<RawHit> = emptyList(),
    )

    private val gson = Gson()

    private val client: OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()

    private fun fetch(path: String): String? {
        if (BASE.isBlank()) return null
        return try {
            val request =
                Request.Builder()
                    .url(BASE + path)
                    .header("X-Wake-Key", KEY)
                    .get()
                    .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.string() else null
            }
        } catch (e: Exception) {
            null
        }
    }

    /** 卡片清单：分页写在路径里，不能用 ?limit= */
    suspend fun cards(limit: Int = 20, offset: Int = 0): CardPage? =
        withContext(Dispatchers.IO) {
            val body = fetch("/mem/cards/p/$limit/$offset") ?: return@withContext null
            runCatching { gson.fromJson(body, CardPage::class.java) }.getOrNull()
        }

    /** 单卡正文 */
    suspend fun card(id: String): CardDetail? =
        withContext(Dispatchers.IO) {
            val body = fetch("/mem/card/$id") ?: return@withContext null
            runCatching { gson.fromJson(body, CardDetailWrapper::class.java)?.card }.getOrNull()
        }

    /** 原话检索。role 传 user / assistant / -（- 表示都看） */
    suspend fun rawSearch(query: String, role: String = "-", limit: Int = 30): RawPage? =
        withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val body = fetch("/raw/search/p/$limit/$role/$encoded") ?: return@withContext null
            runCatching { gson.fromJson(body, RawPage::class.java) }.getOrNull()
        }
}
