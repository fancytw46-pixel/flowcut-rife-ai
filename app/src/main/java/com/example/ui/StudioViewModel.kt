package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.EnginePreferences
import com.example.data.RenderJobEntity
import com.example.data.RenderJobRepository
import com.example.engine.GalleryExporter
import com.example.engine.TestPatternGenerator
import com.example.engine.VideoMetadataInspector
import com.example.engine.VideoRenderPipeline
import com.example.model.AppTab
import com.example.model.ClipMetadata
import com.example.model.EncoderCapabilityInfo
import com.example.model.PreviewFrameBundle
import com.example.model.PreviewMode
import com.example.model.RenderProgress
import com.example.model.RenderSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class StudioUiState(
    val activeTab: AppTab = AppTab.STUDIO,
    val selectedClip: ClipMetadata? = null,
    val isLoadingClip: Boolean = false,
    val isGeneratingTestClip: Boolean = false,
    val previewBundle: PreviewFrameBundle? = null,
    val isLoadingPreview: Boolean = false,
    val previewPosition: Float = 0.25f,
    val previewMode: PreviewMode = PreviewMode.SPLIT,
    val splitFraction: Float = 0.5f,
    val showFlowVectors: Boolean = true,
    val settings: RenderSettings = RenderSettings(),
    val isRendering: Boolean = false,
    val renderProgress: RenderProgress = RenderProgress(),
    val lastCompletedJob: RenderJobEntity? = null,
    val activePlayerJob: RenderJobEntity? = null,
    val encoderCapabilities: List<EncoderCapabilityInfo> = emptyList(),
    val errorMessage: String? = null
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = RenderJobRepository(AppDatabase.getInstance(appContext).renderJobDao())
    private val preferences = EnginePreferences(appContext)

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val renderHistory: StateFlow<List<RenderJobEntity>> = repository.allJobs
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var previewJob: Job? = null
    private var renderJob: Job? = null

    init {
        viewModelScope.launch {
            preferences.settingsFlow.collect { saved ->
                _uiState.update { it.copy(settings = saved) }
            }
        }
        viewModelScope.launch(Dispatchers.Default) {
            val caps = runCatching { VideoMetadataInspector.queryDeviceEncoders() }.getOrDefault(emptyList())
            _uiState.update { it.copy(encoderCapabilities = caps) }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun onClipPicked(uri: Uri, isTestPattern: Boolean = false) {
        if (_uiState.value.isRendering) {
            emitEvent("Cancel or finish the active render before switching clips.")
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingClip = true,
                    errorMessage = null,
                    lastCompletedJob = null,
                    previewBundle = null,
                    previewPosition = 0.25f
                )
            }
            val result = VideoMetadataInspector.inspect(appContext, uri, isTestPattern = isTestPattern)
            result.onSuccess { clip ->
                _uiState.update {
                    it.copy(
                        selectedClip = clip,
                        isLoadingClip = false,
                        errorMessage = null
                    )
                }
                refreshPreview(debounced = false)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingClip = false,
                        errorMessage = err.message ?: "Could not inspect selected video"
                    )
                }
                emitEvent(err.message ?: "Could not open selected video clip.")
            }
        }
    }

    fun generateCalibrationClip() {
        if (_uiState.value.isRendering || _uiState.value.isGeneratingTestClip) return
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingTestClip = true, errorMessage = null) }
            val result = TestPatternGenerator.generate24FpsClip(appContext)
            _uiState.update { it.copy(isGeneratingTestClip = false) }
            result.onSuccess { uri ->
                emitEvent("Created 24 fps H.264 calibration clip.")
                onClipPicked(uri, isTestPattern = true)
            }.onFailure { err ->
                emitEvent("Could not generate test clip: ${err.message ?: "unknown error"}")
            }
        }
    }

    fun clearSelectedClip() {
        if (_uiState.value.isRendering) return
        previewJob?.cancel()
        _uiState.update {
            it.copy(
                selectedClip = null,
                previewBundle = null,
                lastCompletedJob = null,
                errorMessage = null
            )
        }
    }

    fun updatePreviewPosition(pos: Float) {
        val clamped = pos.coerceIn(0f, 1f)
        _uiState.update { it.copy(previewPosition = clamped) }
        refreshPreview(debounced = true)
    }

    fun setPreviewMode(mode: PreviewMode) {
        _uiState.update { it.copy(previewMode = mode) }
    }

    fun setSplitFraction(fraction: Float) {
        _uiState.update { it.copy(splitFraction = fraction.coerceIn(0.05f, 0.95f)) }
    }

    fun toggleFlowVectors() {
        _uiState.update { it.copy(showFlowVectors = !it.showFlowVectors) }
    }

    fun updateSettings(transform: (RenderSettings) -> RenderSettings) {
        val previous = _uiState.value.settings
        val updated = transform(previous)
        if (updated == previous) return
        _uiState.update { it.copy(settings = updated) }
        viewModelScope.launch {
            preferences.save(updated)
        }
        val affectsPreview = previous.engine != updated.engine ||
            previous.motionPrecision != updated.motionPrecision ||
            previous.sceneCutDetection != updated.sceneCutDetection ||
            previous.sceneCutThreshold != updated.sceneCutThreshold
        if (affectsPreview && _uiState.value.selectedClip != null) {
            refreshPreview(debounced = true)
        }
    }

    private fun refreshPreview(debounced: Boolean) {
        val clip = _uiState.value.selectedClip ?: return
        val state = _uiState.value
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            if (debounced) delay(160L)
            _uiState.update { it.copy(isLoadingPreview = true) }
            val result = VideoMetadataInspector.extractPreviewPair(
                context = appContext,
                clip = clip,
                normalizedPosition = state.previewPosition,
                engine = state.settings.engine,
                precision = state.settings.motionPrecision,
                sceneCutDetection = state.settings.sceneCutDetection,
                sceneCutThreshold = state.settings.sceneCutThreshold
            )
            result.onSuccess { bundle ->
                _uiState.update { it.copy(previewBundle = bundle, isLoadingPreview = false) }
            }.onFailure {
                _uiState.update { it.copy(isLoadingPreview = false) }
            }
        }
    }

    fun startRender() {
        val clip = _uiState.value.selectedClip
        if (clip == null) {
            emitEvent("Import a video clip first.")
            return
        }
        if (_uiState.value.isRendering) return
        val settings = _uiState.value.settings

        renderJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRendering = true,
                    lastCompletedJob = null,
                    errorMessage = null,
                    renderProgress = RenderProgress(
                        stage = "Initializing encoder…",
                        totalFrames = settings.estimateOutputFrames(clip)
                    )
                )
            }

            val result = try {
                VideoRenderPipeline.render(
                    context = appContext,
                    clip = clip,
                    settings = settings,
                    onProgress = { progress ->
                        _uiState.update { it.copy(renderProgress = progress) }
                    }
                )
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        isRendering = false,
                        renderProgress = RenderProgress()
                    )
                }
                emitEvent("Render cancelled.")
                return@launch
            }

            result.onSuccess { render ->
                var galleryUri: String? = null
                if (settings.autoSaveToGallery) {
                    val saved = GalleryExporter.exportToMovies(
                        context = appContext,
                        sourceFile = render.outputFile,
                        displayName = render.outputFile.name
                    )
                    galleryUri = saved.getOrNull()?.toString()
                }

                val entity = RenderJobEntity(
                    sourceName = clip.displayName,
                    outputFilePath = render.outputFile.absolutePath,
                    thumbnailPath = render.thumbnailFile?.absolutePath,
                    galleryUri = galleryUri,
                    sourceFps = clip.sourceFps,
                    targetFps = settings.targetFps.fps,
                    speedFactor = settings.speedPreset.factor,
                    engineName = settings.engine.title,
                    engineShortLabel = settings.engine.shortLabel,
                    codecLabel = render.codecUsed,
                    width = render.width,
                    height = render.height,
                    durationMs = render.durationMs,
                    outputFrameCount = render.outputFrameCount,
                    sceneCutsDetected = render.sceneCutsDetected,
                    fileSizeBytes = render.fileSizeBytes,
                    renderElapsedMs = render.elapsedMs
                )
                val id = repository.insert(entity)
                val savedEntity = entity.copy(id = id)

                _uiState.update {
                    it.copy(
                        isRendering = false,
                        lastCompletedJob = savedEntity,
                        renderProgress = RenderProgress()
                    )
                }
                val galleryNote = if (galleryUri != null) " and saved to Movies/FlowCut" else ""
                emitEvent("Exported ${settings.targetFps.fps} fps MP4$galleryNote.")
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isRendering = false,
                        renderProgress = RenderProgress(),
                        errorMessage = err.message ?: "Export failed"
                    )
                }
                emitEvent("Render failed: ${err.message ?: "codec error"}")
            }
        }
    }

    fun cancelRender() {
        renderJob?.cancel()
    }

    fun openPlayer(job: RenderJobEntity) {
        val file = File(job.outputFilePath)
        if (!file.exists()) {
            emitEvent("Exported file is no longer available on disk.")
            return
        }
        _uiState.update { it.copy(activePlayerJob = job) }
    }

    fun closePlayer() {
        _uiState.update { it.copy(activePlayerJob = null) }
    }

    fun saveJobToGallery(job: RenderJobEntity) {
        val file = File(job.outputFilePath)
        if (!file.exists()) {
            emitEvent("Exported file not found on disk.")
            return
        }
        viewModelScope.launch {
            val result = GalleryExporter.exportToMovies(appContext, file, file.name)
            result.onSuccess { uri ->
                repository.markExportedToGallery(job.id, uri.toString())
                if (_uiState.value.activePlayerJob?.id == job.id) {
                    _uiState.update { it.copy(activePlayerJob = job.copy(galleryUri = uri.toString())) }
                }
                emitEvent("Saved to Movies/FlowCut.")
            }.onFailure { err ->
                emitEvent("Gallery save failed: ${err.message ?: "error"}")
            }
        }
    }

    fun deleteJob(job: RenderJobEntity) {
        viewModelScope.launch {
            if (_uiState.value.activePlayerJob?.id == job.id) {
                _uiState.update { it.copy(activePlayerJob = null) }
            }
            if (_uiState.value.lastCompletedJob?.id == job.id) {
                _uiState.update { it.copy(lastCompletedJob = null) }
            }
            repository.delete(job)
            emitEvent("Deleted export.")
        }
    }

    private fun emitEvent(message: String) {
        _events.tryEmit(message)
    }

    override fun onCleared() {
        super.onCleared()
        previewJob?.cancel()
        renderJob?.cancel()
    }
}
