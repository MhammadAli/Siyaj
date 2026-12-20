package com.nightguard.detox.guard

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.FloatBuffer

data class FrameData(
    val buffer: ByteBuffer,
    val width: Int,
    val height: Int,
    val rowStride: Int,
    val pixelStride: Int
)

data class LetterboxTransform(
    val srcWidth: Int,
    val srcHeight: Int,
    val targetSize: Int = 320,
    val scale: Float,
    val padLeft: Int,
    val padTop: Int,
    val scaledWidth: Int,
    val scaledHeight: Int
) {
    val activeArea: Float get() = (scaledWidth * scaledHeight).toFloat().coerceAtLeast(1f)
}

data class DetectionBox(
    val classId: Int,
    val label: String,
    val score: Float,
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val areaRatio: Float
)

data class Tier2Result(
    val detections: List<DetectionBox>,
    val maxExplicitScore: Float,
    val topClassId: Int?,
    val topLabel: String?
)

enum class PollingMode { NORMAL, SLOW_CPU, POWER_SAVE, BURST }
enum class BlockAction { NONE, ENTER_BURST, BLOCK }
enum class FrameDiffDecision { PROCESS, SKIP_UNCHANGED, SKIP_SECURE_BLACK }

data class DecisionOutcome(
    val action: BlockAction,
    val pollingMode: PollingMode,
    val nextDelayMs: Long,
    val burstHits: Int,
    val burstFramesEvaluated: Int
)

data class GuardStats(
    val isRunning: Boolean = false,
    val isPausedScreenOff: Boolean = false,
    val isStrictMode: Boolean = false,
    val modelsReady: Boolean = false,
    val modelLoaded: Boolean = false,
    val captureMode: String = "",
    val pollingIntervalMs: Long = 5_000L,
    val framesCaptured: Long = 0L,
    val framesSkippedDiff: Long = 0L,
    val framesSkippedSecure: Long = 0L,
    val framesEvaluated: Long = 0L,
    val blocksTriggered: Long = 0L,
    val lastInferenceMs: Long = 0L,
    val lastMaxScore: Float = 0f,
    val lastTopLabel: String = "",
    val lastForegroundApp: String = "",
    val lastScreenSecure: Boolean = false,
    val lastStopReason: String = "",
    val wasInterrupted: Boolean = false,
    val disableUnlockAtMillis: Long = 0L,
    val oemManufacturer: String = ""
)

fun interface ForegroundAppDetector {
    fun currentForegroundPackage(): String?
}


interface ScreenFrameCapturer {
    val captureModeName: String
    suspend fun <T> captureFrame(
        allowCachedStatic: Boolean = false,
        consumer: (FrameData) -> T
    ): T?

    fun invalidateCache() {}
    fun pause()
    fun resume()
    fun release()
}

interface Tier2ObjectJudge : AutoCloseable {
    val isLoaded: Boolean
    val lastInferenceMs: Long
    fun judge(
        nchwBuffer: FloatBuffer,
        letterbox: LetterboxTransform,
        strictMode: Boolean,
        threads: Int,
        nowMs: Long = System.currentTimeMillis()
    ): Tier2Result

    fun onCleanScan(nowMs: Long = System.currentTimeMillis())
    fun releaseSession()
}

fun interface OverlayBlocker {
    fun triggerBlock(result: Tier2Result, foregroundPackage: String?)
}

object GuardConstants {
    const val NUDENET_MODEL_ASSET = "models/nudenet_320n.onnx"
    const val MODEL_INPUT_SIZE = 320

    val NUDENET_V3_LABELS: List<String> = listOf(
        "FEMALE_GENITALIA_COVERED",  // 0
        "FACE_FEMALE",               // 1
        "BUTTOCKS_EXPOSED",          // 2
        "FEMALE_BREAST_EXPOSED",     // 3
        "FEMALE_GENITALIA_EXPOSED",  // 4
        "MALE_BREAST_EXPOSED",       // 5
        "ANUS_EXPOSED",              // 6
        "FEET_EXPOSED",              // 7
        "BELLY_COVERED",             // 8
        "FEET_COVERED",              // 9
        "ARMPITS_COVERED",           // 10
        "ARMPITS_EXPOSED",           // 11
        "FACE_MALE",                 // 12
        "BELLY_EXPOSED",             // 13
        "MALE_GENITALIA_EXPOSED",    // 14
        "ANUS_COVERED",              // 15
        "FEMALE_BREAST_COVERED",     // 16
        "BUTTOCKS_COVERED"           // 17
    )

    val PRIMARY_EXPLICIT_CLASS_IDS: Set<Int> = setOf(3, 4, 6, 14)
    const val STRICT_MODE_EXTRA_CLASS_ID: Int = 2
}

/**
 * Stages bundled ONNX model assets once into noBackupFilesDir so ONNX Runtime can mmap/read
 * directly from disk without allocating intermediate JVM ByteArrays.
 */
object ModelAssetStager {

    private const val BUFFER_SIZE = 64 * 1024
    @Volatile
    private var cachedBundled: Boolean? = null

    fun areModelsBundled(context: Context): Boolean {
        if (cachedBundled == true) return true
        val assetPath = GuardConstants.NUDENET_MODEL_ASSET
        val dir = assetPath.substringBeforeLast('/', "")
        val name = assetPath.substringAfterLast('/')
        val present = runCatching {
            context.assets.list(dir)?.contains(name) == true
        }.getOrDefault(false)
        if (present) {
            cachedBundled = true
        }
        return present
    }

    fun stageModel(context: Context, assetPath: String): File {
        val outFile = File(context.noBackupFilesDir, assetPath)
        val expectedLength = runCatching {
            context.assets.openFd(assetPath).use { it.length }
        }.getOrNull()

        if (outFile.exists() && outFile.length() > 0L &&
            (expectedLength == null || outFile.length() == expectedLength)
        ) {
            return outFile
        }

        outFile.parentFile?.mkdirs()
        val tmpFile = File(outFile.parentFile, "${outFile.name}.tmp")
        context.assets.open(assetPath).use { input ->
            FileOutputStream(tmpFile).use { output ->
                val buf = ByteArray(BUFFER_SIZE)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    output.write(buf, 0, read)
                }
                output.flush()
                output.fd.sync()
            }
        }
        if (outFile.exists()) {
            outFile.delete()
        }
        if (!tmpFile.renameTo(outFile)) {
            tmpFile.delete()
            error("Failed to stage model asset $assetPath")
        }
        return outFile
    }
}
