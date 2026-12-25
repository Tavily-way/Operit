package com.ai.assistance.operit.core.tools

import com.ai.assistance.operit.BuildConfig

/**
 * 通用版（发给别人的包）的工具闸门。
 *
 * 目的有两个：
 * 1) 省钱：工具清单每一轮请求都要重发一遍，工具越少，每轮越便宜；
 * 2) 可控：不知道对方的手机里装了什么 MCP / 沙盒包 / 技能，就别让它们进请求。
 *
 * 专属版完全不受影响，闸门直接放行。
 */
object GenericEditionToolGate {

    /** 通用版只放这些：看屏幕、点一点、翻记忆。 */
    val ALLOWED_TOOLS: Set<String> =
        setOf(
            // 屏幕 / 交互
            "capture_screenshot",
            "tap",
            "swipe",
            "long_press",
            "press_key",
            "set_input_text",
            "open_file",
            "start_app",
            "device_info",
            "get_notifications",
            // 记忆
            "query_memory",
            "get_memory_by_title",
            "create_memory",
            "update_memory",
        )

    val isGenericEdition: Boolean
        get() = BuildConfig.GENERIC_EDITION

    /** 专属版永远放行；通用版只放行白名单。 */
    fun isAllowed(toolName: String): Boolean =
        !BuildConfig.GENERIC_EDITION || toolName in ALLOWED_TOOLS

    /** 被闸门挡下时回给模型的话，简短，别浪费 token。 */
    fun blockedMessage(toolName: String): String =
        "Tool '$toolName' is not available in this build."
}
