package com.example.data.model

import android.net.Uri
import androidx.compose.ui.geometry.Offset

enum class AppScreen {
    CAMERA,
    GALLERY,
    EDITOR,
    VIDEO_PLAYER
}

enum class CaptureMode(val label: String) {
    SLOMO("SLO-MO"),
    VIDEO("VIDEO"),
    PHOTO("PHOTO"),
    PORTRAIT("PORTRAIT"),
    PRO("PRO"),
    CREATOR("CREATOR")
}

enum class GridOverlay(val label: String, val shortLabel: String) {
    OFF("Off", "OFF"),
    RULE_OF_THIRDS("Rule of Thirds", "3×3"),
    GOLDEN_RATIO("Golden Ratio", "PHI"),
    GOLDEN_SPIRAL("Fibonacci Spiral", "FIB"),
    DIAGONALS("Diagonals", "DIAG"),
    CROSSHAIR("Center Level", "CROSS"),
    SQUARE_GUIDE("Square Crop", "1:1"),
    SOCIAL_SAFE("Reels Safe Zone", "SAFE")
}

enum class AspectRatioOption(val label: String, val widthRatio: Float, val heightRatio: Float) {
    RATIO_4_3("4:3", 3f, 4f),
    RATIO_16_9("16:9", 9f, 16f),
    RATIO_9_16("9:16", 9f, 16f),
    RATIO_1_1("1:1", 1f, 1f),
    RATIO_4_5("4:5", 4f, 5f),
    RATIO_3_2("3:2", 2f, 3f),
    RATIO_CINEMA("2.39:1", 9f, 16f) // Letterboxed anamorphic cinema frame inside 16:9/9:16
}

enum class FlashModeOption(val label: String) {
    OFF("OFF"),
    AUTO("AUTO"),
    ON("ON"),
    TORCH("TORCH")
}

enum class TimerOption(val seconds: Int, val label: String) {
    OFF(0, "OFF"),
    THREE(3, "3s"),
    FIVE(5, "5s"),
    TEN(10, "10s")
}

enum class VideoQualityOption(val label: String) {
    HD_720("720p"),
    FHD_1080("1080p"),
    UHD_4K("4K")
}

enum class VideoFpsOption(val fps: Int, val label: String) {
    FPS_24(24, "24"),
    FPS_30(30, "30"),
    FPS_60(60, "60")
}

enum class SlowMoSpeed(val factor: Float, val label: String) {
    HALF(0.5f, "0.5× 120fps"),
    QUARTER(0.25f, "0.25× 240fps")
}

enum class PortraitLighting(val label: String) {
    NATURAL("Natural"),
    STUDIO("Studio"),
    CONTOUR("Contour"),
    STAGE_MONO("Stage Mono"),
    GOLDEN_RIM("Golden Rim")
}

enum class ExportFormat(val label: String, val extension: String, val mimeType: String) {
    JPEG("JPEG", "jpg", "image/jpeg"),
    PNG("PNG", "png", "image/png"),
    WEBP("WebP", "webp", "image/webp")
}

enum class ExportResolution(val label: String, val maxDimension: Int) {
    HD_1080("HD 1080p", 1920),
    QHD_2K("2K QHD", 2560),
    MAX_ORIGINAL("Max HD+", 4096)
}

enum class FrameStampStyle(val label: String) {
    NONE("None"),
    MINIMAL_WHITE("Gallery White"),
    POLAROID("Film Border"),
    CINEMA_DARK("Cinema Slate")
}

enum class FilterCategory(val label: String) {
    ALL("All"),
    SIGNATURE("Pro HDR"),
    VINTAGE("Vintage"),
    CINEMA("Cinema"),
    CREATOR("Creator"),
    CUSTOM("Saved")
}

enum class WhiteBalancePreset(val label: String, val kelvin: Int) {
    AUTO("AUTO", 5500),
    TUNGSTEN("TUNG", 3200),
    WARM("WARM", 4200),
    DAYLIGHT("DAY", 5600),
    CLOUDY("CLOUD", 6500),
    SHADE("SHADE", 7500)
}

data class ColorAdjustments(
    val exposure: Float = 0f,     // -1f..1f
    val contrast: Float = 0f,     // -1f..1f
    val saturation: Float = 0f,   // -1f..1f
    val warmth: Float = 0f,       // -1f..1f (cool blue to warm amber)
    val tint: Float = 0f,         // -1f..1f (green to magenta)
    val highlights: Float = 0f,   // -1f..1f
    val shadows: Float = 0f,      // -1f..1f
    val sharpness: Float = 0f,    // 0f..1f
    val fade: Float = 0f,         // 0f..1f (lifted film blacks)
    val grain: Float = 0f,        // 0f..1f
    val vignette: Float = 0f      // 0f..1f
) {
    val isNeutral: Boolean
        get() = exposure == 0f && contrast == 0f && saturation == 0f &&
            warmth == 0f && tint == 0f && highlights == 0f &&
            shadows == 0f && sharpness == 0f && fade == 0f &&
            grain == 0f && vignette == 0f
}

data class ManualControlsState(
    val isoAuto: Boolean = true,
    val isoValue: Int = 200,
    val shutterAuto: Boolean = true,
    val shutterDenominator: Int = 125, // 1/125s
    val evCompensation: Float = 0f,    // -3.0..+3.0
    val whiteBalance: WhiteBalancePreset = WhiteBalancePreset.AUTO,
    val kelvin: Int = 5500,
    val manualFocusEnabled: Boolean = false,
    val focusDistance: Float = 0.5f,   // 0 (macro) to 1 (infinity)
    val aeAfLocked: Boolean = false
)

data class CustomRecipe(
    val id: String,
    val name: String,
    val baseFilterId: String,
    val filterIntensity: Float,
    val adjustments: ColorAdjustments
)

data class CapturedMediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val isVideo: Boolean,
    val dateAddedSec: Long,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val filterUsed: String = "Natural"
)

data class PortraitSettings(
    val aperture: Float = 2.8f,        // f/1.4 to f/16
    val focusPoint: Offset = Offset(0.5f, 0.42f),
    val lighting: PortraitLighting = PortraitLighting.NATURAL,
    val useSubjectCutout: Boolean = true
)

data class ExportOptions(
    val format: ExportFormat = ExportFormat.JPEG,
    val resolution: ExportResolution = ExportResolution.MAX_ORIGINAL,
    val quality: Int = 94,
    val cropRatio: AspectRatioOption? = null,
    val frameStamp: FrameStampStyle = FrameStampStyle.NONE,
    val showExifMetadata: Boolean = true,
    val showRetroDateStamp: Boolean = false
)

data class TeleprompterState(
    val enabled: Boolean = false,
    val playing: Boolean = false,
    val speed: Float = 1.0f,
    val fontSizeSp: Float = 22f,
    val script: String = "Hey creators! Welcome back. Today I'm showing you how to capture crisp, cinematic shots right from your phone using zero-lag film color grades, natural portrait bokeh, and golden-ratio framing. Let's jump right in!"
)
