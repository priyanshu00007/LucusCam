package com.example.ui.state

import com.example.data.model.AspectRatioOption
import com.example.data.model.CaptureMode

/** Minimal capture-mode state needed for the pure mode-switch policy. */
data class ModeSwitchState(
    val mode: CaptureMode,
    val activeDrawer: ActivePanel,
    val aspectRatio: AspectRatioOption,
    val showSafeZones: Boolean,
    val teleprompterEnabled: Boolean,
    val teleprompterPlaying: Boolean,
    val manualSafeZones: Boolean = false
)

/**
 * Pure state transition for capture-mode switches.
 *
 * Mode-specific overlays (Creator safe zones / teleprompter) are scoped to CREATOR;
 * an explicit safe-zone preference enabled outside Creator is preserved.
 */
fun applyModeSwitch(state: ModeSwitchState, mode: CaptureMode): ModeSwitchState {
    val newRatio = when (mode) {
        CaptureMode.VIDEO, CaptureMode.SLOMO, CaptureMode.CREATOR -> AspectRatioOption.RATIO_9_16
        else -> if (state.aspectRatio == AspectRatioOption.RATIO_9_16) {
            AspectRatioOption.RATIO_4_3
        } else state.aspectRatio
    }
    val newSafeZones = when {
        mode == CaptureMode.CREATOR -> true
        state.mode == CaptureMode.CREATOR -> state.manualSafeZones
        else -> state.showSafeZones
    }
    val teleprompterEnabled = mode == CaptureMode.CREATOR && state.teleprompterEnabled
    return state.copy(
        mode = mode,
        activeDrawer = if (mode != state.mode) ActivePanel.NONE else state.activeDrawer,
        aspectRatio = newRatio,
        showSafeZones = newSafeZones,
        teleprompterEnabled = teleprompterEnabled,
        teleprompterPlaying = teleprompterEnabled && state.teleprompterPlaying
    )
}

/** Applies [applyModeSwitch] to the full [CameraUiState]. */
fun applyCaptureMode(state: CameraUiState, mode: CaptureMode): CameraUiState {
    val next = applyModeSwitch(
        ModeSwitchState(
            mode = state.mode,
            activeDrawer = state.activeDrawer,
            aspectRatio = state.aspectRatio,
            showSafeZones = state.showSafeZones,
            teleprompterEnabled = state.teleprompter.enabled,
            teleprompterPlaying = state.teleprompter.playing,
            manualSafeZones = state.manualSafeZones
        ),
        mode
    )
    return state.copy(
        mode = next.mode,
        activeDrawer = next.activeDrawer,
        aspectRatio = next.aspectRatio,
        showSafeZones = next.showSafeZones,
        teleprompter = state.teleprompter.copy(
            enabled = next.teleprompterEnabled,
            playing = next.teleprompterPlaying
        )
    )
}
