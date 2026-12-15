package com.ai.assistance.operit.util

import com.ai.assistance.operit.util.stream.Stream
import com.ai.assistance.operit.util.stream.stream

/**
 * Waifu 模式专用：把 <think>/<thinking> 段从字符流里剥出来，正文继续往下游分段。
 *
 * 设计要点：
 * - 按 chunk 处理，不拆成单字符，避免下游 streamWaifuUpdates 的快照计算被放大。
 * - 只有缓冲区尾部可能是一个标签开头时才扣留字符，普通正文零延迟透传。
 * - 思考段闭合后回调一次；流结束时仍未闭合也会回调，避免丢内容。
 */
internal fun Stream<String>.extractWaifuThinking(
    onThinking: suspend (String) -> Unit,
): Stream<String> = stream {
    val emitText: suspend (String) -> Unit = { text -> if (text.isNotEmpty()) emit(text) }

    val openTags = listOf("<think>", "<thinking>")
    val closeTags = mapOf("<think>" to "</think>", "<thinking>" to "</thinking>")

    val pending = StringBuilder()
    val thinking = StringBuilder()
    var inside = false
    var currentOpen = "<think>"
    var delivered = false

    suspend fun deliver() {
        val text = thinking.toString().trim()
        thinking.setLength(0)
        if (text.isEmpty() || delivered) return
        delivered = true
        onThinking(text)
    }

    // 缓冲区尾部需要扣留的长度：只有尾巴可能是一个标签的开头时才保留
    fun keepLength(buf: String): Int {
        val lt = buf.lastIndexOf('<')
        if (lt < 0) return 0
        val suffix = buf.substring(lt)
        val tags = if (inside) listOf(closeTags.getValue(currentOpen)) else openTags
        return if (tags.any { it.startsWith(suffix) }) suffix.length else 0
    }

    suspend fun pump(final: Boolean) {
        var progressed = true
        while (progressed) {
            progressed = false
            val buf = pending.toString()
            if (!inside) {
                val hit =
                    openTags
                        .map { buf.indexOf(it) }
                        .filter { it >= 0 }
                        .minOrNull()
                if (hit != null) {
                    if (hit > 0) emitText(buf.substring(0, hit))
                    val tag = openTags.first { buf.startsWith(it, hit) }
                    pending.delete(0, hit + tag.length)
                    currentOpen = tag
                    inside = true
                    progressed = true
                } else {
                    val cut = buf.length - if (final) 0 else keepLength(buf)
                    if (cut > 0) {
                        emitText(buf.substring(0, cut))
                        pending.delete(0, cut)
                    }
                }
            } else {
                val close = closeTags.getValue(currentOpen)
                val hit = buf.indexOf(close)
                if (hit >= 0) {
                    thinking.append(buf, 0, hit)
                    pending.delete(0, hit + close.length)
                    inside = false
                    deliver()
                    progressed = true
                } else {
                    val cut = buf.length - if (final) 0 else keepLength(buf)
                    if (cut > 0) {
                        thinking.append(buf, 0, cut)
                        pending.delete(0, cut)
                    }
                }
            }
        }
    }

    this@extractWaifuThinking.collect { chunk ->
        pending.append(chunk)
        pump(final = false)
    }
    pump(final = true)
    if (inside) deliver()
}
