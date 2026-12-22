package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.PreviewFrameBundle
import com.example.model.PreviewMode
import com.example.model.RenderProgress
import com.example.model.formatDuration
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.AuroraCobalt
import com.example.ui.theme.AuroraCyan
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassDarkTint
import com.example.ui.theme.GlassRimLight
import com.example.ui.theme.VoidBlack
import kotlin.math.min

@Composable
fun StudioSectionCard(
    modifier: Modifier = Modifier,
    animateSheen: Boolean = false,
    content: @Composable () -> Unit
) {
    LiquidGlassPanel(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        tint = GlassDarkTint,
        accentGlow = AuroraCyan,
        borderWidth = 1.dp,
        animateSheen = animateSheen,
        contentPadding = 16.dp
    ) {
        content()
    }
}

@Composable
fun TelemetryPill(
    text: String,
    accent: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    container: Color = Color(0x88101829),
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(container)
            .border(
                width = 0.9.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.34f),
                        accent.copy(alpha = 0.28f)
                    )
                ),
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            maxLines = 1
        )
    }
}

/**
 * Animated sliding liquid glass pill selector where a single glowing glass capsule
 * flows smoothly between choices with spring physics.
 */
@Composable
fun <T> SegmentedPillRow(
    items: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    badge: ((T) -> String?)? = null,
    tagPrefix: String,
    modifier: Modifier = Modifier
) {
    val selectedIndex = items.indexOf(selected).coerceAtLeast(0)
    val count = items.size.coerceAtLeast(1)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x99060A14))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.08f))
                ),
                shape = RoundedCornerShape(16.dp)
            )
            .padding(4.dp)
    ) {
        val slotWidth = maxWidth / count
        val capsuleX by animateDpAsState(
            targetValue = slotWidth * selectedIndex,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
            label = "liquid_segment_x"
        )

        // Sliding liquid cyan glass indicator bubble
        Box(
            modifier = Modifier
                .offset(x = capsuleX)
                .width(slotWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(AuroraCyan, Color(0xFF00C2FF), AuroraCobalt)
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.80f), Color.White.copy(alpha = 0.22f))
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
        )

        Row(modifier = Modifier.fillMaxSize()) {
            items.forEachIndexed { idx, item ->
                val isSelected = idx == selectedIndex
                val interaction = remember { MutableInteractionSource() }
                val fg by animateColorAsState(
                    targetValue = if (isSelected) VoidBlack else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = spring(stiffness = 460f),
                    label = "pill_fg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .liquidPressScale(interaction, 0.94f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = interaction,
                            indication = null
                        ) { onSelect(item) }
                        .testTag("${tagPrefix}_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = label(item),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            color = fg,
                            maxLines = 1
                        )
                        val bText = badge?.invoke(item)
                        if (!bText.isNullOrBlank()) {
                            Text(
                                text = bText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) VoidBlack.copy(alpha = 0.78f) else ElectricCyan,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FrameComparisonStage(
    bundle: PreviewFrameBundle?,
    aspectRatio: Float,
    previewMode: PreviewMode,
    splitFraction: Float,
    showFlowVectors: Boolean,
    isLoading: Boolean,
    sourceLabel: String,
    targetLabel: String,
    onSplitChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeAspect = aspectRatio.coerceIn(0.65f, 2.2f)
    val imageA = remember(bundle?.frameA) { bundle?.frameA?.asImageBitmap() }
    val imageMid = remember(bundle?.interpolated) { bundle?.interpolated?.asImageBitmap() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(safeAspect)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xCC04070F))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(GlassRimLight.copy(alpha = 0.55f), AuroraCyan.copy(alpha = 0.3f), Color.White.copy(alpha = 0.16f))
                ),
                shape = RoundedCornerShape(20.dp)
            )
            .then(
                if (previewMode == PreviewMode.SPLIT && bundle != null) {
                    Modifier.pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val newFraction = (change.position.x / size.width.toFloat()).coerceIn(0.05f, 0.95f)
                            onSplitChange(newFraction)
                        }
                    }
                } else Modifier
            )
            .testTag("comparison_stage")
    ) {
        if (imageA != null && imageMid != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val canvasW = size.width
                val canvasH = size.height
                val imgW = imageA.width.toFloat()
                val imgH = imageA.height.toFloat()
                val fitScale = min(canvasW / imgW, canvasH / imgH)
                val drawW = (imgW * fitScale).toInt()
                val drawH = (imgH * fitScale).toInt()
                val offsetX = ((canvasW - drawW) / 2f).toInt()
                val offsetY = ((canvasH - drawH) / 2f).toInt()
                val dstOffset = androidx.compose.ui.unit.IntOffset(offsetX, offsetY)
                val dstSize = androidx.compose.ui.unit.IntSize(drawW, drawH)

                when (previewMode) {
                    PreviewMode.ORIGINAL -> drawImage(imageA, dstOffset = dstOffset, dstSize = dstSize)
                    PreviewMode.INTERPOLATED -> drawImage(imageMid, dstOffset = dstOffset, dstSize = dstSize)
                    PreviewMode.SPLIT -> {
                        val dividerX = canvasW * splitFraction
                        clipRect(left = 0f, top = 0f, right = dividerX, bottom = canvasH) {
                            drawImage(imageA, dstOffset = dstOffset, dstSize = dstSize)
                        }
                        clipRect(left = dividerX, top = 0f, right = canvasW, bottom = canvasH) {
                            drawImage(imageMid, dstOffset = dstOffset, dstSize = dstSize)
                        }
                    }
                }

                if (showFlowVectors && bundle != null && bundle.motionVectors.isNotEmpty() &&
                    previewMode != PreviewMode.ORIGINAL
                ) {
                    val clipLeft = if (previewMode == PreviewMode.SPLIT) canvasW * splitFraction else 0f
                    clipRect(left = clipLeft, top = 0f, right = canvasW, bottom = canvasH) {
                        val vectorScale = drawW.coerceAtLeast(1) * 4.5f
                        for (v in bundle.motionVectors) {
                            val sx = offsetX + v.normX * drawW
                            val sy = offsetY + v.normY * drawH
                            val ex = sx + v.dx * vectorScale
                            val ey = sy + v.dy * vectorScale
                            val color = ElectricCyan.copy(alpha = (0.38f + v.confidence * 0.52f).coerceIn(0.28f, 0.92f))
                            drawLine(
                                color = color,
                                start = Offset(sx, sy),
                                end = Offset(ex, ey),
                                strokeWidth = 2.6f,
                                cap = StrokeCap.Round
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.9f),
                                radius = 2.6f,
                                center = Offset(ex, ey)
                            )
                        }
                    }
                }

                if (previewMode == PreviewMode.SPLIT) {
                    val dx = canvasW * splitFraction
                    // Soft cyan glow behind wipe line
                    drawLine(
                        color = ElectricCyan.copy(alpha = 0.35f),
                        start = Offset(dx, 0f),
                        end = Offset(dx, canvasH),
                        strokeWidth = 9f
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.92f),
                        start = Offset(dx, 0f),
                        end = Offset(dx, canvasH),
                        strokeWidth = 2.5f
                    )
                    // Liquid glass circular thumb handle
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color(0xD90E182B), Color(0xBB070D19)),
                            center = Offset(dx, canvasH / 2f),
                            radius = 24f
                        ),
                        radius = 23f,
                        center = Offset(dx, canvasH / 2f)
                    )
                    drawCircle(
                        brush = Brush.verticalGradient(listOf(Color.White, ElectricCyan)),
                        radius = 22f,
                        center = Offset(dx, canvasH / 2f),
                        style = Stroke(width = 2.8f)
                    )
                    drawLine(Color.White, Offset(dx - 8f, canvasH / 2f - 5f), Offset(dx - 13f, canvasH / 2f), 2.5f, StrokeCap.Round)
                    drawLine(Color.White, Offset(dx - 13f, canvasH / 2f), Offset(dx - 8f, canvasH / 2f + 5f), 2.5f, StrokeCap.Round)
                    drawLine(Color.White, Offset(dx + 8f, canvasH / 2f - 5f), Offset(dx + 13f, canvasH / 2f), 2.5f, StrokeCap.Round)
                    drawLine(Color.White, Offset(dx + 13f, canvasH / 2f), Offset(dx + 8f, canvasH / 2f + 5f), 2.5f, StrokeCap.Round)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TelemetryPill(
                    text = sourceLabel,
                    accent = Color.White,
                    container = Color(0x99060B15)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (bundle?.isSceneCut == true) {
                        TelemetryPill(
                            text = "CUT LOCK",
                            accent = AmberSignal,
                            container = Color(0xB02A1B04)
                        )
                    }
                    TelemetryPill(
                        text = targetLabel,
                        accent = ElectricCyan,
                        container = Color(0xAA061C28)
                    )
                }
            }

            if (bundle != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, VoidBlack.copy(alpha = 0.80f)))
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "t=${formatDuration(bundle.frameATimestampMs)} · Δ${String.format("%.1f", bundle.meanMotionPx)}px",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                    Text(
                        text = if (previewMode == PreviewMode.SPLIT) "Drag wipe" else previewMode.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                }
            }
        }

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(VoidBlack.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(32.dp),
                    color = ElectricCyan,
                    strokeWidth = 3.dp
                )
            }
        }
    }
}

@Composable
fun RenderProgressCard(
    progress: RenderProgress,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "progress_flow")
    val flowOffset by inf.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "flow_x"
    )
    val glowPulse by inf.animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    LiquidGlassPanel(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        tint = Color(0xC80A192A),
        accentGlow = AuroraCyan,
        borderWidth = 1.2.dp,
        animateSheen = true,
        contentPadding = 16.dp
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = progress.stage,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "${(progress.fraction * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricCyan
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Animated liquid glass progress meter with caustic shimmer & leading meniscus orb
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
            ) {
                val r = CornerRadius(size.height / 2f)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.12f),
                    cornerRadius = r
                )
                val fillW = (size.width * progress.fraction.coerceIn(0.02f, 1f))
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(AuroraCobalt, AuroraCyan, Color(0xFF7CF4FF))),
                    size = Size(fillW, size.height),
                    cornerRadius = r
                )
                clipRect(0f, 0f, fillW, size.height) {
                    val sx = fillW * flowOffset
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent),
                            startX = sx - 60f,
                            endX = sx + 60f
                        ),
                        size = Size(fillW, size.height),
                        cornerRadius = r
                    )
                }
                drawCircle(
                    color = Color.White.copy(alpha = glowPulse),
                    radius = size.height * 0.45f,
                    center = Offset((fillW - size.height * 0.5f).coerceAtLeast(size.height * 0.5f), size.height / 2f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "FRAME ${progress.currentFrame}/${progress.totalFrames} · ${String.format("%.1f", progress.renderSpeedFps)} fps",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val etaText = if (progress.etaMs > 0L) "ETA ${formatDuration(progress.etaMs)}" else "Estimating…"
                    Text(
                        text = "$etaText · ${progress.sceneCutsDetected} cuts · ${progress.outputWidth}×${progress.outputHeight}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("cancel_render_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cancel render",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Cancel",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
