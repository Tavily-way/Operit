package com.ai.assistance.operit.core.call

import com.ai.assistance.operit.core.screenshare.ScreenShareManager
import com.ai.assistance.operit.util.AppLogger
import com.ai.assistance.operit.util.ImagePoolManager

/**
 * 每一轮对话前，把「现在在通话/在共享屏幕」告诉模型；共享时顺手把画面翻译成人话。
 *
 * 关键点：画面交给设置里独立的「图像识别」模型去看（FunctionType.IMAGE_RECOGNITION），
 * 聊天模型可以继续用纯文本便宜模型，两者互不影响。
 * 识图失败才退回直接附图，保证「至少还能看」。
 */
object StatusContextInjector {

    private const val TAG = "StatusContextInjector"
    private var lastFrameSequence = -1

    suspend fun augment(
        message: String,
        analyzer: (suspend (String) -> String)? = null,
    ): String {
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
                        val described =
                            if (analyzer != null) {
                                runCatching { analyzer(info.path) }
                                    .onFailure { AppLogger.w(TAG, "screen describe failed: ${it.message}") }
                                    .getOrDefault("")
                            } else {
                                ""
                            }
                        if (described.isNotBlank() && !described.startsWith("Image recognition failed")) {
                            parts += "画面内容：$described"
                        } else if (analyzer == null) {
                            // 没有识图通道时退回直接附图，让多模态聊天模型自己看
                            val imageId = ImagePoolManager.addImage(info.path)
                            if (imageId != "error") {
                                parts += "\n<link type=\"image\" id=\"$imageId\"></link>"
                            }
                        }
                        lastFrameSequence = info.sequence
                    } else {
                        parts += "画面与上一轮相同，不重复看"
                    }
                }
            }
        } else {
            lastFrameSequence = -1
        }

        if (parts.isEmpty()) return message
        return "【当前状态】" + parts.joinToString("；") + "\n\n" + message
    }
}
