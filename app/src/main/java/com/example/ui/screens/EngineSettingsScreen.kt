package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BitratePreset
import com.example.model.EncoderCapabilityInfo
import com.example.model.MotionPrecision
import com.example.model.OutputResolution
import com.example.model.RenderSettings
import com.example.model.VideoCodecOption
import com.example.ui.components.LiquidGlassPanel
import com.example.ui.components.SegmentedPillRow
import com.example.ui.components.StudioSectionCard
import com.example.ui.components.TelemetryPill
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.VoidBlack

@Composable
fun EngineSettingsScreen(
    settings: RenderSettings,
    capabilities: List<EncoderCapabilityInfo>,
    onUpdateSettings: ((RenderSettings) -> RenderSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(
                    text = "Engine & Encoder",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Interpolation backend status, export codec, and motion tuning",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            StudioSectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Interpolation Backends",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    BackendStatusRow(
                        title = "Bidirectional Optical Flow",
                        subtitle = "Pure on-device block-matching motion estimation, spatial median smoothing, and bilinear warping",
                        status = "ACTIVE",
                        active = true
                    )

                    BackendStatusRow(
                        title = "Linear Temporal Blend",
                        subtitle = "Direct weighted frame blending for fast exports with minimal CPU overhead",
                        status = "ACTIVE",
                        active = true
                    )

                    LiquidGlassPanel(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        tint = Color(0x88322208),
                        accentGlow = AmberSignal,
                        borderWidth = 1.dp,
                        contentPadding = 12.dp
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = null,
                                        tint = AmberSignal,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "RIFE v4.x Neural Model",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                TelemetryPill(
                                    text = "NOT BUNDLED",
                                    accent = AmberSignal,
                                    container = Color(0x991C1202)
                                )
                            }
                            Text(
                                text = "Neural RIFE inference requires bundling native ncnn/Vulkan or ONNX Runtime libraries plus trained flownet weights (.param/.bin or .onnx). To keep this build real and Play-compliant (no runtime code downloads), exports use the built-in Optical Flow engine instead of simulating RIFE.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            StudioSectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Output & Encoder",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Text("Max Resolution", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SegmentedPillRow(
                        items = OutputResolution.entries,
                        selected = settings.resolution,
                        onSelect = { res -> onUpdateSettings { it.copy(resolution = res) } },
                        label = { it.label },
                        tagPrefix = "resolution"
                    )

                    Text("Video Codec", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SegmentedPillRow(
                        items = VideoCodecOption.entries,
                        selected = settings.codec,
                        onSelect = { c -> onUpdateSettings { it.copy(codec = c) } },
                        label = { it.label },
                        badge = { if (it == VideoCodecOption.H265_HEVC) "Compact" else "Max compat" },
                        tagPrefix = "codec"
                    )

                    Text("Bitrate Profile", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SegmentedPillRow(
                        items = BitratePreset.entries,
                        selected = settings.bitratePreset,
                        onSelect = { b -> onUpdateSettings { it.copy(bitratePreset = b) } },
                        label = { it.label },
                        badge = { it.multiplierLabel },
                        tagPrefix = "bitrate"
                    )

                    Text("Optical Flow Precision", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SegmentedPillRow(
                        items = MotionPrecision.entries,
                        selected = settings.motionPrecision,
                        onSelect = { p -> onUpdateSettings { it.copy(motionPrecision = p) } },
                        label = { it.label },
                        badge = { "${it.blockSize}px" },
                        tagPrefix = "precision"
                    )
                }
            }

            StudioSectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToggleRow(
                        title = "Scene-cut detection",
                        subtitle = "Lock to nearest real frame across hard cuts to prevent warping",
                        checked = settings.sceneCutDetection,
                        onCheckedChange = { checked -> onUpdateSettings { it.copy(sceneCutDetection = checked) } },
                        testTag = "switch_scene_cut"
                    )

                    if (settings.sceneCutDetection) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Cut sensitivity threshold",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${(settings.sceneCutThreshold * 100).toInt()}% Δluma",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricCyan
                                )
                            }
                            Slider(
                                value = settings.sceneCutThreshold,
                                onValueChange = { v -> onUpdateSettings { it.copy(sceneCutThreshold = v) } },
                                valueRange = 0.12f..0.50f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = ElectricCyan,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                                ),
                                modifier = Modifier.testTag("slider_scene_cut_threshold")
                            )
                        }
                    }

                    ToggleRow(
                        title = "Preserve original audio",
                        subtitle = "Copies audio stream without re-encoding on 1.0× exports",
                        checked = settings.keepAudio,
                        onCheckedChange = { checked -> onUpdateSettings { it.copy(keepAudio = checked) } },
                        testTag = "switch_keep_audio"
                    )

                    ToggleRow(
                        title = "Auto-save to Gallery",
                        subtitle = "Also writes completed renders into Movies/FlowCut",
                        checked = settings.autoSaveToGallery,
                        onCheckedChange = { checked -> onUpdateSettings { it.copy(autoSaveToGallery = checked) } },
                        testTag = "switch_auto_save"
                    )
                }
            }

            StudioSectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Device Video Encoders",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (capabilities.isEmpty()) {
                        Text(
                            text = "No AVC/HEVC encoder capabilities reported.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        capabilities.take(6).forEach { cap ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0x660E182B))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cap.codecName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val fpsNote = buildString {
                                        append(cap.mimeType.substringAfter('/').uppercase())
                                        cap.maxFpsAt1080p?.let { append(" · 1080p@${it}fps") }
                                        cap.maxFpsAt720p?.let { append(" · 720p@${it}fps") }
                                    }
                                    Text(
                                        text = fpsNote,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TelemetryPill(
                                    text = if (cap.isHardware) "HW" else "SW",
                                    accent = if (cap.isHardware) SignalEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    container = if (cap.isHardware) Color(0x8808261C) else Color(0x88050912)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.navigationBarsPadding().height(92.dp))
        }
    }
}

@Composable
private fun BackendStatusRow(
    title: String,
    subtitle: String,
    status: String,
    active: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x660E182B))
            .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = if (active) SignalEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TelemetryPill(
                    text = status,
                    accent = SignalEmerald,
                    container = Color(0x8808261C)
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidBlack,
                checkedTrackColor = ElectricCyan,
                uncheckedThumbColor = Color.White.copy(alpha = 0.72f),
                uncheckedTrackColor = Color(0x880A101D)
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
