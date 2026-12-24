package com.example.ui.state

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.camera.core.CameraSelector
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.camera.CameraBindingState
import com.example.camera.CameraEngine
import com.example.camera.HorizonLevelSensor
import com.example.camera.HorizonState
import com.example.data.filters.CameraFilter
import com.example.data.filters.FilterCatalog
import com.example.data.media.ImageProcessor
import com.example.data.media.MediaRepository
import com.example.data.media.VideoTrimmer
import com.example.data.model.AppScreen
import com.example.data.model.AspectRatioOption
import com.example.data.model.CaptureMode
import com.example.data.model.CapturedMediaItem
import com.example.data.model.ColorAdjustments
import com.example.data.model.CustomRecipe
import com.example.data.model.ExportOptions
import com.example.data.model.FilterCategory
import com.example.data.model.FlashModeOption
import com.example.data.model.FrameStampStyle
import com.example.data.model.GridOverlay
import com.example.data.model.ManualControlsState
import com.example.data.model.PortraitLighting
import com.example.data.model.PortraitSettings
import com.example.data.model.SlowMoSpeed
import com.example.data.model.TeleprompterState
import com.example.data.model.TimerOption
import com.example.data.model.VideoFpsOption
import com.example.data.model.VideoQualityOption
import com.example.data.model.WhiteBalancePreset
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

data class FocusIndicatorState(
    val normalizedPoint: Offset,
    val visible: Boolean,
    val locked: Boolean
)

data class CameraUiState(
    val currentScreen: AppScreen = AppScreen.CAMERA,
    val mode: CaptureMode = CaptureMode.PHOTO,
    val lensFacing: Int = CameraSelector.LENS_FACING_BACK,
    val gridOverlay: GridOverlay = GridOverlay.RULE_OF_THIRDS,
    val aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_4_3,
    val flashMode: FlashModeOption = FlashModeOption.OFF,
    val timerOption: TimerOption = TimerOption.OFF,
    val countdownValue: Int = 0,
    val showHorizonLevel: Boolean = true,
    val showHistogram: Boolean = false,
    val showZebraClipping: Boolean = false,
    val showSafeZones: Boolean = false,
    val showRetroDateStamp: Boolean = false,
    val mirrorFrontCamera: Boolean = true,

    // Filters & HDR
    val selectedCategory: FilterCategory = FilterCategory.ALL,
    val activeFilter: CameraFilter = FilterCatalog.findById("crisp_pro"),
    val filterIntensity: Float = 0.85f,
    val autoEnhanceHdr: Boolean = true,
    val adjustments: ColorAdjustments = ColorAdjustments(),
    val customRecipes: List<CustomRecipe> = emptyList(),
    val activeDrawer: ActivePanel = ActivePanel.NONE,

    // Portrait
    val portraitSettings: PortraitSettings = PortraitSettings(),

    // Manual Pro
    val manualControls: ManualControlsState = ManualControlsState(),

    // Video & Slo-Mo
    val videoQuality: VideoQualityOption = VideoQualityOption.FHD_1080,
    val videoFps: VideoFpsOption = VideoFpsOption.FPS_30,
    val slowMoSpeed: SlowMoSpeed = SlowMoSpeed.HALF,
    val stabilizationEnabled: Boolean = true,
    val audioEnabled: Boolean = true,
    val recordingElapsedSec: Long = 0L,

    // Creator Teleprompter
    val teleprompter: TeleprompterState = TeleprompterState(),

    // Capture Feedback & Status
    val isCapturing: Boolean = false,
    val shutterFlashTick: Int = 0,
    val focusIndicator: FocusIndicatorState? = null,
    val histogramBins: FloatArray = defaultHistogram(),
    val toastMessage: String? = null,

    // Gallery & Darkroom Editor
    val galleryItems: List<CapturedMediaItem> = emptyList(),
    val lastCapturedItem: CapturedMediaItem? = null,
    val editorSourceBitmap: Bitmap? = null,
    val editorOriginalUri: Uri? = null,
    val editorFilter: CameraFilter = FilterCatalog.findById("natural"),
    val editorIntensity: Float = 1f,
    val editorAdjustments: ColorAdjustments = ColorAdjustments(),
    val editorAutoEnhance: Boolean = false,
    val editorPortraitEnabled: Boolean = false,
    val editorPortraitSettings: PortraitSettings = PortraitSettings(),
    val editorExportOptions: ExportOptions = ExportOptions(),
    val isExporting: Boolean = false,
    val exportSuccessUri: Uri? = null,

    // In-App Video Player & Lossless Trim
    val activeVideoItem: CapturedMediaItem? = null,
    val isTrimmingVideo: Boolean = false
) {
    val isVideoLikeMode: Boolean
        get() = mode == CaptureMode.VIDEO || mode == CaptureMode.SLOMO

    fun buildLiveExifSummary(): String {
        val focal = "24mm"
        val aperture = if (mode == CaptureMode.PORTRAIT) {
            "f/${String.format(Locale.US, "%.1f", portraitSettings.aperture)}"
        } else {
            "f/1.8"
        }
        val iso = if (manualControls.isoAuto) "ISO AUTO" else "ISO ${manualControls.isoValue}"
        val shutter = if (manualControls.shutterAuto) "1/125s" else "1/${manualControls.shutterDenominator}s"
        return "$focal · $aperture · $shutter · $iso"
    }
}

enum class ActivePanel {
    NONE,
    FILTERS,
    ADJUSTMENTS,
    PRO_DIALS,
    PORTRAIT,
    SETTINGS,
    EXPORT
}

private fun defaultHistogram(): FloatArray = floatArrayOf(
    0.08f, 0.12f, 0.18f, 0.25f, 0.34f, 0.42f, 0.56f, 0.68f,
    0.72f, 0.80f, 0.88f, 0.94f, 0.90f, 0.84f, 0.78f, 0.74f,
    0.68f, 0.62f, 0.58f, 0.54f, 0.48f, 0.42f, 0.38f, 0.32f,
    0.26f, 0.22f, 0.18f, 0.16f, 0.14f, 0.12f, 0.10f, 0.06f
)

class CameraViewModel(application: Application) : AndroidViewModel(application) {

    val cameraEngine = CameraEngine(application)
    val horizonSensor = HorizonLevelSensor(application)
    private val repository = MediaRepository(application)

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    val bindingState: StateFlow<CameraBindingState> = cameraEngine.bindingState
    val zoomRatio: StateFlow<Float> = cameraEngine.zoomRatio
    val isRecording: StateFlow<Boolean> = cameraEngine.isRecording
    val isPaused: StateFlow<Boolean> = cameraEngine.isPaused
    val hasHardwareCamera: StateFlow<Boolean> = cameraEngine.hasHardwareCamera
    val horizonState: StateFlow<HorizonState> = horizonSensor.state

    private var timerJob: Job? = null
    private var recordClockJob: Job? = null
    private var toastJob: Job? = null

    init {
        viewModelScope.launch {
            repository.savedRecipesFlow.collect { recipes ->
                _uiState.update { it.copy(customRecipes = recipes) }
            }
        }
        viewModelScope.launch {
            repository.teleprompterScriptFlow.collect { script ->
                if (!script.isNullOrBlank()) {
                    _uiState.update { it.copy(teleprompter = it.teleprompter.copy(script = script)) }
                }
            }
        }
        refreshGallery()
    }

    fun startSensors() = horizonSensor.start()
    fun stopSensors() = horizonSensor.stop()

    fun navigateTo(screen: AppScreen) {
        _uiState.update { it.copy(currentScreen = screen, activeDrawer = ActivePanel.NONE) }
        if (screen == AppScreen.GALLERY) refreshGallery()
    }

    fun refreshGallery() {
        viewModelScope.launch {
            val items = repository.loadCapturedMedia()
            _uiState.update {
                it.copy(
                    galleryItems = items,
                    lastCapturedItem = items.firstOrNull() ?: it.lastCapturedItem
                )
            }
        }
    }

    fun selectMode(mode: CaptureMode) {
        _uiState.update { state ->
            val newDrawer = when (mode) {
                CaptureMode.PRO -> ActivePanel.PRO_DIALS
                CaptureMode.PORTRAIT -> ActivePanel.PORTRAIT
                else -> if (state.activeDrawer == ActivePanel.PRO_DIALS || state.activeDrawer == ActivePanel.PORTRAIT) {
                    ActivePanel.NONE
                } else state.activeDrawer
            }
            val newRatio = when (mode) {
                CaptureMode.VIDEO, CaptureMode.SLOMO, CaptureMode.CREATOR -> AspectRatioOption.RATIO_9_16
                else -> if (state.aspectRatio == AspectRatioOption.RATIO_9_16) AspectRatioOption.RATIO_4_3 else state.aspectRatio
            }
            val newSafe = mode == CaptureMode.CREATOR || state.showSafeZones
            val newTeleprompter = state.teleprompter.copy(
                enabled = mode == CaptureMode.CREATOR && state.teleprompter.enabled
            )
            state.copy(
                mode = mode,
                activeDrawer = newDrawer,
                aspectRatio = newRatio,
                showSafeZones = if (mode == CaptureMode.CREATOR) true else state.showSafeZones,
                teleprompter = newTeleprompter
            )
        }
    }

    fun togglePanel(panel: ActivePanel) {
        _uiState.update { it.copy(activeDrawer = if (it.activeDrawer == panel) ActivePanel.NONE else panel) }
    }

    fun closePanels() {
        _uiState.update { it.copy(activeDrawer = ActivePanel.NONE) }
    }

    fun flipCamera() {
        _uiState.update {
            it.copy(
                lensFacing = if (it.lensFacing == CameraSelector.LENS_FACING_BACK) {
                    CameraSelector.LENS_FACING_FRONT
                } else {
                    CameraSelector.LENS_FACING_BACK
                }
            )
        }
    }

    fun cycleFlash() {
        _uiState.update { state ->
            val next = when (state.flashMode) {
                FlashModeOption.OFF -> FlashModeOption.AUTO
                FlashModeOption.AUTO -> FlashModeOption.ON
                FlashModeOption.ON -> FlashModeOption.TORCH
                FlashModeOption.TORCH -> FlashModeOption.OFF
            }
            cameraEngine.setFlashMode(next)
            state.copy(flashMode = next)
        }
    }

    fun cycleTimer() {
        _uiState.update { state ->
            val next = when (state.timerOption) {
                TimerOption.OFF -> TimerOption.THREE
                TimerOption.THREE -> TimerOption.FIVE
                TimerOption.FIVE -> TimerOption.TEN
                TimerOption.TEN -> TimerOption.OFF
            }
            state.copy(timerOption = next)
        }
    }

    fun setGrid(grid: GridOverlay) {
        _uiState.update { it.copy(gridOverlay = grid) }
    }

    fun cycleGrid() {
        val values = GridOverlay.entries
        _uiState.update { state ->
            val next = values[(values.indexOf(state.gridOverlay) + 1) % values.size]
            state.copy(gridOverlay = next)
        }
    }

    fun setAspectRatio(ratio: AspectRatioOption) {
        _uiState.update { it.copy(aspectRatio = ratio) }
    }

    fun toggleHorizonLevel() {
        _uiState.update { it.copy(showHorizonLevel = !it.showHorizonLevel) }
    }

    fun toggleHistogram() {
        _uiState.update { it.copy(showHistogram = !it.showHistogram) }
    }

    fun toggleZebraClipping() {
        _uiState.update { it.copy(showZebraClipping = !it.showZebraClipping) }
    }

    fun toggleSafeZones() {
        _uiState.update { it.copy(showSafeZones = !it.showSafeZones) }
    }

    fun toggleAutoEnhanceHdr() {
        _uiState.update {
            val next = !it.autoEnhanceHdr
            showToast(if (next) "Smart HDR+ Enabled" else "Smart HDR+ Off")
            it.copy(autoEnhanceHdr = next)
        }
    }

    fun selectCategory(category: FilterCategory) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun selectFilter(filter: CameraFilter) {
        _uiState.update {
            it.copy(
                activeFilter = filter,
                filterIntensity = if (filter.id == "natural") 1f else it.filterIntensity.coerceAtLeast(0.75f)
            )
        }
        updateSimulatedHistogram(filter)
    }

    fun setFilterIntensity(value: Float) {
        _uiState.update { it.copy(filterIntensity = value.coerceIn(0f, 1f)) }
    }

    fun updateAdjustments(transform: (ColorAdjustments) -> ColorAdjustments) {
        _uiState.update { it.copy(adjustments = transform(it.adjustments)) }
    }

    fun resetAdjustments() {
        _uiState.update { it.copy(adjustments = ColorAdjustments()) }
    }

    fun saveCustomRecipe(name: String) {
        val state = _uiState.value
        val trimmed = name.trim().ifEmpty { "${state.activeFilter.name} Mix" }
        val recipe = CustomRecipe(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            baseFilterId = state.activeFilter.id,
            filterIntensity = state.filterIntensity,
            adjustments = state.adjustments
        )
        val updated = listOf(recipe) + state.customRecipes
        _uiState.update { it.copy(customRecipes = updated, selectedCategory = FilterCategory.CUSTOM) }
        viewModelScope.launch { repository.saveRecipes(updated) }
        showToast("Saved recipe \"$trimmed\"")
    }

    fun applyRecipe(recipe: CustomRecipe) {
        val filter = FilterCatalog.findById(recipe.baseFilterId)
        _uiState.update {
            it.copy(
                activeFilter = filter,
                filterIntensity = recipe.filterIntensity,
                adjustments = recipe.adjustments
            )
        }
        showToast("Applied ${recipe.name}")
    }

    fun deleteRecipe(recipe: CustomRecipe) {
        val updated = _uiState.value.customRecipes.filterNot { it.id == recipe.id }
        _uiState.update { it.copy(customRecipes = updated) }
        viewModelScope.launch { repository.saveRecipes(updated) }
    }

    // Portrait controls
    fun setPortraitAperture(fStop: Float) {
        _uiState.update {
            it.copy(portraitSettings = it.portraitSettings.copy(aperture = fStop.coerceIn(1.4f, 16f)))
        }
    }

    fun setPortraitLighting(lighting: PortraitLighting) {
        _uiState.update {
            it.copy(portraitSettings = it.portraitSettings.copy(lighting = lighting))
        }
    }

    // Tap to focus
    fun handleTapToFocus(point: Offset) {
        val state = _uiState.value
        cameraEngine.focusAt(point.x, point.y, state.manualControls.aeAfLocked)
        _uiState.update {
            it.copy(
                focusIndicator = FocusIndicatorState(point, visible = true, locked = state.manualControls.aeAfLocked),
                portraitSettings = if (state.mode == CaptureMode.PORTRAIT) {
                    state.portraitSettings.copy(focusPoint = point)
                } else state.portraitSettings
            )
        }
        viewModelScope.launch {
            delay(2200)
            _uiState.update { s ->
                if (s.focusIndicator?.normalizedPoint == point && !s.manualControls.aeAfLocked) {
                    s.copy(focusIndicator = null)
                } else s
            }
        }
    }

    fun toggleAeAfLock() {
        _uiState.update { s ->
            val nextLock = !s.manualControls.aeAfLocked
            val updated = s.manualControls.copy(aeAfLocked = nextLock)
            s.focusIndicator?.let { fi ->
                cameraEngine.focusAt(fi.normalizedPoint.x, fi.normalizedPoint.y, nextLock)
            }
            showToast(if (nextLock) "AE/AF Locked" else "AE/AF Unlocked")
            s.copy(
                manualControls = updated,
                focusIndicator = s.focusIndicator?.copy(locked = nextLock)
            )
        }
    }

    // Manual Pro dials
    fun updateManualControls(transform: (ManualControlsState) -> ManualControlsState) {
        _uiState.update { s ->
            val next = transform(s.manualControls)
            cameraEngine.applyManualControls(next)
            s.copy(manualControls = next)
        }
    }

    fun setWhiteBalancePreset(preset: WhiteBalancePreset) {
        updateManualControls { it.copy(whiteBalance = preset, kelvin = preset.kelvin) }
    }

    fun setZoom(ratio: Float) {
        cameraEngine.setZoom(ratio)
    }

    // Video & Slo-Mo
    fun setVideoQuality(quality: VideoQualityOption) {
        _uiState.update { it.copy(videoQuality = quality) }
    }

    fun setVideoFps(fps: VideoFpsOption) {
        _uiState.update { it.copy(videoFps = fps) }
    }

    fun setSlowMoSpeed(speed: SlowMoSpeed) {
        _uiState.update { it.copy(slowMoSpeed = speed) }
    }

    fun toggleStabilization() {
        _uiState.update {
            val next = !it.stabilizationEnabled
            showToast(if (next) "EIS Stabilization On" else "Stabilization Off")
            it.copy(stabilizationEnabled = next)
        }
    }

    fun toggleAudio() {
        _uiState.update { it.copy(audioEnabled = !it.audioEnabled) }
    }

    fun toggleDateStamp() {
        _uiState.update {
            val next = !it.showRetroDateStamp
            showToast(if (next) "90s Film Date Stamp On" else "Date Stamp Off")
            it.copy(showRetroDateStamp = next)
        }
    }

    fun toggleSubjectCutout() {
        _uiState.update {
            val next = !it.portraitSettings.useSubjectCutout
            showToast(if (next) "AI Subject Cutout Bokeh" else "Radial Depth Bokeh")
            it.copy(portraitSettings = it.portraitSettings.copy(useSubjectCutout = next))
        }
    }

    fun openVideoPlayer(item: CapturedMediaItem) {
        _uiState.update { it.copy(activeVideoItem = item, currentScreen = AppScreen.VIDEO_PLAYER) }
    }

    fun trimActiveVideo(startMs: Long, endMs: Long) {
        val item = _uiState.value.activeVideoItem ?: return
        if (_uiState.value.isTrimmingVideo) return
        _uiState.update { it.copy(isTrimmingVideo = true) }
        viewModelScope.launch {
            val trimmed = VideoTrimmer.trimToMediaStore(
                context = getApplication(),
                sourceUri = item.uri,
                startMs = startMs,
                endMs = endMs
            )
            _uiState.update { s ->
                s.copy(
                    isTrimmingVideo = false,
                    activeVideoItem = trimmed ?: s.activeVideoItem,
                    galleryItems = if (trimmed != null) listOf(trimmed) + s.galleryItems else s.galleryItems
                )
            }
            showToast(if (trimmed != null) "Trimmed clip saved!" else "Could not trim video")
        }
    }

    // Teleprompter
    fun toggleTeleprompter() {
        _uiState.update {
            it.copy(teleprompter = it.teleprompter.copy(enabled = !it.teleprompter.enabled, playing = false))
        }
    }

    fun toggleTeleprompterPlay() {
        _uiState.update {
            it.copy(teleprompter = it.teleprompter.copy(playing = !it.teleprompter.playing))
        }
    }

    fun updateTeleprompterSpeed(speed: Float) {
        _uiState.update {
            it.copy(teleprompter = it.teleprompter.copy(speed = speed.coerceIn(0.4f, 2.5f)))
        }
    }

    fun updateTeleprompterScript(script: String) {
        _uiState.update { it.copy(teleprompter = it.teleprompter.copy(script = script)) }
        viewModelScope.launch { repository.saveTeleprompterScript(script) }
    }

    // Shutter trigger
    fun onShutterClicked(hasAudioPermission: Boolean) {
        val state = _uiState.value
        if (state.isVideoLikeMode) {
            if (isRecording.value) {
                cameraEngine.stopRecording()
                recordClockJob?.cancel()
            } else {
                startVideoCapture(hasAudioPermission)
            }
            return
        }

        if (state.timerOption != TimerOption.OFF && timerJob?.isActive != true) {
            timerJob = viewModelScope.launch {
                for (sec in state.timerOption.seconds downTo 1) {
                    _uiState.update { it.copy(countdownValue = sec) }
                    delay(1000)
                }
                _uiState.update { it.copy(countdownValue = 0) }
                executePhotoCapture()
            }
        } else if (timerJob?.isActive == true) {
            timerJob?.cancel()
            _uiState.update { it.copy(countdownValue = 0) }
        } else {
            executePhotoCapture()
        }
    }

    private fun startVideoCapture(hasAudioPermission: Boolean) {
        if (!hasHardwareCamera.value) {
            showToast("Video recording requires device camera hardware")
            return
        }
        val state = _uiState.value
        val prefix = if (state.mode == CaptureMode.SLOMO) "LUMEN_SLOMO" else "LUMEN_VID"
        _uiState.update { it.copy(recordingElapsedSec = 0L) }
        recordClockJob?.cancel()
        recordClockJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                if (!isPaused.value && isRecording.value) {
                    _uiState.update { it.copy(recordingElapsedSec = it.recordingElapsedSec + 1L) }
                }
            }
        }
        cameraEngine.startRecording(
            recordAudio = state.audioEnabled && hasAudioPermission,
            tagPrefix = prefix,
            onSaved = { _, _ ->
                recordClockJob?.cancel()
                val label = if (state.mode == CaptureMode.SLOMO) {
                    "Slow-Mo saved (${state.slowMoSpeed.label})"
                } else {
                    "Video saved to LumenCam"
                }
                showToast(label)
                refreshGallery()
            },
            onError = { err ->
                recordClockJob?.cancel()
                showToast(err)
            }
        )
    }

    fun executePhotoCapture() {
        val state = _uiState.value
        if (state.isCapturing) return
        _uiState.update { it.copy(isCapturing = true, shutterFlashTick = it.shutterFlashTick + 1) }

        if (!hasHardwareCamera.value) {
            // Demo lens capture: processes our crisp bundled sample image through the exact live pipeline
            viewModelScope.launch {
                val bmp = BitmapFactory.decodeResource(
                    getApplication<Application>().resources,
                    R.drawable.img_camera_hero_1798139342053
                )
                if (bmp != null) {
                    processAndSaveCapturedBitmap(bmp, state)
                } else {
                    _uiState.update { it.copy(isCapturing = false) }
                    showToast("Capture unavailable")
                }
            }
            return
        }

        val isFront = state.lensFacing == CameraSelector.LENS_FACING_FRONT && state.mirrorFrontCamera
        cameraEngine.capturePhotoBitmap(
            isFrontCamera = isFront,
            onCaptured = { bitmap ->
                viewModelScope.launch {
                    processAndSaveCapturedBitmap(bitmap, state)
                }
            },
            onError = {
                _uiState.update { it.copy(isCapturing = false) }
                showToast("Shot failed — retrying lens focus")
            }
        )
    }

    private suspend fun processAndSaveCapturedBitmap(raw: Bitmap, state: CameraUiState) {
        val processed = ImageProcessor.renderProcessedBitmap(
            source = raw,
            filter = state.activeFilter,
            intensity = state.filterIntensity,
            adjustments = state.adjustments,
            autoEnhance = state.autoEnhanceHdr,
            portraitEnabled = state.mode == CaptureMode.PORTRAIT,
            portraitSettings = state.portraitSettings,
            exportOptions = ExportOptions(
                cropRatio = if (state.aspectRatio == AspectRatioOption.RATIO_4_3) null else state.aspectRatio,
                showRetroDateStamp = state.showRetroDateStamp
            ),
            exifSummary = state.buildLiveExifSummary()
        )
        val bins = ImageProcessor.computeHistogram(processed)
        val bytes = ImageProcessor.compressToBytes(processed, ExportFormatSafe.JPEG, 94)
        val saved = repository.savePhotoBytes(
            bytes = bytes,
            extension = "jpg",
            mimeType = "image/jpeg",
            width = processed.width,
            height = processed.height,
            filterUsed = state.activeFilter.name
        )
        raw.recycle()
        processed.recycle()

        _uiState.update {
            it.copy(
                isCapturing = false,
                histogramBins = bins,
                lastCapturedItem = saved ?: it.lastCapturedItem,
                galleryItems = if (saved != null) listOf(saved) + it.galleryItems else it.galleryItems
            )
        }
        showToast(if (saved != null) "Saved · ${state.activeFilter.name}" else "Could not save photo")
    }

    // Darkroom Editor operations
    fun openInEditor(uri: Uri) {
        viewModelScope.launch {
            val bmp = ImageProcessor.decodeSampledBitmap(getApplication(), uri, 2048)
            if (bmp != null) {
                _uiState.update {
                    it.copy(
                        currentScreen = AppScreen.EDITOR,
                        editorSourceBitmap = bmp,
                        editorOriginalUri = uri,
                        editorFilter = FilterCatalog.findById("natural"),
                        editorIntensity = 1f,
                        editorAdjustments = ColorAdjustments(),
                        editorAutoEnhance = false,
                        editorPortraitEnabled = false,
                        editorPortraitSettings = PortraitSettings(),
                        editorExportOptions = ExportOptions(),
                        exportSuccessUri = null,
                        histogramBins = ImageProcessor.computeHistogram(bmp)
                    )
                }
            } else {
                showToast("Could not open image")
            }
        }
    }

    fun openDemoPhotoInEditor() {
        viewModelScope.launch {
            val bmp = BitmapFactory.decodeResource(
                getApplication<Application>().resources,
                R.drawable.img_filter_sample_1798139342628
            )
            if (bmp != null) {
                _uiState.update {
                    it.copy(
                        currentScreen = AppScreen.EDITOR,
                        editorSourceBitmap = bmp,
                        editorOriginalUri = null,
                        editorFilter = it.activeFilter,
                        editorIntensity = it.filterIntensity,
                        editorAdjustments = it.adjustments,
                        editorAutoEnhance = it.autoEnhanceHdr,
                        editorPortraitEnabled = false,
                        editorExportOptions = ExportOptions(),
                        exportSuccessUri = null,
                        histogramBins = ImageProcessor.computeHistogram(bmp)
                    )
                }
            }
        }
    }

    fun setEditorFilter(filter: CameraFilter) {
        _uiState.update { it.copy(editorFilter = filter, editorIntensity = 1f) }
    }

    fun setEditorIntensity(value: Float) {
        _uiState.update { it.copy(editorIntensity = value.coerceIn(0f, 1f)) }
    }

    fun updateEditorAdjustments(transform: (ColorAdjustments) -> ColorAdjustments) {
        _uiState.update { it.copy(editorAdjustments = transform(it.editorAdjustments)) }
    }

    fun resetEditorAdjustments() {
        _uiState.update {
            it.copy(
                editorFilter = FilterCatalog.findById("natural"),
                editorIntensity = 1f,
                editorAdjustments = ColorAdjustments(),
                editorAutoEnhance = false,
                editorPortraitEnabled = false,
                editorExportOptions = ExportOptions()
            )
        }
    }

    fun toggleEditorAutoEnhance() {
        _uiState.update { it.copy(editorAutoEnhance = !it.editorAutoEnhance) }
    }

    fun toggleEditorPortrait() {
        _uiState.update { it.copy(editorPortraitEnabled = !it.editorPortraitEnabled) }
    }

    fun setEditorPortraitAperture(aperture: Float) {
        _uiState.update {
            it.copy(editorPortraitSettings = it.editorPortraitSettings.copy(aperture = aperture.coerceIn(1.4f, 16f)))
        }
    }

    fun setEditorPortraitLighting(lighting: PortraitLighting) {
        _uiState.update {
            it.copy(editorPortraitSettings = it.editorPortraitSettings.copy(lighting = lighting))
        }
    }

    fun setEditorPortraitFocus(point: Offset) {
        _uiState.update {
            it.copy(editorPortraitSettings = it.editorPortraitSettings.copy(focusPoint = point))
        }
    }

    fun updateEditorExportOptions(transform: (ExportOptions) -> ExportOptions) {
        _uiState.update { it.copy(editorExportOptions = transform(it.editorExportOptions)) }
    }

    fun exportEditedPhoto(shareAfter: Boolean = false) {
        val state = _uiState.value
        val src = state.editorSourceBitmap ?: return
        if (state.isExporting) return

        _uiState.update { it.copy(isExporting = true) }
        viewModelScope.launch {
            val opts = state.editorExportOptions
            val processed = ImageProcessor.renderProcessedBitmap(
                source = src,
                filter = state.editorFilter,
                intensity = state.editorIntensity,
                adjustments = state.editorAdjustments,
                autoEnhance = state.editorAutoEnhance,
                portraitEnabled = state.editorPortraitEnabled,
                portraitSettings = state.editorPortraitSettings,
                exportOptions = opts,
                exifSummary = "24mm · f/1.8 · PRO"
            )
            val bytes = ImageProcessor.compressToBytes(processed, opts.format, opts.quality)
            val saved = repository.savePhotoBytes(
                bytes = bytes,
                extension = opts.format.extension,
                mimeType = opts.format.mimeType,
                width = processed.width,
                height = processed.height,
                filterUsed = state.editorFilter.name
            )
            processed.recycle()
            _uiState.update {
                it.copy(
                    isExporting = false,
                    exportSuccessUri = saved?.uri,
                    galleryItems = if (saved != null) listOf(saved) + it.galleryItems else it.galleryItems,
                    lastCapturedItem = saved ?: it.lastCapturedItem
                )
            }
            if (saved != null) {
                showToast("Exported ${opts.format.label} (${opts.resolution.label})")
                if (shareAfter) {
                    repository.shareMedia(saved.uri, opts.format.mimeType)
                }
            } else {
                showToast("Export failed")
            }
        }
    }

    fun shareItem(item: CapturedMediaItem) {
        val mime = if (item.isVideo) "video/mp4" else "image/jpeg"
        repository.shareMedia(item.uri, mime)
    }

    fun deleteItem(item: CapturedMediaItem) {
        viewModelScope.launch {
            if (repository.deleteMedia(item)) {
                _uiState.update { s ->
                    val remaining = s.galleryItems.filterNot { it.id == item.id }
                    s.copy(
                        galleryItems = remaining,
                        lastCapturedItem = remaining.firstOrNull()
                    )
                }
                showToast("Deleted")
            }
        }
    }

    private fun updateSimulatedHistogram(filter: CameraFilter) {
        val base = defaultHistogram()
        val shift = filter.matrix[4] / 120f
        val shifted = FloatArray(base.size) { i ->
            val srcIdx = (i - (shift * 4).toInt()).coerceIn(0, base.lastIndex)
            base[srcIdx]
        }
        _uiState.update { it.copy(histogramBins = shifted) }
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        _uiState.update { it.copy(toastMessage = message) }
        toastJob = viewModelScope.launch {
            delay(2200)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        horizonSensor.stop()
        cameraEngine.release()
    }
}

private typealias ExportFormatSafe = com.example.data.model.ExportFormat
