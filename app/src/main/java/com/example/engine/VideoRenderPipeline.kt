package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.SystemClock
import com.example.model.ClipMetadata
import com.example.model.InterpolationEngine
import com.example.model.RenderProgress
import com.example.model.RenderSettings
import com.example.model.SpeedPreset
import com.example.model.VideoCodecOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext
import kotlin.math.max

data class RenderResult(
    val outputFile: File,
    val thumbnailFile: File?,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val outputFrameCount: Int,
    val sceneCutsDetected: Int,
    val elapsedMs: Long,
    val fileSizeBytes: Long,
    val codecUsed: String
)

/**
 * Full on-device MediaExtractor -> MediaCodec Decoder -> OpticalFlowInterpolator
 * -> MediaCodec Encoder -> MediaMuxer MP4 pipeline with optional audio passthrough.
 */
object VideoRenderPipeline {

    suspend fun render(
        context: Context,
        clip: ClipMetadata,
        settings: RenderSettings,
        onProgress: (RenderProgress) -> Unit
    ): Result<RenderResult> = withContext(Dispatchers.Default) {
        val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
        val stamp = System.currentTimeMillis()
        val safeBase = clip.displayName
            .substringBeforeLast('.')
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .take(28)
            .ifBlank { "clip" }
        val outFile = File(exportsDir, "${safeBase}_${settings.targetFps.fps}fps_${stamp}.mp4")
        val thumbFile = File(exportsDir, "${safeBase}_${settings.targetFps.fps}fps_${stamp}.jpg")

        val startTime = SystemClock.elapsedRealtime()
        var videoExtractor: MediaExtractor? = null
        var audioExtractor: MediaExtractor? = null
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var muxerStopped = false
        var videoSamplesWritten = 0
        var audioSamplesWritten = 0
        var success = false

        try {
            val (reqW, reqH) = settings.computeOutputDimensions(clip.width, clip.height)
            val totalExpectedFrames = settings.estimateOutputFrames(clip)
            val outStepUs = (1_000_000.0 / settings.targetFps.fps.toDouble()).toLong().coerceAtLeast(1L)
            val speedFactor = settings.speedPreset.factor.coerceIn(0.1, 4.0)

            onProgress(
                RenderProgress(
                    stage = "Opening media tracks…",
                    totalFrames = totalExpectedFrames,
                    outputWidth = reqW,
                    outputHeight = reqH
                )
            )

            videoExtractor = MediaExtractor().apply { setDataSource(context, Uri.parse(clip.uriString), null) }
            var videoTrackIndex = -1
            var videoInputFormat: MediaFormat? = null
            var audioTrackIndex = -1
            var audioInputFormat: MediaFormat? = null

            for (i in 0 until videoExtractor.trackCount) {
                val format = videoExtractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") && videoTrackIndex < 0) {
                    videoTrackIndex = i
                    videoInputFormat = format
                } else if (mime.startsWith("audio/") && audioTrackIndex < 0) {
                    audioTrackIndex = i
                    audioInputFormat = format
                }
            }
            require(videoTrackIndex >= 0 && videoInputFormat != null) {
                "Selected file does not contain a readable video track"
            }
            videoExtractor.selectTrack(videoTrackIndex)

            val inputMime = videoInputFormat.getString(MediaFormat.KEY_MIME)
                ?: error("Missing video MIME type")
            val rotation = if (videoInputFormat.containsKey(MediaFormat.KEY_ROTATION)) {
                videoInputFormat.getInteger(MediaFormat.KEY_ROTATION)
            } else {
                clip.rotationDegrees
            }

            // Probe audio track to guarantee at least one real audio sample before adding it to MediaMuxer
            var hasReadableAudioSample = false
            if (settings.keepAudio && settings.speedPreset == SpeedPreset.REAL_TIME && audioTrackIndex >= 0 && audioInputFormat != null) {
                val probeExt = MediaExtractor()
                hasReadableAudioSample = runCatching {
                    probeExt.setDataSource(context, Uri.parse(clip.uriString), null)
                    probeExt.selectTrack(audioTrackIndex)
                    val maxProbe = runCatching { audioInputFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) }
                        .getOrNull()?.coerceAtLeast(16 * 1024) ?: (128 * 1024)
                    val probeBuf = ByteBuffer.allocateDirect(maxProbe)
                    probeExt.readSampleData(probeBuf, 0) > 0
                }.getOrDefault(false).also {
                    runCatching { probeExt.release() }
                }
            }

            videoInputFormat.setInteger(
                MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
            )
            decoder = MediaCodec.createDecoderByType(inputMime)
            decoder.configure(videoInputFormat, null, null, 0)
            decoder.start()

            var activeCodec = settings.codec
            val encoderInstance = runCatching {
                MediaCodec.createEncoderByType(activeCodec.mimeType)
            }.getOrElse {
                activeCodec = VideoCodecOption.H264_AVC
                MediaCodec.createEncoderByType(activeCodec.mimeType)
            }
            encoder = encoderInstance

            val caps = encoderInstance.codecInfo.getCapabilitiesForType(activeCodec.mimeType)
            val colorFormat = VideoColorConverter.pickBestYuvFormat(caps.colorFormats)
            val targetBitrate = settings.computeTargetBitrate(reqW, reqH)

            val outFormat = MediaFormat.createVideoFormat(activeCodec.mimeType, reqW, reqH).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, colorFormat)
                setInteger(MediaFormat.KEY_BIT_RATE, targetBitrate)
                setInteger(MediaFormat.KEY_FRAME_RATE, settings.targetFps.fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            encoderInstance.configure(outFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoderInstance.start()

            val activeMuxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = activeMuxer

            val copyAudio = hasReadableAudioSample && audioInputFormat != null
            var pendingVideoFormat: MediaFormat? = null
            var muxVideoTrack = -1
            var muxAudioTrack = -1

            fun startMuxerWithFirstSample() {
                if (muxerStarted) return
                val videoFmt = pendingVideoFormat ?: encoderInstance.outputFormat
                muxVideoTrack = activeMuxer.addTrack(videoFmt)
                if (copyAudio && audioInputFormat != null) {
                    muxAudioTrack = runCatching { activeMuxer.addTrack(audioInputFormat) }.getOrDefault(-1)
                }
                activeMuxer.start()
                muxerStarted = true
            }

            val decInfo = MediaCodec.BufferInfo()
            val encInfo = MediaCodec.BufferInfo()

            var inputDone = false
            var decodeDone = false
            var prevFrame: IntArray? = null
            var prevPtsUs = 0L
            var baseSrcPtsUs = -1L
            var outFrameIndex = 0
            var nextOutPtsUs = 0L
            var sceneCuts = 0
            var lastMotionScore = 0f
            var savedThumb = false
            val synthBuffer = IntArray(reqW * reqH)

            fun drainEncoderOutputs(waitForEos: Boolean) {
                var idleRetries = 0
                val maxIdleRetries = if (waitForEos) 250 else 0
                while (true) {
                    val status = encoderInstance.dequeueOutputBuffer(encInfo, if (waitForEos) 10_000L else 0L)
                    when {
                        status == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!waitForEos || ++idleRetries >= maxIdleRetries) break
                        }
                        status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            pendingVideoFormat = encoderInstance.outputFormat
                            idleRetries = 0
                        }
                        status >= 0 -> {
                            idleRetries = 0
                            val encoded = encoderInstance.getOutputBuffer(status)
                            val isConfig = (encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                            if (encoded != null && encInfo.size > 0 && !isConfig) {
                                startMuxerWithFirstSample()
                                encoded.position(encInfo.offset)
                                encoded.limit(encInfo.offset + encInfo.size)
                                activeMuxer.writeSampleData(muxVideoTrack, encoded, encInfo)
                                videoSamplesWritten++
                            }
                            encoderInstance.releaseOutputBuffer(status, false)
                            if ((encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                break
                            }
                        }
                    }
                }
            }

            fun queueFrameToEncoder(argb: IntArray, ptsUs: Long) {
                var queued = false
                for (attempt in 0 until 120) {
                    val inIdx = encoderInstance.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val image = runCatching { encoderInstance.getInputImage(inIdx) }.getOrNull()
                        val written = if (image != null) {
                            try {
                                VideoColorConverter.writeArgbToYuvImage(argb, reqW, reqH, image)
                            } finally {
                                image.close()
                            }
                        } else {
                            val inBuf = encoderInstance.getInputBuffer(inIdx) ?: break
                            VideoColorConverter.argbToYuv420Buffer(argb, reqW, reqH, colorFormat, inBuf)
                        }
                        encoderInstance.queueInputBuffer(inIdx, 0, written, ptsUs, 0)
                        queued = true
                        break
                    } else {
                        drainEncoderOutputs(waitForEos = false)
                    }
                }
                if (!queued) {
                    error("Encoder input queue timed out while rendering frame $outFrameIndex")
                }
                drainEncoderOutputs(waitForEos = false)

                if (!savedThumb && outFrameIndex >= 0) {
                    savedThumb = runCatching {
                        val bmp = VideoColorConverter.argbToBitmap(argb, reqW, reqH)
                        val thumb = VideoColorConverter.scaleBitmapToMaxEdge(bmp, 480)
                        FileOutputStream(thumbFile).use { fos ->
                            thumb.compress(Bitmap.CompressFormat.JPEG, 86, fos)
                        }
                        if (thumb !== bmp) thumb.recycle()
                        bmp.recycle()
                        true
                    }.getOrDefault(false)
                }

                outFrameIndex++
                if (outFrameIndex == 1 || outFrameIndex % 3 == 0 || outFrameIndex == totalExpectedFrames) {
                    val elapsed = (SystemClock.elapsedRealtime() - startTime).coerceAtLeast(1L)
                    val fpsSpeed = (outFrameIndex * 1000f) / elapsed.toFloat()
                    val remainingFrames = (totalExpectedFrames - outFrameIndex).coerceAtLeast(0)
                    val eta = if (fpsSpeed > 0.01f) (remainingFrames / fpsSpeed * 1000f).toLong() else 0L
                    val stage = when (settings.engine) {
                        InterpolationEngine.OPTICAL_FLOW -> "Interpolating optical flow…"
                        InterpolationEngine.LINEAR_BLEND -> "Blending intermediate frames…"
                        InterpolationEngine.FRAME_DUP -> "Converting frame rate…"
                    }
                    onProgress(
                        RenderProgress(
                            stage = stage,
                            currentFrame = outFrameIndex,
                            totalFrames = max(totalExpectedFrames, outFrameIndex),
                            renderSpeedFps = fpsSpeed,
                            elapsedMs = elapsed,
                            etaMs = eta,
                            sceneCutsDetected = sceneCuts,
                            lastMotionScore = lastMotionScore,
                            outputWidth = reqW,
                            outputHeight = reqH
                        )
                    )
                }
            }

            fun queueEosAndDrain() {
                var eosQueued = false
                for (attempt in 0 until 120) {
                    val idx = encoderInstance.dequeueInputBuffer(10_000L)
                    if (idx >= 0) {
                        encoderInstance.queueInputBuffer(
                            idx,
                            0,
                            0,
                            nextOutPtsUs,
                            MediaCodec.BUFFER_FLAG_END_OF_STREAM
                        )
                        eosQueued = true
                        break
                    } else {
                        drainEncoderOutputs(waitForEos = false)
                    }
                }
                drainEncoderOutputs(waitForEos = eosQueued)
            }

            while (!decodeDone) {
                coroutineContext.ensureActive()

                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val buf = decoder.getInputBuffer(inIdx)
                        if (buf != null) {
                            val sampleSize = videoExtractor.readSampleData(buf, 0)
                            if (sampleSize < 0) {
                                decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                val pts = videoExtractor.sampleTime.coerceAtLeast(0L)
                                decoder.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                                videoExtractor.advance()
                            }
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(decInfo, 10_000L)
                if (outIdx >= 0) {
                    val isEos = (decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    val hasFrame = decInfo.size > 0
                    if (hasFrame) {
                        val image = runCatching { decoder.getOutputImage(outIdx) }.getOrNull()
                        if (image != null) {
                            val fmt = decoder.outputFormat
                            val cropLeft = if (fmt.containsKey(MediaFormat.KEY_CROP_LEFT)) fmt.getInteger(MediaFormat.KEY_CROP_LEFT) else 0
                            val cropTop = if (fmt.containsKey(MediaFormat.KEY_CROP_TOP)) fmt.getInteger(MediaFormat.KEY_CROP_TOP) else 0
                            val cropRight = if (fmt.containsKey(MediaFormat.KEY_CROP_RIGHT)) fmt.getInteger(MediaFormat.KEY_CROP_RIGHT) + 1 else image.width
                            val cropBottom = if (fmt.containsKey(MediaFormat.KEY_CROP_BOTTOM)) fmt.getInteger(MediaFormat.KEY_CROP_BOTTOM) + 1 else image.height

                            val currFrame = VideoColorConverter.imageToArgbScaled(
                                image = image,
                                cropLeft = cropLeft,
                                cropTop = cropTop,
                                cropRight = cropRight,
                                cropBottom = cropBottom,
                                rotationDegrees = rotation,
                                targetWidth = reqW,
                                targetHeight = reqH
                            )
                            image.close()

                            val rawPts = decInfo.presentationTimeUs.coerceAtLeast(0L)
                            if (baseSrcPtsUs < 0L) baseSrcPtsUs = rawPts
                            val scaledCurrPtsUs = ((rawPts - baseSrcPtsUs) / speedFactor).toLong()

                            val previous = prevFrame
                            if (previous == null) {
                                queueFrameToEncoder(currFrame, 0L)
                                nextOutPtsUs = outStepUs
                            } else {
                                val pairSpan = (scaledCurrPtsUs - prevPtsUs).coerceAtLeast(1L)
                                if (nextOutPtsUs <= scaledCurrPtsUs) {
                                    val flow = if (settings.engine == InterpolationEngine.OPTICAL_FLOW || settings.sceneCutDetection) {
                                        OpticalFlowInterpolator.estimateFlow(
                                            frameA = previous,
                                            frameB = currFrame,
                                            width = reqW,
                                            height = reqH,
                                            precision = settings.motionPrecision,
                                            sceneCutDetection = settings.sceneCutDetection,
                                            sceneCutThreshold = settings.sceneCutThreshold
                                        )
                                    } else {
                                        null
                                    }
                                    if (flow != null) {
                                        lastMotionScore = flow.meanMotionPx
                                        if (flow.isSceneCut) sceneCuts++
                                    }

                                    while (nextOutPtsUs <= scaledCurrPtsUs) {
                                        coroutineContext.ensureActive()
                                        val alpha = ((nextOutPtsUs - prevPtsUs).toFloat() / pairSpan.toFloat()).coerceIn(0f, 1f)
                                        val outFrame = OpticalFlowInterpolator.synthesizeFrame(
                                            frameA = previous,
                                            frameB = currFrame,
                                            width = reqW,
                                            height = reqH,
                                            alpha = alpha,
                                            engine = settings.engine,
                                            flow = flow,
                                            reuse = synthBuffer
                                        )
                                        queueFrameToEncoder(outFrame, nextOutPtsUs)
                                        nextOutPtsUs += outStepUs
                                    }
                                }
                            }
                            prevFrame = currFrame
                            prevPtsUs = scaledCurrPtsUs
                        }
                    }
                    decoder.releaseOutputBuffer(outIdx, false)
                    if (isEos) {
                        decodeDone = true
                    }
                }
            }

            if (outFrameIndex == 0 && prevFrame != null) {
                queueFrameToEncoder(prevFrame!!, 0L)
            }

            onProgress(
                RenderProgress(
                    stage = "Finalizing MP4 container…",
                    currentFrame = outFrameIndex,
                    totalFrames = max(outFrameIndex, 1),
                    elapsedMs = SystemClock.elapsedRealtime() - startTime,
                    sceneCutsDetected = sceneCuts,
                    lastMotionScore = lastMotionScore,
                    outputWidth = reqW,
                    outputHeight = reqH
                )
            )

            queueEosAndDrain()

            if (muxerStarted && muxAudioTrack >= 0) {
                val aExt = MediaExtractor().apply {
                    setDataSource(context, Uri.parse(clip.uriString), null)
                    selectTrack(audioTrackIndex)
                }
                audioExtractor = aExt
                val maxSampleSize = runCatching {
                    audioInputFormat?.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
                }.getOrNull()?.coerceAtLeast(64 * 1024) ?: (256 * 1024)
                val audioBuf = ByteBuffer.allocateDirect(maxSampleSize)
                val audioInfo = MediaCodec.BufferInfo()
                while (true) {
                    coroutineContext.ensureActive()
                    audioBuf.clear()
                    val size = aExt.readSampleData(audioBuf, 0)
                    if (size < 0) break
                    audioInfo.offset = 0
                    audioInfo.size = size
                    audioInfo.presentationTimeUs = aExt.sampleTime.coerceAtLeast(0L)
                    audioInfo.flags = aExt.sampleFlags
                    activeMuxer.writeSampleData(muxAudioTrack, audioBuf, audioInfo)
                    audioSamplesWritten++
                    aExt.advance()
                }
            }

            check(muxerStarted && videoSamplesWritten > 0) {
                "Encoder produced zero output video frames"
            }
            activeMuxer.stop()
            muxerStopped = true

            val elapsed = SystemClock.elapsedRealtime() - startTime
            val finalDurationMs = ((outFrameIndex * outStepUs) / 1000L).coerceAtLeast(100L)
            success = true

            Result.success(
                RenderResult(
                    outputFile = outFile,
                    thumbnailFile = if (thumbFile.exists()) thumbFile else null,
                    width = reqW,
                    height = reqH,
                    durationMs = finalDurationMs,
                    outputFrameCount = outFrameIndex,
                    sceneCutsDetected = sceneCuts,
                    elapsedMs = elapsed,
                    fileSizeBytes = outFile.length(),
                    codecUsed = activeCodec.shortLabel
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            runCatching { videoExtractor?.release() }
            runCatching { audioExtractor?.release() }
            runCatching { muxer?.release() }
            if (!success) {
                runCatching { outFile.delete() }
                runCatching { thumbFile.delete() }
            }
        }
    }
}
