package com.example.model

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.roundToInt

enum class AppTab(val label: String) {
    STUDIO("Studio"),
    LIBRARY("Exports"),
    ENGINE("Engine")
}

enum class InterpolationEngine(
    val title: String,
    val shortLabel: String,
    val subtitle: String,
    val badge: String
) {
    OPTICAL_FLOW(
        title = "Optical Flow",
        shortLabel = "Flow",
        subtitle = "Bidirectional motion-compensated warping with scene-cut lock",
        badge = "BUILT-IN"
    ),
    LINEAR_BLEND(
        title = "Linear Blend",
        shortLabel = "Blend",
        subtitle = "Weighted temporal dissolve between adjacent frames for fast renders",
        badge = "FAST"
    ),
    FRAME_DUP(
        title = "Frame Repeat",
        shortLabel = "CFR",
        subtitle = "Nearest-frame constant-FPS container conversion with zero ghosting",
        badge = "LOSSLESS"
    )
}

enum class TargetFps(val fps: Int, val label: String) {
    FPS_30(30, "30"),
    FPS_60(60, "60"),
    FPS_90(90, "90"),
    FPS_120(120, "120")
}

enum class SpeedPreset(val factor: Double, val label: String, val detail: String) {
    REAL_TIME(1.0, "1.0×", "Real-time"),
    SLOW_2X(0.5, "0.5×", "2× Slow-mo"),
    SLOW_4X(0.25, "0.25×", "4× Ultra slow")
}

enum class OutputResolution(val maxLongEdge: Int, val label: String) {
    ORIGINAL(0, "Original"),
    P1080(1920, "1080p"),
    P720(1280, "720p")
}

enum class VideoCodecOption(val mimeType: String, val label: String, val shortLabel: String) {
    H264_AVC("video/avc", "H.264 / AVC", "H.264"),
    H265_HEVC("video/hevc", "H.265 / HEVC", "H.265")
}

enum class MotionPrecision(
    val blockSize: Int,
    val searchRadius: Int,
    val maxGridLongEdge: Int,
    val label: String,
    val detail: String
) {
    FAST(16, 4, 240, "Fast", "16px blocks · low CPU"),
    BALANCED(12, 6, 320, "Balanced", "12px blocks · recommended"),
    FINE(8, 8, 400, "Fine", "8px blocks · sharpest motion")
}

enum class BitratePreset(val bitsPerPixelPerSec: Double, val label: String, val multiplierLabel: String) {
    STANDARD(0.10, "Standard", "Balanced"),
    HIGH(0.16, "High", "Crisp"),
    STUDIO(0.26, "Studio", "High-motion")
}

enum class PreviewMode(val label: String) {
    SPLIT("Split"),
    INTERPOLATED("Interpolated"),
    ORIGINAL("Original")
}

data class ClipMetadata(
    val uriString: String,
    val displayName: String,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int,
    val durationMs: Long,
    val sourceFps: Double,
    val frameCount: Int,
    val sizeBytes: Long,
    val hasAudio: Boolean,
    val bitrateBps: Long,
    val codecMime: String,
    val isTestPattern: Boolean = false
) {
    val aspectRatio: Float
        get() = if (width > 0 && height > 0) width.toFloat() / height.toFloat() else 16f / 9f
}

data class RenderSettings(
    val targetFps: TargetFps = TargetFps.FPS_60,
    val speedPreset: SpeedPreset = SpeedPreset.REAL_TIME,
    val engine: InterpolationEngine = InterpolationEngine.OPTICAL_FLOW,
    val resolution: OutputResolution = OutputResolution.P720,
    val codec: VideoCodecOption = VideoCodecOption.H264_AVC,
    val motionPrecision: MotionPrecision = MotionPrecision.BALANCED,
    val bitratePreset: BitratePreset = BitratePreset.HIGH,
    val sceneCutDetection: Boolean = true,
    val sceneCutThreshold: Float = 0.28f,
    val keepAudio: Boolean = true,
    val autoSaveToGallery: Boolean = false
) {
    fun computeOutputDimensions(srcWidth: Int, srcHeight: Int): Pair<Int, Int> {
        val safeW = max(16, srcWidth)
        val safeH = max(16, srcHeight)
        val maxEdge = resolution.maxLongEdge
        val longEdge = max(safeW, safeH)
        val scale = if (maxEdge in 1 until longEdge) maxEdge.toDouble() / longEdge.toDouble() else 1.0
        // MediaCodec YUV420 encoders require even dimensions, ideally multiples of 2/4/8; align to 16 for wide compat
        val outW = max(16, ((safeW * scale) / 2.0).roundToInt() * 2)
        val outH = max(16, ((safeH * scale) / 2.0).roundToInt() * 2)
        return outW to outH
    }

    fun computeTargetBitrate(outWidth: Int, outHeight: Int): Int {
        // Scale bitrate gracefully with sqrt(fps/30) so 120fps retains crispness without exploding file sizes
        val fpsScale = kotlin.math.sqrt(targetFps.fps / 30.0)
        val raw = (outWidth.toDouble() * outHeight.toDouble() * 30.0 * fpsScale * bitratePreset.bitsPerPixelPerSec)
        val codecFactor = if (codec == VideoCodecOption.H265_HEVC) 0.72 else 1.0
        return (raw * codecFactor).roundToInt().coerceIn(2_000_000, 48_000_000)
    }

    fun estimateOutputFrames(clip: ClipMetadata): Int {
        val outDurationSec = (clip.durationMs.coerceAtLeast(100L) / 1000.0) / speedPreset.factor
        return max(2, (outDurationSec * targetFps.fps).roundToInt())
    }

    fun estimateOutputDurationMs(clip: ClipMetadata): Long {
        return (clip.durationMs.coerceAtLeast(100L) / speedPreset.factor).toLong()
    }

    fun estimateOutputBytes(clip: ClipMetadata): Long {
        val (w, h) = computeOutputDimensions(clip.width, clip.height)
        val videoBps = computeTargetBitrate(w, h).toDouble()
        val audioBps = if (keepAudio && clip.hasAudio && speedPreset == SpeedPreset.REAL_TIME) 160_000.0 else 0.0
        val outSec = estimateOutputDurationMs(clip) / 1000.0
        return ((videoBps + audioBps) / 8.0 * outSec).toLong().coerceAtLeast(1024L)
    }

    fun fpsMultiplierLabel(sourceFps: Double): String {
        val safeSrc = if (sourceFps > 1.0) sourceFps else 30.0
        val ratio = (targetFps.fps / safeSrc) / speedPreset.factor
        return if (ratio >= 1.95 || ratio % 1.0 < 0.05) {
            "${ratio.roundToInt()}×"
        } else {
            String.format("%.1f×", ratio)
        }
    }
}

data class MotionVector(
    val normX: Float,
    val normY: Float,
    val dx: Float,
    val dy: Float,
    val confidence: Float
)

data class PreviewFrameBundle(
    val frameA: Bitmap,
    val frameB: Bitmap,
    val interpolated: Bitmap,
    val motionVectors: List<MotionVector>,
    val isSceneCut: Boolean,
    val meanMotionPx: Float,
    val lumaDiff: Float,
    val frameATimestampMs: Long,
    val frameBTimestampMs: Long
)

data class RenderProgress(
    val stage: String = "Preparing decoder…",
    val currentFrame: Int = 0,
    val totalFrames: Int = 0,
    val renderSpeedFps: Float = 0f,
    val elapsedMs: Long = 0L,
    val etaMs: Long = 0L,
    val sceneCutsDetected: Int = 0,
    val lastMotionScore: Float = 0f,
    val outputWidth: Int = 0,
    val outputHeight: Int = 0
) {
    val fraction: Float
        get() = if (totalFrames > 0) (currentFrame.toFloat() / totalFrames.toFloat()).coerceIn(0f, 1f) else 0f
}

data class EncoderCapabilityInfo(
    val codecName: String,
    val mimeType: String,
    val isHardware: Boolean,
    val maxWidth: Int,
    val maxHeight: Int,
    val maxFpsAt1080p: Int?,
    val maxFpsAt720p: Int?
)

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val tenths = (ms % 1000L) / 100L
    return if (minutes >= 60L) {
        val hours = minutes / 60L
        String.format("%d:%02d:%02d", hours, minutes % 60L, seconds)
    } else {
        String.format("%02d:%02d.%d", minutes, seconds, tenths)
    }
}

fun formatBytes(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format("%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
        else -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }
}

fun formatFps(fps: Double): String {
    val rounded = fps.roundToInt()
    return if (kotlin.math.abs(fps - rounded) < 0.08) "$rounded fps" else String.format("%.2f fps", fps)
}
