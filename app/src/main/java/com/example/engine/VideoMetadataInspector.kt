package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.ClipMetadata
import com.example.model.EncoderCapabilityInfo
import com.example.model.InterpolationEngine
import com.example.model.MotionPrecision
import com.example.model.PreviewFrameBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

object VideoMetadataInspector {

    suspend fun inspect(
        context: Context,
        uri: Uri,
        isTestPattern: Boolean = false
    ): Result<ClipMetadata> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "clip.mp4"
            var sizeBytes = 0L

            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                        }
                    }
                }

            val retriever = MediaMetadataRetriever()
            val extractor = MediaExtractor()
            try {
                retriever.setDataSource(context, uri)
                val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                val bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
                val hasAudioMeta = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
                val frameCountMeta = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toIntOrNull() ?: 0

                extractor.setDataSource(context, uri, null)
                var videoTrack = -1
                var audioTrack = -1
                var codecMime = "video/avc"
                var formatFps = 0.0
                var fmtW = rawW
                var fmtH = rawH

                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                    if (mime.startsWith("video/") && videoTrack < 0) {
                        videoTrack = i
                        codecMime = mime
                        if (fmtW <= 0 && format.containsKey(MediaFormat.KEY_WIDTH)) {
                            fmtW = format.getInteger(MediaFormat.KEY_WIDTH)
                        }
                        if (fmtH <= 0 && format.containsKey(MediaFormat.KEY_HEIGHT)) {
                            fmtH = format.getInteger(MediaFormat.KEY_HEIGHT)
                        }
                        if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                            formatFps = runCatching { format.getInteger(MediaFormat.KEY_FRAME_RATE).toDouble() }
                                .recoverCatching { format.getFloat(MediaFormat.KEY_FRAME_RATE).toDouble() }
                                .getOrDefault(0.0)
                        }
                    } else if (mime.startsWith("audio/") && audioTrack < 0) {
                        audioTrack = i
                    }
                }

                // Measure true average FPS from sample timestamps (handles VFR clips cleanly)
                var sampledCount = 0
                var minTs = Long.MAX_VALUE
                var maxTs = Long.MIN_VALUE
                if (videoTrack >= 0) {
                    extractor.selectTrack(videoTrack)
                    val cap = 2400
                    while (sampledCount < cap) {
                        val ts = extractor.sampleTime
                        if (ts < 0L) break
                        if (ts < minTs) minTs = ts
                        if (ts > maxTs) maxTs = ts
                        sampledCount++
                        if (!extractor.advance()) break
                    }
                }

                val measuredFps = if (sampledCount >= 2 && maxTs > minTs) {
                    ((sampledCount - 1) * 1_000_000.0) / (maxTs - minTs).toDouble()
                } else {
                    0.0
                }

                val finalFps = when {
                    measuredFps in 5.0..240.0 -> measuredFps
                    formatFps in 5.0..240.0 -> formatFps
                    frameCountMeta > 1 && durationMs > 0L -> (frameCountMeta * 1000.0) / durationMs.toDouble()
                    else -> 30.0
                }

                val effectiveDurationMs = when {
                    durationMs > 0L -> durationMs
                    maxTs > minTs && minTs != Long.MAX_VALUE -> ((maxTs - minTs) / 1000L).coerceAtLeast(100L)
                    else -> 1000L
                }

                val finalFrameCount = when {
                    frameCountMeta > 0 -> frameCountMeta
                    sampledCount > 0 && sampledCount < 2400 -> sampledCount
                    else -> max(1, (effectiveDurationMs / 1000.0 * finalFps).toInt())
                }

                val (dispW, dispH) = if (rotation == 90 || rotation == 270) {
                    fmtH.coerceAtLeast(16) to fmtW.coerceAtLeast(16)
                } else {
                    fmtW.coerceAtLeast(16) to fmtH.coerceAtLeast(16)
                }

                if (sizeBytes <= 0L) {
                    sizeBytes = runCatching {
                        resolver.openFileDescriptor(uri, "r")?.use { it.statSize.coerceAtLeast(0L) } ?: 0L
                    }.getOrDefault(0L)
                }

                ClipMetadata(
                    uriString = uri.toString(),
                    displayName = displayName,
                    width = dispW,
                    height = dispH,
                    rotationDegrees = rotation,
                    durationMs = effectiveDurationMs,
                    sourceFps = finalFps,
                    frameCount = finalFrameCount,
                    sizeBytes = sizeBytes,
                    hasAudio = hasAudioMeta || audioTrack >= 0,
                    bitrateBps = bitrateBps,
                    codecMime = codecMime,
                    isTestPattern = isTestPattern
                )
            } finally {
                runCatching { retriever.release() }
                runCatching { extractor.release() }
            }
        }
    }

    suspend fun extractPreviewPair(
        context: Context,
        clip: ClipMetadata,
        normalizedPosition: Float,
        engine: InterpolationEngine,
        precision: MotionPrecision,
        sceneCutDetection: Boolean,
        sceneCutThreshold: Float,
        maxPreviewEdge: Int = 560
    ): Result<PreviewFrameBundle> = withContext(Dispatchers.Default) {
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, Uri.parse(clip.uriString))
                val frameStepUs = (1_000_000.0 / clip.sourceFps.coerceIn(5.0, 240.0)).roundToLong()
                val totalUs = (clip.durationMs.coerceAtLeast(100L) * 1000L)
                val maxStartUs = (totalUs - frameStepUs - 10_000L).coerceAtLeast(0L)
                val posAUs = (normalizedPosition.coerceIn(0f, 1f) * maxStartUs).toLong()
                val posBUs = min(totalUs, posAUs + frameStepUs)

                val rawA = retriever.getFrameAtTime(posAUs, MediaMetadataRetriever.OPTION_CLOSEST)
                    ?: retriever.getFrameAtTime(posAUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: error("Could not decode source frame at ${posAUs / 1000L} ms")

                val rawB = retriever.getFrameAtTime(posBUs, MediaMetadataRetriever.OPTION_CLOSEST)
                    ?: rawA.copy(Bitmap.Config.ARGB_8888, false)

                val scaledA = VideoColorConverter.scaleBitmapToMaxEdge(rawA, maxPreviewEdge)
                val scaledB = if (rawB.width != scaledA.width || rawB.height != scaledA.height) {
                    Bitmap.createScaledBitmap(rawB, scaledA.width, scaledA.height, true)
                } else {
                    rawB
                }

                val argbA = VideoColorConverter.bitmapToArgb(scaledA)
                val argbB = VideoColorConverter.bitmapToArgb(scaledB)

                val flow = if (engine == InterpolationEngine.OPTICAL_FLOW || sceneCutDetection) {
                    OpticalFlowInterpolator.estimateFlow(
                        frameA = argbA,
                        frameB = argbB,
                        width = scaledA.width,
                        height = scaledA.height,
                        precision = precision,
                        sceneCutDetection = sceneCutDetection,
                        sceneCutThreshold = sceneCutThreshold
                    )
                } else {
                    null
                }

                val midArgb = OpticalFlowInterpolator.synthesizeFrame(
                    frameA = argbA,
                    frameB = argbB,
                    width = scaledA.width,
                    height = scaledA.height,
                    alpha = 0.5f,
                    engine = engine,
                    flow = flow
                )

                val midBitmap = VideoColorConverter.argbToBitmap(midArgb, scaledA.width, scaledA.height)

                val frameACopy = if (scaledA !== rawA) {
                    rawA.recycle()
                    scaledA
                } else {
                    scaledA
                }
                val frameBCopy = if (scaledB !== rawB) {
                    rawB.recycle()
                    scaledB
                } else {
                    scaledB
                }

                PreviewFrameBundle(
                    frameA = frameACopy,
                    frameB = frameBCopy,
                    interpolated = midBitmap,
                    motionVectors = flow?.toOverlayVectors(maxSamples = 84) ?: emptyList(),
                    isSceneCut = flow?.isSceneCut == true,
                    meanMotionPx = flow?.meanMotionPx ?: 0f,
                    lumaDiff = flow?.lumaDiff ?: 0f,
                    frameATimestampMs = posAUs / 1000L,
                    frameBTimestampMs = posBUs / 1000L
                )
            } finally {
                runCatching { retriever.release() }
            }
        }
    }

    fun queryDeviceEncoders(): List<EncoderCapabilityInfo> {
        val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        val targets = setOf("video/avc", "video/hevc")
        val results = mutableListOf<EncoderCapabilityInfo>()

        for (info in list.codecInfos) {
            if (!info.isEncoder) continue
            for (mime in info.supportedTypes) {
                if (mime !in targets) continue
                val caps = runCatching { info.getCapabilitiesForType(mime) }.getOrNull() ?: continue
                val videoCaps = caps.videoCapabilities ?: continue
                val isHardware = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    info.isHardwareAccelerated
                } else {
                    !info.name.startsWith("OMX.google.", ignoreCase = true) &&
                        !info.name.startsWith("c2.android.", ignoreCase = true)
                }
                val maxW = videoCaps.supportedWidths.upper
                val maxH = videoCaps.supportedHeights.upper
                val fps1080 = runCatching {
                    if (videoCaps.isSizeSupported(1920, 1080)) {
                        videoCaps.getSupportedFrameRatesFor(1920, 1080).upper.toInt()
                    } else null
                }.getOrNull()
                val fps720 = runCatching {
                    if (videoCaps.isSizeSupported(1280, 720)) {
                        videoCaps.getSupportedFrameRatesFor(1280, 720).upper.toInt()
                    } else null
                }.getOrNull()
                results.add(
                    EncoderCapabilityInfo(
                        codecName = info.name,
                        mimeType = mime,
                        isHardware = isHardware,
                        maxWidth = maxW,
                        maxHeight = maxH,
                        maxFpsAt1080p = fps1080,
                        maxFpsAt720p = fps720
                    )
                )
            }
        }
        return results.sortedWith(compareByDescending<EncoderCapabilityInfo> { it.isHardware }.thenBy { it.mimeType })
    }
}
