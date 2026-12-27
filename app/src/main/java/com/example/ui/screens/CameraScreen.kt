package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.ColorMatrix as AndroidColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoCameraFront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.camera.CameraBindingState
import com.example.data.filters.FilterCatalog
import com.example.data.model.AppScreen
import com.example.data.model.CaptureMode
import com.example.data.model.FlashModeOption
import com.example.ui.components.AdjustmentsPanel
import com.example.ui.components.CAMERA_SHEET_TABS
import com.example.ui.components.CameraToolSheet
import com.example.ui.components.CompositionGridOverlay
import com.example.ui.components.ExportStudioPanel
import com.example.ui.components.FilterStripPanel
import com.example.ui.components.FocusReticleOverlay
import com.example.ui.components.LiveCameraHistogramOverlay
import com.example.ui.components.LiveHorizonLevelOverlay
import com.example.ui.components.PortraitControlPanel
import com.example.ui.components.PortraitPreviewMask
import com.example.ui.components.ProManualDialsPanel
import com.example.ui.components.QuickSettingsPanel
import com.example.ui.components.RetroDateStampOverlay
import com.example.ui.components.TeleprompterEditorDialog
import com.example.ui.components.TeleprompterOverlay
import com.example.ui.components.ZebraOverlay
import com.example.ui.state.ActivePanel
import com.example.ui.state.CameraViewModel
import com.example.ui.theme.GlassPill
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IvoryWhite
import com.example.ui.theme.LevelEmerald
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RecordRed
import com.example.ui.theme.ShutterGold
import com.example.ui.theme.SilverLabel
import java.util.Locale

@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    onOpenGallery: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bindingState by viewModel.bindingState.collectAsStateWithLifecycle()
    val zoomRatio by viewModel.zoomRatio.collectAsStateWithLifecycle()
    val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()
    val isPaused by viewModel.isPaused.collectAsStateWithLifecycle()
    val hasHardwareCamera by viewModel.hasHardwareCamera.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasCameraPermission = result[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        hasAudioPermission = result[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.openInEditor(uri)
    }

    var showTeleprompterDialog by remember { mutableStateOf(false) }
    var viewfinderSize by remember { mutableStateOf(IntSize(1080, 1440)) }
    var previewViewHolder by remember { mutableStateOf<PreviewView?>(null) }

    // Unified real-time zero-lag GPU ColorMatrix
    val combinedMatrixValues = remember(
        state.activeFilter,
        state.filterIntensity,
        state.adjustments,
        state.autoEnhanceHdr,
        state.manualControls.whiteBalance,
        state.manualControls.kelvin,
        state.manualControls.evCompensation
    ) {
        FilterCatalog.buildCombinedColorMatrix(
            filter = state.activeFilter,
            intensity = state.filterIntensity,
            adjustments = state.adjustments,
            autoEnhance = state.autoEnhanceHdr,
            kelvin = state.manualControls.kelvin,
            whiteBalance = state.manualControls.whiteBalance,
            extraEv = if (!hasHardwareCamera) state.manualControls.evCompensation * 0.5f else 0f
        )
    }

    // Rebind CameraX whenever lens, video mode, quality, fps, or stabilization changes
    LaunchedEffect(
        hasCameraPermission,
        previewViewHolder,
        state.lensFacing,
        state.isVideoLikeMode,
        state.videoQuality,
        state.videoFps,
        state.stabilizationEnabled
    ) {
        val pv = previewViewHolder ?: return@LaunchedEffect
        if (hasCameraPermission) {
            viewModel.cameraEngine.bind(
                lifecycleOwner = lifecycleOwner,
                previewView = pv,
                lensFacing = state.lensFacing,
                isVideoMode = state.isVideoLikeMode,
                videoQuality = state.videoQuality,
                videoFps = state.videoFps,
                stabilizationEnabled = state.stabilizationEnabled,
                flashMode = state.flashMode
            )
        }
    }

    // Apply zero-lag GPU RenderEffect ColorMatrix on API 31+ directly to TextureView PreviewView
    LaunchedEffect(previewViewHolder, combinedMatrixValues) {
        val pv = previewViewHolder ?: return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val androidMatrix = AndroidColorMatrix(combinedMatrixValues)
            val effect = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(androidMatrix))
            pv.setRenderEffect(effect)
        }
    }

    // Brief white shutter flash pulse on photo capture
    var flashVisible by remember { mutableStateOf(false) }
    var lastFlashTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(state.shutterFlashTick) {
        if (state.shutterFlashTick > lastFlashTick) {
            lastFlashTick = state.shutterFlashTick
            flashVisible = true
            kotlinx.coroutines.delay(95)
            flashVisible = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── TOP CONTROL BAR (clean 3-part alignment) ──
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                IconButton(
                    onClick = { viewModel.cycleFlash() },
                    modifier = Modifier.size(52.dp).testTag("flash_button")
                ) {
                    Icon(
                        imageVector = when (state.flashMode) {
                            FlashModeOption.OFF -> Icons.Rounded.FlashOff
                            FlashModeOption.AUTO -> Icons.Rounded.FlashAuto
                            FlashModeOption.ON -> Icons.Rounded.FlashOn
                            FlashModeOption.TORCH -> Icons.Rounded.FlashlightOn
                        },
                        contentDescription = "Flash mode ${state.flashMode.label}",
                        tint = if (state.flashMode == FlashModeOption.OFF) IvoryWhite else ShutterGold,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // One quiet status chip replaces the three former top pills
                if (isRecording) {
                    RecordingTimerPill(elapsedSec = state.recordingElapsedSec, paused = isPaused)
                } else {
                    Box(Modifier.testTag("top_hdr_pill")) {
                        Box(Modifier.testTag("top_ratio_pill")) {
                            Box(Modifier.testTag("top_slomo_pill")) {
                                Surface(
                                    color = GlassPill,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(999.dp))
                                        .border(0.6.dp, HairlineBorder, RoundedCornerShape(999.dp))
                                        .clickable { viewModel.togglePanel(ActivePanel.SETTINGS) }
                                        .testTag("top_status_pill")
                                ) {
                                    val statusParts = buildList {
                                        add(if (state.autoEnhanceHdr) "HDR+" else "RAW")
                                        add(
                                            if (state.isVideoLikeMode) {
                                                "${state.videoQuality.label} · ${state.videoFps.label}"
                                            } else state.aspectRatio.label
                                        )
                                        if (state.mode == CaptureMode.SLOMO) {
                                            add(state.slowMoSpeed.label.substringBefore(" "))
                                        }
                                    }
                                    Text(
                                        text = statusParts.joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = IvoryWhite,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { viewModel.cycleGrid() },
                        modifier = Modifier.size(52.dp).testTag("grid_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GridOn,
                            contentDescription = "Cycle composition grid",
                            tint = if (state.gridOverlay.name == "OFF") SilverLabel else ShutterGold,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(
                        onClick = { viewModel.toggleMoreSheet() },
                        modifier = Modifier.size(52.dp).testTag("settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Camera settings",
                            tint = if (state.activeDrawer != ActivePanel.NONE) ShutterGold else IvoryWhite,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            // ── VIEWFINDER CANVAS ──
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF0A0A0D))
                    .onSizeChanged { viewfinderSize = it }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, zoomChange, _ ->
                            if (zoomChange != 1f) {
                                viewModel.setZoom(zoomRatio * zoomChange)
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { offset ->
                                val nx = (offset.x / viewfinderSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val ny = (offset.y / viewfinderSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                viewModel.handleTapToFocus(Offset(nx, ny))
                            }
                        )
                    }
            ) {
                val showRealCamera = hasCameraPermission && hasHardwareCamera &&
                    bindingState !is CameraBindingState.Unavailable

                if (showRealCamera) {
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).apply {
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                                previewViewHolder = this
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // Live filtered hero sample canvas (zero-crash permission/emulator fallback, downsampled for 2GB RAM)
                    val heroRequest = remember(context) {
                        ImageRequest.Builder(context)
                            .data(R.drawable.img_camera_hero_1798139342053)
                            .size(720, 1280)
                            .crossfade(false)
                            .build()
                    }
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_camera_hero_1798139342053)
                    } else null
                    val liveColorFilter = remember(combinedMatrixValues) {
                        ColorFilter.colorMatrix(ComposeColorMatrix(combinedMatrixValues))
                    }
                    AsyncImage(
                        model = heroRequest,
                        contentDescription = "Camera viewfinder preview",
                        placeholder = previewPainter,
                        error = previewPainter,
                        colorFilter = liveColorFilter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Portrait Mode optical depth ring & studio lighting preview
                if (state.mode == CaptureMode.PORTRAIT) {
                    PortraitPreviewMask(settings = state.portraitSettings)
                }

                // Dynamic Zebra Highlight Warning Overlay (reacts to live Y-plane clipping)
                if (state.showZebraClipping) {
                    ZebraOverlay(clipFlow = viewModel.cameraEngine.highlightClipRatio)
                }

                // Composition Grids, Anamorphic 2.39:1 Bars & Social Safe Zones
                CompositionGridOverlay(
                    grid = state.gridOverlay,
                    showSocialSafeZones = state.showSafeZones,
                    aspectRatio = state.aspectRatio
                )

                // Hardware Horizon Spirit Level (isolated collector — zero full-screen recompositions!)
                if (state.showHorizonLevel) {
                    LiveHorizonLevelOverlay(horizonFlow = viewModel.horizonSensor.state)
                }

                // 90s Vintage Film Date Stamp Preview
                if (state.showRetroDateStamp) {
                    RetroDateStampOverlay()
                }

                // Focus Reticle
                state.focusIndicator?.let { focus ->
                    FocusReticleOverlay(
                        state = focus,
                        viewWidthPx = viewfinderSize.width,
                        viewHeightPx = viewfinderSize.height
                    )
                }

                // Top Viewfinder Telemetry Row (Histogram + Active Lens/Filter Tag)
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (state.showHistogram) {
                            LiveCameraHistogramOverlay(
                                histogramFlow = viewModel.cameraEngine.liveHistogram,
                                clipFlow = viewModel.cameraEngine.highlightClipRatio,
                                fallbackBins = state.histogramBins,
                                hasLiveCamera = showRealCamera
                            )
                        }
                        if (!showRealCamera) {
                            Surface(
                                color = ObsidianBlack.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.border(0.6.dp, ShutterGold.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                            ) {
                                Text(
                                    text = if (!hasCameraPermission) "PREVIEW · TAP ENABLE" else "DEMO LENS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ShutterGold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Active Filter Pill
                    Surface(
                        color = GlassPill,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .border(0.6.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(999.dp))
                            .clickable { viewModel.togglePanel(ActivePanel.FILTERS) }
                            .testTag("active_filter_badge")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FilterVintage,
                                contentDescription = "Active filter",
                                tint = ShutterGold,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = state.activeFilter.name.uppercase(Locale.US),
                                style = MaterialTheme.typography.labelSmall,
                                color = IvoryWhite,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Creator Teleprompter Overlay (Creator mode only)
                if (state.mode == CaptureMode.CREATOR && state.teleprompter.enabled) {
                    TeleprompterOverlay(
                        state = state.teleprompter,
                        onTogglePlay = { viewModel.toggleTeleprompterPlay() },
                        onEditScript = { showTeleprompterDialog = true },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 56.dp)
                    )
                }

                // Permission Prompt Banner (non-blocking — user can already test all filters & editor!)
                if (!hasCameraPermission) {
                    Surface(
                        color = ObsidianBlack.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                            .border(1.dp, ShutterGold.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Text(
                                text = "Live Camera Access",
                                style = MaterialTheme.typography.titleMedium,
                                color = IvoryWhite
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Enable your camera for real-time filters, portrait depth, manual dials, and 4K video.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SilverLabel
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        permissionLauncher.launch(
                                            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ShutterGold,
                                        contentColor = ObsidianBlack
                                    ),
                                    modifier = Modifier.testTag("enable_camera_button")
                                ) {
                                    Text("Enable Camera", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Countdown Timer Overlay
                if (state.countdownValue > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ObsidianBlack.copy(alpha = 0.42f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.countdownValue.toString(),
                            fontSize = 96.sp,
                            fontWeight = FontWeight.Bold,
                            color = ShutterGold
                        )
                    }
                }

                // Bottom Viewfinder Floating Controls: Zoom Stops + Quick Tool Icons
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = 12.dp, start = 12.dp, end = 12.dp)
                ) {
                    // Optical Zoom Selector + AE/AF Lock + Teleprompter
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ZoomStopRow(
                            currentZoom = zoomRatio,
                            onSelectZoom = { viewModel.setZoom(it) }
                        )
                        Surface(
                            color = if (state.manualControls.aeAfLocked) ShutterGold else GlassPill,
                            shape = CircleShape,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable { viewModel.toggleAeAfLock() }
                                .testTag("ae_af_lock_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (state.manualControls.aeAfLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                    contentDescription = "Lock AE/AF",
                                    tint = if (state.manualControls.aeAfLocked) ObsidianBlack else IvoryWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (state.mode == CaptureMode.CREATOR) {
                            Surface(
                                color = if (state.teleprompter.enabled) ShutterGold else GlassPill,
                                shape = CircleShape,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable { viewModel.toggleTeleprompter() }
                                    .testTag("toggle_teleprompter_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Subtitles,
                                        contentDescription = "Toggle teleprompter",
                                        tint = if (state.teleprompter.enabled) ObsidianBlack else IvoryWhite,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Live EXIF mini bar for PRO / Portrait
                    if (state.mode == CaptureMode.PRO || state.mode == CaptureMode.PORTRAIT) {
                        Surface(
                            color = ObsidianBlack.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = state.buildLiveExifSummary(),
                                style = MaterialTheme.typography.labelSmall,
                                color = ShutterGold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Capture Toast Notification
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.toastMessage != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 56.dp)
                ) {
                    Surface(
                        color = ObsidianBlack.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.border(0.6.dp, ShutterGold.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                    ) {
                        Text(
                            text = state.toastMessage.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = IvoryWhite,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }

                // Shutter white blink effect
                if (flashVisible) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White.copy(alpha = 0.72f))
                    )
                }
            }

            // ── SINGLE TABBED TOOL SHEET ──
            AnimatedVisibility(
                visible = state.activeDrawer != ActivePanel.NONE,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                val activeTab = if (state.activeDrawer in CAMERA_SHEET_TABS) {
                    state.activeDrawer
                } else state.lastSheetTab
                CameraToolSheet(
                    selectedTab = activeTab,
                    onSelectTab = viewModel::setSheetTab,
                    onImportPhoto = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onClose = viewModel::closePanels
                ) { tab ->
                    when (tab) {
                        ActivePanel.FILTERS -> FilterStripPanel(
                            selectedCategory = state.selectedCategory,
                            activeFilter = state.activeFilter,
                            intensity = state.filterIntensity,
                            autoEnhanceHdr = state.autoEnhanceHdr,
                            customRecipes = state.customRecipes,
                            onSelectCategory = viewModel::selectCategory,
                            onSelectFilter = viewModel::selectFilter,
                            onIntensityChange = viewModel::setFilterIntensity,
                            onToggleAutoHdr = viewModel::toggleAutoEnhanceHdr,
                            onSaveRecipe = viewModel::saveCustomRecipe,
                            onApplyRecipe = viewModel::applyRecipe,
                            onDeleteRecipe = viewModel::deleteRecipe
                        )
                        ActivePanel.ADJUSTMENTS -> AdjustmentsPanel(
                            adjustments = state.adjustments,
                            onUpdate = viewModel::updateAdjustments,
                            onReset = viewModel::resetAdjustments
                        )
                        ActivePanel.PRO_DIALS -> ProManualDialsPanel(
                            manual = state.manualControls,
                            onUpdateManual = viewModel::updateManualControls,
                            onSelectWb = viewModel::setWhiteBalancePreset
                        )
                        ActivePanel.PORTRAIT -> PortraitControlPanel(
                            settings = state.portraitSettings,
                            onApertureChange = viewModel::setPortraitAperture,
                            onLightingSelect = viewModel::setPortraitLighting,
                            onToggleSubjectCutout = viewModel::toggleSubjectCutout
                        )
                        ActivePanel.SETTINGS -> QuickSettingsPanel(
                            grid = state.gridOverlay,
                            aspectRatio = state.aspectRatio,
                            timer = state.timerOption,
                            showHorizon = state.showHorizonLevel,
                            showHistogram = state.showHistogram,
                            showZebra = state.showZebraClipping,
                            showSafeZones = state.showSafeZones,
                            showDateStamp = state.showRetroDateStamp,
                            isVideoMode = state.isVideoLikeMode,
                            isSlowMo = state.mode == CaptureMode.SLOMO,
                            videoQuality = state.videoQuality,
                            videoFps = state.videoFps,
                            slowMoSpeed = state.slowMoSpeed,
                            stabilization = state.stabilizationEnabled,
                            audioEnabled = state.audioEnabled,
                            onGridSelect = viewModel::setGrid,
                            onRatioSelect = viewModel::setAspectRatio,
                            onTimerSelect = { viewModel.cycleTimer() },
                            onToggleHorizon = viewModel::toggleHorizonLevel,
                            onToggleHistogram = viewModel::toggleHistogram,
                            onToggleZebra = viewModel::toggleZebraClipping,
                            onToggleSafeZones = viewModel::toggleSafeZones,
                            onToggleDateStamp = viewModel::toggleDateStamp,
                            onVideoQualitySelect = viewModel::setVideoQuality,
                            onVideoFpsSelect = viewModel::setVideoFps,
                            onSlowMoSpeedSelect = viewModel::setSlowMoSpeed,
                            onToggleStabilization = viewModel::toggleStabilization,
                            onToggleAudio = viewModel::toggleAudio
                        )
                        ActivePanel.EXPORT -> ExportStudioPanel(
                            options = state.editorExportOptions,
                            isExporting = state.isExporting,
                            onUpdateOptions = viewModel::updateEditorExportOptions,
                            onSave = { viewModel.exportEditedPhoto(shareAfter = false) },
                            onSaveAndShare = { viewModel.exportEditedPhoto(shareAfter = true) }
                        )
                        else -> Unit
                    }
                }
            }

            // ── QUICK TOOL ROW (3 aligned buttons) ──
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp, start = 12.dp, end = 12.dp)
            ) {
                ToolToggleChip(
                    label = "FILTERS",
                    icon = Icons.Rounded.FilterVintage,
                    active = state.activeDrawer == ActivePanel.FILTERS,
                    onClick = { viewModel.togglePanel(ActivePanel.FILTERS) },
                    testTag = "drawer_filters_button"
                )
                ToolToggleChip(
                    label = "TUNE",
                    icon = Icons.Rounded.Tune,
                    active = state.activeDrawer == ActivePanel.ADJUSTMENTS,
                    onClick = { viewModel.togglePanel(ActivePanel.ADJUSTMENTS) },
                    testTag = "drawer_tone_button"
                )
                ToolToggleChip(
                    label = "MORE",
                    icon = Icons.Rounded.AutoAwesome,
                    active = state.activeDrawer != ActivePanel.NONE &&
                        state.activeDrawer != ActivePanel.FILTERS &&
                        state.activeDrawer != ActivePanel.ADJUSTMENTS,
                    onClick = viewModel::toggleMoreSheet,
                    testTag = "drawer_more_button"
                )
            }

            // ── COMPACT MODE STRIP ──
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                items(CaptureMode.entries) { mode ->
                    val selected = state.mode == mode
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) ShutterGold else SilverLabel,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        letterSpacing = 1.sp,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { viewModel.selectMode(mode) }
                            .padding(horizontal = 4.dp)
                            .testTag("mode_${mode.name.lowercase()}")
                    )
                }
            }

            // ── SHUTTER DECK ──
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                // Gallery Thumbnail Preview
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1A1A22))
                        .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenGallery)
                        .testTag("gallery_button"),
                    contentAlignment = Alignment.Center
                ) {
                    val last = state.lastCapturedItem
                    if (last != null) {
                        AsyncImage(
                            model = last.uri,
                            contentDescription = "Open gallery",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = "Open gallery",
                            tint = SilverLabel,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Pause/Resume button when recording video
                if (isRecording) {
                    IconButton(
                        onClick = { viewModel.cameraEngine.togglePauseRecording() },
                        modifier = Modifier
                            .size(52.dp)
                            .background(Color(0xFF1E1E26), CircleShape)
                            .border(1.dp, HairlineBorder, CircleShape)
                            .testTag("pause_recording_button")
                    ) {
                        Icon(
                            imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (isPaused) "Resume recording" else "Pause recording",
                            tint = IvoryWhite
                        )
                    }
                }

                // Primary Shutter / Record Button with crisp tactile haptic click
                ShutterButton(
                    isVideoMode = state.isVideoLikeMode,
                    isRecording = isRecording,
                    isCapturing = state.isCapturing,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.onShutterClicked(hasAudioPermission)
                    }
                )

                // Flip Lens Button
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.flipCamera()
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .background(Color(0xFF1A1A22), CircleShape)
                        .border(1.dp, HairlineBorder, CircleShape)
                        .testTag("flip_camera_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cameraswitch,
                        contentDescription = "Switch front and rear camera",
                        tint = IvoryWhite,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }

    if (showTeleprompterDialog) {
        TeleprompterEditorDialog(
            initialScript = state.teleprompter.script,
            initialSpeed = state.teleprompter.speed,
            onDismiss = { showTeleprompterDialog = false },
            onSave = { script, speed ->
                viewModel.updateTeleprompterScript(script)
                viewModel.updateTeleprompterSpeed(speed)
                showTeleprompterDialog = false
            }
        )
    }
}

@Composable
private fun ShutterButton(
    isVideoMode: Boolean,
    isRecording: Boolean,
    isCapturing: Boolean,
    onClick: () -> Unit
) {
    val outerColor = if (isVideoMode) Color.White else Color.White
    val innerColor = when {
        isRecording -> RecordRed
        isVideoMode -> RecordRed
        else -> IvoryWhite
    }
    val innerSize = if (isRecording) 30.dp else 60.dp
    val innerShape = if (isRecording) RoundedCornerShape(8.dp) else CircleShape

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(76.dp)
            .clip(CircleShape)
            .border(3.dp, outerColor, CircleShape)
            .clickable(enabled = !isCapturing, onClick = onClick)
            .testTag("shutter_button")
    ) {
        Box(
            modifier = Modifier
                .size(innerSize)
                .clip(innerShape)
                .background(innerColor)
                .alpha(if (isCapturing) 0.55f else 1f)
        )
    }
}

@Composable
private fun ZoomStopRow(
    currentZoom: Float,
    onSelectZoom: (Float) -> Unit
) {
    val stops = listOf(1f to "1×", 2f to "2×", 3f to "3×")
    Surface(
        color = GlassPill,
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier.border(0.6.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(999.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            stops.forEach { (ratio, label) ->
                val active = kotlin.math.abs(currentZoom - ratio) < 0.35f
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (active) ShutterGold else Color.Transparent)
                        .clickable { onSelectZoom(ratio) }
                        .testTag("zoom_${label.replace("×", "x")}")
                ) {
                    Text(
                        text = if (active) "${String.format(Locale.US, "%.0f", currentZoom.coerceAtLeast(1f))}×" else label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) ObsidianBlack else IvoryWhite,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordingTimerPill(elapsedSec: Long, paused: Boolean) {
    val infinite = rememberInfiniteTransition(label = "rec_pulse")
    val dotAlpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "rec_dot"
    )
    val mins = elapsedSec / 60
    val secs = elapsedSec % 60
    Surface(
        color = RecordRed.copy(alpha = 0.92f),
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(if (paused) 0.4f else dotAlpha)
                    .background(Color.White, CircleShape)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = String.format(Locale.US, "%s %02d:%02d", if (paused) "PAUSED" else "REC", mins, secs),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ToolToggleChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = if (active) ShutterGold.copy(alpha = 0.18f) else Color.Transparent,
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier
            .height(52.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) ShutterGold else SilverLabel,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) ShutterGold else SilverLabel,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}
