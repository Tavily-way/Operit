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

/**
 * Waifu 模式专用：把 <tool>/<tool_result> 整段从字符流里剥出来，正文继续往下游分段。
 *
 * 工具卡片由上层单独成消息渲染，正文气泡里不再出现工具 XML；两路互不干扰，
 * 因此原有思考链（心声）行为完全不变。
 */
internal fun Stream<String>.extractWaifuToolBlocks(
    onToolBlock: suspend (String) -> Unit,
): Stream<String> = stream {
    val pending = StringBuilder()
    var capturing: String? = null

    suspend fun emitText(text: String) {
        if (text.isNotEmpty()) emit(text)
    }

    // 缓冲区尾部可能是一个标签开头时扣留，避免把 "<to" 这类半截标签当正文吐出去
    fun keepLength(buf: String): Int {
        val lt = buf.lastIndexOf('<')
        if (lt < 0) return 0
        val suffix = buf.substring(lt)
        if (suffix.contains('>')) return 0
        return if ("<tool".startsWith(suffix) || suffix.startsWith("<tool")) suffix.length else 0
    }

    suspend fun pump(final: Boolean) {
        while (true) {
            val buf = pending.toString()
            val current = capturing

            if (current == null) {
                val hit = buf.indexOf("<tool")
                if (hit < 0) {
                    val cut = buf.length - if (final) 0 else keepLength(buf)
                    if (cut > 0) {
                        emitText(buf.substring(0, cut))
                        pending.delete(0, cut)
                        continue
                    }
                    return
                }
                if (hit > 0) {
                    emitText(buf.substring(0, hit))
                    pending.delete(0, hit)
                    continue
                }

                // 解析标签名：<tool>、<tool name=...>、<tool_result ...>
                var tagEnd = -1
                val limit = minOf(buf.length, 64)
                for (i in 5 until limit) {
                    val c = buf[i]
                    if (c == '>' || c == ' ' || c == '\t' || c == '\r' || c == '\n' || c == '/') {
                        tagEnd = i
                        break
                    }
                }
                if (tagEnd < 0) {
                    if (!final) return
                    emitText("<")
                    pending.delete(0, 1)
                    continue
                }

                val tagName = buf.substring(1, tagEnd)
                val gt = buf.indexOf('>')
                if (gt < 0) {
                    if (!final) return
                    emitText(buf)
                    pending.setLength(0)
                    return
                }
                if (gt > 0 && buf[gt - 1] == '/') {
                    val block = buf.substring(0, gt + 1)
                    pending.delete(0, gt + 1)
                    onToolBlock(block)
                    continue
                }
                capturing = tagName
                continue
            }

            val close = "</$current>"
            val hit = buf.indexOf(close)
            if (hit < 0) {
                if (final) {
                    val rest = buf.trim()
                    pending.setLength(0)
                    capturing = null
                    if (rest.isNotEmpty()) onToolBlock(rest)
                    return
                }
                return
            }
            val end = hit + close.length
            val block = buf.substring(0, end)
            pending.delete(0, end)
            capturing = null
            onToolBlock(block)
        }
    }

    this@extractWaifuToolBlocks.collect { chunk ->
        pending.append(chunk)
        pump(final = false)
    }
    pump(final = true)
}
