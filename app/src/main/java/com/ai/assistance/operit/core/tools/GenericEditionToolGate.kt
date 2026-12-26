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

    /**
     * 通用版只放这些：看屏幕、点一点。
     * 记忆类工具一律不给——通用版不该有任何翻记忆的动作，既省钱也不让人误会。
     */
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
            // 角色卡 / 世界书：通用版也得能建卡、换卡、导入 SillyTavern 卡，
            // 不然对方连自己的角色都导不进来
            "list_character_cards",
            "list_character_cards_settings",
            "get_character_card",
            "create_character_card",
            "update_character_card",
            "delete_character_card",
            "set_active_character_card",
            "clear_active_character_card",
            "import_character_card_from_tavern_json",
            "export_character_card_to_tavern_json",
        )

    val isGenericEdition: Boolean
        get() = BuildConfig.GENERIC_EDITION

    /**
     * 世界书这类插件工具的名字是「包名:工具名」，逐个列不现实，
     * 按包名放进来：通用版也得能导入、编辑世界书。
     */
    private val ALLOWED_TOOL_PREFIXES =
        listOf(
            "worldbook_tools:",
            "worldbook_tools_fixed:",
        )

    /** 专属版永远放行；通用版只放行白名单。 */
    fun isAllowed(toolName: String): Boolean =
        !BuildConfig.GENERIC_EDITION ||
            toolName in ALLOWED_TOOLS ||
            ALLOWED_TOOL_PREFIXES.any { toolName.startsWith(it) }

    /** 被闸门挡下时回给模型的话，简短，别浪费 token。 */
    fun blockedMessage(toolName: String): String =
        "Tool '$toolName' is not available in this build."
}
