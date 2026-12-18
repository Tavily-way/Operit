package com.ai.assistance.operit.ui.features.chat

import androidx.compose.runtime.mutableStateOf

/**
 * 聊天页顶栏上原本那排图标的动作登记处。
 *
 * 顶栏现在只留「三条杠 + 头像 + 角色名」，历史、画中画、终端、Web 开发、上下文占用
 * 这几项统一挪进侧栏的 AI 功能分组。这里只做动作转发，不持有业务逻辑。
 */
object ChatHeaderActions {
    val history = mutableStateOf<(() -> Unit)?>(null)
    val pip = mutableStateOf<(() -> Unit)?>(null)
    val terminal = mutableStateOf<(() -> Unit)?>(null)
    val code = mutableStateOf<(() -> Unit)?>(null)

    val historyOn = mutableStateOf(false)
    val pipOn = mutableStateOf(false)
    val terminalOn = mutableStateOf(false)
    val codeOn = mutableStateOf(false)

    val characterName = mutableStateOf("")
    val characterAvatarUri = mutableStateOf<String?>(null)
    val onCharacterClick = mutableStateOf<(() -> Unit)?>(null)
    val openDrawer = mutableStateOf<(() -> Unit)?>(null)
    val onOpenCharacterManager = mutableStateOf<(() -> Unit)?>(null)

    val tokenPercent = mutableStateOf(0)
    val tokenDetail = mutableStateOf("")
}
