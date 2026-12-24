package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.camera.HorizonState
import com.example.data.model.AspectRatioOption
import com.example.data.model.GridOverlay
import com.example.data.model.PortraitLighting
import com.example.data.model.PortraitSettings
import com.example.data.model.TeleprompterState
import com.example.ui.state.FocusIndicatorState
import com.example.ui.theme.GlassPill
import com.example.ui.theme.IvoryWhite
import com.example.ui.theme.LevelEmerald
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ShutterGold
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** Composition Grids & Social Safe-Zone Overlays */
@Composable
fun CompositionGridOverlay(
    grid: GridOverlay,
    showSocialSafeZones: Boolean,
    aspectRatio: AspectRatioOption,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val lineColor = Color.White.copy(alpha = 0.42f)
        val thinStroke = 1.dp.toPx()

        // Anamorphic 2.39:1 cinema letterbox bars inside vertical frame
        if (aspectRatio == AspectRatioOption.RATIO_CINEMA) {
            val activeH = w / 2.39f
            val barH = ((h - activeH) / 2f).coerceAtLeast(0f)
            drawRect(ObsidianBlack.copy(alpha = 0.92f), Offset.Zero, Size(w, barH))
            drawRect(ObsidianBlack.copy(alpha = 0.92f), Offset(0f, h - barH), Size(w, barH))
            drawLine(ShutterGold.copy(alpha = 0.45f), Offset(0f, barH), Offset(w, barH), strokeWidth = 1.dp.toPx())
            drawLine(ShutterGold.copy(alpha = 0.45f), Offset(0f, h - barH), Offset(w, h - barH), strokeWidth = 1.dp.toPx())
        }

        when (grid) {
            GridOverlay.OFF -> Unit
            GridOverlay.RULE_OF_THIRDS -> {
                for (i in 1..2) {
                    val x = w * i / 3f
                    val y = h * i / 3f
                    drawLine(lineColor, Offset(x, 0f), Offset(x, h), thinStroke)
                    drawLine(lineColor, Offset(0f, y), Offset(w, y), thinStroke)
                }
            }
            GridOverlay.GOLDEN_RATIO -> {
                val phi1 = 0.382f
                val phi2 = 0.618f
                drawLine(ShutterGold.copy(alpha = 0.48f), Offset(w * phi1, 0f), Offset(w * phi1, h), thinStroke)
                drawLine(ShutterGold.copy(alpha = 0.48f), Offset(w * phi2, 0f), Offset(w * phi2, h), thinStroke)
                drawLine(ShutterGold.copy(alpha = 0.48f), Offset(0f, h * phi1), Offset(w, h * phi1), thinStroke)
                drawLine(ShutterGold.copy(alpha = 0.48f), Offset(0f, h * phi2), Offset(w, h * phi2), thinStroke)
            }
            GridOverlay.GOLDEN_SPIRAL -> {
                val stroke = Stroke(width = 1.3.dp.toPx())
                val sc = ShutterGold.copy(alpha = 0.56f)
                val x1 = w * 0.618f
                val y1 = h * 0.618f
                drawLine(sc.copy(alpha = 0.3f), Offset(x1, 0f), Offset(x1, h), thinStroke)
                drawLine(sc.copy(alpha = 0.3f), Offset(0f, y1), Offset(x1, y1), thinStroke)
                val spiral = Path().apply {
                    moveTo(0f, h)
                    cubicTo(0f, h * 0.15f, w * 0.25f, 0f, x1, 0f)
                    cubicTo(w * 0.92f, 0f, w, h * 0.28f, w, y1)
                    cubicTo(w, h * 0.88f, w * 0.78f, h, x1, h)
                    cubicTo(w * 0.42f, h, w * 0.34f, h * 0.74f, w * 0.50f, h * 0.66f)
                }
                drawPath(spiral, sc, style = stroke)
                drawCircle(sc, radius = 4.dp.toPx(), center = Offset(w * 0.618f, h * 0.618f))
            }
            GridOverlay.DIAGONALS -> {
                drawLine(lineColor, Offset.Zero, Offset(w, h), thinStroke)
                drawLine(lineColor, Offset(w, 0f), Offset(0f, h), thinStroke)
                drawCircle(lineColor.copy(alpha = 0.35f), min(w, h) * 0.08f, Offset(w / 2f, h / 2f), style = Stroke(thinStroke))
            }
            GridOverlay.CROSSHAIR -> {
                val cx = w / 2f
                val cy = h / 2f
                val arm = 20.dp.toPx()
                drawLine(ShutterGold.copy(alpha = 0.75f), Offset(cx - arm, cy), Offset(cx + arm, cy), 1.5.dp.toPx())
                drawLine(ShutterGold.copy(alpha = 0.75f), Offset(cx, cy - arm), Offset(cx, cy + arm), 1.5.dp.toPx())
                drawCircle(ShutterGold.copy(alpha = 0.45f), 26.dp.toPx(), Offset(cx, cy), style = Stroke(1.dp.toPx()))
            }
            GridOverlay.SQUARE_GUIDE -> {
                val sq = min(w, h)
                val left = (w - sq) / 2f
                val top = (h - sq) / 2f
                drawRect(Color.Black.copy(alpha = 0.45f), Offset.Zero, Size(w, top))
                drawRect(Color.Black.copy(alpha = 0.45f), Offset(0f, top + sq), Size(w, h - top - sq))
                drawRect(Color.White.copy(alpha = 0.65f), Offset(left, top), Size(sq, sq), style = Stroke(1.2.dp.toPx()))
            }
            GridOverlay.SOCIAL_SAFE -> Unit
        }

        // Social media (TikTok / IG Reels / YT Shorts) UI safe-zone dashed outline
        if (showSocialSafeZones || grid == GridOverlay.SOCIAL_SAFE) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
            val topMargin = h * 0.11f
            val bottomMargin = h * 0.22f
            val rightDanger = w * 0.17f
            val safeColor = Color(0xFF64D2FF).copy(alpha = 0.68f)

            drawRect(
                color = safeColor,
                topLeft = Offset(w * 0.05f, topMargin),
                size = Size(w - w * 0.05f - rightDanger, h - topMargin - bottomMargin),
                style = Stroke(width = 1.4.dp.toPx(), pathEffect = dash)
            )
            // Right-side icon stack danger indicators (like/comment/share buttons)
            for (i in 0..3) {
                val cy = h * (0.48f + i * 0.075f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.18f),
                    radius = 13.dp.toPx(),
                    center = Offset(w - rightDanger * 0.48f, cy),
                    style = Stroke(1.dp.toPx())
                )
            }
        }
    }
}

/** Isolated wrapper so accelerometer updates NEVER recompose the entire CameraScreen. */
@Composable
fun LiveHorizonLevelOverlay(
    horizonFlow: StateFlow<HorizonState>,
    modifier: Modifier = Modifier
) {
    val horizon by horizonFlow.collectAsStateWithLifecycle()
    HorizonLevelOverlay(horizon = horizon, modifier = modifier)
}

/** Real-time Hardware Horizon Spirit Level */
@Composable
fun HorizonLevelOverlay(
    horizon: HorizonState,
    modifier: Modifier = Modifier
) {
    val animatedAngle by animateFloatAsState(
        targetValue = -horizon.rollDegrees.coerceIn(-45f, 45f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 300f),
        label = "horizon_angle"
    )
    val lineColor = if (horizon.isLevel) LevelEmerald else IvoryWhite.copy(alpha = 0.65f)

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxWidth(0.56f).height(48.dp)) {
            val cy = size.height / 2f
            val cx = size.width / 2f
            // Fixed center reference ticks
            drawLine(IvoryWhite.copy(alpha = 0.35f), Offset(0f, cy), Offset(cx - 28.dp.toPx(), cy), 1.dp.toPx())
            drawLine(IvoryWhite.copy(alpha = 0.35f), Offset(cx + 28.dp.toPx(), cy), Offset(size.width, cy), 1.dp.toPx())

            // Rotating horizon bar
            rotate(degrees = animatedAngle, pivot = Offset(cx, cy)) {
                drawLine(
                    color = lineColor,
                    start = Offset(cx - 22.dp.toPx(), cy),
                    end = Offset(cx + 22.dp.toPx(), cy),
                    strokeWidth = if (horizon.isLevel) 2.5.dp.toPx() else 1.6.dp.toPx()
                )
                drawCircle(
                    color = lineColor,
                    radius = if (horizon.isLevel) 3.5.dp.toPx() else 2.5.dp.toPx(),
                    center = Offset(cx, cy)
                )
            }
        }
        if (abs(horizon.rollDegrees) >= 0.4f) {
            Text(
                text = String.format(Locale.US, "%.1f°", abs(horizon.rollDegrees)),
                style = MaterialTheme.typography.labelSmall,
                color = if (horizon.isLevel) LevelEmerald else IvoryWhite.copy(alpha = 0.7f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = 22.dp)
            )
        }
    }
}

/** Real-time Radial Bokeh & Studio Lighting visual preview overlay for Portrait Mode */
@Composable
fun PortraitPreviewMask(
    settings: PortraitSettings,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = settings.focusPoint.x * w
        val cy = settings.focusPoint.y * h
        val strength = ((16f - settings.aperture) / 14.6f).coerceIn(0.1f, 1f)
        val maxR = maxOf(w, h) * 0.72f
        val innerR = minOf(w, h) * (0.22f + (1f - strength) * 0.14f)

        // Subtle optical depth falloff ring to indicate shallow depth-of-field plane
        when (settings.lighting) {
            PortraitLighting.STAGE_MONO -> {
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to Color.Transparent,
                        0.42f to Color.Transparent,
                        0.82f to Color.Black.copy(alpha = 0.88f),
                        1.0f to Color.Black.copy(alpha = 0.96f),
                        center = Offset(cx, cy),
                        radius = maxR * 0.82f
                    )
                )
            }
            PortraitLighting.CONTOUR -> {
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to Color.Transparent,
                        0.48f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.48f * strength + 0.15f),
                        center = Offset(cx, cy),
                        radius = maxR
                    )
                )
            }
            PortraitLighting.GOLDEN_RIM -> {
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to Color(0xFFFFC65C).copy(alpha = 0.28f),
                        0.65f to Color.Transparent,
                        center = Offset(w * 0.88f, h * 0.12f),
                        radius = maxR * 0.85f
                    )
                )
            }
            PortraitLighting.STUDIO -> {
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to Color.White.copy(alpha = 0.14f),
                        0.75f to Color.Transparent,
                        center = Offset(cx, cy),
                        radius = maxR * 0.75f
                    )
                )
            }
            PortraitLighting.NATURAL -> {
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to Color.Transparent,
                        (innerR / maxR).coerceIn(0.18f, 0.55f) to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.24f * strength),
                        center = Offset(cx, cy),
                        radius = maxR
                    )
                )
            }
        }

        // Subtle focal plane indicator ring
        drawCircle(
            color = ShutterGold.copy(alpha = 0.35f),
            radius = innerR,
            center = Offset(cx, cy),
            style = Stroke(
                width = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)
            )
        )
    }
}

/** Animated Tap-to-Focus Reticle with AE/AF Lock badge */
@Composable
fun FocusReticleOverlay(
    state: FocusIndicatorState,
    viewWidthPx: Int,
    viewHeightPx: Int,
    modifier: Modifier = Modifier
) {
    val pxX = (state.normalizedPoint.x * viewWidthPx).roundToInt()
    val pxY = (state.normalizedPoint.y * viewHeightPx).roundToInt()
    val color = if (state.locked) ShutterGold else IvoryWhite

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.offset { IntOffset(pxX - 50, pxY - 50) }
        ) {
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .border(1.5.dp, color, RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Rounded.WbSunny,
                    contentDescription = "Exposure point",
                    tint = color,
                    modifier = Modifier.offset(x = 20.dp).size(16.dp)
                )
            }
            if (state.locked) {
                Spacer(Modifier.height(4.dp))
                Surface(
                    color = ShutterGold,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "AE/AF Locked",
                            tint = ObsidianBlack,
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "AE/AF",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianBlack,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/** Isolated Real-Time Live Luminance Histogram Sparkline with Highlight Clip Warning */
@Composable
fun LiveCameraHistogramOverlay(
    histogramFlow: StateFlow<FloatArray>,
    clipFlow: StateFlow<Float>,
    fallbackBins: FloatArray,
    hasLiveCamera: Boolean,
    modifier: Modifier = Modifier
) {
    val liveBins by histogramFlow.collectAsStateWithLifecycle()
    val clipRatio by clipFlow.collectAsStateWithLifecycle()
    val bins = if (hasLiveCamera) liveBins else fallbackBins
    val isClipping = clipRatio >= 0.06f

    Surface(
        color = GlassPill,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .border(
                width = if (isClipping) 1.dp else 0.5.dp,
                color = if (isClipping) Color(0xFFFF453A) else Color.White.copy(alpha = 0.2f),
                shape = RoundedCornerShape(10.dp)
            )
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.width(96.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("LUMA", style = MaterialTheme.typography.labelSmall, color = ShutterGold, fontSize = 8.sp)
                Text(
                    text = if (isClipping) "CLIP!" else "LIVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isClipping) Color(0xFFFF453A) else LevelEmerald,
                    fontSize = 8.sp
                )
            }
            Spacer(Modifier.height(3.dp))
            Canvas(modifier = Modifier.width(96.dp).height(30.dp)) {
                val barW = size.width / bins.size.coerceAtLeast(1)
                bins.forEachIndexed { idx, v ->
                    val h = (v * size.height).coerceAtLeast(1.5f)
                    val color = when {
                        idx < 5 -> Color(0xFF64D2FF).copy(alpha = 0.8f)
                        idx > bins.size - 4 && isClipping -> Color(0xFFFF453A)
                        idx > bins.size - 5 -> ShutterGold.copy(alpha = 0.9f)
                        else -> IvoryWhite.copy(alpha = 0.82f)
                    }
                    drawRect(
                        color = color,
                        topLeft = Offset(idx * barW, size.height - h),
                        size = Size((barW - 1f).coerceAtLeast(1f), h)
                    )
                }
            }
        }
    }
}

/** Dynamic Zebra Highlight Stripes Overlay reacting to real-time scene clipping */
@Composable
fun ZebraOverlay(
    clipFlow: StateFlow<Float>? = null,
    modifier: Modifier = Modifier
) {
    val clipRatio = clipFlow?.collectAsStateWithLifecycle()?.value ?: 0.08f
    val alpha = (0.04f + clipRatio * 0.65f).coerceIn(0.05f, 0.22f)
    Canvas(modifier = modifier.fillMaxSize()) {
        val spacing = 14.dp.toPx()
        var x = -size.height
        val color = Color(0xFFFFE082).copy(alpha = alpha)
        while (x < size.width + size.height) {
            drawLine(
                color = color,
                start = Offset(x, 0f),
                end = Offset(x + size.height * 0.22f, size.height * 0.22f),
                strokeWidth = 2.dp.toPx()
            )
            x += spacing
        }
    }
}

/** Glowing vintage 1990s quartz film date stamp preview overlay ('26 12 24) */
@Composable
fun RetroDateStampOverlay(modifier: Modifier = Modifier) {
    val stamp = remember { SimpleDateFormat("''yy MM dd", Locale.US).format(Date()) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(end = 18.dp, bottom = 58.dp),
        contentAlignment = Alignment.BottomEnd
    ) {
        Text(
            text = stamp,
            color = Color(0xFFFF9130),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp,
            style = MaterialTheme.typography.labelMedium.copy(
                shadow = androidx.compose.ui.graphics.Shadow(
                    color = Color(0xFFFF4D0D),
                    offset = Offset.Zero,
                    blurRadius = 14f
                )
            )
        )
    }
}

/** Scrolling Creator Teleprompter Overlay placed near the top lens for natural eye contact */
@Composable
fun TeleprompterOverlay(
    state: TeleprompterState,
    onTogglePlay: () -> Unit,
    onEditScript: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    LaunchedEffect(state.playing, state.speed) {
        while (state.playing) {
            val step = (2 * state.speed).roundToInt().coerceAtLeast(1)
            val next = scrollState.value + step
            if (next >= scrollState.maxValue) {
                scrollState.scrollTo(0)
                delay(600)
            } else {
                scrollState.scrollTo(next)
            }
            delay(32)
        }
    }

    Surface(
        color = ObsidianBlack.copy(alpha = 0.62f),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .border(1.dp, ShutterGold.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "TELEPROMPTER · ${String.format(Locale.US, "%.1f×", state.speed)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ShutterGold
                )
                Row {
                    IconButton(
                        onClick = onTogglePlay,
                        modifier = Modifier.testTag("teleprompter_play_button")
                    ) {
                        Icon(
                            imageVector = if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.playing) "Pause script" else "Play script",
                            tint = IvoryWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onEditScript,
                        modifier = Modifier.testTag("teleprompter_edit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit script",
                            tint = ShutterGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp)
                    .verticalScroll(scrollState)
            ) {
                Text(
                    text = state.script,
                    color = IvoryWhite,
                    fontSize = state.fontSizeSp.sp,
                    lineHeight = (state.fontSizeSp * 1.38f).sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
