package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AuroraCobalt
import com.example.ui.theme.AuroraCyan
import com.example.ui.theme.AuroraTeal
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassDarkTint
import com.example.ui.theme.GlassRimLight
import com.example.ui.theme.GlassRimSoft
import com.example.ui.theme.VoidBlack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen animated liquid aurora mesh background that provides living
 * chromatic light behind every frosted glass surface without blurring text.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "liquid_aurora")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_phase"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aurora_pulse"
    )

    Box(modifier = modifier.fillMaxSize().background(VoidBlack)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle deep obsidian-navy base wash
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF050811),
                        Color(0xFF070B16),
                        Color(0xFF04060D)
                    )
                )
            )

            // Orb 1: Electric Cyan drifting near upper-left
            val c1 = Offset(
                x = w * (0.22f + 0.16f * cos(phase)),
                y = h * (0.18f + 0.10f * sin(phase * 1.1f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AuroraCyan.copy(alpha = 0.28f),
                        AuroraCyan.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = c1,
                    radius = w * 0.72f * pulse
                ),
                radius = w * 0.72f * pulse,
                center = c1
            )

            // Orb 2: Liquid Cobalt drifting near middle-right
            val c2 = Offset(
                x = w * (0.82f + 0.14f * sin(phase + 1.4f)),
                y = h * (0.44f + 0.14f * cos(phase * 0.9f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AuroraCobalt.copy(alpha = 0.30f),
                        AuroraCobalt.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = c2,
                    radius = w * 0.78f
                ),
                radius = w * 0.78f,
                center = c2
            )

            // Orb 3: Iridescent Violet drifting near lower-left / floating nav dock
            val c3 = Offset(
                x = w * (0.28f + 0.18f * cos(phase + 3.0f)),
                y = h * (0.82f + 0.09f * sin(phase * 1.2f + 0.8f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AuroraViolet.copy(alpha = 0.25f),
                        AuroraViolet.copy(alpha = 0.07f),
                        Color.Transparent
                    ),
                    center = c3,
                    radius = w * 0.68f * pulse
                ),
                radius = w * 0.68f * pulse,
                center = c3
            )

            // Orb 4: Crisp Aqua/Teal specular glint near bottom-right
            val c4 = Offset(
                x = w * (0.76f + 0.10f * sin(phase * 0.8f + 4.1f)),
                y = h * (0.86f + 0.08f * cos(phase + 2.2f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AuroraTeal.copy(alpha = 0.18f),
                        Color.Transparent
                    ),
                    center = c4,
                    radius = w * 0.52f
                ),
                radius = w * 0.52f,
                center = c4
            )
        }

        content()
    }
}

/**
 * Frosted curved liquid glass panel with translucent tint, diagonal specular sheen,
 * bright top-edge rim reflection, and optional gently shifting prismatic border.
 */
@Composable
fun LiquidGlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    tint: Color = GlassDarkTint,
    accentGlow: Color = ElectricCyan,
    borderWidth: Dp = 1.dp,
    animateSheen: Boolean = false,
    contentPadding: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val sheenOffset = if (animateSheen) {
        val inf = rememberInfiniteTransition(label = "glass_sheen")
        val v by inf.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sheen_pos"
        )
        v
    } else {
        0.2f
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(tint)
            .drawBehind {
                // Multi-stop translucent specular glass body reflection
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.11f),
                            Color.White.copy(alpha = 0.03f),
                            accentGlow.copy(alpha = 0.04f),
                            Color.White.copy(alpha = 0.06f)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height)
                    )
                )
                // Bright caustic lip highlight across upper glass curve
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.24f
                    )
                )
                if (animateSheen) {
                    val sx = size.width * sheenOffset
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.09f),
                                accentGlow.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            start = Offset(sx - size.width * 0.3f, 0f),
                            end = Offset(sx + size.width * 0.3f, size.height)
                        )
                    )
                }
            }
            .border(
                width = borderWidth,
                brush = Brush.linearGradient(
                    colors = listOf(
                        GlassRimLight.copy(alpha = 0.55f),
                        accentGlow.copy(alpha = 0.28f),
                        GlassRimSoft,
                        Color.White.copy(alpha = 0.28f)
                    ),
                    start = Offset.Zero,
                    end = Offset(600f, 600f)
                ),
                shape = shape
            )
            .padding(contentPadding),
        content = content
    )
}

/**
 * Tactile spring scale press animation for interactive liquid glass controls.
 */
fun Modifier.liquidPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 550f),
        label = "liquid_press_scale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Primary liquid cyan glass action button with animated diagonal specular shimmer sweep
 * and bouncy spring press feedback.
 */
@Composable
fun LiquidShimmerButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    cornerRadius: Dp = 18.dp,
    baseStartColor: Color = AuroraCyan,
    baseEndColor: Color = AuroraCobalt,
    contentColor: Color = VoidBlack,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val inf = rememberInfiniteTransition(label = "cta_shimmer")
    val sweep by inf.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "cta_sweep"
    )

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .liquidPressScale(interactionSource, pressedScale = 0.965f)
            .height(height)
            .clip(shape)
            .drawBehind {
                if (enabled) {
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(baseStartColor, Color(0xFF00C2FF), baseEndColor),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        ),
                        cornerRadius = CornerRadius(cornerRadius.toPx())
                    )
                    val sx = size.width * sweep
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.42f),
                                Color.Transparent
                            ),
                            start = Offset(sx - size.width * 0.25f, 0f),
                            end = Offset(sx + size.width * 0.25f, size.height)
                        ),
                        cornerRadius = CornerRadius(cornerRadius.toPx())
                    )
                    // Specular upper glass bevel highlight
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.48f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = size.height * 0.42f
                        ),
                        cornerRadius = CornerRadius(cornerRadius.toPx())
                    )
                } else {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.10f),
                        cornerRadius = CornerRadius(cornerRadius.toPx())
                    )
                }
            }
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = if (enabled) {
                        listOf(Color.White.copy(alpha = 0.72f), Color.White.copy(alpha = 0.18f))
                    } else {
                        listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.06f))
                    }
                ),
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * Floating pill-shaped liquid glass bottom navigation dock with a spring-animated
 * sliding caustic indicator bubble that smoothly glides between tabs.
 */
data class LiquidNavItem(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Int = 0
)

@Composable
fun FloatingLiquidNavDock(
    items: List<LiquidNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val currentSelected by androidx.compose.runtime.rememberUpdatedState(selectedIndex)
    val currentOnSelect by androidx.compose.runtime.rememberUpdatedState(onSelect)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassPanel(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .height(66.dp),
            shape = CircleShape,
            tint = Color(0xC209101E),
            accentGlow = AuroraCyan,
            borderWidth = 1.2.dp,
            animateSheen = true
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
            ) {
                val count = items.size.coerceAtLeast(1)
                val slotWidth = maxWidth / count
                val slotWidthPx = with(density) { slotWidth.toPx() }.coerceAtLeast(1f)
                val maxTravelPx = slotWidthPx * (count - 1)

                var isHolding by remember { androidx.compose.runtime.mutableStateOf(false) }
                var dragOffsetPx by remember { androidx.compose.runtime.mutableFloatStateOf(selectedIndex * slotWidthPx) }
                var lastHoverIndex by remember { androidx.compose.runtime.mutableIntStateOf(selectedIndex) }

                // Keep resting target synced when tab changes externally
                androidx.compose.runtime.LaunchedEffect(selectedIndex, slotWidthPx) {
                    if (!isHolding) {
                        dragOffsetPx = selectedIndex * slotWidthPx
                        lastHoverIndex = selectedIndex
                    }
                }

                // Spring-driven resting position + direct 1:1 tracking when holding/sliding
                val restOffsetPx by animateFloatAsState(
                    targetValue = selectedIndex.coerceIn(0, count - 1) * slotWidthPx,
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = 360f),
                    label = "nav_rest_x"
                )
                val liveOffsetPx = if (isHolding) dragOffsetPx else restOffsetPx

                // Liquid glass lens swells and brightens while held & dragged
                val lensScaleX by animateFloatAsState(
                    targetValue = if (isHolding) 1.09f else 1f,
                    animationSpec = spring(dampingRatio = 0.58f, stiffness = 420f),
                    label = "lens_scale_x"
                )
                val lensScaleY by animateFloatAsState(
                    targetValue = if (isHolding) 1.15f else 1f,
                    animationSpec = spring(dampingRatio = 0.58f, stiffness = 420f),
                    label = "lens_scale_y"
                )
                val lensGlowAlpha by animateFloatAsState(
                    targetValue = if (isHolding) 0.52f else 0.28f,
                    animationSpec = tween(160),
                    label = "lens_glow"
                )

                val gestureModifier = Modifier.pointerInput(count, slotWidthPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startTarget = ((down.position.x / slotWidthPx) - 0.5f) * slotWidthPx
                        val clampedStart = startTarget.coerceIn(0f, maxTravelPx)
                        isHolding = true
                        dragOffsetPx = clampedStart
                        val startIdx = (down.position.x / slotWidthPx).toInt().coerceIn(0, count - 1)
                        lastHoverIndex = startIdx
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)

                        var lastPointerX = down.position.x
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                // Released: snap to closest tab and commit selection
                                val finalIdx = ((dragOffsetPx / slotWidthPx) + 0.5f)
                                    .toInt()
                                    .coerceIn(0, count - 1)
                                isHolding = false
                                if (finalIdx != currentSelected) {
                                    currentOnSelect(finalIdx)
                                }
                                change.consume()
                                break
                            }
                            lastPointerX = change.position.x
                            val raw = lastPointerX - slotWidthPx * 0.5f
                            // Subtle rubber-band stretch past outer tabs
                            dragOffsetPx = when {
                                raw < 0f -> raw * 0.22f
                                raw > maxTravelPx -> maxTravelPx + (raw - maxTravelPx) * 0.22f
                                else -> raw
                            }
                            val hoverIdx = ((dragOffsetPx / slotWidthPx) + 0.5f)
                                .toInt()
                                .coerceIn(0, count - 1)
                            if (hoverIdx != lastHoverIndex) {
                                lastHoverIndex = hoverIdx
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            }
                            change.consume()
                        }
                        isHolding = false
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(gestureModifier)
                        .testTag("liquid_nav_dock_track")
                ) {
                    // Gliding liquid glass active lens bubble
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                translationX = liveOffsetPx
                                scaleX = lensScaleX
                                scaleY = lensScaleY
                            }
                            .width(slotWidth)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        AuroraCyan.copy(alpha = lensGlowAlpha),
                                        AuroraCobalt.copy(alpha = lensGlowAlpha * 0.85f)
                                    )
                                )
                            )
                            .border(
                                width = if (isHolding) 1.5.dp else 1.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (isHolding) 0.90f else 0.65f),
                                        AuroraCyan.copy(alpha = if (isHolding) 0.60f else 0.35f)
                                    )
                                ),
                                shape = CircleShape
                            )
                            .drawWithContent {
                                drawContent()
                                drawLine(
                                    brush = Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = if (isHolding) 0.82f else 0.55f),
                                            Color.Transparent
                                        )
                                    ),
                                    start = Offset(size.width * 0.18f, 2f),
                                    end = Offset(size.width * 0.82f, 2f),
                                    strokeWidth = if (isHolding) 3f else 2f
                                )
                            }
                    )

                    Row(modifier = Modifier.fillMaxSize()) {
                        items.forEachIndexed { idx, item ->
                            val lensCenterSlots = (liveOffsetPx / slotWidthPx)
                            val proximity = (1f - kotlin.math.abs(lensCenterSlots - idx)).coerceIn(0f, 1f)
                            val highlighted = proximity > 0.5f
                            val tint = androidx.compose.ui.graphics.lerp(
                                Color.White.copy(alpha = 0.62f),
                                AuroraCyan,
                                proximity
                            )
                            val itemScale by animateFloatAsState(
                                targetValue = if (isHolding && highlighted) 1.12f else 1f,
                                animationSpec = spring(dampingRatio = 0.62f, stiffness = 460f),
                                label = "nav_item_scale"
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .graphicsLayer {
                                        scaleX = itemScale
                                        scaleY = itemScale
                                    }
                                    .testTag("nav_tab_${item.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    if (item.badgeCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(
                                                    containerColor = AuroraCyan,
                                                    contentColor = VoidBlack
                                                ) {
                                                    Text(if (item.badgeCount > 99) "99+" else item.badgeCount.toString())
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (highlighted) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label,
                                                tint = tint,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (highlighted) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label,
                                            tint = tint,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                                        color = tint,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingLiquidNavRail(
    items: List<LiquidNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val currentSelected by androidx.compose.runtime.rememberUpdatedState(selectedIndex)
    val currentOnSelect by androidx.compose.runtime.rememberUpdatedState(onSelect)

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(start = 12.dp, top = 16.dp, bottom = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        val count = items.size.coerceAtLeast(1)
        val itemHeight = 60.dp
        val gap = 10.dp
        val stepDp = itemHeight + gap
        val stepPx = with(density) { stepDp.toPx() }.coerceAtLeast(1f)
        val maxTravelPx = stepPx * (count - 1)

        var isHolding by remember { androidx.compose.runtime.mutableStateOf(false) }
        var dragOffsetPx by remember { androidx.compose.runtime.mutableFloatStateOf(selectedIndex * stepPx) }
        var lastHoverIndex by remember { androidx.compose.runtime.mutableIntStateOf(selectedIndex) }

        androidx.compose.runtime.LaunchedEffect(selectedIndex, stepPx) {
            if (!isHolding) {
                dragOffsetPx = selectedIndex * stepPx
                lastHoverIndex = selectedIndex
            }
        }

        val restOffsetPx by animateFloatAsState(
            targetValue = selectedIndex.coerceIn(0, count - 1) * stepPx,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = 360f),
            label = "rail_rest_y"
        )
        val liveOffsetPx = if (isHolding) dragOffsetPx else restOffsetPx
        val lensScale by animateFloatAsState(
            targetValue = if (isHolding) 1.09f else 1f,
            animationSpec = spring(dampingRatio = 0.58f, stiffness = 420f),
            label = "rail_lens_scale"
        )

        LiquidGlassPanel(
            modifier = Modifier.width(84.dp),
            shape = RoundedCornerShape(32.dp),
            tint = Color(0xC209101E),
            accentGlow = AuroraCyan,
            borderWidth = 1.2.dp,
            animateSheen = true,
            contentPadding = 8.dp
        ) {
            Box(
                modifier = Modifier
                    .width(68.dp)
                    .height(itemHeight * count + gap * (count - 1))
                    .pointerInput(count, stepPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            isHolding = true
                            val startRaw = down.position.y - stepPx * 0.45f
                            dragOffsetPx = startRaw.coerceIn(0f, maxTravelPx)
                            lastHoverIndex = ((dragOffsetPx / stepPx) + 0.5f).toInt().coerceIn(0, count - 1)
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    val finalIdx = ((dragOffsetPx / stepPx) + 0.5f).toInt().coerceIn(0, count - 1)
                                    isHolding = false
                                    if (finalIdx != currentSelected) {
                                        currentOnSelect(finalIdx)
                                    }
                                    change.consume()
                                    break
                                }
                                val raw = change.position.y - stepPx * 0.45f
                                dragOffsetPx = when {
                                    raw < 0f -> raw * 0.22f
                                    raw > maxTravelPx -> maxTravelPx + (raw - maxTravelPx) * 0.22f
                                    else -> raw
                                }
                                val hoverIdx = ((dragOffsetPx / stepPx) + 0.5f).toInt().coerceIn(0, count - 1)
                                if (hoverIdx != lastHoverIndex) {
                                    lastHoverIndex = hoverIdx
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                }
                                change.consume()
                            }
                            isHolding = false
                        }
                    }
            ) {
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            translationY = liveOffsetPx
                            scaleX = lensScale
                            scaleY = lensScale
                        }
                        .size(width = 68.dp, height = itemHeight)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    AuroraCyan.copy(alpha = if (isHolding) 0.48f else 0.30f),
                                    AuroraCobalt.copy(alpha = if (isHolding) 0.38f else 0.22f)
                                )
                            )
                        )
                        .border(
                            1.dp,
                            Color.White.copy(alpha = if (isHolding) 0.85f else 0.48f),
                            RoundedCornerShape(22.dp)
                        )
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(gap),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    items.forEachIndexed { idx, item ->
                        val proximity = (1f - kotlin.math.abs((liveOffsetPx / stepPx) - idx)).coerceIn(0f, 1f)
                        val highlighted = proximity > 0.5f
                        val tint = androidx.compose.ui.graphics.lerp(
                            Color.White.copy(alpha = 0.65f),
                            AuroraCyan,
                            proximity
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 68.dp, height = itemHeight)
                                .testTag("rail_tab_${item.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = if (highlighted) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label,
                                    tint = tint,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                                    color = tint,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
