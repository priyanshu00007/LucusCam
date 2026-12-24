package com.example.camera

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.camera2.CaptureRequest
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Range
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.data.media.ImageProcessor
import com.example.data.model.FlashModeOption
import com.example.data.model.ManualControlsState
import com.example.data.model.VideoFpsOption
import com.example.data.model.VideoQualityOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

sealed interface CameraBindingState {
    data object Idle : CameraBindingState
    data object Ready : CameraBindingState
    data class Unavailable(val reason: String) : CameraBindingState
}

/**
 * Hardware CameraX engine supporting:
 * - Zero-lag PreviewView (COMPATIBLE mode for hardware-accelerated ColorMatrix/RenderEffect filters)
 * - Full-resolution ImageCapture with zero-lag flash & lens switching
 * - Real VideoCapture (720p / 1080p / 4K with graceful fallback, pause/resume, mute, stabilization)
 * - Optical zoom ratio + pinch zoom + EV compensation + tap-to-focus & AE/AF lock
 * - Optional Camera2 interop for ISO, Shutter Speed, and Manual Focus on supported sensors
 */
class CameraEngine(private val context: Context) {

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var preview: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var activeRecording: Recording? = null
    private var previewViewRef: PreviewView? = null

    private val mainExecutor = ContextCompat.getMainExecutor(context)
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private var lastAnalysisMs = 0L

    private val _bindingState = MutableStateFlow<CameraBindingState>(CameraBindingState.Idle)
    val bindingState: StateFlow<CameraBindingState> = _bindingState.asStateFlow()

    private val _zoomRatio = MutableStateFlow(1f)
    val zoomRatio: StateFlow<Float> = _zoomRatio.asStateFlow()

    private val _minZoom = MutableStateFlow(1f)
    val minZoom: StateFlow<Float> = _minZoom.asStateFlow()

    private val _maxZoom = MutableStateFlow(8f)
    val maxZoom: StateFlow<Float> = _maxZoom.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _hasHardwareCamera = MutableStateFlow(true)
    val hasHardwareCamera: StateFlow<Boolean> = _hasHardwareCamera.asStateFlow()

    private val _liveHistogram = MutableStateFlow(FloatArray(32) { 0.1f })
    val liveHistogram: StateFlow<FloatArray> = _liveHistogram.asStateFlow()

    private val _highlightClipRatio = MutableStateFlow(0f)
    val highlightClipRatio: StateFlow<Float> = _highlightClipRatio.asStateFlow()

    @OptIn(ExperimentalCamera2Interop::class)
    fun bind(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        lensFacing: Int,
        isVideoMode: Boolean,
        videoQuality: VideoQualityOption,
        videoFps: VideoFpsOption,
        stabilizationEnabled: Boolean,
        flashMode: FlashModeOption
    ) {
        previewViewRef = previewView
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider

                val selector = CameraSelector.Builder()
                    .requireLensFacing(lensFacing)
                    .build()

                val hasRequested = provider.hasCamera(selector)
                val finalSelector = if (hasRequested) {
                    selector
                } else if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                    CameraSelector.DEFAULT_BACK_CAMERA
                } else if (provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    _hasHardwareCamera.value = false
                    _bindingState.value = CameraBindingState.Unavailable("No camera hardware detected")
                    return@addListener
                }

                _hasHardwareCamera.value = true
                provider.unbindAll()

                val previewBuilder = Preview.Builder()
                    .setTargetAspectRatio(AspectRatio.RATIO_4_3)

                // Only hint target FPS when actively binding video mode
                if (isVideoMode) {
                    val cam2PreviewExt = Camera2Interop.Extender(previewBuilder)
                    val fpsRange = Range(videoFps.fps.coerceAtMost(30), videoFps.fps)
                    cam2PreviewExt.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                        fpsRange
                    )
                }

                val builtPreview = previewBuilder.build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                preview = builtPreview

                val builtImageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setFlashMode(mapFlashMode(flashMode))
                    .build()
                imageCapture = builtImageCapture

                // Reset videoCapture when not in video mode so Recorder never probes EncoderProfiles unnecessarily
                videoCapture = null

                val bound = if (isVideoMode) {
                    val supportedQualities = try {
                        val info = provider.availableCameraInfos.firstOrNull { info ->
                            try {
                                finalSelector.filter(listOf(info)).isNotEmpty()
                            } catch (_: Exception) {
                                false
                            }
                        }
                        if (info != null) {
                            Recorder.getVideoCapabilities(info).getSupportedQualities(DynamicRange.SDR)
                        } else {
                            emptyList()
                        }
                    } catch (_: Exception) {
                        emptyList()
                    }

                    val preferred = when (videoQuality) {
                        VideoQualityOption.UHD_4K -> Quality.UHD
                        VideoQualityOption.FHD_1080 -> Quality.FHD
                        VideoQualityOption.HD_720 -> Quality.HD
                    }

                    val builtVideoCapture = if (supportedQualities.isNotEmpty()) {
                        val chosen = if (preferred in supportedQualities) {
                            preferred
                        } else {
                            listOf(Quality.FHD, Quality.HD, Quality.SD, Quality.LOWEST)
                                .firstOrNull { it in supportedQualities }
                                ?: supportedQualities.first()
                        }
                        val recorder = Recorder.Builder()
                            .setQualitySelector(QualitySelector.from(chosen))
                            .build()
                        VideoCapture.withOutput(recorder)
                    } else {
                        null
                    }
                    videoCapture = builtVideoCapture

                    if (builtVideoCapture != null) {
                        try {
                            provider.bindToLifecycle(
                                lifecycleOwner,
                                finalSelector,
                                builtPreview,
                                builtVideoCapture,
                                builtImageCapture
                            )
                        } catch (_: Exception) {
                            videoCapture = null
                            provider.bindToLifecycle(
                                lifecycleOwner,
                                finalSelector,
                                builtPreview,
                                builtImageCapture
                            )
                        }
                    } else {
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            finalSelector,
                            builtPreview,
                            builtImageCapture
                        )
                    }
                } else {
                    val builtAnalysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                        .build().also { analysis ->
                            analysis.setAnalyzer(analysisExecutor) { image ->
                                try {
                                    val now = System.currentTimeMillis()
                                    if (now - lastAnalysisMs >= 260L) {
                                        lastAnalysisMs = now
                                        analyzeLumaPlane(image)
                                    }
                                } finally {
                                    image.close()
                                }
                            }
                        }
                    imageAnalysis = builtAnalysis

                    try {
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            finalSelector,
                            builtPreview,
                            builtImageCapture,
                            builtAnalysis
                        )
                    } catch (_: Exception) {
                        // Graceful fallback on devices limiting simultaneous use cases
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            finalSelector,
                            builtPreview,
                            builtImageCapture
                        )
                    }
                }
                camera = bound

                bound.cameraInfo.zoomState.value?.let { zs ->
                    _minZoom.value = zs.minZoomRatio
                    _maxZoom.value = zs.maxZoomRatio.coerceAtMost(10f)
                    _zoomRatio.value = zs.zoomRatio
                }

                // Torch handling
                if (bound.cameraInfo.hasFlashUnit()) {
                    bound.cameraControl.enableTorch(flashMode == FlashModeOption.TORCH)
                }

                // Video stabilization via Camera2 interop when supported
                if (isVideoMode) {
                    val cam2Ctrl = Camera2CameraControl.from(bound.cameraControl)
                    val stabMode = if (stabilizationEnabled) {
                        CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON
                    } else {
                        CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF
                    }
                    cam2Ctrl.setCaptureRequestOptions(
                        CaptureRequestOptions.Builder()
                            .setCaptureRequestOption(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, stabMode)
                            .build()
                    )
                }

                _bindingState.value = CameraBindingState.Ready
            } catch (e: Exception) {
                _hasHardwareCamera.value = false
                _bindingState.value = CameraBindingState.Unavailable(e.message ?: "Camera error")
            }
        }, mainExecutor)
    }

    private fun mapFlashMode(option: FlashModeOption): Int = when (option) {
        FlashModeOption.ON -> ImageCapture.FLASH_MODE_ON
        FlashModeOption.AUTO -> ImageCapture.FLASH_MODE_AUTO
        FlashModeOption.OFF, FlashModeOption.TORCH -> ImageCapture.FLASH_MODE_OFF
    }

    fun setFlashMode(option: FlashModeOption) {
        imageCapture?.flashMode = mapFlashMode(option)
        val cam = camera ?: return
        if (cam.cameraInfo.hasFlashUnit()) {
            cam.cameraControl.enableTorch(option == FlashModeOption.TORCH)
        }
    }

    fun setZoom(ratio: Float) {
        val cam = camera ?: return
        val clamped = ratio.coerceIn(_minZoom.value, _maxZoom.value)
        cam.cameraControl.setZoomRatio(clamped)
        _zoomRatio.value = clamped
    }

    fun setExposureEv(ev: Float) {
        val cam = camera ?: return
        val range = cam.cameraInfo.exposureState.exposureCompensationRange
        val step = cam.cameraInfo.exposureState.exposureCompensationStep.toFloat()
        if (step <= 0f) return
        val index = (ev / step).roundToInt().coerceIn(range.lower, range.upper)
        cam.cameraControl.setExposureCompensationIndex(index)
    }

    fun focusAt(normalizedX: Float, normalizedY: Float, lockAeAf: Boolean = false) {
        val pv = previewViewRef ?: return
        val cam = camera ?: return
        val point = pv.meteringPointFactory.createPoint(
            normalizedX * pv.width.coerceAtLeast(1),
            normalizedY * pv.height.coerceAtLeast(1)
        )
        val flags = FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB
        val actionBuilder = FocusMeteringAction.Builder(point, flags)
        if (lockAeAf) {
            actionBuilder.disableAutoCancel()
        } else {
            actionBuilder.setAutoCancelDuration(3, TimeUnit.SECONDS)
        }
        cam.cameraControl.startFocusAndMetering(actionBuilder.build())
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun applyManualControls(manual: ManualControlsState) {
        val cam = camera ?: return
        setExposureEv(manual.evCompensation)
        try {
            val cam2Ctrl = Camera2CameraControl.from(cam.cameraControl)
            val builder = CaptureRequestOptions.Builder()
            if (manual.isoAuto && manual.shutterAuto) {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CaptureRequest.CONTROL_AE_MODE_ON
                )
            } else {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CaptureRequest.CONTROL_AE_MODE_OFF
                )
                builder.setCaptureRequestOption(
                    CaptureRequest.SENSOR_SENSITIVITY,
                    manual.isoValue.coerceIn(50, 3200)
                )
                val exposureNs = (1_000_000_000L / manual.shutterDenominator.coerceIn(4, 4000))
                builder.setCaptureRequestOption(
                    CaptureRequest.SENSOR_EXPOSURE_TIME,
                    exposureNs
                )
            }
            if (manual.manualFocusEnabled) {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CaptureRequest.CONTROL_AF_MODE_OFF
                )
                // Diopters: 0 = infinity, higher = closer macro
                val diopter = ((1f - manual.focusDistance) * 8f).coerceIn(0f, 10f)
                builder.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, diopter)
            } else {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                )
            }
            cam2Ctrl.setCaptureRequestOptions(builder.build())
        } catch (_: Exception) {
            // Gracefully ignore on budget hardware lacking Camera2 FULL manual capability
        }
    }

    fun capturePhotoBitmap(
        isFrontCamera: Boolean,
        onCaptured: (Bitmap) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        val capture = imageCapture
        if (capture == null) {
            onError(IllegalStateException("Camera not ready"))
            return
        }
        capture.takePicture(
            mainExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    try {
                        val buffer = image.planes[0].buffer
                        val bytes = ByteArray(buffer.remaining())
                        buffer.get(bytes)
                        val rotation = image.imageInfo.rotationDegrees
                        var bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        image.close()
                        if (bmp != null) {
                            if (rotation != 0) bmp = ImageProcessor.rotateBitmap(bmp, rotation)
                            if (isFrontCamera) bmp = ImageProcessor.flipHorizontal(bmp)
                            onCaptured(bmp)
                        } else {
                            onError(IllegalStateException("Failed to decode frame"))
                        }
                    } catch (t: Throwable) {
                        image.close()
                        onError(t)
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    onError(exception)
                }
            }
        )
    }

    @SuppressLint("MissingPermission")
    fun startRecording(
        recordAudio: Boolean,
        tagPrefix: String = "LUMEN_VID",
        onSaved: (Uri, Long) -> Unit,
        onError: (String) -> Unit
    ) {
        val vc = videoCapture ?: run {
            onError("Video mode not ready")
            return
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val name = "${tagPrefix}_${stamp}.mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/LumenCam")
            }
        }
        val outputOptions = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(values).build()

        var pending = vc.output.prepareRecording(context, outputOptions)
        if (recordAudio) {
            pending = pending.withAudioEnabled()
        }

        val startTime = System.currentTimeMillis()
        activeRecording = pending.start(mainExecutor) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    _isRecording.value = true
                    _isPaused.value = false
                }
                is VideoRecordEvent.Pause -> {
                    _isPaused.value = true
                }
                is VideoRecordEvent.Resume -> {
                    _isPaused.value = false
                }
                is VideoRecordEvent.Finalize -> {
                    _isRecording.value = false
                    _isPaused.value = false
                    activeRecording = null
                    if (!event.hasError()) {
                        onSaved(event.outputResults.outputUri, System.currentTimeMillis() - startTime)
                    } else {
                        onError(event.cause?.message ?: "Recording stopped")
                    }
                }
            }
        }
    }

    fun togglePauseRecording() {
        val rec = activeRecording ?: return
        if (_isPaused.value) rec.resume() else rec.pause()
    }

    fun stopRecording() {
        activeRecording?.stop()
    }

    /**
     * Zero-allocation Y-plane luminance sampling for real-time histogram and highlight clipping.
     * Runs on a dedicated single-thread background executor throttled to ~4Hz.
     */
    private fun analyzeLumaPlane(image: ImageProxy) {
        val plane = image.planes.firstOrNull() ?: return
        val buffer = plane.buffer
        val remaining = buffer.remaining()
        if (remaining <= 0) return

        val bins = IntArray(32)
        val stride = (remaining / 1200).coerceAtLeast(16)
        var totalSamples = 0
        var clippedSamples = 0
        var maxCount = 1

        var i = 0
        while (i < remaining) {
            val luma = buffer.get(i).toInt() and 0xFF
            val binIdx = (luma ushr 3).coerceIn(0, 31)
            val c = bins[binIdx] + 1
            bins[binIdx] = c
            if (c > maxCount) maxCount = c
            if (luma >= 242) clippedSamples++
            totalSamples++
            i += stride
        }

        if (totalSamples == 0) return
        val normalized = FloatArray(32) { idx -> (bins[idx].toFloat() / maxCount.toFloat()).coerceIn(0f, 1f) }
        _liveHistogram.value = normalized
        _highlightClipRatio.value = (clippedSamples.toFloat() / totalSamples.toFloat()).coerceIn(0f, 1f)
    }

    fun release() {
        try {
            activeRecording?.stop()
            cameraProvider?.unbindAll()
            analysisExecutor.shutdown()
        } catch (_: Exception) {
        }
    }
}
