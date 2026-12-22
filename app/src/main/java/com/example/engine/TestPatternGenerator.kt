package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates a real 24 fps H.264 MP4 calibration clip with crisp high-motion targets
 * so optical flow interpolation (24 -> 60 / 120 fps) can be verified on any device
 * even when no local videos are present in the gallery.
 */
object TestPatternGenerator {

    suspend fun generate24FpsClip(
        context: Context,
        width: Int = 640,
        height: Int = 368,
        fps: Int = 24,
        durationSeconds: Int = 3
    ): Result<Uri> = withContext(Dispatchers.Default) {
        runCatching {
            val dir = File(context.cacheDir, "test_clips").apply { mkdirs() }
            val file = File(dir, "flowcut_calibration_24fps.mp4")
            if (file.exists()) file.delete()

            val mime = "video/avc"
            val encoder = MediaCodec.createEncoderByType(mime)
            val caps = encoder.codecInfo.getCapabilitiesForType(mime)
            val colorFormat = VideoColorConverter.pickBestYuvFormat(caps.colorFormats)
            val format = MediaFormat.createVideoFormat(mime, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, colorFormat)
                setInteger(MediaFormat.KEY_BIT_RATE, 3_200_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            val muxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var pendingFormat: MediaFormat? = null
            var muxTrack = -1
            var muxStarted = false
            var muxStopped = false
            var writtenSamples = 0
            var success = false

            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val totalFrames = fps * durationSeconds
            val stepUs = 1_000_000L / fps
            val info = MediaCodec.BufferInfo()
            val argb = IntArray(width * height)

            val bgPaint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(Color.rgb(8, 12, 22), Color.rgb(14, 25, 44), Color.rgb(6, 10, 18)),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(42, 0, 229, 255)
                strokeWidth = 1.5f
            }
            val cyanOrb = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0, 229, 255) }
            val cobaltOrb = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(41, 121, 255) }
            val whitePuck = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 83, 112) }
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(230, 242, 246, 252)
                textSize = 24f
                isFakeBoldText = true
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(180, 0, 229, 255)
                textSize = 16f
            }

            fun startMuxerWithSampleFormat() {
                if (muxStarted) return
                val fmt = pendingFormat ?: encoder.outputFormat
                muxTrack = muxer.addTrack(fmt)
                muxer.start()
                muxStarted = true
            }

            fun drainOutputs(waitForEos: Boolean) {
                var idleRetries = 0
                val maxIdleRetries = if (waitForEos) 250 else 0
                while (true) {
                    val status = encoder.dequeueOutputBuffer(info, if (waitForEos) 10_000L else 0L)
                    when {
                        status == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!waitForEos || ++idleRetries >= maxIdleRetries) break
                        }
                        status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            pendingFormat = encoder.outputFormat
                            idleRetries = 0
                        }
                        status >= 0 -> {
                            idleRetries = 0
                            val encoded = encoder.getOutputBuffer(status)
                            val isConfig = (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                            if (encoded != null && info.size > 0 && !isConfig) {
                                startMuxerWithSampleFormat()
                                encoded.position(info.offset)
                                encoded.limit(info.offset + info.size)
                                muxer.writeSampleData(muxTrack, encoded, info)
                                writtenSamples++
                            }
                            encoder.releaseOutputBuffer(status, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            fun queueFrame(ptsUs: Long) {
                var queued = false
                for (attempt in 0 until 120) {
                    val inIdx = encoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val image = runCatching { encoder.getInputImage(inIdx) }.getOrNull()
                        val written = if (image != null) {
                            try {
                                VideoColorConverter.writeArgbToYuvImage(argb, width, height, image)
                            } finally {
                                image.close()
                            }
                        } else {
                            val buf = encoder.getInputBuffer(inIdx) ?: break
                            VideoColorConverter.argbToYuv420Buffer(argb, width, height, colorFormat, buf)
                        }
                        encoder.queueInputBuffer(inIdx, 0, written, ptsUs, 0)
                        queued = true
                        break
                    } else {
                        drainOutputs(waitForEos = false)
                    }
                }
                if (!queued) {
                    error("Encoder input queue timed out while generating test frame")
                }
                drainOutputs(waitForEos = false)
            }

            fun queueEosAndDrain() {
                var eosQueued = false
                for (attempt in 0 until 120) {
                    val idx = encoder.dequeueInputBuffer(10_000L)
                    if (idx >= 0) {
                        encoder.queueInputBuffer(
                            idx,
                            0,
                            0,
                            totalFrames * stepUs,
                            MediaCodec.BUFFER_FLAG_END_OF_STREAM
                        )
                        eosQueued = true
                        break
                    } else {
                        drainOutputs(waitForEos = false)
                    }
                }
                drainOutputs(waitForEos = eosQueued)
            }

            try {
                for (f in 0 until totalFrames) {
                    val t = f.toFloat() / (totalFrames - 1).coerceAtLeast(1)
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

                    val scroll = ((t * 160f) % 40f)
                    var gx = -40f + scroll
                    while (gx < width + 40f) {
                        canvas.drawLine(gx, 0f, gx, height.toFloat(), gridPaint)
                        gx += 40f
                    }
                    for (gy in 0..height step 40) {
                        canvas.drawLine(0f, gy.toFloat(), width.toFloat(), gy.toFloat(), gridPaint)
                    }

                    val barX = 48f + (width - 96f) * (0.5f + 0.5f * sin(t * 2f * PI.toFloat()))
                    canvas.drawRoundRect(barX - 10f, 70f, barX + 10f, height - 70f, 8f, 8f, barPaint)

                    val cx = width * 0.5f
                    val cy = height * 0.5f
                    val angle1 = t * 2f * PI.toFloat()
                    val x1 = cx + cos(angle1) * 180f
                    val y1 = cy + sin(angle1) * 90f
                    canvas.drawCircle(x1, y1, 30f, cyanOrb)
                    canvas.drawCircle(x1, y1, 10f, whitePuck)

                    val angle2 = -t * 4f * PI.toFloat()
                    val x2 = cx + cos(angle2) * 120f
                    val y2 = cy + sin(angle2) * 70f
                    canvas.drawCircle(x2, y2, 22f, cobaltOrb)
                    canvas.drawCircle(x2, y2, 8f, whitePuck)

                    canvas.drawText("FLOWCUT 24 FPS TEST", 24f, 38f, labelPaint)
                    canvas.drawText(String.format("FRAME %02d / %02d", f + 1, totalFrames), 24f, height - 22f, subPaint)

                    bitmap.getPixels(argb, 0, width, 0, 0, width, height)
                    queueFrame(f * stepUs)
                }
                queueEosAndDrain()
                check(muxStarted && writtenSamples > 0) {
                    "Video encoder produced zero frames for calibration clip"
                }
                muxer.stop()
                muxStopped = true
                success = true
            } finally {
                bitmap.recycle()
                runCatching { encoder.stop() }
                runCatching { encoder.release() }
                runCatching { muxer.release() }
                if (!success) {
                    runCatching { file.delete() }
                }
            }

            Uri.fromFile(file)
        }
    }
}
