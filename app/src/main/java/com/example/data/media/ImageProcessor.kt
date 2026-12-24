package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import com.example.data.filters.CameraFilter
import com.example.data.filters.FilterCatalog
import com.example.data.model.AspectRatioOption
import com.example.data.model.ColorAdjustments
import com.example.data.model.ExportFormat
import com.example.data.model.ExportOptions
import com.example.data.model.FrameStampStyle
import com.example.data.model.PortraitLighting
import com.example.data.model.PortraitSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

object ImageProcessor {

    /**
     * Loads a bitmap from a Uri safely respecting EXIF orientation and bounding max dimension
     * so even 2GB RAM devices never OOM when opening high-megapixel photos.
     */
    suspend fun decodeSampledBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = 2560
    ): Bitmap? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

        var sampleSize = 1
        val largest = max(bounds.outWidth, bounds.outHeight)
        while (largest / sampleSize > maxDimension) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            ?: return@withContext null

        val rotation = readExifRotation(resolver.openInputStream(uri))
        if (rotation != 0) rotateBitmap(raw, rotation) else raw
    }

    private fun readExifRotation(stream: InputStream?): Int {
        if (stream == null) return 0
        return try {
            stream.use {
                val exif = ExifInterface(it)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            }
        } catch (_: Exception) {
            0
        }
    }

    fun rotateBitmap(source: Bitmap, degrees: Int): Bitmap {
        if (degrees % 360 == 0) return source
        val m = Matrix().apply { postRotate(degrees.toFloat()) }
        val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
        if (rotated != source) source.recycle()
        return rotated
    }

    fun flipHorizontal(source: Bitmap): Bitmap {
        val m = Matrix().apply { postScale(-1f, 1f, source.width / 2f, source.height / 2f) }
        val flipped = Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
        if (flipped != source) source.recycle()
        return flipped
    }

    /**
     * Full rendering pipeline:
     * 1. Aspect crop (optional)
     * 2. Resolution cap
     * 3. Combined GPU-equivalent 4x5 ColorMatrix (filter + HDR + manual adjustments)
     * 4. Portrait bokeh blur + studio lighting (if portraitEnabled)
     * 5. Vignette & subtle film grain
     * 6. Optional Polaroid / Gallery / Cinema EXIF frame stamp
     */
    suspend fun renderProcessedBitmap(
        source: Bitmap,
        filter: CameraFilter,
        intensity: Float,
        adjustments: ColorAdjustments,
        autoEnhance: Boolean,
        portraitEnabled: Boolean,
        portraitSettings: PortraitSettings,
        exportOptions: ExportOptions,
        exifSummary: String
    ): Bitmap = withContext(Dispatchers.Default) {
        // 1. Crop
        var working = exportOptions.cropRatio?.let { cropToAspectRatio(source, it) } ?: source

        // 2. Scale down if exceeds target maxDimension
        val maxDim = exportOptions.resolution.maxDimension
        val largest = max(working.width, working.height)
        if (largest > maxDim) {
            val scale = maxDim.toFloat() / largest.toFloat()
            val nw = (working.width * scale).roundToInt().coerceAtLeast(1)
            val nh = (working.height * scale).roundToInt().coerceAtLeast(1)
            working = Bitmap.createScaledBitmap(working, nw, nh, true)
        }

        // 3. Apply combined color matrix
        val output = Bitmap.createBitmap(working.width, working.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val colorMatrixArr = FilterCatalog.buildCombinedColorMatrix(
            filter = filter,
            intensity = intensity,
            adjustments = adjustments,
            autoEnhance = autoEnhance
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix(colorMatrixArr))
        }
        canvas.drawBitmap(working, 0f, 0f, paint)

        // 4. Portrait mode bokeh (ML Kit subject cutout with radial fallback) & studio lighting
        if (portraitEnabled) {
            applyPortraitBokeh(output, portraitSettings)
            applyPortraitLighting(canvas, output.width.toFloat(), output.height.toFloat(), portraitSettings)
        }

        // 5. Film vignette & subtle organic grain
        val totalVignette = max(filter.defaultVignette * intensity, adjustments.vignette)
        if (totalVignette > 0.02f) {
            drawVignette(canvas, output.width.toFloat(), output.height.toFloat(), totalVignette)
        }
        val totalGrain = max(filter.defaultGrain * intensity, adjustments.grain)
        if (totalGrain > 0.04f) {
            drawFilmGrain(output, totalGrain)
        }

        // 6. Subtle clarity sharpening lift (lightweight unsharp hint for low-end camera sensors)
        val sharpness = max(filter.defaultSharpness * intensity, adjustments.sharpness)
        if (autoEnhance || sharpness > 0.25f) {
            applyMicroContrast(output, if (autoEnhance) 0.14f else sharpness * 0.22f)
        }

        // 6b. Retro 90s Quartz Film Date Stamp ('26 12 24)
        if (exportOptions.showRetroDateStamp) {
            drawRetroDateStamp(canvas, output.width.toFloat(), output.height.toFloat())
        }

        // 7. Optional editorial frame stamp
        val finalBitmap = if (exportOptions.frameStamp != FrameStampStyle.NONE) {
            applyFrameStamp(
                content = output,
                style = exportOptions.frameStamp,
                filterName = filter.name.uppercase(Locale.US),
                exifLine = exifSummary,
                showExif = exportOptions.showExifMetadata
            )
        } else {
            output
        }

        if (working != source && working != finalBitmap && working != output) {
            working.recycle()
        }
        finalBitmap
    }

    fun cropToAspectRatio(source: Bitmap, ratio: AspectRatioOption): Bitmap {
        val targetAspect = when (ratio) {
            AspectRatioOption.RATIO_CINEMA -> 2.39f
            AspectRatioOption.RATIO_4_3 -> if (source.width >= source.height) 4f / 3f else 3f / 4f
            AspectRatioOption.RATIO_16_9 -> if (source.width >= source.height) 16f / 9f else 9f / 16f
            AspectRatioOption.RATIO_9_16 -> 9f / 16f
            AspectRatioOption.RATIO_1_1 -> 1f
            AspectRatioOption.RATIO_4_5 -> 4f / 5f
            AspectRatioOption.RATIO_3_2 -> if (source.width >= source.height) 3f / 2f else 2f / 3f
        }
        val srcAspect = source.width.toFloat() / source.height.toFloat()
        val cropW: Int
        val cropH: Int
        if (srcAspect > targetAspect) {
            cropH = source.height
            cropW = (cropH * targetAspect).roundToInt().coerceAtMost(source.width)
        } else {
            cropW = source.width
            cropH = (cropW / targetAspect).roundToInt().coerceAtMost(source.height)
        }
        val left = (source.width - cropW) / 2
        val top = (source.height - cropH) / 2
        return Bitmap.createBitmap(source, left.coerceAtLeast(0), top.coerceAtLeast(0), cropW, cropH)
    }

    /**
     * Memory-efficient portrait bokeh: uses offline ML Kit Selfie Segmentation for crisp
     * person/subject cutout bokeh when enabled and detected, falling back cleanly to radial
     * tap-to-focus depth blur otherwise.
     */
    private suspend fun applyPortraitBokeh(target: Bitmap, settings: PortraitSettings) {
        val strength = ((16f - settings.aperture) / 14.6f).coerceIn(0.08f, 1f)
        val scale = (0.14f + (1f - strength) * 0.14f).coerceIn(0.10f, 0.28f)
        val bw = (target.width * scale).roundToInt().coerceAtLeast(24)
        val bh = (target.height * scale).roundToInt().coerceAtLeast(24)
        val blurredSmall = Bitmap.createScaledBitmap(target, bw, bh, true)
        val radius = (3 + strength * 6).roundToInt().coerceIn(2, 9)
        fastBoxBlur(blurredSmall, radius)
        val blurredFull = Bitmap.createScaledBitmap(blurredSmall, target.width, target.height, true)
        blurredSmall.recycle()

        // Try ML Kit real subject cutout first
        val subjectMask = if (settings.useSubjectCutout) {
            PortraitCutoutEngine.generateSubjectMask(target)
        } else null

        if (subjectMask != null) {
            PortraitCutoutEngine.applySubjectCutoutBokeh(target, blurredFull, subjectMask)
            subjectMask.recycle()
            blurredFull.recycle()
            return
        }

        // Graceful fallback: radial depth bokeh around tap-to-focus point
        val maskBitmap = Bitmap.createBitmap(target.width, target.height, Bitmap.Config.ARGB_8888)
        val maskCanvas = Canvas(maskBitmap)
        maskCanvas.drawBitmap(blurredFull, 0f, 0f, null)
        blurredFull.recycle()

        val cx = settings.focusPoint.x * target.width
        val cy = settings.focusPoint.y * target.height
        val innerR = min(target.width, target.height) * (0.20f + (1f - strength) * 0.16f)
        val outerR = max(target.width, target.height) * 0.72f

        val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            shader = RadialGradient(
                cx, cy, outerR,
                intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT),
                floatArrayOf(0f, (innerR / outerR).coerceIn(0.1f, 0.65f), 1f),
                Shader.TileMode.CLAMP
            )
        }
        maskCanvas.drawRect(0f, 0f, target.width.toFloat(), target.height.toFloat(), holePaint)

        val outCanvas = Canvas(target)
        outCanvas.drawBitmap(maskBitmap, 0f, 0f, null)
        maskBitmap.recycle()
    }

    /** Renders authentic glowing orange 1990s quartz film date stamp in bottom-right corner. */
    private fun drawRetroDateStamp(canvas: Canvas, w: Float, h: Float) {
        val stamp = SimpleDateFormat("''yy MM dd", Locale.US).format(Date())
        val textSize = (min(w, h) * 0.042f).coerceIn(18f, 68f)
        val padX = w * 0.055f
        val padY = h * 0.052f
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 118, 28)
            this.textSize = textSize
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            letterSpacing = 0.08f
            setShadowLayer(textSize * 0.42f, 0f, 0f, Color.argb(220, 255, 78, 12))
        }
        val corePaint = Paint(glowPaint).apply {
            color = Color.rgb(255, 206, 112)
            clearShadowLayer()
        }
        canvas.drawText(stamp, w - padX, h - padY, glowPaint)
        canvas.drawText(stamp, w - padX, h - padY, corePaint)
    }

    private fun applyPortraitLighting(canvas: Canvas, w: Float, h: Float, settings: PortraitSettings) {
        val cx = settings.focusPoint.x * w
        val cy = settings.focusPoint.y * h
        val r = max(w, h) * 0.68f
        when (settings.lighting) {
            PortraitLighting.NATURAL -> Unit
            PortraitLighting.STUDIO -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cx, cy, r * 0.85f,
                        intArrayOf(Color.argb(38, 255, 250, 240), Color.argb(0, 255, 255, 255)),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w, h, p)
            }
            PortraitLighting.CONTOUR -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cx, cy, r,
                        intArrayOf(Color.TRANSPARENT, Color.argb(120, 8, 8, 12)),
                        floatArrayOf(0.45f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w, h, p)
            }
            PortraitLighting.STAGE_MONO -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cx, cy, r * 0.72f,
                        intArrayOf(Color.TRANSPARENT, Color.argb(235, 5, 5, 7)),
                        floatArrayOf(0.42f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w, h, p)
            }
            PortraitLighting.GOLDEN_RIM -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        w * 0.82f, h * 0.14f, r * 0.9f,
                        intArrayOf(Color.argb(85, 255, 198, 92), Color.TRANSPARENT),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w, h, p)
            }
        }
    }

    private fun drawVignette(canvas: Canvas, w: Float, h: Float, strength: Float) {
        val alpha = (strength * 185).roundToInt().coerceIn(0, 210)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w / 2f, h / 2f, max(w, h) * 0.72f,
                intArrayOf(Color.TRANSPARENT, Color.argb(alpha, 6, 6, 10)),
                floatArrayOf(0.38f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, p)
    }

    private fun drawFilmGrain(target: Bitmap, strength: Float) {
        // Draw subtle tiled noise pattern via Canvas for speed on low-RAM phones
        val tileSize = 128
        val noise = Bitmap.createBitmap(tileSize, tileSize, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(tileSize * tileSize)
        val rng = Random(42)
        val alpha = (strength * 46).roundToInt().coerceIn(8, 56)
        for (i in pixels.indices) {
            val v = rng.nextInt(256)
            pixels[i] = Color.argb(alpha, v, v, v)
        }
        noise.setPixels(pixels, 0, tileSize, 0, 0, tileSize, tileSize)
        val canvas = Canvas(target)
        val paint = Paint().apply {
            shader = android.graphics.BitmapShader(noise, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
        }
        canvas.drawRect(0f, 0f, target.width.toFloat(), target.height.toFloat(), paint)
        noise.recycle()
    }

    private fun applyMicroContrast(target: Bitmap, amount: Float) {
        val canvas = Canvas(target)
        val boost = 1f + amount * 0.14f
        val off = (-0.5f * boost + 0.5f) * 255f
        val m = ColorMatrix(
            floatArrayOf(
                boost, 0f, 0f, 0f, off,
                0f, boost, 0f, 0f, off,
                0f, 0f, boost, 0f, off,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val p = Paint().apply {
            colorFilter = ColorMatrixColorFilter(m)
            alpha = 90
        }
        canvas.drawBitmap(target, 0f, 0f, p)
    }

    private fun applyFrameStamp(
        content: Bitmap,
        style: FrameStampStyle,
        filterName: String,
        exifLine: String,
        showExif: Boolean
    ): Bitmap {
        val pad = (min(content.width, content.height) * 0.048f).roundToInt().coerceAtLeast(18)
        val bottomExtra = when (style) {
            FrameStampStyle.POLAROID -> (pad * 3.2f).roundToInt()
            FrameStampStyle.MINIMAL_WHITE, FrameStampStyle.CINEMA_DARK -> (pad * 2.2f).roundToInt()
            FrameStampStyle.NONE -> 0
        }
        val sidePad = if (style == FrameStampStyle.CINEMA_DARK) (pad * 0.65f).roundToInt() else pad
        val outW = content.width + sidePad * 2
        val outH = content.height + sidePad + bottomExtra
        val framed = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(framed)

        val bgColor = when (style) {
            FrameStampStyle.CINEMA_DARK -> Color.rgb(10, 10, 14)
            else -> Color.rgb(248, 247, 244)
        }
        val titleColor = when (style) {
            FrameStampStyle.CINEMA_DARK -> Color.rgb(244, 185, 66)
            else -> Color.rgb(22, 22, 26)
        }
        val metaColor = when (style) {
            FrameStampStyle.CINEMA_DARK -> Color.rgb(175, 175, 185)
            else -> Color.rgb(112, 112, 122)
        }

        canvas.drawColor(bgColor)
        canvas.drawBitmap(content, sidePad.toFloat(), sidePad.toFloat(), null)

        if (showExif) {
            val centerY = content.height + sidePad + bottomExtra / 2f
            val titleSize = (outW * 0.025f).coerceIn(16f, 54f)
            val metaSize = (outW * 0.018f).coerceIn(12f, 38f)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = titleColor
                textSize = titleSize
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.14f
            }
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = metaColor
                textSize = metaSize
                typeface = Typeface.MONOSPACE
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.06f
            }
            val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
            canvas.drawText("LUMENCAM · $filterName", outW / 2f, centerY - metaSize * 0.35f, titlePaint)
            canvas.drawText("$exifLine · $dateStr", outW / 2f, centerY + metaSize * 1.15f, metaPaint)
        }

        return framed
    }

    fun compressToBytes(bitmap: Bitmap, format: ExportFormat, quality: Int): ByteArray {
        val stream = ByteArrayOutputStream()
        val cf = when (format) {
            ExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
            ExportFormat.PNG -> Bitmap.CompressFormat.PNG
            ExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
        }
        bitmap.compress(cf, quality.coerceIn(55, 100), stream)
        return stream.toByteArray()
    }

    /** Computes a lightweight 32-bin normalized luminance histogram from a thumbnail bitmap. */
    fun computeHistogram(bitmap: Bitmap): FloatArray {
        val bins = FloatArray(32)
        val w = bitmap.width
        val h = bitmap.height
        val stepX = max(1, w / 24)
        val stepY = max(1, h / 24)
        var maxCount = 1f
        for (y in 0 until h step stepY) {
            for (x in 0 until w step stepX) {
                val c = bitmap.getPixel(x, y)
                val luma = (0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c))
                val idx = ((luma / 255f) * 31f).roundToInt().coerceIn(0, 31)
                bins[idx] += 1f
                if (bins[idx] > maxCount) maxCount = bins[idx]
            }
        }
        for (i in bins.indices) bins[i] = (bins[i] / maxCount).coerceIn(0f, 1f)
        return bins
    }

    private fun fastBoxBlur(bitmap: Bitmap, radius: Int) {
        val w = bitmap.width
        val h = bitmap.height
        val pix = IntArray(w * h)
        bitmap.getPixels(pix, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)

        repeat(2) {
            // Horizontal pass
            for (y in 0 until h) {
                val rowOff = y * w
                for (x in 0 until w) {
                    var r = 0
                    var g = 0
                    var b = 0
                    var count = 0
                    val start = max(0, x - radius)
                    val end = min(w - 1, x + radius)
                    for (kx in start..end) {
                        val c = pix[rowOff + kx]
                        r += (c ushr 16) and 0xFF
                        g += (c ushr 8) and 0xFF
                        b += c and 0xFF
                        count++
                    }
                    tmp[rowOff + x] = (0xFF shl 24) or ((r / count) shl 16) or ((g / count) shl 8) or (b / count)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                for (y in 0 until h) {
                    var r = 0
                    var g = 0
                    var b = 0
                    var count = 0
                    val start = max(0, y - radius)
                    val end = min(h - 1, y + radius)
                    for (ky in start..end) {
                        val c = tmp[ky * w + x]
                        r += (c ushr 16) and 0xFF
                        g += (c ushr 8) and 0xFF
                        b += c and 0xFF
                        count++
                    }
                    pix[y * w + x] = (0xFF shl 24) or ((r / count) shl 16) or ((g / count) shl 8) or (b / count)
                }
            }
        }
        bitmap.setPixels(pix, 0, w, 0, 0, w, h)
    }
}
