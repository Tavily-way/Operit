package com.ai.assistance.operit.core.screenshare

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.HandlerThread
import android.util.DisplayMetrics
import android.view.WindowManager
import com.ai.assistance.operit.core.tools.system.MediaProjectionHolder
import com.ai.assistance.operit.core.tools.system.ScreenCaptureActivity
import com.ai.assistance.operit.util.AppLogger
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.io.FileOutputStream

/**
 * 真实屏幕的连续采集。
 *
 * 走的是用户授权的 MediaProjection + VirtualDisplay(AUTO_MIRROR)，镜像的是整块真实屏幕，
 * 不是 Shower 那种虚拟显示，也不是悬浮窗截图。
 *
 * 画面在内存里降采样 + JPEG 压缩后落到 cacheDir，帧率默认 1.2 秒一帧，省电也不至于卡顿。
 */
object ScreenShareManager {

    private const val TAG = "ScreenShareManager"

    enum class Mode {
        OBSERVE,
        ASSIST,
    }

    enum class Quality {
        AUTO,
        LOW_POWER,
        SHARP,
    }

    data class FrameInfo(
        val path: String = "",
        val width: Int = 0,
        val height: Int = 0,
        val at: Long = 0L,
        val fps: Float = 0f,
        val version: Int = 0,
    )

    val isSharing = MutableStateFlow(false)
    val isPaused = MutableStateFlow(false)
    val mode = MutableStateFlow(Mode.OBSERVE)
    val quality = MutableStateFlow(Quality.AUTO)
    val frameInfo = MutableStateFlow(FrameInfo())

    @Volatile private var projection: MediaProjection? = null
    @Volatile private var virtualDisplay: VirtualDisplay? = null
    @Volatile private var imageReader: ImageReader? = null
    @Volatile private var appContext: Context? = null

    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var displayListener: DisplayManager.DisplayListener? = null
    private var displaySize: Pair<Int, Int> = 0 to 0

    @Volatile private var lastCaptureAt = 0L
    @Volatile private var frameCounter = 0
    @Volatile private var version = 0


    /** 采集间隔：低功耗更慢，清晰模式更快。 */
    private fun intervalMs(): Long =
        when (quality.value) {
            Quality.LOW_POWER -> 2200L
            Quality.SHARP -> 650L
            Quality.AUTO -> 1200L
        }

    private fun maxLongSide(): Int =
        when (quality.value) {
            Quality.LOW_POWER -> 720
            Quality.SHARP -> 1080
            Quality.AUTO -> 900
        }

    /**
     * 用户点了「共享屏幕」：先走系统授权，拿到 token 后再开始连续采集。
     * 只有这条路径会开启共享，普通截图不会顺手开始录屏。
     */
    fun requestStart(context: Context) {
        if (isSharing.value) return
        val ctx = context.applicationContext
        ScreenCaptureActivity.cleanStart(ctx)
        Thread {
                var waited = 0L
                while (waited < 20_000L && MediaProjectionHolder.mediaProjection == null) {
                    Thread.sleep(300L)
                    waited += 300L
                }
                if (MediaProjectionHolder.mediaProjection == null) return@Thread
                begin(ctx)
            }
            .start()
    }

    /** 开始连续采集；调用前必须已经拿到系统授权的 MediaProjection。 */
    fun begin(context: Context): Boolean {
        if (isSharing.value && !isPaused.value) return true
        val token = MediaProjectionHolder.mediaProjection
        if (token == null) {
            AppLogger.w(TAG, "begin: no media projection token")
            return false
        }
        appContext = context.applicationContext
        projection = token
        ensureThread()
        isPaused.value = false
        return try {
            startCapture()
            isSharing.value = true
            AppLogger.d(TAG, "screen share started")
            true
        } catch (e: Exception) {
            AppLogger.e(TAG, "begin failed", e)
            releaseCapture()
            false
        }
    }

    fun pause() {
        if (!isSharing.value) return
        isPaused.value = true
        releaseCapture(keepProjection = true)
        AppLogger.d(TAG, "screen share paused")
    }

    fun resume(context: Context) {
        if (!isSharing.value) return
        val token = MediaProjectionHolder.mediaProjection
        if (token == null) {
            stop(context)
            return
        }
        appContext = context.applicationContext
        projection = token
        ensureThread()
        isPaused.value = false
        startCapture()
        AppLogger.d(TAG, "screen share resumed")
    }

    fun stop(context: Context) {
        isSharing.value = false
        isPaused.value = false
        releaseCapture()
        frameInfo.value = FrameInfo()
        MediaProjectionHolder.clear(context.applicationContext)
        AppLogger.d(TAG, "screen share stopped")
    }

    fun setMode(value: Mode) {
        mode.value = value
    }

    fun setQuality(context: Context, value: Quality) {
        quality.value = value
        if (isSharing.value && !isPaused.value) {
            releaseCapture()
            startCapture()
        }
    }

    /** 最近一帧的 JPEG；没有就返回 null，调用方不要编造内容。 */
    fun latestJpeg(): ByteArray? {
        val file = frameInfo.value.path.takeIf { it.isNotBlank() }?.let { File(it) } ?: return null
        if (!file.exists() || file.length() == 0L) return null
        return runCatching { file.readBytes() }.getOrNull()
    }

    fun latestPath(): String? = frameInfo.value.path.takeIf { it.isNotBlank() }

    // ---- 内部实现 ----

    private fun ensureThread() {
        if (thread == null) {
            val t = HandlerThread("ScreenShareCapture").apply { start() }
            thread = t
            handler = Handler(t.looper)
        }
    }

    private fun startCapture() {
        val context = appContext ?: return
        val token = projection ?: return
        val metrics = realMetrics(context)
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        displaySize = width to height

        val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        imageReader = reader

        reader.setOnImageAvailableListener({ r ->
            val image = try {
                r.acquireLatestImage()
            } catch (_: Exception) {
                null
            } ?: return@setOnImageAvailableListener
            try {
                val now = System.currentTimeMillis()
                if (now - lastCaptureAt < intervalMs()) return@setOnImageAvailableListener
                lastCaptureAt = now
                handleFrame(context, image)
            } finally {
                try {
                    image.close()
                } catch (_: Exception) {
                }
            }
        }, handler)

        virtualDisplay = token.createVirtualDisplay(
            "EchoScreenShare",
            width,
            height,
            metrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            handler,
        )

        registerRotationWatcher(context)
    }

    private fun handleFrame(context: Context, image: Image) {
        val width = image.width
        val height = image.height
        if (width <= 0 || height <= 0) return
        val plane = image.planes[0]
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * width
        val raw = Bitmap.createBitmap(width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888)
        raw.copyPixelsFromBuffer(buffer)
        val cropped = if (raw.width == width) raw else Bitmap.createBitmap(raw, 0, 0, width, height)
        if (cropped !== raw) raw.recycle()

        val maxSide = maxLongSide()
        val scale = minOf(1f, maxSide.toFloat() / maxOf(cropped.width, cropped.height))
        val scaled =
            if (scale < 0.99f) {
                Bitmap.createScaledBitmap(
                    cropped,
                    (cropped.width * scale).toInt().coerceAtLeast(1),
                    (cropped.height * scale).toInt().coerceAtLeast(1),
                    true,
                )
            } else cropped
        if (scaled !== cropped) cropped.recycle()

        version++
        frameCounter++
        val interval = (System.currentTimeMillis() - lastCaptureAt).coerceAtLeast(1L)

        val dir = File(context.cacheDir, "screen_share").apply { mkdirs() }
        val target = File(dir, "latest.jpg")
        val tmp = File(dir, "latest.tmp")
        try {
            FileOutputStream(tmp).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 62, out)
            }
            if (target.exists()) target.delete()
            tmp.renameTo(target)
            frameInfo.value =
                FrameInfo(
                    path = target.absolutePath,
                    width = scaled.width,
                    height = scaled.height,
                    at = System.currentTimeMillis(),
                    fps = (1000f / interval).coerceAtMost(30f),
                    version = version,
                )
        } catch (e: Exception) {
            AppLogger.e(TAG, "write frame failed", e)
        } finally {
            scaled.recycle()
        }
    }

    private fun registerRotationWatcher(context: Context) {
        if (displayListener != null) return
        val manager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                if (displayId != android.view.Display.DEFAULT_DISPLAY) return
                val metrics = realMetrics(context)
                val now = metrics.widthPixels to metrics.heightPixels
                if (now == displaySize) return
                AppLogger.d(TAG, "display size changed -> ${now.first}x${now.second}, rebuild capture")
                handler?.post {
                    if (!isSharing.value || isPaused.value) return@post
                    releaseCapture(keepProjection = true)
                    startCapture()
                }
            }
        }
        displayListener = listener
        manager.registerDisplayListener(listener, handler)
    }

    private fun realMetrics(context: Context): DisplayMetrics {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)
        return metrics
    }

    private fun releaseCapture(keepProjection: Boolean = false) {
        try {
            virtualDisplay?.release()
        } catch (_: Exception) {
        }
        try {
            imageReader?.close()
        } catch (_: Exception) {
        }
        virtualDisplay = null
        imageReader = null
        displayListener?.let {
            runCatching {
                (appContext?.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager)
                    ?.unregisterDisplayListener(it)
            }
        }
        displayListener = null
        if (!keepProjection) {
            thread?.quitSafely()
            thread = null
            handler = null
        }
    }
}
