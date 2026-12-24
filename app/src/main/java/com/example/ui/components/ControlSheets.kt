package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AspectRatioOption
import com.example.data.model.ColorAdjustments
import com.example.data.model.ExportFormat
import com.example.data.model.ExportOptions
import com.example.data.model.ExportResolution
import com.example.data.model.FrameStampStyle
import com.example.data.model.GridOverlay
import com.example.data.model.ManualControlsState
import com.example.data.model.PortraitLighting
import com.example.data.model.PortraitSettings
import com.example.data.model.SlowMoSpeed
import com.example.data.model.TimerOption
import com.example.data.model.VideoFpsOption
import com.example.data.model.VideoQualityOption
import com.example.data.model.WhiteBalancePreset
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IvoryWhite
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ShutterGold
import com.example.ui.theme.SilverLabel
import java.util.Locale
import kotlin.math.roundToInt

/** Manual Pro Camera Dials Bar (ISO, Shutter Speed, EV, White Balance, Manual Focus) */
@Composable
fun ProManualDialsPanel(
    manual: ManualControlsState,
    onUpdateManual: ((ManualControlsState) -> ManualControlsState) -> Unit,
    onSelectWb: (WhiteBalancePreset) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeDial by remember { mutableStateOf("EV") }
    val isoOptions = listOf(50, 100, 200, 400, 800, 1600, 3200)
    val shutterOptions = listOf(4000, 2000, 1000, 500, 250, 125, 60, 30, 15, 8, 4)

    Surface(
        color = CharcoalSurface.copy(alpha = 0.94f),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(0.5.dp, HairlineBorder, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            // Readout Selector Tabs
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                DialTab(
                    label = "ISO",
                    value = if (manual.isoAuto) "AUTO" else manual.isoValue.toString(),
                    selected = activeDial == "ISO",
                    onClick = { activeDial = "ISO" }
                )
                DialTab(
                    label = "SHUTTER",
                    value = if (manual.shutterAuto) "AUTO" else "1/${manual.shutterDenominator}",
                    selected = activeDial == "S",
                    onClick = { activeDial = "S" }
                )
                DialTab(
                    label = "EV",
                    value = String.format(Locale.US, "%+.1f", manual.evCompensation),
                    selected = activeDial == "EV",
                    onClick = { activeDial = "EV" }
                )
                DialTab(
                    label = "WB",
                    value = if (manual.whiteBalance == WhiteBalancePreset.AUTO) "AUTO" else "${manual.kelvin}K",
                    selected = activeDial == "WB",
                    onClick = { activeDial = "WB" }
                )
                DialTab(
                    label = "FOCUS",
                    value = if (!manual.manualFocusEnabled) "AF" else "${(manual.focusDistance * 100).roundToInt()}%",
                    selected = activeDial == "MF",
                    onClick = { activeDial = "MF" }
                )
            }

            Spacer(Modifier.height(10.dp))

            when (activeDial) {
                "ISO" -> {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            OptionChip("AUTO", manual.isoAuto) {
                                onUpdateManual { it.copy(isoAuto = true) }
                            }
                        }
                        items(isoOptions) { iso ->
                            OptionChip(iso.toString(), !manual.isoAuto && manual.isoValue == iso) {
                                onUpdateManual { it.copy(isoAuto = false, isoValue = iso) }
                            }
                        }
                    }
                }
                "S" -> {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            OptionChip("AUTO", manual.shutterAuto) {
                                onUpdateManual { it.copy(shutterAuto = true) }
                            }
                        }
                        items(shutterOptions) { den ->
                            OptionChip("1/$den", !manual.shutterAuto && manual.shutterDenominator == den) {
                                onUpdateManual { it.copy(shutterAuto = false, shutterDenominator = den) }
                            }
                        }
                    }
                }
                "EV" -> {
                    LabeledSliderRow(
                        label = "EXPOSURE",
                        valueText = String.format(Locale.US, "%+.1f EV", manual.evCompensation),
                        value = manual.evCompensation,
                        range = -3f..3f,
                        onValueChange = { ev -> onUpdateManual { it.copy(evCompensation = ev) } }
                    )
                }
                "WB" -> {
                    Column {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(WhiteBalancePreset.entries) { preset ->
                                OptionChip(preset.label, manual.whiteBalance == preset) {
                                    onSelectWb(preset)
                                }
                            }
                        }
                        if (manual.whiteBalance != WhiteBalancePreset.AUTO) {
                            Spacer(Modifier.height(6.dp))
                            LabeledSliderRow(
                                label = "KELVIN",
                                valueText = "${manual.kelvin}K",
                                value = manual.kelvin.toFloat(),
                                range = 2800f..8000f,
                                onValueChange = { k ->
                                    onUpdateManual { it.copy(kelvin = (k / 100f).roundToInt() * 100) }
                                }
                            )
                        }
                    }
                }
                "MF" -> {
                    Column {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OptionChip("AUTO AF", !manual.manualFocusEnabled) {
                                onUpdateManual { it.copy(manualFocusEnabled = false) }
                            }
                            OptionChip("MANUAL MF", manual.manualFocusEnabled) {
                                onUpdateManual { it.copy(manualFocusEnabled = true) }
                            }
                        }
                        if (manual.manualFocusEnabled) {
                            Spacer(Modifier.height(6.dp))
                            LabeledSliderRow(
                                label = "MACRO → INF",
                                valueText = "${(manual.focusDistance * 100).roundToInt()}%",
                                value = manual.focusDistance,
                                range = 0f..1f,
                                onValueChange = { d -> onUpdateManual { it.copy(focusDistance = d) } }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Portrait Mode Aperture f-stop & Studio Lighting Panel */
@Composable
fun PortraitControlPanel(
    settings: PortraitSettings,
    onApertureChange: (Float) -> Unit,
    onLightingSelect: (PortraitLighting) -> Unit,
    onToggleSubjectCutout: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CharcoalSurface.copy(alpha = 0.94f),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(0.5.dp, HairlineBorder, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            LabeledSliderRow(
                label = if (settings.useSubjectCutout) "AI SUBJECT CUTOUT BOKEH" else "RADIAL DEPTH BLUR",
                valueText = "f/${String.format(Locale.US, "%.1f", settings.aperture)}",
                value = settings.aperture,
                range = 1.4f..16f,
                onValueChange = onApertureChange
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onToggleSubjectCutout != null) {
                    item {
                        OptionChip(
                            label = if (settings.useSubjectCutout) "AI CUTOUT ✓" else "RADIAL BLUR",
                            selected = settings.useSubjectCutout,
                            onClick = onToggleSubjectCutout
                        )
                    }
                }
                items(PortraitLighting.entries) { light ->
                    OptionChip(light.label.uppercase(Locale.US), settings.lighting == light) {
                        onLightingSelect(light)
                    }
                }
            }
        }
    }
}

/** Fine-grained Color Grading Adjustments Panel (used in both Camera & Darkroom Editor) */
@Composable
fun AdjustmentsPanel(
    adjustments: ColorAdjustments,
    onUpdate: ((ColorAdjustments) -> ColorAdjustments) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTool by remember { mutableStateOf("EXP") }
    val tools = listOf(
        "EXP" to "Exposure",
        "CON" to "Contrast",
        "SAT" to "Saturation",
        "WRM" to "Warmth",
        "TNT" to "Tint",
        "SHD" to "Shadows",
        "HL" to "Highlights",
        "SHP" to "Clarity",
        "FAD" to "Fade",
        "GRN" to "Grain",
        "VIG" to "Vignette"
    )

    Surface(
        color = CharcoalSurface.copy(alpha = 0.94f),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(0.5.dp, HairlineBorder, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            val (currentVal, range) = when (selectedTool) {
                "EXP" -> adjustments.exposure to (-1f..1f)
                "CON" -> adjustments.contrast to (-1f..1f)
                "SAT" -> adjustments.saturation to (-1f..1f)
                "WRM" -> adjustments.warmth to (-1f..1f)
                "TNT" -> adjustments.tint to (-1f..1f)
                "SHD" -> adjustments.shadows to (-1f..1f)
                "HL" -> adjustments.highlights to (-1f..1f)
                "SHP" -> adjustments.sharpness to (0f..1f)
                "FAD" -> adjustments.fade to (0f..1f)
                "GRN" -> adjustments.grain to (0f..1f)
                else -> adjustments.vignette to (0f..1f)
            }
            val currentLabel = tools.firstOrNull { it.first == selectedTool }?.second ?: selectedTool

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) {
                    LabeledSliderRow(
                        label = currentLabel.uppercase(Locale.US),
                        valueText = String.format(Locale.US, "%+d", (currentVal * 100).roundToInt()),
                        value = currentVal,
                        range = range,
                        onValueChange = { v ->
                            onUpdate { a ->
                                when (selectedTool) {
                                    "EXP" -> a.copy(exposure = v)
                                    "CON" -> a.copy(contrast = v)
                                    "SAT" -> a.copy(saturation = v)
                                    "WRM" -> a.copy(warmth = v)
                                    "TNT" -> a.copy(tint = v)
                                    "SHD" -> a.copy(shadows = v)
                                    "HL" -> a.copy(highlights = v)
                                    "SHP" -> a.copy(sharpness = v)
                                    "FAD" -> a.copy(fade = v)
                                    "GRN" -> a.copy(grain = v)
                                    else -> a.copy(vignette = v)
                                }
                            }
                        }
                    )
                }
                TextButton(
                    onClick = onReset,
                    enabled = !adjustments.isNeutral
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Reset adjustments",
                        tint = if (adjustments.isNeutral) MutedSteel else ShutterGold,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tools) { (key, label) ->
                    OptionChip(label, selectedTool == key) { selectedTool = key }
                }
            }
        }
    }
}

/** Quick Camera Settings Drawer (Grid, Aspect Ratio, Timer, Level, Histogram, Zebra, Safe Zones) */
@Composable
fun QuickSettingsPanel(
    grid: GridOverlay,
    aspectRatio: AspectRatioOption,
    timer: TimerOption,
    showHorizon: Boolean,
    showHistogram: Boolean,
    showZebra: Boolean,
    showSafeZones: Boolean,
    isVideoMode: Boolean,
    isSlowMo: Boolean,
    videoQuality: VideoQualityOption,
    videoFps: VideoFpsOption,
    slowMoSpeed: SlowMoSpeed,
    stabilization: Boolean,
    audioEnabled: Boolean,
    onGridSelect: (GridOverlay) -> Unit,
    onRatioSelect: (AspectRatioOption) -> Unit,
    onTimerSelect: (TimerOption) -> Unit,
    onToggleHorizon: () -> Unit,
    onToggleHistogram: () -> Unit,
    onToggleZebra: () -> Unit,
    onToggleSafeZones: () -> Unit,
    showDateStamp: Boolean,
    onToggleDateStamp: () -> Unit,
    onVideoQualitySelect: (VideoQualityOption) -> Unit,
    onVideoFpsSelect: (VideoFpsOption) -> Unit,
    onSlowMoSpeedSelect: (SlowMoSpeed) -> Unit,
    onToggleStabilization: () -> Unit,
    onToggleAudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CharcoalSurface.copy(alpha = 0.96f),
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(0.5.dp, HairlineBorder, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (isVideoMode) {
                SectionLabel("VIDEO RESOLUTION & FPS")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VideoQualityOption.entries) { q ->
                        OptionChip(q.label, videoQuality == q) { onVideoQualitySelect(q) }
                    }
                    items(VideoFpsOption.entries) { f ->
                        OptionChip("${f.label} FPS", videoFps == f) { onVideoFpsSelect(f) }
                    }
                    item { OptionChip("EIS ${if (stabilization) "ON" else "OFF"}", stabilization, onToggleStabilization) }
                    item { OptionChip("MIC ${if (audioEnabled) "ON" else "MUTE"}", audioEnabled, onToggleAudio) }
                }
                if (isSlowMo) {
                    SectionLabel("SLOW-MOTION RATE")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SlowMoSpeed.entries.forEach { spd ->
                            OptionChip(spd.label, slowMoSpeed == spd) { onSlowMoSpeedSelect(spd) }
                        }
                    }
                }
                HorizontalDivider(color = HairlineBorder)
            }

            SectionLabel("ASPECT RATIO")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AspectRatioOption.entries) { r ->
                    OptionChip(r.label, aspectRatio == r) { onRatioSelect(r) }
                }
            }

            SectionLabel("PRO GRID & GUIDES")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(GridOverlay.entries) { g ->
                    OptionChip(g.shortLabel, grid == g) { onGridSelect(g) }
                }
            }

            SectionLabel("TIMER & TELEMETRY")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TimerOption.entries) { t ->
                    OptionChip("⏱ ${t.label}", timer == t) { onTimerSelect(t) }
                }
                item { OptionChip("LEVEL", showHorizon, onToggleHorizon) }
                item { OptionChip("HISTO", showHistogram, onToggleHistogram) }
                item { OptionChip("ZEBRA", showZebra, onToggleZebra) }
                item { OptionChip("SAFE ZONE", showSafeZones, onToggleSafeZones) }
                item { OptionChip("'90s DATE", showDateStamp, onToggleDateStamp) }
            }
        }
    }
}

/** High-Definition Export Studio Sheet for Format, Resolution, Crop, Frame Stamp & Share */
@Composable
fun ExportStudioPanel(
    options: ExportOptions,
    isExporting: Boolean,
    onUpdateOptions: ((ExportOptions) -> ExportOptions) -> Unit,
    onSave: () -> Unit,
    onSaveAndShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CharcoalSurface.copy(alpha = 0.96f),
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(0.5.dp, HairlineBorder, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("FORMAT & RESOLUTION")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ExportFormat.entries) { fmt ->
                    OptionChip(fmt.label, options.format == fmt) {
                        onUpdateOptions { it.copy(format = fmt) }
                    }
                }
                items(ExportResolution.entries) { res ->
                    OptionChip(res.label, options.resolution == res) {
                        onUpdateOptions { it.copy(resolution = res) }
                    }
                }
            }

            if (options.format != ExportFormat.PNG) {
                LabeledSliderRow(
                    label = "COMPRESSION QUALITY",
                    valueText = "${options.quality}%",
                    value = options.quality.toFloat(),
                    range = 60f..100f,
                    onValueChange = { q -> onUpdateOptions { it.copy(quality = q.roundToInt()) } }
                )
            }

            SectionLabel("PLATFORM CROP")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OptionChip("ORIG", options.cropRatio == null) {
                        onUpdateOptions { it.copy(cropRatio = null) }
                    }
                }
                items(
                    listOf(
                        AspectRatioOption.RATIO_4_5,
                        AspectRatioOption.RATIO_1_1,
                        AspectRatioOption.RATIO_9_16,
                        AspectRatioOption.RATIO_16_9,
                        AspectRatioOption.RATIO_CINEMA
                    )
                ) { ratio ->
                    OptionChip(ratio.label, options.cropRatio == ratio) {
                        onUpdateOptions { it.copy(cropRatio = ratio) }
                    }
                }
            }

            SectionLabel("EDITORIAL FRAME & EXIF STAMP")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FrameStampStyle.entries) { frame ->
                    OptionChip(frame.label, options.frameStamp == frame) {
                        onUpdateOptions { it.copy(frameStamp = frame) }
                    }
                }
            }
            if (options.frameStamp != FrameStampStyle.NONE) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Show Lens & Filter Stamp", style = MaterialTheme.typography.bodyMedium, color = SilverLabel)
                    Switch(
                        checked = options.showExifMetadata,
                        onCheckedChange = { onUpdateOptions { o -> o.copy(showExifMetadata = it) } },
                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = ShutterGold)
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("90s Film Date Stamp ('26 12 24)", style = MaterialTheme.typography.bodyMedium, color = SilverLabel)
                Switch(
                    checked = options.showRetroDateStamp,
                    onCheckedChange = { onUpdateOptions { o -> o.copy(showRetroDateStamp = it) } },
                    colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = ShutterGold)
                )
            }

            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onSave,
                    enabled = !isExporting,
                    modifier = Modifier.weight(1f).testTag("export_save_button")
                ) {
                    Text(if (isExporting) "Saving..." else "Save HD", color = IvoryWhite)
                }
                Button(
                    onClick = onSaveAndShare,
                    enabled = !isExporting,
                    colors = ButtonDefaults.buttonColors(containerColor = ShutterGold, contentColor = ObsidianBlack),
                    modifier = Modifier.weight(1f).testTag("export_share_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save & Share", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** Dialog to edit Creator Teleprompter script & scroll speed */
@Composable
fun TeleprompterEditorDialog(
    initialScript: String,
    initialSpeed: Float,
    onDismiss: () -> Unit,
    onSave: (String, Float) -> Unit
) {
    var script by remember { mutableStateOf(initialScript) }
    var speed by remember { mutableStateOf(initialSpeed) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GraphiteElevated,
        title = { Text("Creator Teleprompter", color = IvoryWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = script,
                    onValueChange = { script = it },
                    label = { Text("Script") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
                LabeledSliderRow(
                    label = "SCROLL SPEED",
                    valueText = String.format(Locale.US, "%.1f×", speed),
                    value = speed,
                    range = 0.4f..2.5f,
                    onValueChange = { speed = it }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(script, speed) }) {
                Text("Apply", color = ShutterGold, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SilverLabel)
            }
        }
    )
}

@Composable
private fun DialTab(
    label: String,
    value: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) ShutterGold.copy(alpha = 0.16f) else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) ShutterGold else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) ShutterGold else MutedSteel
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) IvoryWhite else SilverLabel,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun OptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) ShutterGold else GraphiteElevated,
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .border(
                width = 0.6.dp,
                color = if (selected) ShutterGold else HairlineBorder,
                shape = RoundedCornerShape(999.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) ObsidianBlack else IvoryWhite,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun LabeledSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = SilverLabel)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = ShutterGold, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = ShutterGold,
                activeTrackColor = ShutterGold,
                inactiveTrackColor = HairlineBorder
            ),
            modifier = Modifier.fillMaxWidth().height(32.dp)
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MutedSteel,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun Box(modifier: Modifier, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Box(modifier = modifier) { content() }
}
