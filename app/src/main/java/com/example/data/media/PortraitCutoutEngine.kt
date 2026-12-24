package com.example.data.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * Offline on-device ML Kit Selfie/Person Segmentation for true subject-cutout portrait bokeh.
 * Falls back cleanly returning null when no person is detected or ML Kit fails, so the caller
 * seamlessly uses radial tap-to-focus depth bokeh instead.
 */
object PortraitCutoutEngine {

    private val segmenter by lazy {
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build()
        Segmentation.getClient(options)
    }

    /**
     * Generates a feathered alpha mask where WHITE = foreground subject, TRANSPARENT = background.
     * Returns null if fewer than 3% or more than 96% of pixels are classified as subject (no clear cutout).
     */
    suspend fun generateSubjectMask(source: Bitmap): Bitmap? = withContext(Dispatchers.Default) {
        val maxSide = 512
        val scale = (maxSide.toFloat() / maxOf(source.width, source.height)).coerceAtMost(1f)
        val small = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                source,
                (source.width * scale).roundToInt().coerceAtLeast(1),
                (source.height * scale).roundToInt().coerceAtLeast(1),
                true
            )
        } else {
            source
        }

        val maskData = runSegmentation(small)
        if (small != source) small.recycle()
        if (maskData == null) return@withContext null

        val (mw, mh, buf) = maskData
        buf.rewind()
        val pixels = IntArray(mw * mh)
        var fgCount = 0
        for (i in pixels.indices) {
            val confidence = buf.float
            // Soft feather band between 0.35 and 0.72 avoids jagged hair/shoulder edges
            val alpha = when {
                confidence <= 0.32f -> 0
                confidence >= 0.74f -> 255
                else -> (((confidence - 0.32f) / 0.42f) * 255f).roundToInt().coerceIn(0, 255)
            }
            if (alpha > 128) fgCount++
            pixels[i] = Color.argb(alpha, 255, 255, 255)
        }

        val coverage = fgCount.toFloat() / pixels.size.toFloat()
        if (coverage < 0.035f || coverage > 0.96f) {
            return@withContext null
        }

        val smallMask = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888)
        smallMask.setPixels(pixels, 0, mw, 0, 0, mw, mh)
        val fullMask = Bitmap.createScaledBitmap(smallMask, source.width, source.height, true)
        smallMask.recycle()
        fullMask
    }

    private data class RawMask(val width: Int, val height: Int, val buffer: ByteBuffer)

    private suspend fun runSegmentation(bitmap: Bitmap): RawMask? = suspendCancellableCoroutine { cont ->
        try {
            val image = InputImage.fromBitmap(bitmap, 0)
            segmenter.process(image)
                .addOnSuccessListener { result ->
                    val w = result.width
                    val h = result.height
                    val srcBuf = result.buffer
                    srcBuf.rewind()
                    val copy = ByteBuffer.allocateDirect(srcBuf.remaining())
                    copy.put(srcBuf)
                    copy.rewind()
                    if (cont.isActive) cont.resume(RawMask(w, h, copy))
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(null)
                }
        } catch (_: Throwable) {
            if (cont.isActive) cont.resume(null)
        }
    }

    /**
     * Composites a razor-sharp subject cutout over a blurred background layer using PorterDuff DST_OUT.
     */
    fun applySubjectCutoutBokeh(target: Bitmap, blurredBg: Bitmap, subjectMask: Bitmap) {
        val maskedBlur = Bitmap.createBitmap(target.width, target.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(maskedBlur)
        c.drawBitmap(blurredBg, 0f, 0f, null)
        val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        }
        c.drawBitmap(subjectMask, 0f, 0f, cutPaint)

        val outCanvas = Canvas(target)
        outCanvas.drawBitmap(maskedBlur, 0f, 0f, null)
        maskedBlur.recycle()
    }
}
