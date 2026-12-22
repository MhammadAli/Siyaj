package com.nightguard.detox.guard

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import java.nio.ByteBuffer

/**
 * Hardware-downscaled MediaProjection + VirtualDisplay + ImageReader capturer.
 * Guarantees Image.close() inside finally, handles rowStride padding safely,
 * and caches the latest static frame for Android 9-10 burst confirmation.
 */
class ProjectionCapturer(
    private val context: Context,
    private val onProjectionStopped: () -> Unit
) : ScreenFrameCapturer {

    companion object {
        private const val TAG = "ProjectionCapturer"
        private const val CAPTURE_WIDTH = 360
        private const val MAX_IMAGES = 2
    }

    override val captureModeName: String = "MediaProjection"

    private val projectionManager =
        context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    private val callbackHandler = Handler(Looper.getMainLooper())
    private val captureLock = Any()

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    private var currentWidth = 0
    private var currentHeight = 0
    private var currentDensityDpi = 0

    private var cachedRgbaBuffer: ByteBuffer = ByteBuffer.allocateDirect(0)
    private var cachedWidth = 0
    private var cachedHeight = 0

    @Volatile
    private var hasCachedFrame = false

    @Volatile
    private var isPaused = false

    @Volatile
    private var isStarted = false

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            Log.i(TAG, "MediaProjection stopped by system/user")
            onProjectionStopped()
        }
    }

    fun start(resultCode: Int, resultData: Intent) {
        synchronized(captureLock) {
            releaseLocked()
            val (width, height, densityDpi) = resolveScaledDisplayMetrics()

            val projection = projectionManager.getMediaProjection(resultCode, resultData)
                ?: throw IllegalStateException("MediaProjection returned null")
            mediaProjection = projection

            // Android 14+ requires registering the callback BEFORE creating VirtualDisplay.
            projection.registerCallback(projectionCallback, callbackHandler)

            val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, MAX_IMAGES)
            imageReader = reader

            virtualDisplay = projection.createVirtualDisplay(
                "SiyajScreenCapture",
                width,
                height,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                callbackHandler
            )
            currentWidth = width
            currentHeight = height
            currentDensityDpi = densityDpi
            isPaused = false
            isStarted = true
            Log.d(TAG, "Started VirtualDisplay ${width}x${height} @ ${densityDpi}dpi")
        }
    }

    override fun invalidateCache() {
        synchronized(captureLock) {
            hasCachedFrame = false
        }
    }

    override fun pause() {
        synchronized(captureLock) {
            if (!isStarted || isPaused) return
            isPaused = true
            hasCachedFrame = false
            drainLatestImageLocked()
            Log.d(TAG, "Capture paused (polling stopped, surface kept attached)")
        }
    }

    override fun resume() {
        synchronized(captureLock) {
            if (!isStarted || !isPaused) return
            isPaused = false
            hasCachedFrame = false
            drainLatestImageLocked()
            Log.d(TAG, "Capture resumed")
        }
    }

    override suspend fun <T> captureFrame(
        allowCachedStatic: Boolean,
        consumer: (FrameData) -> T
    ): T? {
        synchronized(captureLock) {
            if (!isStarted || isPaused) return null
            if (reconfigureDisplayIfNeededLocked()) {
                return null
            }
            val reader = imageReader ?: return null
            val image: Image? = try {
                reader.acquireLatestImage()
            } catch (e: Exception) {
                Log.w(TAG, "acquireLatestImage failed: ${e.message}")
                null
            }

            if (image != null) {
                return try {
                    val plane = image.planes.firstOrNull() ?: return null
                    val w = image.width.coerceAtLeast(1)
                    val h = image.height.coerceAtLeast(1)
                    copyToCache(plane.buffer, w, h, plane.rowStride, plane.pixelStride)
                    val view = cachedRgbaBuffer.duplicate().apply {
                        position(0)
                        limit(w * h * 4)
                    }
                    consumer(FrameData(view, w, h, w * 4, 4))
                } finally {
                    image.close()
                }
            }

            if (allowCachedStatic && hasCachedFrame && cachedWidth > 0 && cachedHeight > 0) {
                val view = cachedRgbaBuffer.duplicate().apply {
                    position(0)
                    limit(cachedWidth * cachedHeight * 4)
                }
                return consumer(FrameData(view, cachedWidth, cachedHeight, cachedWidth * 4, 4))
            }
            return null
        }
    }

    override fun release() {
        synchronized(captureLock) {
            releaseLocked()
        }
    }

    private fun releaseLocked() {
        isStarted = false
        isPaused = false
        hasCachedFrame = false
        currentWidth = 0
        currentHeight = 0
        currentDensityDpi = 0
        runCatching { virtualDisplay?.surface = null }
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null

        runCatching { imageReader?.close() }
        imageReader = null

        mediaProjection?.let { projection ->
            runCatching { projection.unregisterCallback(projectionCallback) }
            runCatching { projection.stop() }
        }
        mediaProjection = null
    }

    private fun reconfigureDisplayIfNeededLocked(): Boolean {
        val display = virtualDisplay ?: return false
        val (width, height, densityDpi) = resolveScaledDisplayMetrics()
        if (width == currentWidth && height == currentHeight) {
            return false
        }

        val oldReader = imageReader
        val newReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, MAX_IMAGES)
        return try {
            display.resize(width, height, densityDpi)
            display.surface = newReader.surface
            imageReader = newReader
            currentWidth = width
            currentHeight = height
            currentDensityDpi = densityDpi
            hasCachedFrame = false
            runCatching { oldReader?.close() }
            Log.d(TAG, "Resized VirtualDisplay to ${width}x${height} @ ${densityDpi}dpi")
            true
        } catch (e: Exception) {
            Log.w(TAG, "Failed to resize VirtualDisplay: ${e.message}")
            runCatching { newReader.close() }
            false
        }
    }

    private fun copyToCache(
        srcBuf: ByteBuffer,
        width: Int,
        height: Int,
        rowStride: Int,
        pixelStride: Int
    ) {
        val neededBytes = width * height * 4
        if (cachedRgbaBuffer.capacity() < neededBytes) {
            cachedRgbaBuffer = ByteBuffer.allocateDirect(neededBytes)
        }
        cachedRgbaBuffer.clear()
        val dup = srcBuf.duplicate()
        val limit = dup.limit()

        if (pixelStride == 4 && rowStride == width * 4 && limit >= neededBytes) {
            dup.position(0)
            dup.limit(neededBytes)
            cachedRgbaBuffer.put(dup)
        } else {
            for (y in 0 until height) {
                val rowBase = y * rowStride
                for (x in 0 until width) {
                    val off = rowBase + x * pixelStride
                    if (off + 3 < limit) {
                        cachedRgbaBuffer.put(dup.get(off))
                        cachedRgbaBuffer.put(dup.get(off + 1))
                        cachedRgbaBuffer.put(dup.get(off + 2))
                        cachedRgbaBuffer.put(dup.get(off + 3))
                    } else {
                        cachedRgbaBuffer.put(0)
                        cachedRgbaBuffer.put(0)
                        cachedRgbaBuffer.put(0)
                        cachedRgbaBuffer.put(0xFF.toByte())
                    }
                }
            }
        }
        cachedRgbaBuffer.flip()
        cachedWidth = width
        cachedHeight = height
        hasCachedFrame = true
    }

    private fun drainLatestImageLocked() {
        val reader = imageReader ?: return
        val image = runCatching { reader.acquireLatestImage() }.getOrNull() ?: return
        try {
            // Drained only to release SurfaceFlinger buffer back to pool.
        } finally {
            image.close()
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveScaledDisplayMetrics(): Triple<Int, Int, Int> {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val densityDpi = context.resources.displayMetrics.densityDpi.coerceAtLeast(160)

        val (rawWidth, rawHeight) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            Pair(bounds.width(), bounds.height())
        } else {
            val metrics = DisplayMetrics()
            wm.defaultDisplay.getRealMetrics(metrics)
            Pair(metrics.widthPixels, metrics.heightPixels)
        }

        val safeW = rawWidth.coerceAtLeast(1)
        val safeH = rawHeight.coerceAtLeast(1)
        val proportionalHeight = ((CAPTURE_WIDTH.toFloat() * safeH) / safeW)
            .toInt()
            .coerceAtLeast(120)
        val evenHeight = if (proportionalHeight % 2 == 0) proportionalHeight else proportionalHeight + 1
        return Triple(CAPTURE_WIDTH, evenHeight, densityDpi)
    }
}
