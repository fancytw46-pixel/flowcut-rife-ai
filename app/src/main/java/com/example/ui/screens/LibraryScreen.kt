package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.RenderJobEntity
import com.example.model.formatBytes
import com.example.model.formatDuration
import com.example.model.formatFps
import com.example.ui.components.LiquidGlassPanel
import com.example.ui.components.LiquidShimmerButton
import com.example.ui.components.TelemetryPill
import com.example.ui.components.liquidPressScale
import com.example.ui.theme.AuroraCyan
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassDarkTint
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun LibraryScreen(
    jobs: List<RenderJobEntity>,
    onPlay: (RenderJobEntity) -> Unit,
    onSaveToGallery: (RenderJobEntity) -> Unit,
    onShare: (RenderJobEntity) -> Unit,
    onDelete: (RenderJobEntity) -> Unit,
    onGoToStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingDelete by remember { mutableStateOf<RenderJobEntity?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        if (jobs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassPanel(
                    shape = RoundedCornerShape(28.dp),
                    tint = GlassDarkTint,
                    accentGlow = AuroraCyan,
                    borderWidth = 1.1.dp,
                    animateSheen = true,
                    contentPadding = 28.dp
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(74.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(AuroraCyan.copy(alpha = 0.22f), Color.White.copy(alpha = 0.08f))
                                    )
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(22.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VideoLibrary,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No exported clips yet",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Interpolated 60 and 120 fps MP4 renders will appear here for playback, gallery export, and sharing.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(22.dp))
                        LiquidShimmerButton(
                            onClick = onGoToStudio,
                            height = 48.dp,
                            cornerRadius = 14.dp,
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .testTag("library_go_studio_button")
                        ) {
                            Text(
                                text = "Open Studio",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = VoidBlack
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(modifier = Modifier.padding(bottom = 4.dp)) {
                        Text(
                            text = "Exports",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${jobs.size} rendered ${if (jobs.size == 1) "clip" else "clips"} stored locally",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(jobs, key = { it.id }) { job ->
                    ExportJobCard(
                        job = job,
                        onPlay = { onPlay(job) },
                        onSaveToGallery = { onSaveToGallery(job) },
                        onShare = { onShare(job) },
                        onDeleteRequest = { pendingDelete = job }
                    )
                }

                item {
                    Spacer(modifier = Modifier.navigationBarsPadding())
                }
            }
        }
    }

    pendingDelete?.let { job ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = SurfaceCard.copy(alpha = 0.96f),
            title = { Text("Delete exported clip?") },
            text = {
                Text(
                    text = "This removes \"${job.sourceName}\" (${job.targetFps} fps) and its local MP4 file from app storage.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(job)
                        pendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_button")
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ExportJobCard(
    job: RenderJobEntity,
    onPlay: () -> Unit,
    onSaveToGallery: () -> Unit,
    onShare: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val thumb by produceState<ImageBitmap?>(initialValue = null, job.thumbnailPath) {
        value = withContext(Dispatchers.IO) {
            val path = job.thumbnailPath ?: return@withContext null
            val f = File(path)
            if (!f.exists()) return@withContext null
            runCatching { BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() }.getOrNull()
        }
    }
    val interaction = remember { MutableInteractionSource() }

    LiquidGlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .liquidPressScale(interaction, 0.98f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onPlay
            )
            .testTag("export_card_${job.id}"),
        shape = RoundedCornerShape(22.dp),
        tint = GlassDarkTint,
        accentGlow = AuroraCyan,
        borderWidth = 1.dp,
        contentPadding = 12.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 106.dp, height = 68.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(VoidBlack)
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = thumb
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "Thumbnail for ${job.sourceName}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(0xAA081322))
                            .border(1.dp, Color.White.copy(alpha = 0.72f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play clip",
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = job.sourceName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatFps(job.sourceFps)} → ${job.targetFps} fps · ${job.width}×${job.height}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                    Text(
                        text = "${formatDuration(job.durationMs)} · ${formatBytes(job.fileSizeBytes)} · ${job.outputFrameCount} f",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TelemetryPill(job.engineShortLabel, accent = ElectricCyan, container = Color(0xAA062634))
                TelemetryPill(job.codecLabel)
                if (job.speedFactor != 1.0) TelemetryPill("${job.speedFactor}× SPEED")
                if (job.sceneCutsDetected > 0) TelemetryPill("${job.sceneCutsDetected} CUTS")
                TelemetryPill("${String.format("%.1f", job.renderElapsedMs / 1000.0)}s render")
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x55FFFFFF).copy(alpha = 0.06f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPlay, modifier = Modifier.testTag("play_job_${job.id}")) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = ElectricCyan)
                    }
                    IconButton(
                        onClick = onSaveToGallery,
                        enabled = job.galleryUri == null,
                        modifier = Modifier.testTag("save_job_${job.id}")
                    ) {
                        Icon(
                            imageVector = if (job.galleryUri != null) Icons.Rounded.DownloadDone else Icons.Rounded.SaveAlt,
                            contentDescription = if (job.galleryUri != null) "Saved to gallery" else "Save to gallery",
                            tint = if (job.galleryUri != null) SignalEmerald else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = onShare, modifier = Modifier.testTag("share_job_${job.id}")) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share clip", tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
                IconButton(onClick = onDeleteRequest, modifier = Modifier.testTag("delete_job_${job.id}")) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete clip",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
