package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.RenderJobEntity
import com.example.model.ClipMetadata
import com.example.model.InterpolationEngine
import com.example.model.PreviewMode
import com.example.model.RenderSettings
import com.example.model.SpeedPreset
import com.example.model.TargetFps
import com.example.model.formatBytes
import com.example.model.formatDuration
import com.example.model.formatFps
import com.example.ui.StudioUiState
import com.example.ui.components.FrameComparisonStage
import com.example.ui.components.LiquidGlassPanel
import com.example.ui.components.LiquidShimmerButton
import com.example.ui.components.RenderProgressCard
import com.example.ui.components.SegmentedPillRow
import com.example.ui.components.StudioSectionCard
import com.example.ui.components.TelemetryPill
import com.example.ui.components.liquidPressScale
import com.example.ui.theme.AuroraCobalt
import com.example.ui.theme.AuroraCyan
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanContainer
import com.example.ui.theme.GlassRimLight
import com.example.ui.theme.HairlineStroke
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.VoidBlack

@Composable
fun StudioScreen(
    state: StudioUiState,
    onPickVideo: () -> Unit,
    onGenerateTestClip: () -> Unit,
    onClearClip: () -> Unit,
    onPreviewPositionChange: (Float) -> Unit,
    onPreviewModeChange: (PreviewMode) -> Unit,
    onSplitChange: (Float) -> Unit,
    onToggleVectors: () -> Unit,
    onUpdateSettings: ((RenderSettings) -> RenderSettings) -> Unit,
    onStartRender: () -> Unit,
    onCancelRender: () -> Unit,
    onOpenCompletedJob: (RenderJobEntity) -> Unit,
    onSaveCompletedToGallery: (RenderJobEntity) -> Unit,
    onOpenEngineTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StudioHeader(
                targetFps = state.settings.targetFps.fps,
                engineLabel = state.settings.engine.shortLabel,
                onOpenEngineTab = onOpenEngineTab
            )

            val clip = state.selectedClip
            if (clip == null) {
                EmptyHeroImportCard(
                    isLoading = state.isLoadingClip,
                    isGeneratingTest = state.isGeneratingTestClip,
                    onPickVideo = onPickVideo,
                    onGenerateTestClip = onGenerateTestClip
                )
            } else {
                LoadedClipCard(
                    clip = clip,
                    state = state,
                    onPickAnother = onPickVideo,
                    onClearClip = onClearClip,
                    onPreviewPositionChange = onPreviewPositionChange,
                    onPreviewModeChange = onPreviewModeChange,
                    onSplitChange = onSplitChange,
                    onToggleVectors = onToggleVectors
                )
            }

            StudioSectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                                text = "Target Frame Rate",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (clip != null) {
                            TelemetryPill(
                                text = state.settings.fpsMultiplierLabel(clip.sourceFps) + " FRAMES",
                                accent = ElectricCyan,
                                container = Color(0xAA062634)
                            )
                        }
                    }

                    SegmentedPillRow(
                        items = TargetFps.entries,
                        selected = state.settings.targetFps,
                        onSelect = { fps -> onUpdateSettings { it.copy(targetFps = fps) } },
                        label = { "${it.label} fps" },
                        badge = { fps ->
                            when (fps) {
                                TargetFps.FPS_60 -> "SMOOTH"
                                TargetFps.FPS_120 -> "ULTRA"
                                else -> null
                            }
                        },
                        tagPrefix = "target_fps"
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SlowMotionVideo,
                            contentDescription = null,
                            tint = CobaltBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Playback Speed",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    SegmentedPillRow(
                        items = SpeedPreset.entries,
                        selected = state.settings.speedPreset,
                        onSelect = { sp -> onUpdateSettings { it.copy(speedPreset = sp) } },
                        label = { it.label },
                        badge = { it.detail },
                        tagPrefix = "speed_preset"
                    )

                    if (state.settings.speedPreset != SpeedPreset.REAL_TIME && clip?.hasAudio == true) {
                        Text(
                            text = "Slow-motion exports mute original audio to keep frame timing exact.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            StudioSectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                imageVector = Icons.Rounded.Timeline,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Interpolation Engine",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "RIFE status",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenEngineTab() }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }

                    InterpolationEngine.entries.forEachIndexed { idx, engine ->
                        val selected = state.settings.engine == engine
                        val interaction = remember { MutableInteractionSource() }
                        LiquidGlassPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidPressScale(interaction, 0.975f)
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null
                                ) { onUpdateSettings { it.copy(engine = engine) } }
                                .testTag("engine_option_$idx"),
                            shape = RoundedCornerShape(16.dp),
                            tint = if (selected) Color(0x9E08293A) else Color(0x700D1524),
                            accentGlow = if (selected) AuroraCyan else Color.White,
                            borderWidth = if (selected) 1.3.dp else 0.9.dp,
                            contentPadding = 12.dp
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = if (selected) 5.dp else 2.dp,
                                            color = if (selected) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                            shape = CircleShape
                                        )
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = engine.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        TelemetryPill(
                                            text = engine.badge,
                                            accent = if (selected) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                            container = Color(0x88040812)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = engine.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = state.isRendering,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                RenderProgressCard(
                    progress = state.renderProgress,
                    onCancel = onCancelRender
                )
            }

            AnimatedVisibility(
                visible = !state.isRendering && state.lastCompletedJob != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                state.lastCompletedJob?.let { completed ->
                    LiquidGlassPanel(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        tint = Color(0xAA08261E),
                        accentGlow = SignalEmerald,
                        borderWidth = 1.2.dp,
                        animateSheen = true,
                        contentPadding = 14.dp
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = SignalEmerald,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Ready: ${completed.targetFps} fps · ${completed.width}×${completed.height} · ${formatBytes(completed.fileSizeBytes)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SignalEmerald
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { onOpenCompletedJob(completed) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("play_completed_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SignalEmerald,
                                        contentColor = VoidBlack
                                    )
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Play Clip")
                                }
                                OutlinedButton(
                                    onClick = { onSaveCompletedToGallery(completed) },
                                    enabled = completed.galleryUri == null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("save_completed_button"),
                                    border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.65f))
                                ) {
                                    Text(
                                        text = if (completed.galleryUri != null) "Saved" else "Save to Gallery",
                                        color = SignalEmerald
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (clip != null) {
                val (outW, outH) = state.settings.computeOutputDimensions(clip.width, clip.height)
                val estFrames = state.settings.estimateOutputFrames(clip)
                val estDuration = state.settings.estimateOutputDurationMs(clip)
                val estBytes = state.settings.estimateOutputBytes(clip)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TelemetryPill("${outW}×${outH}", accent = ElectricCyan)
                    TelemetryPill(state.settings.codec.shortLabel)
                    TelemetryPill("$estFrames frames")
                    TelemetryPill(formatDuration(estDuration))
                    TelemetryPill("~${formatBytes(estBytes)}")
                }
            }

            LiquidShimmerButton(
                onClick = {
                    if (clip == null) onPickVideo() else onStartRender()
                },
                enabled = !state.isRendering && !state.isLoadingClip,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("primary_export_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (state.isRendering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = ElectricCyan,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Rendering ${state.settings.targetFps.fps} FPS…",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    } else {
                        Icon(
                            imageVector = if (clip == null) Icons.Rounded.VideoLibrary else Icons.Rounded.HighQuality,
                            contentDescription = null,
                            tint = VoidBlack,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (clip == null) {
                                "Import Clip to Interpolate"
                            } else {
                                "Export ${state.settings.targetFps.fps} FPS MP4"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = VoidBlack
                        )
                    }
                }
            }

            // Clearance for floating liquid glass dock + gesture bar
            Spacer(modifier = Modifier.navigationBarsPadding().height(92.dp))
        }
    }
}

@Composable
private fun StudioHeader(
    targetFps: Int,
    engineLabel: String,
    onOpenEngineTab: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "FlowCut",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.horizontalGradient(listOf(AuroraCyan, AuroraCobalt)))
                        .border(0.8.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${targetFps} FPS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = VoidBlack
                    )
                }
            }
            Text(
                text = "Liquid frame interpolation studio",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val interaction = remember { MutableInteractionSource() }
        LiquidGlassPanel(
            modifier = Modifier
                .liquidPressScale(interaction, 0.94f)
                .clickable(
                    interactionSource = interaction,
                    indication = null
                ) { onOpenEngineTab() }
                .testTag("header_engine_badge"),
            shape = CircleShape,
            tint = Color(0x9E0D1628),
            accentGlow = SignalEmerald,
            borderWidth = 1.dp,
            contentPadding = 0.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(SignalEmerald)
                )
                Text(
                    text = engineLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun EmptyHeroImportCard(
    isLoading: Boolean,
    isGeneratingTest: Boolean,
    onPickVideo: () -> Unit,
    onGenerateTestClip: () -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    listOf(GlassRimLight.copy(alpha = 0.65f), AuroraCyan.copy(alpha = 0.35f), Color.White.copy(alpha = 0.16f))
                ),
                shape = shape
            )
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_studio_banner_1797934109882),
            contentDescription = "High-speed motion interpolation preview artwork",
            modifier = Modifier
                .fillMaxWidth()
                .height(262.dp),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(262.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            VoidBlack.copy(alpha = 0.18f),
                            VoidBlack.copy(alpha = 0.50f),
                            Color(0xE8050A14)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(262.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TelemetryPill("24/30 → 60/120 FPS", accent = ElectricCyan, container = Color(0x99061626))
                TelemetryPill("ON-DEVICE", accent = SignalEmerald, container = Color(0x9906241C))
            }

            // Floating frosted liquid glass caption dock inside the hero frame
            LiquidGlassPanel(
                shape = RoundedCornerShape(20.dp),
                tint = Color(0x88081120),
                accentGlow = AuroraCyan,
                borderWidth = 1.dp,
                contentPadding = 14.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Silky 60 & 120 fps motion",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Text(
                            text = "Preview real optical-flow mid-frames with split wipe before exporting MP4.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.84f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidShimmerButton(
                            onClick = onPickVideo,
                            enabled = !isLoading && !isGeneratingTest,
                            height = 48.dp,
                            cornerRadius = 14.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_clip_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = VoidBlack, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = VoidBlack, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Import Clip", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = VoidBlack, maxLines = 1)
                                }
                            }
                        }

                        val testInteraction = remember { MutableInteractionSource() }
                        LiquidGlassPanel(
                            modifier = Modifier
                                .height(48.dp)
                                .liquidPressScale(testInteraction, 0.94f)
                                .clickable(
                                    interactionSource = testInteraction,
                                    indication = null,
                                    enabled = !isLoading && !isGeneratingTest,
                                    onClick = onGenerateTestClip
                                )
                                .testTag("generate_test_clip_button"),
                            shape = RoundedCornerShape(14.dp),
                            tint = Color(0x99081E2E),
                            accentGlow = AuroraCyan,
                            borderWidth = 1.dp,
                            contentPadding = 0.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isGeneratingTest) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = ElectricCyan, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.Science, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                                    Text("24 fps Test", style = MaterialTheme.typography.labelLarge, color = ElectricCyan, maxLines = 1)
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
private fun LoadedClipCard(
    clip: ClipMetadata,
    state: StudioUiState,
    onPickAnother: () -> Unit,
    onClearClip: () -> Unit,
    onPreviewPositionChange: (Float) -> Unit,
    onPreviewModeChange: (PreviewMode) -> Unit,
    onSplitChange: (Float) -> Unit,
    onToggleVectors: () -> Unit
) {
    StudioSectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = clip.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${clip.width}×${clip.height} · ${formatFps(clip.sourceFps)} · ${formatDuration(clip.durationMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Change",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !state.isRendering) { onPickAnother() }
                            .padding(horizontal = 10.dp, vertical = 14.dp)
                    )
                    IconButton(
                        onClick = onClearClip,
                        enabled = !state.isRendering,
                        modifier = Modifier.testTag("clear_clip_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove selected clip",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            FrameComparisonStage(
                bundle = state.previewBundle,
                aspectRatio = clip.aspectRatio,
                previewMode = state.previewMode,
                splitFraction = state.splitFraction,
                showFlowVectors = state.showFlowVectors,
                isLoading = state.isLoadingPreview,
                sourceLabel = "SRC ${formatFps(clip.sourceFps)}",
                targetLabel = "${state.settings.engine.shortLabel.uppercase()} ${state.settings.targetFps.fps}",
                onSplitChange = onSplitChange
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PreviewMode.entries.forEach { mode ->
                    val selected = state.previewMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onPreviewModeChange(mode) },
                        label = { Text(mode.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color(0x660B1322),
                            selectedContainerColor = Color(0xB3092D3F),
                            selectedLabelColor = ElectricCyan
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = Color.White.copy(alpha = 0.16f),
                            selectedBorderColor = ElectricCyan
                        ),
                        modifier = Modifier.testTag("preview_mode_${mode.name.lowercase()}")
                    )
                }
                FilterChip(
                    selected = state.showFlowVectors,
                    onClick = onToggleVectors,
                    label = { Text("Flow Vectors") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color(0x660B1322),
                        selectedContainerColor = Color(0xB3092D3F),
                        selectedLabelColor = ElectricCyan
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = state.showFlowVectors,
                        borderColor = Color.White.copy(alpha = 0.16f),
                        selectedBorderColor = ElectricCyan
                    ),
                    modifier = Modifier.testTag("toggle_flow_vectors_chip")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "PREVIEW FRAME SCRUBBER",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${formatDuration((state.previewPosition * clip.durationMs).toLong())} / ${formatDuration(clip.durationMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                }
                Slider(
                    value = state.previewPosition,
                    onValueChange = onPreviewPositionChange,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = ElectricCyan,
                        inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier.testTag("preview_scrubber_slider")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TelemetryPill("${clip.frameCount} src frames")
                if (clip.sizeBytes > 0L) TelemetryPill(formatBytes(clip.sizeBytes))
                TelemetryPill(clip.codecMime.substringAfter('/').uppercase())
                if (clip.hasAudio) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x8808241C))
                            .border(0.9.dp, SignalEmerald.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = SignalEmerald,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "AUDIO",
                            style = MaterialTheme.typography.labelMedium,
                            color = SignalEmerald
                        )
                    }
                }
                if (clip.isTestPattern) {
                    TelemetryPill("TEST PATTERN", accent = ElectricCyan, container = ElectricCyanContainer)
                }
            }
        }
    }
}
