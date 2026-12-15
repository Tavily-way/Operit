package com.ai.assistance.operit.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class ChatMessageDisplayMode {
    NORMAL,
    HIDDEN_PLACEHOLDER,
    // 工具调用步骤：以无气泡的内联样式渲染
    TOOL_STEP,
}
