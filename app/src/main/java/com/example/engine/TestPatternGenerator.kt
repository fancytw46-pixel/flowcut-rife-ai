package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.MediaCodec
import android.media.MediaCodecInfo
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
        height: Int = 360,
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
            var muxTrack = -1
            var muxStarted = false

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

            fun drain(eos: Boolean) {
                if (eos) {
                    val idx = encoder.dequeueInputBuffer(10_000L)
                    if (idx >= 0) {
                        encoder.queueInputBuffer(idx, 0, 0, totalFrames * stepUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    }
                }
                while (true) {
                    val status = encoder.dequeueOutputBuffer(info, if (eos) 10_000L else 0L)
                    when {
                        status == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!eos) break
                        status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxStarted) {
                                muxTrack = muxer.addTrack(encoder.outputFormat)
                                muxer.start()
                                muxStarted = true
                            }
                        }
                        status >= 0 -> {
                            val encoded = encoder.getOutputBuffer(status)
                            if (encoded != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                if (!muxStarted) {
                                    muxTrack = muxer.addTrack(encoder.outputFormat)
                                    muxer.start()
                                    muxStarted = true
                                }
                                encoded.position(info.offset)
                                encoded.limit(info.offset + info.size)
                                muxer.writeSampleData(muxTrack, encoded, info)
                            }
                            encoder.releaseOutputBuffer(status, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            try {
                for (f in 0 until totalFrames) {
                    val t = f.toFloat() / (totalFrames - 1).coerceAtLeast(1)
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

                    // Subtle moving background grid for optical flow vector visibility
                    val scroll = ((t * 160f) % 40f)
                    var gx = -40f + scroll
                    while (gx < width + 40f) {
                        canvas.drawLine(gx, 0f, gx, height.toFloat(), gridPaint)
                        gx += 40f
                    }
                    for (gy in 0..height step 40) {
                        canvas.drawLine(0f, gy.toFloat(), width.toFloat(), gy.toFloat(), gridPaint)
                    }

                    // High-speed horizontal sweeping calibration bar
                    val barX = 48f + (width - 96f) * (0.5f + 0.5f * sin(t * 2f * PI.toFloat()))
                    canvas.drawRoundRect(barX - 10f, 70f, barX + 10f, height - 70f, 8f, 8f, barPaint)

                    // Orbital high-contrast motion spheres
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
                    val inIdx = encoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val buf = encoder.getInputBuffer(inIdx)
                        if (buf != null) {
                            val written = VideoColorConverter.argbToYuv420Buffer(argb, width, height, colorFormat, buf)
                            encoder.queueInputBuffer(inIdx, 0, written, f * stepUs, 0)
                        }
                    }
                    drain(false)
                }
                drain(true)
            } finally {
                bitmap.recycle()
                runCatching { encoder.stop() }
                runCatching { encoder.release() }
                if (muxStarted) runCatching { muxer.stop() }
                runCatching { muxer.release() }
            }

            Uri.fromFile(file)
        }
    }
}
