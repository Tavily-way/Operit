package com.ai.assistance.operit.core.call

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 通话状态。现在只负责「当前是不是在通话、通了多久」，给状态行和后续通话页共用。
 * 真语音链路（VoiceCallEngine）接进来时只需要更新这里。
 */
object CallStateManager {

    enum class Kind {
        NONE,
        TEXT,
        VOICE,
    }

    data class State(
        val kind: Kind = Kind.NONE,
        val startedAt: Long = 0L,
        val connected: Boolean = false,
        val peerName: String = "",
    ) {
        val isActive: Boolean get() = kind != Kind.NONE
    }

    val state = MutableStateFlow(State())

    fun begin(kind: Kind, peerName: String = "") {
        if (kind == Kind.NONE) return
        state.value =
            State(
                kind = kind,
                startedAt = System.currentTimeMillis(),
                connected = true,
                peerName = peerName,
            )
    }

    fun end() {
        state.value = State()
    }

    fun durationText(now: Long = System.currentTimeMillis()): String {
        val s = state.value
        if (!s.isActive || s.startedAt <= 0L) return "00:00"
        val total = ((now - s.startedAt) / 1000L).coerceAtLeast(0L)
        return "%02d:%02d".format(total / 60, total % 60)
    }

    /** 「语音通话中，已通话 02:33」这种一句话，没有通话就返回 null。 */
    fun statusLine(): String? {
        val s = state.value
        if (!s.isActive) return null
        val mode =
            when (s.kind) {
                Kind.VOICE -> "语音通话中"
                Kind.TEXT -> "文字通话中"
                Kind.NONE -> return null
            }
        return "$mode，已通话 ${durationText()}"
    }
}
