package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.filters.FilterCatalog
import com.example.data.model.FilterCategory
import com.example.ui.components.AdjustmentsPanel
import com.example.ui.components.ExportStudioPanel
import com.example.ui.components.FilterStripPanel
import com.example.ui.components.PortraitControlPanel
import com.example.ui.components.PortraitPreviewMask
import com.example.ui.components.RetroDateStampOverlay
import com.example.ui.state.CameraViewModel
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IvoryWhite
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ShutterGold
import com.example.ui.theme.SilverLabel
import kotlin.math.roundToInt

private enum class EditorTab(val label: String) {
    FILTERS("FILTERS"),
    ADJUST("TONE"),
    PORTRAIT("BOKEH"),
    EXPORT("EXPORT")
}

@Composable
fun DarkroomEditorScreen(
    viewModel: CameraViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val srcBitmap = state.editorSourceBitmap
    var activeTab by remember { mutableStateOf(EditorTab.FILTERS) }
    var selectedCategory by remember { mutableStateOf(FilterCategory.ALL) }
    var compareSplitEnabled by remember { mutableStateOf(false) }
    var splitFraction by remember { mutableFloatStateOf(0.5f) }
    var canvasSize by remember { mutableStateOf(IntSize(1080, 1080)) }

    val colorMatrixArr = remember(
        state.editorFilter,
        state.editorIntensity,
        state.editorAdjustments,
        state.editorAutoEnhance
    ) {
        FilterCatalog.buildCombinedColorMatrix(
            filter = state.editorFilter,
            intensity = state.editorIntensity,
            adjustments = state.editorAdjustments,
            autoEnhance = state.editorAutoEnhance
        )
    }
    val liveFilter = remember(colorMatrixArr) {
        ColorFilter.colorMatrix(ComposeColorMatrix(colorMatrixArr))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("editor_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = IvoryWhite)
                }
                Text(
                    text = "Darkroom",
                    style = MaterialTheme.typography.titleMedium,
                    color = IvoryWhite
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { viewModel.toggleEditorAutoEnhance() },
                    modifier = Modifier.testTag("editor_hdr_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Auto enhance HDR",
                        tint = if (state.editorAutoEnhance) ShutterGold else SilverLabel
                    )
                }
                IconButton(
                    onClick = { compareSplitEnabled = !compareSplitEnabled },
                    modifier = Modifier.testTag("editor_compare_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Compare,
                        contentDescription = "Before and after compare",
                        tint = if (compareSplitEnabled) ShutterGold else SilverLabel
                    )
                }
                IconButton(
                    onClick = { viewModel.resetEditorAdjustments() },
                    modifier = Modifier.testTag("editor_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Reset edits",
                        tint = SilverLabel
                    )
                }
            }
        }

        // Photo Canvas with Interactive Draggable Before/After Split Compare
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF0C0C10))
                .onSizeChanged { canvasSize = it }
                .pointerInput(compareSplitEnabled, activeTab, state.editorPortraitEnabled) {
                    if (compareSplitEnabled) {
                        detectHorizontalDragGestures { _, dragAmount ->
                            val delta = dragAmount / canvasSize.width.coerceAtLeast(1)
                            splitFraction = (splitFraction + delta).coerceIn(0.08f, 0.92f)
                        }
                    } else if (activeTab == EditorTab.PORTRAIT && state.editorPortraitEnabled) {
                        detectTapGestures { offset ->
                            viewModel.setEditorPortraitFocus(
                                Offset(
                                    (offset.x / canvasSize.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                    (offset.y / canvasSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                )
                            )
                        }
                    }
                }
        ) {
            if (srcBitmap != null) {
                val imageBitmap = remember(srcBitmap) { srcBitmap.asImageBitmap() }

                // Edited layer
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "Edited photo",
                    colorFilter = liveFilter,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                // Portrait Bokeh / Lighting live preview
                if (state.editorPortraitEnabled) {
                    PortraitPreviewMask(settings = state.editorPortraitSettings)
                }

                // 90s Vintage Film Date Stamp Preview
                if (state.editorExportOptions.showRetroDateStamp) {
                    RetroDateStampOverlay()
                }

                // Original "BEFORE" layer clipped to left side when split compare is active
                if (compareSplitEnabled) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithContent {
                                clipRect(right = size.width * splitFraction) {
                                    this@drawWithContent.drawContent()
                                }
                            }
                    ) {
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = "Original photo before edits",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Split Divider Handle
                    val lineX = (canvasSize.width * splitFraction).roundToInt()
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset { IntOffset(lineX - 1, 0) }
                            .width(2.dp)
                            .fillMaxSize()
                            .background(ShutterGold)
                    )
                    Surface(
                        color = ShutterGold,
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset { IntOffset(lineX - 36, 0) }
                            .size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Compare, contentDescription = null, tint = ObsidianBlack, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Toast feedback
                state.toastMessage?.let { msg ->
                    Surface(
                        color = ObsidianBlack.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                            .border(0.6.dp, ShutterGold.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = IvoryWhite,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Active Panel Controls
        when (activeTab) {
            EditorTab.FILTERS -> FilterStripPanel(
                selectedCategory = selectedCategory,
                activeFilter = state.editorFilter,
                intensity = state.editorIntensity,
                autoEnhanceHdr = state.editorAutoEnhance,
                customRecipes = state.customRecipes,
                onSelectCategory = { selectedCategory = it },
                onSelectFilter = viewModel::setEditorFilter,
                onIntensityChange = viewModel::setEditorIntensity,
                onToggleAutoHdr = viewModel::toggleEditorAutoEnhance
            )
            EditorTab.ADJUST -> AdjustmentsPanel(
                adjustments = state.editorAdjustments,
                onUpdate = viewModel::updateEditorAdjustments,
                onReset = viewModel::resetEditorAdjustments
            )
            EditorTab.PORTRAIT -> Column {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (state.editorPortraitEnabled) "Depth Bokeh Active (tap photo to refocus)" else "Enable Portrait Depth Bokeh",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.editorPortraitEnabled) ShutterGold else SilverLabel
                    )
                    Surface(
                        color = if (state.editorPortraitEnabled) ShutterGold else Color(0xFF1F1F28),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { viewModel.toggleEditorPortrait() }
                            .testTag("editor_bokeh_toggle")
                    ) {
                        Text(
                            text = if (state.editorPortraitEnabled) "ON" else "OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.editorPortraitEnabled) ObsidianBlack else IvoryWhite,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
                PortraitControlPanel(
                    settings = state.editorPortraitSettings,
                    onApertureChange = viewModel::setEditorPortraitAperture,
                    onLightingSelect = viewModel::setEditorPortraitLighting
                )
            }
            EditorTab.EXPORT -> ExportStudioPanel(
                options = state.editorExportOptions,
                isExporting = state.isExporting,
                onUpdateOptions = viewModel::updateEditorExportOptions,
                onSave = { viewModel.exportEditedPhoto(shareAfter = false) },
                onSaveAndShare = { viewModel.exportEditedPhoto(shareAfter = true) }
            )
        }

        // Bottom Editor Tabs
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianBlack)
                .border(0.5.dp, HairlineBorder)
                .padding(vertical = 8.dp)
        ) {
            EditorTabItem(EditorTab.FILTERS, Icons.Rounded.FilterVintage, activeTab == EditorTab.FILTERS) {
                activeTab = EditorTab.FILTERS
            }
            EditorTabItem(EditorTab.ADJUST, Icons.Rounded.Tune, activeTab == EditorTab.ADJUST) {
                activeTab = EditorTab.ADJUST
            }
            EditorTabItem(EditorTab.PORTRAIT, Icons.Rounded.BlurOn, activeTab == EditorTab.PORTRAIT) {
                activeTab = EditorTab.PORTRAIT
            }
            EditorTabItem(EditorTab.EXPORT, Icons.Rounded.Download, activeTab == EditorTab.EXPORT) {
                activeTab = EditorTab.EXPORT
            }
        }
    }
}

@Composable
private fun EditorTabItem(
    tab: EditorTab,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("editor_tab_${tab.name.lowercase()}")
    ) {
        Icon(
            imageVector = icon,
            contentDescription = tab.label,
            tint = if (selected) ShutterGold else MutedSteel,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) ShutterGold else MutedSteel,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
