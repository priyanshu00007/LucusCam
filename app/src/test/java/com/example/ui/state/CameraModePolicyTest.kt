package com.example.ui.state

import com.example.data.filters.CameraFilter
import com.example.data.model.AspectRatioOption
import com.example.data.model.CaptureMode
import com.example.data.model.ColorAdjustments
import com.example.data.model.CustomRecipe
import com.example.data.model.FilterCategory
import com.example.data.model.ManualControlsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraModePolicyTest {

    private fun state(
        mode: CaptureMode = CaptureMode.PHOTO,
        activeDrawer: ActivePanel = ActivePanel.NONE,
        showSafeZones: Boolean = false,
        teleprompterEnabled: Boolean = false,
        teleprompterPlaying: Boolean = false,
        manualSafeZones: Boolean = false
    ) = ModeSwitchState(
        mode = mode,
        activeDrawer = activeDrawer,
        aspectRatio = AspectRatioOption.RATIO_4_3,
        showSafeZones = showSafeZones,
        teleprompterEnabled = teleprompterEnabled,
        teleprompterPlaying = teleprompterPlaying,
        manualSafeZones = manualSafeZones
    )

    @Test
    fun `creator safe zones do not leak to other modes`() {
        val creator = applyModeSwitch(state(), CaptureMode.CREATOR)
        assertTrue(creator.showSafeZones)

        val photo = applyModeSwitch(creator, CaptureMode.PHOTO)
        assertFalse(photo.showSafeZones)
    }

    @Test
    fun `creator teleprompter is disabled when leaving creator`() {
        val creator = applyModeSwitch(state(teleprompterEnabled = true, teleprompterPlaying = true), CaptureMode.CREATOR)
        assertTrue(creator.teleprompterEnabled)

        val video = applyModeSwitch(creator, CaptureMode.VIDEO)
        assertFalse(video.teleprompterEnabled)
        assertFalse(video.teleprompterPlaying)
    }

    @Test
    fun `drawer closes when changing mode`() {
        val withFilters = state(activeDrawer = ActivePanel.FILTERS)
        val pro = applyModeSwitch(withFilters, CaptureMode.PRO)
        assertEquals(ActivePanel.NONE, pro.activeDrawer)
    }

    @Test
    fun `manual safe zone preference survives mode switch`() {
        val manual = state(showSafeZones = true, manualSafeZones = true)
        val video = applyModeSwitch(manual, CaptureMode.VIDEO)
        assertTrue(video.showSafeZones)
    }

    @Test
    fun `manual safe zone preference is restored after leaving creator`() {
        val manual = state(showSafeZones = true, manualSafeZones = true)
        val creator = applyModeSwitch(manual, CaptureMode.CREATOR)
        assertTrue(creator.showSafeZones)

        val photo = applyModeSwitch(creator, CaptureMode.PHOTO)
        assertTrue(photo.showSafeZones)
    }

    @Test
    fun `filter adjustments manual and recipes survive creator round trip`() {
        val adjustments = ColorAdjustments(exposure = 0.4f, contrast = 0.2f)
        val manual = ManualControlsState(isoAuto = false, isoValue = 800, kelvin = 4200)
        val recipe = CustomRecipe("r1", "Moody", "crisp_pro", 0.7f, adjustments)
        // Construct filters directly so FilterCatalog's Android ColorMatrix helpers are not initialized.
        val activeFilter = CameraFilter(
            id = "natural",
            name = "Natural",
            category = FilterCategory.SIGNATURE,
            tag = "Clean",
            matrix = FloatArray(20)
        )
        val initial = CameraUiState(
            lensFacing = 1,
            activeFilter = activeFilter,
            editorFilter = activeFilter,
            filterIntensity = 0.55f,
            adjustments = adjustments,
            manualControls = manual,
            customRecipes = listOf(recipe)
        )

        val after = applyCaptureMode(applyCaptureMode(initial, CaptureMode.CREATOR), CaptureMode.PHOTO)

        assertEquals(initial.activeFilter, after.activeFilter)
        assertEquals(initial.filterIntensity, after.filterIntensity, 0f)
        assertEquals(initial.adjustments, after.adjustments)
        assertEquals(initial.manualControls, after.manualControls)
        assertEquals(initial.customRecipes, after.customRecipes)
    }

    @Test
    fun `video like modes use 9 16 ratio and photo returns to 4 3`() {
        val video = applyModeSwitch(state(), CaptureMode.VIDEO)
        assertEquals(AspectRatioOption.RATIO_9_16, video.aspectRatio)
        val photo = applyModeSwitch(video, CaptureMode.PHOTO)
        assertEquals(AspectRatioOption.RATIO_4_3, photo.aspectRatio)
    }
}
