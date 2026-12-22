package com.example.ui.screens

import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.RenderJobEntity
import com.example.model.formatBytes
import com.example.model.formatDuration
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.LiquidGlassPanel
import com.example.ui.components.LiquidShimmerButton
import com.example.ui.components.TelemetryPill
import com.example.ui.components.liquidPressScale
import com.example.ui.theme.AuroraCyan
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassDarkTint
import com.example.ui.theme.GlassRimLight
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay

@Composable
fun VideoPlayerScreen(
    job: RenderJobEntity,
    onBack: () -> Unit,
    onSaveToGallery: () -> Unit,
    onShare: () -> Unit
) {
    BackHandler(onBack = onBack)

    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf(job.durationMs.toInt().coerceAtLeast(1)) }
    var positionMs by remember { mutableIntStateOf(0) }
    var playbackRate by remember { mutableFloatStateOf(1.0f) }

    val aspectRatio = remember(job.width, job.height) {
        if (job.width > 0 && job.height > 0) {
            (job.width.toFloat() / job.height.toFloat()).coerceIn(0.55f, 2.2f)
        } else 16f / 9f
    }

    LaunchedEffect(isPrepared, isPlaying) {
        while (isPrepared && isPlaying) {
            val mp = mediaPlayer
            if (mp != null) {
                runCatching { positionMs = mp.currentPosition }
            }
            delay(60L)
        }
    }

    LaunchedEffect(playbackRate, isPrepared) {
        if (!isPrepared) return@LaunchedEffect
        val mp = mediaPlayer ?: return@LaunchedEffect
        runCatching {
            val params = PlaybackParams().setSpeed(playbackRate)
            mp.playbackParams = params
            if (!isPlaying) mp.pause()
        }
    }

    DisposableEffect(job.outputFilePath) {
        onDispose {
            runCatching { mediaPlayer?.stop() }
            runCatching { mediaPlayer?.release() }
            mediaPlayer = null
        }
    }

    LiquidGlassBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            LiquidGlassPanel(
                shape = CircleShape,
                tint = Color(0x9E0B1323),
                accentGlow = AuroraCyan,
                borderWidth = 1.dp,
                contentPadding = 4.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("player_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = job.sourceName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${job.targetFps} fps · ${job.width}×${job.height} · ${formatBytes(job.fileSizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                    TelemetryPill(job.engineShortLabel, accent = ElectricCyan, container = Color(0xAA062634))
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspectRatio)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xDD04070F))
                        .border(
                            width = 1.2.dp,
                            brush = Brush.linearGradient(
                                listOf(GlassRimLight.copy(alpha = 0.55f), AuroraCyan.copy(alpha = 0.35f), Color.White.copy(alpha = 0.14f))
                            ),
                            shape = RoundedCornerShape(22.dp)
                        )
                        .clickable {
                            val mp = mediaPlayer ?: return@clickable
                            if (!isPrepared) return@clickable
                            if (isPlaying) {
                                runCatching { mp.pause() }
                                isPlaying = false
                            } else {
                                runCatching { mp.start() }
                                isPlaying = true
                            }
                        }
                ) {
                    AndroidView(
                        factory = { ctx ->
                            TextureView(ctx).apply {
                                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                    override fun onSurfaceTextureAvailable(
                                        surfaceTexture: SurfaceTexture,
                                        width: Int,
                                        height: Int
                                    ) {
                                        val mp = MediaPlayer()
                                        runCatching {
                                            mp.setDataSource(job.outputFilePath)
                                            mp.setSurface(Surface(surfaceTexture))
                                            mp.isLooping = true
                                            mp.setOnPreparedListener { ready ->
                                                durationMs = ready.duration.coerceAtLeast(1)
                                                isPrepared = true
                                                ready.start()
                                                isPlaying = true
                                            }
                                            mp.prepareAsync()
                                            mediaPlayer = mp
                                        }
                                    }

                                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit
                                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                        runCatching { mediaPlayer?.release() }
                                        mediaPlayer = null
                                        return true
                                    }

                                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            LiquidGlassPanel(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                tint = GlassDarkTint,
                accentGlow = AuroraCyan,
                borderWidth = 1.1.dp,
                animateSheen = true,
                contentPadding = 16.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column {
                        Slider(
                            value = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                            onValueChange = { fraction ->
                                val target = (fraction * durationMs).toInt()
                                positionMs = target
                                runCatching { mediaPlayer?.seekTo(target) }
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = ElectricCyan,
                                inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                            ),
                            modifier = Modifier.testTag("player_scrubber")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(formatDuration(positionMs.toLong()), style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                            Text(formatDuration(durationMs.toLong()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val playInteraction = remember { MutableInteractionSource() }
                        LiquidShimmerButton(
                            onClick = {
                                val mp = mediaPlayer ?: return@LiquidShimmerButton
                                if (!isPrepared) return@LiquidShimmerButton
                                if (isPlaying) {
                                    runCatching { mp.pause() }
                                    isPlaying = false
                                } else {
                                    runCatching { mp.start() }
                                    isPlaying = true
                                }
                            },
                            height = 52.dp,
                            cornerRadius = 26.dp,
                            modifier = Modifier
                                .width(52.dp)
                                .liquidPressScale(playInteraction, 0.92f)
                                .testTag("player_play_pause")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = VoidBlack
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1.0f to "1×", 0.5f to "0.5×", 0.25f to "0.25×").forEach { (rate, label) ->
                                val active = playbackRate == rate
                                val interaction = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .liquidPressScale(interaction, 0.93f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) Color(0xB3092F42) else Color(0x66060B15))
                                        .border(
                                            1.dp,
                                            if (active) ElectricCyan else Color.White.copy(alpha = 0.16f),
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable(
                                            interactionSource = interaction,
                                            indication = null
                                        ) { playbackRate = rate }
                                        .padding(horizontal = 14.dp, vertical = 14.dp)
                                        .testTag("player_speed_$label")
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidShimmerButton(
                            onClick = onSaveToGallery,
                            enabled = job.galleryUri == null,
                            height = 48.dp,
                            cornerRadius = 14.dp,
                            baseStartColor = if (job.galleryUri != null) SignalEmerald else AuroraCyan,
                            baseEndColor = if (job.galleryUri != null) Color(0xFF059669) else Color(0xFF2979FF),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("player_save_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (job.galleryUri != null) Icons.Rounded.DownloadDone else Icons.Rounded.SaveAlt,
                                    contentDescription = null,
                                    tint = if (job.galleryUri != null) Color.White else VoidBlack,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (job.galleryUri != null) "In Gallery" else "Save MP4",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (job.galleryUri != null) Color.White else VoidBlack
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onShare,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("player_share_button"),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }
    }
}
