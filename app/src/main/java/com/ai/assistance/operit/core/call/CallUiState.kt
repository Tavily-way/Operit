package com.ai.assistance.operit.core.call

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 通话界面的开关。界面挂在聊天页里，所以用全局状态控制显隐，不新增路由。
 */
object CallUiState {
    /** 通话页是否全屏展开。 */
    val visible = MutableStateFlow(false)

    fun open() {
        visible.value = true
    }

    fun close() {
        visible.value = false
    }
}
