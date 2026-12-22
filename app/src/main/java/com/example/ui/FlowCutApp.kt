package com.example.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesomeMotion
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.RenderJobEntity
import com.example.model.AppTab
import com.example.ui.components.FloatingLiquidNavDock
import com.example.ui.components.FloatingLiquidNavRail
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.LiquidNavItem
import com.example.ui.screens.EngineSettingsScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.VideoPlayerScreen
import java.io.File

@Composable
fun FlowCutApp(
    studioViewModel: StudioViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by studioViewModel.uiState.collectAsStateWithLifecycle()
    val history by studioViewModel.renderHistory.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            studioViewModel.onClipPicked(uri)
        }
    }

    LaunchedEffect(Unit) {
        studioViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val openPicker = {
        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
    }

    val activePlayer = state.activePlayerJob
    if (activePlayer != null) {
        VideoPlayerScreen(
            job = activePlayer,
            onBack = studioViewModel::closePlayer,
            onSaveToGallery = { studioViewModel.saveJobToGallery(activePlayer) },
            onShare = { shareExportedClip(context, activePlayer) }
        )
        return
    }

    val navItems = remember(history.size) {
        listOf(
            LiquidNavItem(
                id = AppTab.STUDIO.name.lowercase(),
                label = AppTab.STUDIO.label,
                selectedIcon = Icons.Rounded.AutoAwesomeMotion,
                unselectedIcon = Icons.Outlined.AutoAwesomeMotion
            ),
            LiquidNavItem(
                id = AppTab.LIBRARY.name.lowercase(),
                label = AppTab.LIBRARY.label,
                selectedIcon = Icons.Rounded.VideoLibrary,
                unselectedIcon = Icons.Outlined.VideoLibrary,
                badgeCount = history.size
            ),
            LiquidNavItem(
                id = AppTab.ENGINE.name.lowercase(),
                label = AppTab.ENGINE.label,
                selectedIcon = Icons.Rounded.Tune,
                unselectedIcon = Icons.Outlined.Tune
            )
        )
    }
    val selectedIndex = AppTab.entries.indexOf(state.activeTab).coerceAtLeast(0)

    LiquidGlassBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = if (useRail) 12.dp else 86.dp)
                    )
                }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                top = innerPadding.calculateTopPadding(),
                                bottom = if (useRail) innerPadding.calculateBottomPadding() else 0.dp
                            )
                    ) {
                        if (useRail) {
                            FloatingLiquidNavRail(
                                items = navItems,
                                selectedIndex = selectedIndex,
                                onSelect = { idx -> studioViewModel.selectTab(AppTab.entries[idx]) },
                                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            androidx.compose.animation.AnimatedContent(
                                targetState = state.activeTab,
                                transitionSpec = {
                                    val forward = targetState.ordinal >= initialState.ordinal
                                    val slideSpec = androidx.compose.animation.core.spring<androidx.compose.ui.unit.IntOffset>(
                                        dampingRatio = 0.80f,
                                        stiffness = 380f
                                    )
                                    val fadeSpec = androidx.compose.animation.core.tween<Float>(200)
                                    if (forward) {
                                        (androidx.compose.animation.slideInHorizontally(slideSpec) { it / 3 } +
                                            androidx.compose.animation.fadeIn(fadeSpec)) togetherWith
                                            (androidx.compose.animation.slideOutHorizontally(slideSpec) { -it / 4 } +
                                                androidx.compose.animation.fadeOut(fadeSpec))
                                    } else {
                                        (androidx.compose.animation.slideInHorizontally(slideSpec) { -it / 3 } +
                                            androidx.compose.animation.fadeIn(fadeSpec)) togetherWith
                                            (androidx.compose.animation.slideOutHorizontally(slideSpec) { it / 4 } +
                                                androidx.compose.animation.fadeOut(fadeSpec))
                                    }
                                },
                                label = "tab_slide"
                            ) { tab ->
                                when (tab) {
                                    AppTab.STUDIO -> StudioScreen(
                                        state = state,
                                        onPickVideo = openPicker,
                                        onGenerateTestClip = studioViewModel::generateCalibrationClip,
                                        onClearClip = studioViewModel::clearSelectedClip,
                                        onPreviewPositionChange = studioViewModel::updatePreviewPosition,
                                        onPreviewModeChange = studioViewModel::setPreviewMode,
                                        onSplitChange = studioViewModel::setSplitFraction,
                                        onToggleVectors = studioViewModel::toggleFlowVectors,
                                        onUpdateSettings = studioViewModel::updateSettings,
                                        onStartRender = studioViewModel::startRender,
                                        onCancelRender = studioViewModel::cancelRender,
                                        onOpenCompletedJob = studioViewModel::openPlayer,
                                        onSaveCompletedToGallery = studioViewModel::saveJobToGallery,
                                        onOpenEngineTab = { studioViewModel.selectTab(AppTab.ENGINE) }
                                    )

                                    AppTab.LIBRARY -> LibraryScreen(
                                        jobs = history,
                                        onPlay = studioViewModel::openPlayer,
                                        onSaveToGallery = studioViewModel::saveJobToGallery,
                                        onShare = { shareExportedClip(context, it) },
                                        onDelete = studioViewModel::deleteJob,
                                        onGoToStudio = { studioViewModel.selectTab(AppTab.STUDIO) }
                                    )

                                    AppTab.ENGINE -> EngineSettingsScreen(
                                        settings = state.settings,
                                        capabilities = state.encoderCapabilities,
                                        onUpdateSettings = studioViewModel::updateSettings
                                    )
                                }
                            }
                        }
                    }

                    if (!useRail) {
                        FloatingLiquidNavDock(
                            items = navItems,
                            selectedIndex = selectedIndex,
                            onSelect = { idx -> studioViewModel.selectTab(AppTab.entries[idx]) },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }
}

private fun shareExportedClip(context: Context, job: RenderJobEntity) {
    val file = File(job.outputFilePath)
    if (!file.exists()) return
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TITLE, "${job.sourceName} (${job.targetFps} fps)")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share ${job.targetFps} fps video"))
}
