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
 * 走用户授权的 MediaProjection + VirtualDisplay(AUTO_MIRROR)，镜像整块真实屏幕，
 * 不是 Shower 那种虚拟显示，也不是悬浮窗截图。
 *
 * 画面在内存里降采样 + JPEG 压缩后落到 cacheDir，默认 1.2 秒一帧；
 * 画面没变化就不落盘，避免无意义的模型调用。全程不做录像。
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

    /** 一帧的元信息。sequence 递增用于 UI 去重，lastChangeAt 用于判断画面是否静止。 */
    data class FrameInfo(
        val path: String = "",
        val width: Int = 0,
        val height: Int = 0,
        val at: Long = 0L,
        val lastChangeAt: Long = 0L,
        val sequence: Int = 0,
        val intervalMs: Long = 1200L,
    ) {
        val hasFrame: Boolean get() = path.isNotBlank() && width > 0

        /** 帧龄：用于告诉 Agent「这是刚截的」还是「三秒前的」。 */
        fun ageMs(now: Long = System.currentTimeMillis()): Long =
            if (at <= 0L) Long.MAX_VALUE else now - at

        /** 超过 3 个采集周期没拿到新帧，就算静止/过期画面。 */
        fun isStale(now: Long = System.currentTimeMillis()): Boolean =
            at <= 0L || ageMs(now) > intervalMs * 3
    }

    val isSharing = MutableStateFlow(false)
    val isPaused = MutableStateFlow(false)
    val mode = MutableStateFlow(Mode.OBSERVE)
    val quality = MutableStateFlow(Quality.AUTO)
    val frameInfo = MutableStateFlow(FrameInfo())

    /** 采集参数；默认跟随 quality，面板里可以单独覆盖。 */
    val targetLongSide = MutableStateFlow(900)
    val targetIntervalMs = MutableStateFlow(1200L)
    val jpegQuality = MutableStateFlow(62)

    /** 画面是否长期不变（桌面静止、视频暂停时省调用）。 */
    val frameStatic = MutableStateFlow(true)

    @Volatile private var projection: MediaProjection? = null
    @Volatile private var virtualDisplay: VirtualDisplay? = null
    @Volatile private var imageReader: ImageReader? = null
    @Volatile private var appContext: Context? = null
    @Volatile private var projectionCallback: MediaProjection.Callback? = null

    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var displayListener: DisplayManager.DisplayListener? = null
    private var displaySize: Pair<Int, Int> = 0 to 0

    @Volatile private var lastCaptureAt = 0L
    @Volatile private var sequence = 0
    @Volatile private var lastSignature = 0L
    @Volatile private var lastChangeAt = 0L

    /** 面板上的分辨率/帧率覆盖值；null 表示跟随预设。 */
    private var customLongSide: Int? = null
    private var customIntervalMs: Long? = null
    private var customJpegQuality: Int? = null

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
                val token = MediaProjectionHolder.mediaProjection ?: return@Thread
                begin(ctx, token)
            }
            .start()
    }

    /** 开始连续采集；调用前必须已经拿到系统授权的 MediaProjection。 */
    fun begin(context: Context): Boolean {
        val token = MediaProjectionHolder.mediaProjection ?: return false
        return begin(context, token)
    }

    private fun begin(context: Context, token: MediaProjection): Boolean {
        if (isSharing.value && !isPaused.value) return true
        val ctx = context.applicationContext
        appContext = ctx
        projection = token
        ensureThread()
        isPaused.value = false
        return try {
            registerProjectionCallback(token)
            applyQualityDefaults(quality.value)
            startCapture()
            isSharing.value = true
            frameStatic.value = true
            AppLogger.d(TAG, "screen share started")
            true
        } catch (e: Exception) {
            AppLogger.e(TAG, "begin failed", e)
            releaseCapture()
            isSharing.value = false
            false
        }
    }

    fun pause() {
        if (!isSharing.value) return
        isPaused.value = true
        // 暂停即停采集，也不再产生新文件
        releaseCapture(keepProjection = true)
        AppLogger.d(TAG, "screen share paused")
    }

    fun resume(context: Context) {
        if (!isSharing.value) return
        val token = MediaProjectionHolder.mediaProjection
        if (token == null) {
            // 授权已被系统收回，状态必须回正，不能假装还在共享
            stop(context)
            return
        }
        appContext = context.applicationContext
        projection = token
        ensureThread()
        isPaused.value = false
        runCatching { startCapture() }
            .onFailure {
                AppLogger.e(TAG, "resume failed", it)
                stop(context)
            }
        AppLogger.d(TAG, "screen share resumed")
    }

    fun stop(context: Context) {
        isSharing.value = false
        isPaused.value = false
        releaseCapture()
        frameInfo.value = FrameInfo()
        frameStatic.value = true
        MediaProjectionHolder.clear(context.applicationContext)
        AppLogger.d(TAG, "screen share stopped")
    }

    /** 承载共享的前台服务被销毁：只释放资源，不再回头清 token（会递归停服务）。 */
    fun onHostDestroyed() {
        isSharing.value = false
        isPaused.value = false
        releaseCapture()
        frameInfo.value = FrameInfo()
        frameStatic.value = true
        AppLogger.w(TAG, "host service destroyed, capture released")
    }

    fun setMode(value: Mode) {
        mode.value = value
    }

    fun setQuality(context: Context, value: Quality) {
        quality.value = value
        customLongSide = null
        customIntervalMs = null
        customJpegQuality = null
        applyQualityDefaults(value)
        if (isSharing.value && !isPaused.value) {
            releaseCapture(keepProjection = true)
            runCatching { startCapture() }
        }
    }

    /** 面板单独调分辨率，0 表示回到预设。 */
    fun setLongSide(context: Context, value: Int) {
        customLongSide = value.takeIf { it > 0 }
        applyQualityDefaults(quality.value)
        if (isSharing.value && !isPaused.value) {
            releaseCapture(keepProjection = true)
            runCatching { startCapture() }
        }
    }

    fun setIntervalMs(context: Context, value: Long) {
        customIntervalMs = value.takeIf { it > 0 }
        applyQualityDefaults(quality.value)
    }

    fun setJpegQuality(context: Context, value: Int) {
        customJpegQuality = value.takeIf { it in 30..95 }
        applyQualityDefaults(quality.value)
    }

    private fun applyQualityDefaults(value: Quality) {
        val longSide =
            customLongSide
                ?: when (value) {
                    Quality.LOW_POWER -> 720
                    Quality.SHARP -> 1080
                    Quality.AUTO -> 900
                }
        val interval =
            customIntervalMs
                ?: when (value) {
                    Quality.LOW_POWER -> 2200L
                    Quality.SHARP -> 650L
                    Quality.AUTO -> 1200L
                }
        val jpeg =
            customJpegQuality
                ?: when (value) {
                    Quality.LOW_POWER -> 50
                    Quality.SHARP -> 78
                    Quality.AUTO -> 62
                }
        targetLongSide.value = longSide
        targetIntervalMs.value = interval
        jpegQuality.value = jpeg
    }

    /** 最近一帧的 JPEG；没有就返回 null，调用方不要编造内容。 */
    fun latestJpeg(): ByteArray? {
        val file = frameInfo.value.path.takeIf { it.isNotBlank() }?.let { File(it) } ?: return null
        if (!file.exists() || file.length() == 0L) return null
        return runCatching { file.readBytes() }.getOrNull()
    }

    fun latestPath(): String? = frameInfo.value.path.takeIf { it.isNotBlank() }

    /** 给 Agent 用的一句话描述，包含帧龄，防止把旧帧当实时画面。 */
    fun describeLatest(): String {
        val info = frameInfo.value
        if (!isSharing.value) return "用户没有开启屏幕共享，看不到屏幕。"
        if (isPaused.value) return "屏幕共享被用户暂停了，暂停期间拿不到新画面。"
        if (!info.hasFrame) return "共享已开启，但还没拿到第一帧。"
        val age = info.ageMs()
        val ageText =
            when {
                age < 1000L -> "刚刚"
                age < 4000L -> "${age / 1000} 秒前"
                else -> "已经 ${age / 1000} 秒没更新"
            }
        val motion = if (frameStatic.value) "画面静止" else "画面在变"
        return "当前屏幕 ${info.width}×${info.height}，$ageText，$motion，第 ${info.sequence} 帧。"
    }

    /** 仅观察模式下，任何自动化动作都要经过这里。 */
    fun canOperate(): Boolean = isSharing.value && mode.value == Mode.ASSIST && !isPaused.value

    // ---- 内部实现 ----

    private fun ensureThread() {
        if (thread == null) {
            val t = HandlerThread("ScreenShareCapture").apply { start() }
            thread = t
            handler = Handler(t.looper)
        }
    }

    private fun registerProjectionCallback(token: MediaProjection) {
        if (projectionCallback != null) return
        val callback =
            object : MediaProjection.Callback() {
                override fun onStop() {
                    // 用户在系统里停了投屏 / 系统回收：立刻把状态回正并释放
                    AppLogger.w(TAG, "media projection stopped by system")
                    isSharing.value = false
                    isPaused.value = false
                    releaseCapture()
                    frameInfo.value = FrameInfo()
                    appContext?.let { MediaProjectionHolder.clear(it) }
                }
            }
        projectionCallback = callback
        runCatching { token.registerCallback(callback, handler) }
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
            val image =
                try {
                    r.acquireLatestImage()
                } catch (_: Exception) {
                    null
                }
                    ?: return@setOnImageAvailableListener
            try {
                val now = System.currentTimeMillis()
                if (now - lastCaptureAt < targetIntervalMs.value) return@setOnImageAvailableListener
                lastCaptureAt = now
                handleFrame(context, image)
            } finally {
                runCatching { image.close() }
            }
        }, handler)

        virtualDisplay =
            token.createVirtualDisplay(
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

        var raw: Bitmap? = null
        var cropped: Bitmap? = null
        var scaled: Bitmap? = null
        try {
            raw = Bitmap.createBitmap(width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888)
            raw.copyPixelsFromBuffer(buffer)
            cropped = if (raw.width == width) raw else Bitmap.createBitmap(raw, 0, 0, width, height)

            val maxSide = targetLongSide.value
            val scale = minOf(1f, maxSide.toFloat() / maxOf(cropped.width, cropped.height))
            scaled =
                if (scale < 0.99f) {
                    Bitmap.createScaledBitmap(
                        cropped,
                        (cropped.width * scale).toInt().coerceAtLeast(1),
                        (cropped.height * scale).toInt().coerceAtLeast(1),
                        true,
                    )
                } else cropped

            // 画面指纹：8x8 灰度均值哈希，几乎不变的帧直接跳过，省电也省模型调用
            val signature = signatureOf(scaled)
            val now = System.currentTimeMillis()
            val changed = signature != lastSignature
            sequence++
            if (!changed) {
                frameStatic.value = true
                val info = frameInfo.value
                if (info.hasFrame) {
                    frameInfo.value = info.copy(at = now, sequence = sequence)
                }
                return
            }
            lastSignature = signature
            lastChangeAt = now
            frameStatic.value = false

            val dir = File(context.cacheDir, "screen_share").apply { mkdirs() }
            val target = File(dir, "latest.jpg")
            val tmp = File(dir, "latest.tmp")
            FileOutputStream(tmp).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, jpegQuality.value, out)
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            frameInfo.value =
                FrameInfo(
                    path = target.absolutePath,
                    width = scaled.width,
                    height = scaled.height,
                    at = now,
                    lastChangeAt = lastChangeAt,
                    sequence = sequence,
                    intervalMs = targetIntervalMs.value,
                )
        } catch (e: Exception) {
            AppLogger.e(TAG, "handle frame failed", e)
        } finally {
            if (raw != null && raw !== cropped) runCatching { raw.recycle() }
            if (cropped != null && cropped !== scaled) runCatching { cropped.recycle() }
            if (scaled != null && scaled !== cropped) runCatching { scaled.recycle() }
        }
    }

    /** 8x8 灰度 + 均值二值化，得到 64bit 指纹。 */
    private fun signatureOf(bitmap: Bitmap): Long {
        val small = Bitmap.createScaledBitmap(bitmap, 8, 8, true)
        var sum = 0L
        val gray = IntArray(64)
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val c = small.getPixel(x, y)
                val g =
                    (((c shr 16) and 0xFF) * 299 + ((c shr 8) and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
                gray[y * 8 + x] = g
                sum += g
            }
        }
        if (small !== bitmap) small.recycle()
        val avg = sum / 64
        var bits = 0L
        for (i in 0 until 64) {
            if (gray[i] >= avg) bits = bits or (1L shl i)
        }
        return bits
    }

    private fun registerRotationWatcher(context: Context) {
        if (displayListener != null) return
        val manager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val listener =
            object : DisplayManager.DisplayListener {
                override fun onDisplayAdded(displayId: Int) = Unit

                override fun onDisplayRemoved(displayId: Int) = Unit

                override fun onDisplayChanged(displayId: Int) {
                    if (displayId != android.view.Display.DEFAULT_DISPLAY) return
                    val metrics = realMetrics(context)
                    val now = metrics.widthPixels to metrics.heightPixels
                    if (now == displaySize) return
                    AppLogger.d(TAG, "display changed -> ${now.first}x${now.second}, rebuild")
                    handler?.post {
                        if (!isSharing.value || isPaused.value) return@post
                        releaseCapture(keepProjection = true)
                        runCatching { startCapture() }
                            .onFailure {
                                AppLogger.e(TAG, "rebuild after rotation failed", it)
                                isSharing.value = false
                            }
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
        runCatching { virtualDisplay?.release() }
        runCatching { imageReader?.close() }
        virtualDisplay = null
        imageReader = null
        val ctx = appContext
        displayListener?.let {
            runCatching {
                (ctx?.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager)
                    ?.unregisterDisplayListener(it)
            }
        }
        displayListener = null
        if (!keepProjection) {
            runCatching { projectionCallback?.let { cb -> projection?.unregisterCallback(cb) } }
            projectionCallback = null
            thread?.quitSafely()
            thread = null
            handler = null
        }
    }
}
