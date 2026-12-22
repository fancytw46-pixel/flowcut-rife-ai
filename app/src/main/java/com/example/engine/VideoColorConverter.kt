package com.example.engine

import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.Image
import android.media.MediaCodecInfo
import java.nio.ByteBuffer
import kotlin.math.min

/**
 * Converts between MediaCodec YUV420 buffers/Images and packed ARGB IntArrays,
 * including safe bounds clamping for arbitrary stride/pixelStride layouts.
 */
object VideoColorConverter {

    fun imageToArgbScaled(
        image: Image,
        cropLeft: Int,
        cropTop: Int,
        cropRight: Int,
        cropBottom: Int,
        rotationDegrees: Int,
        targetWidth: Int,
        targetHeight: Int,
        reuse: IntArray? = null
    ): IntArray {
        val out = if (reuse != null && reuse.size == targetWidth * targetHeight) {
            reuse
        } else {
            IntArray(targetWidth * targetHeight)
        }

        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer

        val yRowStride = yPlane.rowStride
        val yPixStride = yPlane.pixelStride
        val uRowStride = uPlane.rowStride
        val uPixStride = uPlane.pixelStride
        val vRowStride = vPlane.rowStride
        val vPixStride = vPlane.pixelStride

        val yLimit = yBuf.limit()
        val uLimit = uBuf.limit()
        val vLimit = vBuf.limit()

        val srcW = (cropRight - cropLeft).coerceAtLeast(1)
        val srcH = (cropBottom - cropTop).coerceAtLeast(1)
        val rot = ((rotationDegrees % 360) + 360) % 360

        val maxSrcX = (image.width - 1).coerceAtLeast(0)
        val maxSrcY = (image.height - 1).coerceAtLeast(0)

        for (dy in 0 until targetHeight) {
            val rowOffset = dy * targetWidth
            val vNorm = (dy + 0.5f) / targetHeight
            for (dx in 0 until targetWidth) {
                val uNorm = (dx + 0.5f) / targetWidth
                val (localX, localY) = when (rot) {
                    90 -> vNorm to (1f - uNorm)
                    180 -> (1f - uNorm) to (1f - vNorm)
                    270 -> (1f - vNorm) to uNorm
                    else -> uNorm to vNorm
                }
                val sx = (cropLeft + (localX * srcW).toInt()).coerceIn(0, maxSrcX)
                val sy = (cropTop + (localY * srcH).toInt()).coerceIn(0, maxSrcY)

                val yIdx = sy * yRowStride + sx * yPixStride
                val uvIdx = (sy shr 1) * uRowStride + (sx shr 1) * uPixStride
                val vvIdx = (sy shr 1) * vRowStride + (sx shr 1) * vPixStride

                val y = if (yIdx in 0 until yLimit) yBuf.get(yIdx).toInt() and 0xFF else 0
                val u = if (uvIdx in 0 until uLimit) (uBuf.get(uvIdx).toInt() and 0xFF) - 128 else 0
                val v = if (vvIdx in 0 until vLimit) (vBuf.get(vvIdx).toInt() and 0xFF) - 128 else 0

                out[rowOffset + dx] = yuvToArgb(y, u, v)
            }
        }
        return out
    }

    fun argbToYuv420Buffer(
        argb: IntArray,
        width: Int,
        height: Int,
        colorFormat: Int,
        dest: ByteBuffer
    ): Int {
        val frameSize = width * height
        val chromaSize = frameSize / 4
        val required = frameSize + chromaSize * 2
        val safeBuf = dest
        safeBuf.clear()

        val semiPlanar = colorFormat == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar ||
            colorFormat == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420PackedSemiPlanar

        // Ensure destination capacity fits the frame cleanly
        if (safeBuf.remaining() < required) {
            throw IllegalStateException("Encoder input buffer (${safeBuf.remaining()}) smaller than frame ($required)")
        }

        val yArr = ByteArray(frameSize)
        val uArr = if (semiPlanar) ByteArray(chromaSize * 2) else ByteArray(chromaSize)
        val vArr = if (semiPlanar) ByteArray(0) else ByteArray(chromaSize)

        var yIndex = 0
        var uvIndex = 0
        for (j in 0 until height) {
            val row = j * width
            val evenRow = (j and 1) == 0
            for (i in 0 until width) {
                val pixel = argb[row + i]
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF

                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                yArr[yIndex++] = y.coerceIn(16, 235).toByte()

                if (evenRow && (i and 1) == 0) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    if (semiPlanar) {
                        uArr[uvIndex] = u.coerceIn(16, 240).toByte()
                        uArr[uvIndex + 1] = v.coerceIn(16, 240).toByte()
                        uvIndex += 2
                    } else {
                        uArr[uvIndex] = u.coerceIn(16, 240).toByte()
                        vArr[uvIndex] = v.coerceIn(16, 240).toByte()
                        uvIndex++
                    }
                }
            }
        }

        safeBuf.put(yArr)
        if (semiPlanar) {
            safeBuf.put(uArr)
        } else {
            safeBuf.put(uArr)
            safeBuf.put(vArr)
        }
        return required
    }

    fun writeArgbToYuvImage(
        argb: IntArray,
        width: Int,
        height: Int,
        image: Image
    ): Int {
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer

        val yRowStride = yPlane.rowStride
        val yPixStride = yPlane.pixelStride
        val uRowStride = uPlane.rowStride
        val uPixStride = uPlane.pixelStride
        val vRowStride = vPlane.rowStride
        val vPixStride = vPlane.pixelStride

        val safeW = min(width, image.width)
        val safeH = min(height, image.height)

        for (j in 0 until safeH) {
            val row = j * width
            val evenRow = (j and 1) == 0
            val yRowOffset = j * yRowStride
            val uvRowOffset = (j shr 1) * uRowStride
            val vvRowOffset = (j shr 1) * vRowStride

            for (i in 0 until safeW) {
                val pixel = argb[row + i]
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF

                val y = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(16, 235)
                val yIdx = yRowOffset + i * yPixStride
                if (yIdx in 0 until yBuf.capacity()) {
                    yBuf.put(yIdx, y.toByte())
                }

                if (evenRow && (i and 1) == 0) {
                    val u = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(16, 240)
                    val v = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(16, 240)
                    val halfX = i shr 1
                    val uIdx = uvRowOffset + halfX * uPixStride
                    val vIdx = vvRowOffset + halfX * vPixStride
                    if (uIdx in 0 until uBuf.capacity()) uBuf.put(uIdx, u.toByte())
                    if (vIdx in 0 until vBuf.capacity()) vBuf.put(vIdx, v.toByte())
                }
            }
        }
        return width * height * 3 / 2
    }

    fun argbToBitmap(argb: IntArray, width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(argb, 0, width, 0, 0, width, height)
        return bitmap
    }

    fun bitmapToArgb(bitmap: Bitmap): IntArray {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels
    }

    fun scaleBitmapToMaxEdge(src: Bitmap, maxLongEdge: Int): Bitmap {
        val w = src.width
        val h = src.height
        val longEdge = maxOf(w, h)
        if (longEdge <= maxLongEdge) return src
        val ratio = maxLongEdge.toFloat() / longEdge.toFloat()
        val dstW = (w * ratio).toInt().coerceAtLeast(16) and 0xFFFE
        val dstH = (h * ratio).toInt().coerceAtLeast(16) and 0xFFFE
        return Bitmap.createScaledBitmap(src, dstW, dstH, true)
    }

    fun rotateBitmapIfNeeded(src: Bitmap, rotationDegrees: Int): Bitmap {
        val rot = ((rotationDegrees % 360) + 360) % 360
        if (rot == 0) return src
        val matrix = Matrix().apply { postRotate(rot.toFloat()) }
        val rotated = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
        if (rotated !== src) src.recycle()
        return rotated
    }

    private fun yuvToArgb(y: Int, u: Int, v: Int): Int {
        // BT.601 limited-range integer approximation matching MediaCodec standard decoder output
        val c = (y - 16).coerceAtLeast(0)
        val r = ((298 * c + 409 * v + 128) shr 8).coerceIn(0, 255)
        val g = ((298 * c - 100 * u - 208 * v + 128) shr 8).coerceIn(0, 255)
        val b = ((298 * c + 516 * u + 128) shr 8).coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun pickBestYuvFormat(supportedFormats: IntArray): Int {
        val preferred = intArrayOf(
            MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar,
            MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar,
            MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
        )
        for (format in preferred) {
            if (supportedFormats.contains(format)) return format
        }
        return min(
            MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible,
            supportedFormats.firstOrNull() ?: MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
        )
    }
}
