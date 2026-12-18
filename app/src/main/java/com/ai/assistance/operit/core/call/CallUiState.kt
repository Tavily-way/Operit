package com.ai.assistance.operit.core.call

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 通话界面的开关。界面挂在聊天页里，所以用全局状态控制显隐，不新增路由。
 */
object CallUiState {
    /** 通话页是否打开。 */
    val visible = MutableStateFlow(false)

    /** 是否收成浮卡（通话继续，界面缩成一条）。 */
    val minimized = MutableStateFlow(false)

    fun open() {
        minimized.value = false
        visible.value = true
    }

    /** 收起成全屏下面的小浮卡，通话不中断。 */
    fun minimize() {
        if (visible.value) minimized.value = true
    }

    /** 从浮卡回到全屏。 */
    fun expand() {
        visible.value = true
        minimized.value = false
    }

    fun close() {
        visible.value = false
        minimized.value = false
    }
}
