package com.example.engine

import com.example.model.InterpolationEngine
import com.example.model.MotionPrecision
import com.example.model.MotionVector
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * On-device bidirectional block-matching optical flow interpolator.
 * Estimates a coarse motion field on a downscaled luma grid, checks for scene cuts,
 * and synthesizes intermediate frames at arbitrary t in (0, 1) with bilinear warping
 * and occlusion-aware confidence blending.
 */
object OpticalFlowInterpolator {

    data class FlowField(
        val gridW: Int,
        val gridH: Int,
        val cols: Int,
        val rows: Int,
        val blockSize: Int,
        val vx: FloatArray,
        val vy: FloatArray,
        val conf: FloatArray,
        val lumaDiff: Float,
        val meanMotionPx: Float,
        val isSceneCut: Boolean
    ) {
        fun toOverlayVectors(maxSamples: Int = 96): List<MotionVector> {
            val total = cols * rows
            if (total == 0) return emptyList()
            val stride = max(1, kotlin.math.sqrt(total.toDouble() / maxSamples.toDouble()).toInt())
            val out = ArrayList<MotionVector>(min(total, maxSamples))
            val normScale = max(gridW, gridH).toFloat().coerceAtLeast(1f)
            for (ry in 0 until rows step stride) {
                for (cx in 0 until cols step stride) {
                    val idx = ry * cols + cx
                    val fx = vx[idx]
                    val fy = vy[idx]
                    val mag = hypot(fx, fy)
                    if (mag >= 0.35f) {
                        out.add(
                            MotionVector(
                                normX = ((cx + 0.5f) * blockSize) / gridW.toFloat(),
                                normY = ((ry + 0.5f) * blockSize) / gridH.toFloat(),
                                dx = fx / normScale,
                                dy = fy / normScale,
                                confidence = conf[idx]
                            )
                        )
                    }
                }
            }
            return out
        }
    }

    fun estimateFlow(
        frameA: IntArray,
        frameB: IntArray,
        width: Int,
        height: Int,
        precision: MotionPrecision,
        sceneCutDetection: Boolean,
        sceneCutThreshold: Float
    ): FlowField {
        val longEdge = max(width, height).coerceAtLeast(1)
        val scale = (precision.maxGridLongEdge.toFloat() / longEdge.toFloat()).coerceAtMost(1f)
        val gridW = max(32, (width * scale).toInt())
        val gridH = max(32, (height * scale).toInt())

        val lumaA = buildDownscaledLuma(frameA, width, height, gridW, gridH)
        val lumaB = buildDownscaledLuma(frameB, width, height, gridW, gridH)

        // Normalized mean absolute luma difference [0..1] for scene-cut detection
        var diffSum = 0L
        val pixelCount = gridW * gridH
        for (i in 0 until pixelCount) {
            diffSum += abs(lumaA[i] - lumaB[i])
        }
        val normDiff = diffSum.toFloat() / (pixelCount * 255f)
        val isCut = sceneCutDetection && normDiff >= sceneCutThreshold

        val block = precision.blockSize.coerceIn(8, 24)
        val radius = precision.searchRadius.coerceIn(2, 12)
        val cols = max(1, (gridW + block - 1) / block)
        val rows = max(1, (gridH + block - 1) / block)

        val vx = FloatArray(cols * rows)
        val vy = FloatArray(cols * rows)
        val conf = FloatArray(cols * rows)

        if (isCut) {
            return FlowField(
                gridW = gridW,
                gridH = gridH,
                cols = cols,
                rows = rows,
                blockSize = block,
                vx = vx,
                vy = vy,
                conf = conf,
                lumaDiff = normDiff,
                meanMotionPx = 0f,
                isSceneCut = true
            )
        }

        val scaleBack = width.toFloat() / gridW.toFloat()
        var motionSum = 0f

        for (ry in 0 until rows) {
            val y0 = ry * block
            val y1 = min(gridH, y0 + block)
            for (cx in 0 until cols) {
                val x0 = cx * block
                val x1 = min(gridW, x0 + block)

                var bestDx = 0
                var bestDy = 0
                var zeroSad = 0
                var bestSad = Int.MAX_VALUE
                var samples = 0

                // Compute zero-motion SAD first so static blocks avoid unnecessary drift
                for (yy in y0 until y1 step 2) {
                    val rowOff = yy * gridW
                    for (xx in x0 until x1 step 2) {
                        zeroSad += abs(lumaA[rowOff + xx] - lumaB[rowOff + xx])
                        samples++
                    }
                }
                val safeSamples = max(1, samples)
                bestSad = zeroSad

                if (zeroSad > safeSamples * 3) {
                    // Two-stage diamond/coarse-to-fine search for speed + accuracy
                    for (sy in -radius..radius step 2) {
                        for (sx in -radius..radius step 2) {
                            if (sx == 0 && sy == 0) continue
                            val sad = blockSad(lumaA, lumaB, gridW, gridH, x0, y0, x1, y1, sx, sy, bestSad)
                            // Slight penalty favoring smaller motion vectors when SAD ties (smoothness)
                            val penalty = (abs(sx) + abs(sy)) * (safeSamples / 8 + 1)
                            if (sad + penalty < bestSad) {
                                bestSad = sad + penalty
                                bestDx = sx
                                bestDy = sy
                            }
                        }
                    }
                    // Local ±1 pixel refinement around best coarse vector
                    val cDx = bestDx
                    val cDy = bestDy
                    for (sy in (cDy - 1)..(cDy + 1)) {
                        for (sx in (cDx - 1)..(cDx + 1)) {
                            if (sx == cDx && sy == cDy) continue
                            val sad = blockSad(lumaA, lumaB, gridW, gridH, x0, y0, x1, y1, sx, sy, bestSad)
                            val penalty = (abs(sx) + abs(sy)) * (safeSamples / 10 + 1)
                            if (sad + penalty < bestSad) {
                                bestSad = sad + penalty
                                bestDx = sx
                                bestDy = sy
                            }
                        }
                    }
                }

                val idx = ry * cols + cx
                vx[idx] = bestDx.toFloat()
                vy[idx] = bestDy.toFloat()
                val avgErr = (bestSad.toFloat() / (safeSamples * 255f)).coerceIn(0f, 1f)
                conf[idx] = (1f - avgErr * 2.2f).coerceIn(0.15f, 1f)
                motionSum += hypot(bestDx.toFloat(), bestDy.toFloat()) * scaleBack
            }
        }

        // Spatial 3x3 median smoothing to suppress isolated noisy block vectors
        val smoothVx = FloatArray(cols * rows)
        val smoothVy = FloatArray(cols * rows)
        val scratchX = FloatArray(9)
        val scratchY = FloatArray(9)
        for (ry in 0 until rows) {
            for (cx in 0 until cols) {
                var n = 0
                for (ky in max(0, ry - 1)..min(rows - 1, ry + 1)) {
                    for (kx in max(0, cx - 1)..min(cols - 1, cx + 1)) {
                        val kIdx = ky * cols + kx
                        scratchX[n] = vx[kIdx]
                        scratchY[n] = vy[kIdx]
                        n++
                    }
                }
                scratchX.sort(0, n)
                scratchY.sort(0, n)
                val idx = ry * cols + cx
                smoothVx[idx] = scratchX[n / 2]
                smoothVy[idx] = scratchY[n / 2]
            }
        }

        return FlowField(
            gridW = gridW,
            gridH = gridH,
            cols = cols,
            rows = rows,
            blockSize = block,
            vx = smoothVx,
            vy = smoothVy,
            conf = conf,
            lumaDiff = normDiff,
            meanMotionPx = motionSum / (cols * rows).coerceAtLeast(1),
            isSceneCut = false
        )
    }

    fun synthesizeFrame(
        frameA: IntArray,
        frameB: IntArray,
        width: Int,
        height: Int,
        alpha: Float,
        engine: InterpolationEngine,
        flow: FlowField?,
        reuse: IntArray? = null
    ): IntArray {
        val out = if (reuse != null && reuse.size == width * height) reuse else IntArray(width * height)
        val t = alpha.coerceIn(0f, 1f)

        if (t <= 0.001f) {
            frameA.copyInto(out)
            return out
        }
        if (t >= 0.999f) {
            frameB.copyInto(out)
            return out
        }

        // Scene cut: snap cleanly to the nearest real frame instead of smearing or double-exposing
        if (flow?.isSceneCut == true || engine == InterpolationEngine.FRAME_DUP) {
            val src = if (t < 0.5f) frameA else frameB
            src.copyInto(out)
            return out
        }

        if (engine == InterpolationEngine.LINEAR_BLEND || flow == null) {
            blendLinear(frameA, frameB, out, t)
            return out
        }

        val scaleX = width.toFloat() / flow.gridW.toFloat()
        val scaleY = height.toFloat() / flow.gridH.toFloat()
        val invT = 1f - t
        val cols = flow.cols
        val rows = flow.rows
        val gridW = flow.gridW
        val gridH = flow.gridH
        val block = flow.blockSize.toFloat()

        for (y in 0 until height) {
            val rowOff = y * width
            val gy = ((y / scaleY) / block - 0.5f).coerceIn(0f, (rows - 1).toFloat())
            val gy0 = gy.toInt()
            val gy1 = min(rows - 1, gy0 + 1)
            val fy = gy - gy0

            for (x in 0 until width) {
                val gx = ((x / scaleX) / block - 0.5f).coerceIn(0f, (cols - 1).toFloat())
                val gx0 = gx.toInt()
                val gx1 = min(cols - 1, gx0 + 1)
                val fx = gx - gx0

                // Bilinearly interpolate motion vector field for smooth per-pixel warp (no blocky seams)
                val i00 = gy0 * cols + gx0
                val i10 = gy0 * cols + gx1
                val i01 = gy1 * cols + gx0
                val i11 = gy1 * cols + gx1

                val w00 = (1f - fx) * (1f - fy)
                val w10 = fx * (1f - fy)
                val w01 = (1f - fx) * fy
                val w11 = fx * fy

                val mvx = (flow.vx[i00] * w00 + flow.vx[i10] * w10 + flow.vx[i01] * w01 + flow.vx[i11] * w11) * scaleX
                val mvy = (flow.vy[i00] * w00 + flow.vy[i10] * w10 + flow.vy[i01] * w01 + flow.vy[i11] * w11) * scaleY
                val c = flow.conf[i00] * w00 + flow.conf[i10] * w10 + flow.conf[i01] * w01 + flow.conf[i11] * w11

                // Backward trace into frameA and forward trace into frameB along motion trajectory
                val ax = x - mvx * t
                val ay = y - mvy * t
                val bx = x + mvx * invT
                val by = y + mvy * invT

                val pA = sampleBilinear(frameA, width, height, ax, ay)
                val pB = sampleBilinear(frameB, width, height, bx, by)

                val warped = blendPixels(pA, pB, t)

                // Low-confidence regions gently fall back toward direct temporal blend to curb artifacts
                out[rowOff + x] = if (c < 0.72f) {
                    val direct = blendPixels(frameA[rowOff + x], frameB[rowOff + x], t)
                    blendPixels(direct, warped, (c / 0.72f).coerceIn(0f, 1f))
                } else {
                    warped
                }
            }
        }
        return out
    }

    fun blendLinear(frameA: IntArray, frameB: IntArray, out: IntArray, alpha: Float) {
        val wB = (alpha.coerceIn(0f, 1f) * 256f).toInt()
        val wA = 256 - wB
        for (i in out.indices) {
            val a = frameA[i]
            val b = frameB[i]
            val r = ((((a shr 16) and 0xFF) * wA) + (((b shr 16) and 0xFF) * wB)) shr 8
            val g = ((((a shr 8) and 0xFF) * wA) + (((b shr 8) and 0xFF) * wB)) shr 8
            val bl = (((a and 0xFF) * wA) + ((b and 0xFF) * wB)) shr 8
            out[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
        }
    }

    private fun buildDownscaledLuma(
        argb: IntArray,
        srcW: Int,
        srcH: Int,
        dstW: Int,
        dstH: Int
    ): IntArray {
        val luma = IntArray(dstW * dstH)
        for (y in 0 until dstH) {
            val sy = ((y * srcH) / dstH).coerceIn(0, srcH - 1)
            val srcRow = sy * srcW
            val dstRow = y * dstW
            for (x in 0 until dstW) {
                val sx = ((x * srcW) / dstW).coerceIn(0, srcW - 1)
                val p = argb[srcRow + sx]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                luma[dstRow + x] = (r * 77 + g * 150 + b * 29) shr 8
            }
        }
        return luma
    }

    private fun blockSad(
        lumaA: IntArray,
        lumaB: IntArray,
        w: Int,
        h: Int,
        x0: Int,
        y0: Int,
        x1: Int,
        y1: Int,
        dx: Int,
        dy: Int,
        abortThreshold: Int
    ): Int {
        var sad = 0
        for (yy in y0 until y1 step 2) {
            val by = (yy + dy).coerceIn(0, h - 1)
            val rowA = yy * w
            val rowB = by * w
            for (xx in x0 until x1 step 2) {
                val bx = (xx + dx).coerceIn(0, w - 1)
                sad += abs(lumaA[rowA + xx] - lumaB[rowB + bx])
            }
            if (sad >= abortThreshold) return sad
        }
        return sad
    }

    private fun sampleBilinear(src: IntArray, w: Int, h: Int, fx: Float, fy: Float): Int {
        val cx = fx.coerceIn(0f, (w - 1).toFloat())
        val cy = fy.coerceIn(0f, (h - 1).toFloat())
        val x0 = cx.toInt()
        val y0 = cy.toInt()
        val x1 = min(w - 1, x0 + 1)
        val y1 = min(h - 1, y0 + 1)
        val wx = cx - x0
        val wy = cy - y0

        val w00 = ((1f - wx) * (1f - wy) * 256f).toInt()
        val w10 = (wx * (1f - wy) * 256f).toInt()
        val w01 = ((1f - wx) * wy * 256f).toInt()
        val w11 = (256 - w00 - w10 - w01).coerceAtLeast(0)

        val p00 = src[y0 * w + x0]
        val p10 = src[y0 * w + x1]
        val p01 = src[y1 * w + x0]
        val p11 = src[y1 * w + x1]

        val r = (((p00 shr 16) and 0xFF) * w00 + ((p10 shr 16) and 0xFF) * w10 +
            ((p01 shr 16) and 0xFF) * w01 + ((p11 shr 16) and 0xFF) * w11) shr 8
        val g = (((p00 shr 8) and 0xFF) * w00 + ((p10 shr 8) and 0xFF) * w10 +
            ((p01 shr 8) and 0xFF) * w01 + ((p11 shr 8) and 0xFF) * w11) shr 8
        val b = ((p00 and 0xFF) * w00 + (p10 and 0xFF) * w10 +
            (p01 and 0xFF) * w01 + (p11 and 0xFF) * w11) shr 8
        return (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)
    }

    private fun blendPixels(a: Int, b: Int, t: Float): Int {
        val wB = (t * 256f).toInt().coerceIn(0, 256)
        val wA = 256 - wB
        val r = ((((a shr 16) and 0xFF) * wA) + (((b shr 16) and 0xFF) * wB)) shr 8
        val g = ((((a shr 8) and 0xFF) * wA) + (((b shr 8) and 0xFF) * wB)) shr 8
        val bl = (((a and 0xFF) * wA) + ((b and 0xFF) * wB)) shr 8
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
    }
}
