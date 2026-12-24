package com.example.data.filters

import android.graphics.ColorMatrix
import com.example.data.model.ColorAdjustments
import com.example.data.model.FilterCategory
import com.example.data.model.WhiteBalancePreset
import kotlin.math.abs

data class CameraFilter(
    val id: String,
    val name: String,
    val category: FilterCategory,
    val tag: String,
    /** 20-element 4x5 Android ColorMatrix array in standard RGBA [0..255] space */
    val matrix: FloatArray,
    val defaultGrain: Float = 0f,
    val defaultVignette: Float = 0f,
    val defaultWarmthGlow: Float = 0f,
    val defaultFade: Float = 0f,
    val defaultSharpness: Float = 0f
) {
    override fun equals(other: Any?): Boolean = other is CameraFilter && id == other.id
    override fun hashCode(): Int = id.hashCode()
}

object FilterCatalog {

    private val IDENTITY = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    private fun compose(
        contrast: Float = 1f,
        brightness: Float = 0f,
        saturation: Float = 1f,
        rScale: Float = 1f,
        gScale: Float = 1f,
        bScale: Float = 1f,
        rShift: Float = 0f,
        gShift: Float = 0f,
        bShift: Float = 0f,
        fade: Float = 0f,
        sepia: Float = 0f,
        tealOrange: Float = 0f
    ): FloatArray {
        val m = ColorMatrix()

        // 1. Saturation
        val sat = ColorMatrix()
        sat.setSaturation(saturation)
        m.postConcat(sat)

        // 2. Sepia blend
        if (sepia > 0f) {
            val s = sepia.coerceIn(0f, 1f)
            val inv = 1f - s
            val sep = ColorMatrix(
                floatArrayOf(
                    inv + 0.393f * s, 0.769f * s, 0.189f * s, 0f, 0f,
                    0.349f * s, inv + 0.686f * s, 0.168f * s, 0f, 0f,
                    0.272f * s, 0.534f * s, inv + 0.131f * s, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            m.postConcat(sep)
        }

        // 3. Teal & Orange split-tone approximation via channel matrix
        if (tealOrange != 0f) {
            val t = tealOrange
            val split = ColorMatrix(
                floatArrayOf(
                    1f + 0.14f * t, 0.04f * t, -0.08f * t, 0f, 4f * t,
                    -0.02f * t, 1f + 0.03f * t, 0.02f * t, 0f, 0f,
                    -0.12f * t, 0.04f * t, 1f + 0.12f * t, 0f, 6f * t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            m.postConcat(split)
        }

        // 4. Contrast, Brightness, Channel scales, Fade lift
        val fadeLift = fade * 34f
        val fadeScale = 1f - fade * 0.16f
        val c = contrast * fadeScale
        val offset = (-0.5f * c + 0.5f) * 255f + brightness + fadeLift

        val tone = ColorMatrix(
            floatArrayOf(
                c * rScale, 0f, 0f, 0f, offset + rShift,
                0f, c * gScale, 0f, 0f, offset + gShift,
                0f, 0f, c * bScale, 0f, offset + bShift,
                0f, 0f, 0f, 1f, 0f
            )
        )
        m.postConcat(tone)

        return m.array.copyOf()
    }

    val allFilters: List<CameraFilter> = listOf(
        // ── SIGNATURE / FLAGSHIP HDR ("iPhone-like" clean optics) ──
        CameraFilter(
            id = "natural",
            name = "Natural",
            category = FilterCategory.SIGNATURE,
            tag = "ORIG",
            matrix = IDENTITY.copyOf()
        ),
        CameraFilter(
            id = "crisp_pro",
            name = "Crisp Pro",
            category = FilterCategory.SIGNATURE,
            tag = "HDR",
            matrix = compose(
                contrast = 1.12f,
                brightness = 6f,
                saturation = 1.14f,
                rScale = 1.02f,
                gScale = 1.01f,
                bScale = 1.0f,
                rShift = 2f
            ),
            defaultSharpness = 0.35f
        ),
        CameraFilter(
            id = "smart_hdr",
            name = "Smart HDR",
            category = FilterCategory.SIGNATURE,
            tag = "DR+",
            matrix = compose(
                contrast = 1.08f,
                brightness = 12f,
                saturation = 1.22f,
                rScale = 1.04f,
                gScale = 1.02f,
                bScale = 0.99f,
                rShift = 3f,
                bShift = 2f
            ),
            defaultSharpness = 0.45f
        ),
        CameraFilter(
            id = "luminous",
            name = "Luminous",
            category = FilterCategory.SIGNATURE,
            tag = "PRO",
            matrix = compose(
                contrast = 1.05f,
                brightness = 16f,
                saturation = 1.10f,
                rScale = 1.03f,
                gScale = 1.01f,
                bScale = 1.03f,
                fade = 0.08f
            ),
            defaultSharpness = 0.2f
        ),
        CameraFilter(
            id = "vivid_pop",
            name = "Vivid Pop",
            category = FilterCategory.SIGNATURE,
            tag = "VIV",
            matrix = compose(
                contrast = 1.16f,
                brightness = 4f,
                saturation = 1.38f,
                rScale = 1.03f,
                bScale = 1.02f
            ),
            defaultSharpness = 0.3f
        ),
        CameraFilter(
            id = "true_tone",
            name = "True Tone",
            category = FilterCategory.SIGNATURE,
            tag = "WARM",
            matrix = compose(
                contrast = 1.06f,
                brightness = 8f,
                saturation = 1.06f,
                rScale = 1.07f,
                gScale = 1.02f,
                bScale = 0.92f,
                rShift = 4f,
                gShift = 1f
            ),
            defaultWarmthGlow = 0.15f
        ),
        CameraFilter(
            id = "studio_clean",
            name = "Studio Air",
            category = FilterCategory.SIGNATURE,
            tag = "AIR",
            matrix = compose(
                contrast = 1.09f,
                brightness = 14f,
                saturation = 0.96f,
                rScale = 1.01f,
                gScale = 1.01f,
                bScale = 1.04f
            ),
            defaultSharpness = 0.3f
        ),

        // ── VINTAGE & FILM STOCKS ──
        CameraFilter(
            id = "portra_400",
            name = "Portra 400",
            category = FilterCategory.VINTAGE,
            tag = "FILM",
            matrix = compose(
                contrast = 1.04f,
                brightness = 10f,
                saturation = 0.92f,
                rScale = 1.06f,
                gScale = 1.02f,
                bScale = 0.94f,
                rShift = 6f,
                gShift = 3f,
                bShift = 4f,
                fade = 0.22f
            ),
            defaultGrain = 0.22f,
            defaultFade = 0.22f
        ),
        CameraFilter(
            id = "kodak_gold",
            name = "Gold 200",
            category = FilterCategory.VINTAGE,
            tag = "35MM",
            matrix = compose(
                contrast = 1.10f,
                brightness = 6f,
                saturation = 1.16f,
                rScale = 1.10f,
                gScale = 1.03f,
                bScale = 0.85f,
                rShift = 8f,
                gShift = 4f,
                fade = 0.12f
            ),
            defaultGrain = 0.28f,
            defaultVignette = 0.20f
        ),
        CameraFilter(
            id = "cinestill_800t",
            name = "Cine 800T",
            category = FilterCategory.VINTAGE,
            tag = "NGHT",
            matrix = compose(
                contrast = 1.18f,
                brightness = -4f,
                saturation = 1.08f,
                rScale = 0.95f,
                gScale = 1.04f,
                bScale = 1.16f,
                bShift = 10f,
                gShift = 3f,
                tealOrange = 0.45f
            ),
            defaultGrain = 0.34f,
            defaultVignette = 0.32f
        ),
        CameraFilter(
            id = "superia_400",
            name = "Superia",
            category = FilterCategory.VINTAGE,
            tag = "FUJI",
            matrix = compose(
                contrast = 1.08f,
                brightness = 4f,
                saturation = 1.04f,
                rScale = 0.98f,
                gScale = 1.07f,
                bScale = 1.02f,
                gShift = 5f,
                fade = 0.18f
            ),
            defaultGrain = 0.25f
        ),
        CameraFilter(
            id = "polaroid_70",
            name = "Instant 70",
            category = FilterCategory.VINTAGE,
            tag = "INST",
            matrix = compose(
                contrast = 0.98f,
                brightness = 14f,
                saturation = 0.86f,
                rScale = 1.08f,
                gScale = 1.04f,
                bScale = 0.92f,
                rShift = 10f,
                bShift = 8f,
                fade = 0.38f
            ),
            defaultGrain = 0.30f,
            defaultVignette = 0.28f
        ),
        CameraFilter(
            id = "sepia_lux",
            name = "Sepia Lux",
            category = FilterCategory.VINTAGE,
            tag = "1940",
            matrix = compose(
                contrast = 1.12f,
                brightness = 2f,
                saturation = 0.4f,
                sepia = 0.82f,
                fade = 0.14f
            ),
            defaultGrain = 0.38f,
            defaultVignette = 0.42f
        ),
        CameraFilter(
            id = "seventies_fade",
            name = "70s Fade",
            category = FilterCategory.VINTAGE,
            tag = "RET",
            matrix = compose(
                contrast = 0.94f,
                brightness = 12f,
                saturation = 0.78f,
                rScale = 1.12f,
                gScale = 1.00f,
                bScale = 0.80f,
                rShift = 12f,
                fade = 0.42f
            ),
            defaultGrain = 0.35f,
            defaultVignette = 0.25f
        ),
        CameraFilter(
            id = "vhs_retro",
            name = "VHS Cam",
            category = FilterCategory.VINTAGE,
            tag = "TAPE",
            matrix = compose(
                contrast = 1.14f,
                brightness = 4f,
                saturation = 1.24f,
                rScale = 1.06f,
                gScale = 0.96f,
                bScale = 1.14f,
                bShift = 8f,
                rShift = 6f,
                fade = 0.30f
            ),
            defaultGrain = 0.55f,
            defaultVignette = 0.40f
        ),

        // ── CINEMA & MOODY ──
        CameraFilter(
            id = "teal_orange",
            name = "Teal & Gold",
            category = FilterCategory.CINEMA,
            tag = "LUT",
            matrix = compose(
                contrast = 1.18f,
                brightness = -2f,
                saturation = 1.15f,
                tealOrange = 0.85f
            ),
            defaultVignette = 0.22f
        ),
        CameraFilter(
            id = "noir_bw",
            name = "Noir B&W",
            category = FilterCategory.CINEMA,
            tag = "MONO",
            matrix = compose(
                contrast = 1.42f,
                brightness = -6f,
                saturation = 0f,
                fade = 0.04f
            ),
            defaultGrain = 0.30f,
            defaultVignette = 0.45f
        ),
        CameraFilter(
            id = "silver_gelatin",
            name = "Silver B&W",
            category = FilterCategory.CINEMA,
            tag = "B&W",
            matrix = compose(
                contrast = 1.22f,
                brightness = 8f,
                saturation = 0f,
                fade = 0.16f
            ),
            defaultGrain = 0.22f
        ),
        CameraFilter(
            id = "golden_hour",
            name = "Golden Hr",
            category = FilterCategory.CINEMA,
            tag = "SUN",
            matrix = compose(
                contrast = 1.10f,
                brightness = 8f,
                saturation = 1.18f,
                rScale = 1.14f,
                gScale = 1.02f,
                bScale = 0.80f,
                rShift = 10f,
                gShift = 4f
            ),
            defaultWarmthGlow = 0.35f,
            defaultVignette = 0.18f
        ),
        CameraFilter(
            id = "blade_neon",
            name = "Neon Dusk",
            category = FilterCategory.CINEMA,
            tag = "CYB",
            matrix = compose(
                contrast = 1.26f,
                brightness = -6f,
                saturation = 1.28f,
                rScale = 1.08f,
                gScale = 0.90f,
                bScale = 1.22f,
                bShift = 14f,
                rShift = 6f
            ),
            defaultVignette = 0.36f
        ),
        CameraFilter(
            id = "midnight_blue",
            name = "Midnight",
            category = FilterCategory.CINEMA,
            tag = "MOOD",
            matrix = compose(
                contrast = 1.16f,
                brightness = -10f,
                saturation = 0.78f,
                rScale = 0.88f,
                gScale = 0.96f,
                bScale = 1.16f,
                bShift = 10f
            ),
            defaultVignette = 0.34f
        ),
        CameraFilter(
            id = "matte_olive",
            name = "Matte Olive",
            category = FilterCategory.CINEMA,
            tag = "MAT",
            matrix = compose(
                contrast = 1.02f,
                brightness = 2f,
                saturation = 0.72f,
                rScale = 1.02f,
                gScale = 1.05f,
                bScale = 0.90f,
                fade = 0.34f
            ),
            defaultGrain = 0.18f
        ),

        // ── CREATOR & SOCIAL ──
        CameraFilter(
            id = "tokyo_glow",
            name = "Tokyo Glow",
            category = FilterCategory.CREATOR,
            tag = "IG",
            matrix = compose(
                contrast = 1.06f,
                brightness = 14f,
                saturation = 1.12f,
                rScale = 1.00f,
                gScale = 1.03f,
                bScale = 1.10f,
                bShift = 6f,
                fade = 0.18f
            ),
            defaultWarmthGlow = 0.18f
        ),
        CameraFilter(
            id = "creamy_skin",
            name = "Soft Skin",
            category = FilterCategory.CREATOR,
            tag = "GLOW",
            matrix = compose(
                contrast = 0.98f,
                brightness = 16f,
                saturation = 0.96f,
                rScale = 1.06f,
                gScale = 1.02f,
                bScale = 0.97f,
                rShift = 6f,
                fade = 0.14f
            )
        ),
        CameraFilter(
            id = "desert_sage",
            name = "Desert Sage",
            category = FilterCategory.CREATOR,
            tag = "BOHO",
            matrix = compose(
                contrast = 1.08f,
                brightness = 6f,
                saturation = 0.80f,
                rScale = 1.09f,
                gScale = 1.02f,
                bScale = 0.84f,
                rShift = 7f,
                fade = 0.24f
            ),
            defaultGrain = 0.15f
        ),
        CameraFilter(
            id = "cyber_rose",
            name = "Blush Rose",
            category = FilterCategory.CREATOR,
            tag = "REEL",
            matrix = compose(
                contrast = 1.08f,
                brightness = 10f,
                saturation = 1.14f,
                rScale = 1.10f,
                gScale = 0.95f,
                bScale = 1.06f,
                rShift = 6f,
                bShift = 4f
            )
        ),
        CameraFilter(
            id = "fresh_mint",
            name = "Fresh Mint",
            category = FilterCategory.CREATOR,
            tag = "AIRY",
            matrix = compose(
                contrast = 1.06f,
                brightness = 12f,
                saturation = 1.10f,
                rScale = 0.93f,
                gScale = 1.07f,
                bScale = 1.05f,
                gShift = 4f,
                bShift = 3f
            )
        ),
        CameraFilter(
            id = "editorial",
            name = "Editorial",
            category = FilterCategory.CREATOR,
            tag = "MAG",
            matrix = compose(
                contrast = 1.20f,
                brightness = 2f,
                saturation = 0.82f,
                rScale = 1.02f,
                gScale = 1.01f,
                bScale = 0.96f,
                fade = 0.12f
            ),
            defaultSharpness = 0.35f,
            defaultVignette = 0.20f
        )
    )

    fun findById(id: String): CameraFilter =
        allFilters.firstOrNull { it.id == id } ?: allFilters.first()

    /**
     * Composes a single hardware-friendly 4x5 ColorMatrix merging:
     * - Active filter matrix blended by intensity (0f..1f)
     * - Auto-Enhance "Flagship HDR" polish toggle
     * - Manual adjustments (exposure, contrast, saturation, warmth, tint, highlights, shadows, fade)
     * - Optional white balance Kelvin shift (relative to 5500K neutral)
     * - Optional extra EV brightness factor (used when live Camera2 interop is unavailable)
     */
    fun buildCombinedColorMatrix(
        filter: CameraFilter,
        intensity: Float,
        adjustments: ColorAdjustments,
        autoEnhance: Boolean = false,
        kelvin: Int = 5500,
        whiteBalance: WhiteBalancePreset = WhiteBalancePreset.AUTO,
        extraEv: Float = 0f
    ): FloatArray {
        val alpha = intensity.coerceIn(0f, 1f)
        val blended = FloatArray(20) { i ->
            IDENTITY[i] * (1f - alpha) + filter.matrix[i] * alpha
        }
        val combined = ColorMatrix(blended)

        // Flagship Auto-HDR enhancement curve (lifts dull shadows, crisp contrast, clean color pop)
        if (autoEnhance) {
            val autoSat = ColorMatrix()
            autoSat.setSaturation(1.16f)
            combined.postConcat(autoSat)
            val c = 1.09f
            val off = (-0.5f * c + 0.5f) * 255f + 10f
            combined.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        c * 1.02f, 0f, 0f, 0f, off + 2f,
                        0f, c * 1.01f, 0f, 0f, off,
                        0f, 0f, c * 1.01f, 0f, off,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        // Saturation
        if (abs(adjustments.saturation) > 0.001f) {
            val s = (1f + adjustments.saturation * 0.9f).coerceAtLeast(0f)
            val satMat = ColorMatrix()
            satMat.setSaturation(s)
            combined.postConcat(satMat)
        }

        // White balance shift relative to daylight 5500K
        val wbShift = if (whiteBalance == WhiteBalancePreset.AUTO) 0f
        else ((kelvin - 5500f) / 2500f).coerceIn(-1f, 1f)

        val warmth = (adjustments.warmth + wbShift * 0.55f).coerceIn(-1f, 1f)
        val tint = adjustments.tint.coerceIn(-1f, 1f)
        val contrast = (1f + adjustments.contrast * 0.55f).coerceIn(0.45f, 1.85f)
        val totalFade = adjustments.fade.coerceIn(0f, 1f)
        val fadeLift = totalFade * 36f
        val effectiveContrast = contrast * (1f - totalFade * 0.16f)

        val brightnessShift =
            adjustments.exposure * 65f +
                extraEv * 16f +
                adjustments.shadows * 22f +
                adjustments.highlights * 14f +
                fadeLift

        val offset = (-0.5f * effectiveContrast + 0.5f) * 255f + brightnessShift

        val rGain = (1f + warmth * 0.18f + tint * 0.06f).coerceIn(0.75f, 1.35f)
        val gGain = (1f + warmth * 0.02f - tint * 0.10f).coerceIn(0.75f, 1.30f)
        val bGain = (1f - warmth * 0.18f + tint * 0.06f).coerceIn(0.75f, 1.35f)

        val finalTone = ColorMatrix(
            floatArrayOf(
                effectiveContrast * rGain, 0f, 0f, 0f, offset + warmth * 8f,
                0f, effectiveContrast * gGain, 0f, 0f, offset - tint * 5f,
                0f, 0f, effectiveContrast * bGain, 0f, offset - warmth * 8f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        combined.postConcat(finalTone)

        return combined.array.copyOf()
    }
}
