package com.ai.assistance.operit.core.call

import com.ai.assistance.operit.core.screenshare.ScreenShareManager
import com.ai.assistance.operit.util.ImagePoolManager

/**
 * 每一轮对话前，把「现在在通话/在共享屏幕」这件事告诉模型，共享时顺手带上最新一帧。
 *
 * 规则：
 * - 没通话也没共享，一个字都不加，不影响普通聊天。
 * - 共享暂停时不带图，只说已暂停，避免模型拿旧画面瞎猜。
 * - 画面没变化（帧序号没涨）也不重复带图，省 token。
 */
object StatusContextInjector {

    private var lastFrameSequence = -1

    fun augment(message: String): String {
        val parts = mutableListOf<String>()

        CallStateManager.statusLine()?.let {
            parts += it
            parts += "电话里就说 1～2 句口语，不要列表不要长篇"
        }

        val share = ScreenShareManager
        if (share.isSharing.value) {
            val modeText =
                if (share.mode.value == ScreenShareManager.Mode.ASSIST) "辅助操作模式" else "观察模式"
            val info = share.frameInfo.value
            when {
                share.isPaused.value -> {
                    parts += "屏幕共享已暂停，$modeText（暂停期间没有新画面，不要猜）"
                }
                !info.hasFrame -> {
                    parts += "屏幕共享已开启，$modeText（还没拿到第一帧）"
                }
                else -> {
                    parts += "屏幕共享中，$modeText（${share.describeLatest()}）"
                    if (info.sequence != lastFrameSequence) {
                        val imageId = ImagePoolManager.addImage(info.path)
                        if (imageId != "error") {
                            parts += "\n<link type=\"image\" id=\"$imageId\"></link>"
                            lastFrameSequence = info.sequence
                        }
                    } else {
                        parts += "画面与上一轮相同，不重复附图"
                    }
                }
            }
        } else {
            // 共享结束就重置，下次开启重新带一张
            lastFrameSequence = -1
        }

        if (parts.isEmpty()) return message
        return "【当前状态】" + parts.joinToString("；") + "\n\n" + message
    }
}
