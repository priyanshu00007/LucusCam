# Calm Camera UI Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** Reduce the camera screen to 3 clean bands plus one tabbed tool sheet, and stop Creator-mode overlays/drawers from leaking into other capture modes.

**Architecture:** Keep all existing panel composables and `CameraEngine` untouched. A pure `applyCaptureMode(state, mode)` policy function owns mode-switch state transitions (safe zones, teleprompter, drawer). A new `CameraToolSheet` wraps the existing panels in a single tabbed bottom sheet. `CameraScreen` becomes a thin layout over those pieces.

**Tech Stack:** Kotlin 2.4.21, Jetpack Compose (Material3), AGP 9.1.1, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-25-camera-ui-calm-design.md`

## Global Constraints
- Keep every `CaptureMode` entry (SLOMO, VIDEO, PHOTO, PORTRAIT, PRO, CREATOR) and every `ActivePanel`.
- Preserve all existing `testTag` values on interactive elements.
- Do not modify `CameraEngine`, `FilterCatalog`, media processing, gallery, darkroom editor, or video player.
- 8 dp spacing grid, 52 dp main touch targets, gold accent for active state only.
- versionCode 2 is in Play review; local source changes target a future versionCode 3 release.

## Review Focus
- Entering CREATOR then switching to PHOTO/VIDEO/PRO/PORTRAIT/SLOMO: safe-zone frame and teleprompter must disappear; test in `CameraModePolicyTest`.
- Manually enabling "Reels Safe Zone" in Settings (outside CREATOR) then switching modes: user preference must be honoured; test in `CameraModePolicyTest`.
- Leaving PRO or PORTRAIT with its drawer open: drawer must close/reset; test in `CameraModePolicyTest`.
- All six tool panels reachable from the single tabbed sheet with unchanged callbacks; verified by compile + on-device check.
- Active filter, tone, manual values, and custom recipes persist across mode changes (only mode-scoped overlays reset); test in `CameraModePolicyTest`.

---

### Task 1: Fix mode-switch state policy with unit tests

**Files:**
- Create: `app/src/main/java/com/example/ui/state/CameraModePolicy.kt`
- Modify: `app/src/main/java/com/example/ui/state/CameraViewModel.kt` (`selectMode`)
- Test: `app/src/test/java/com/example/ui/state/CameraModePolicyTest.kt`

**Interfaces:**
- Produces: `fun applyCaptureMode(state: CameraUiState, mode: CaptureMode): CameraUiState` — pure function returning updated `mode`, `aspectRatio`, `activeDrawer`, `showSafeZones`, `teleprompter.enabled` and `teleprompter.playing`.

- [x] **Step 1: Write failing tests in `CameraModePolicyTest.kt`**
  - `creator_safe_zones_do_not_leak_to_other_modes`: start `applyCaptureMode(CameraUiState(), CREATOR)`, assert `showSafeZones == true`; then apply `PHOTO`, assert `showSafeZones == false`.
  - `creator_teleprompter_disabled_when_leaving_creator`: enable teleprompter in CREATOR, apply `VIDEO`, assert `!teleprompter.enabled` and `!teleprompter.playing`.
  - `drawer_closes_when_changing_mode`: open `FILTERS` drawer, apply `PRO`, assert `activeDrawer == ActivePanel.NONE`.
  - `manual_safe_zone_preference_survives_mode_switch`: with `showSafeZones = true` set explicitly outside CREATOR, apply `PHOTO`, assert `showSafeZones == true`.
  - `filter_and_adjustments_survive_mode_switch`: apply CREATOR then PHOTO, assert `activeFilter` and `adjustments` unchanged.

- [x] **Step 2: Run tests to verify they fail**
  Run: `& "$env:USERPROFILE\.gradle\wrapper\dists\gradle-9.3.1-bin\23ovyewtku6u96viwx3xl3oks\gradle-9.3.1\bin\gradle.bat" :app:testDebugUnitTest --tests "com.example.ui.state.CameraModePolicyTest" --console=plain`
  Expected: FAIL (unresolved reference `applyCaptureMode`).

- [x] **Step 3: Implement `applyCaptureMode` in `CameraModePolicy.kt`**
  - `showSafeZones`: `true` when `mode == CREATOR`; otherwise `state.showSafeZones && state.mode == CREATOR` false → preserve only if it was explicitly set outside Creator (track via existing Settings toggle; simplest: `if (mode == CREATOR) true else if (state.mode == CREATOR) false else state.showSafeZones`).
  - `activeDrawer = ActivePanel.NONE` on any mode change.
  - `teleprompter.enabled = mode == CREATOR && state.teleprompter.enabled`, `playing = false` when disabled.
  - Keep existing `aspectRatio` mapping verbatim.

- [x] **Step 4: Replace body of `CameraViewModel.selectMode` with `_uiState.update { applyCaptureMode(it, mode) }`**

- [x] **Step 5: Run tests to verify they pass**
  Same command as Step 2; Expected: 5 tests PASS.

### Task 2: Single tabbed tool sheet

**Files:**
- Create: `app/src/main/java/com/example/ui/components/CameraToolSheet.kt`
- Modify: `app/src/main/java/com/example/ui/components/ControlSheets.kt` (if a shared header/close helper is needed)

**Interfaces:**
- Consumes: existing panel composables `FilterStripPanel`, `AdjustmentsPanel`, `ProManualDialsPanel`, `PortraitControlPanel`, `QuickSettingsPanel`, `ExportStudioPanel` and their existing parameter lists.
- Produces: `fun CameraToolSheet(selectedTab: ActivePanel, onSelectTab: (ActivePanel) -> Unit, onClose: () -> Unit, content: @Composable (ActivePanel) -> Unit)` plus `val CAMERA_SHEET_TABS: List<ActivePanel>` ordered `[FILTERS, ADJUSTMENTS, PRO_DIALS, PORTRAIT, SETTINGS, EXPORT]` with labels `FILTERS, TUNE, MANUAL, PORTRAIT, SETTINGS, EXPORT`.

- [x] **Step 1: Implement `CameraToolSheet`**
  - `Surface` with rounded top corners (24.dp), `CharcoalSurface` background, `HairlineBorder`, consistent 8.dp padding, drag-handle bar, horizontal tab `Row` (equal-weight `ToolToggleChip`-style tabs with `testTag("sheet_tab_${tab.name.lowercase()}")`), close icon (`testTag("sheet_close_button")`), and `content(selectedTab)` filling remaining height.
  - Tabs scroll horizontally on narrow screens; active tab gets `ShutterGold` underline/text.

- [x] **Step 2: Compile check**
  Run: `& "$env:USERPROFILE\.gradle\wrapper\dists\gradle-9.3.1-bin\23ovyewtku6u96viwx3xl3oks\gradle-9.3.1\bin\gradle.bat" :app:compileDebugKotlin --console=plain`
  Expected: BUILD SUCCESSFUL.

### Task 3: Simplify `CameraScreen` layout to 3 bands

**Files:**
- Modify: `app/src/main/java/com/example/ui/screens/CameraScreen.kt`
- Modify: `app/src/main/java/com/example/ui/state/CameraViewModel.kt` (add `sheetTab` state or reuse `activeDrawer` as selected tab)

**Interfaces:**
- Consumes: `CameraToolSheet`, `CAMERA_SHEET_TABS`, `applyCaptureMode`.
- Produces: 3 default bands + optional sheet; all existing `testTag`s intact (`flash_button`, `grid_button`, `settings_button`, `top_hdr_pill`, `top_ratio_pill`, `top_slomo_pill`, `active_filter_badge`, `drawer_filters_button`, `drawer_tone_button`, `import_photo_button`, `mode_*`, `gallery_button`, `flip_camera_button`, `zoom_*`, `ae_af_lock_button`, `toggle_teleprompter_button`).

- [x] **Step 1: Collapse top bar**
  Keep flash (left), one status chip (center, showing active HDR/ratio/slow-mo indicators and opening `ActivePanel.SETTINGS`, retaining `top_hdr_pill`/`top_ratio_pill`/`top_slomo_pill` semantics via child tags where present), grid + settings (right). Remove 3 separate status pills from top row.

- [x] **Step 2: Gate viewfinder overlays**
  Default `CameraUiState`: set `showHorizonLevel = false`, `showSafeZones = false`. Gate `TeleprompterOverlay` with `state.mode == CaptureMode.CREATOR && state.teleprompter.enabled`. Align zoom row/AE-AF lock/EXIF bar to 8.dp grid; keep EXIF visible in PRO/PORTRAIT only.

- [x] **Step 3: Replace quick tool strip + mode carousel + drawer with compact rows**
  - Compact mode strip: single `LazyRow`, 6 modes, no dot indicator, 8.dp padding, gold text for active (keep `mode_*` tags).
  - Tool row: `FILTERS` (`drawer_filters_button`), `TUNE` (`drawer_tone_button`), `MORE` (`drawer_more_button`) — `MORE` opens the sheet on current tab; `FILTERS`/`TUNE` open their tab.
  - Shutter deck unchanged structurally, aligned to same 8.dp grid.
  - Replace `AnimatedVisibility` drawer block with `CameraToolSheet` hosting all 6 panels via `when (selectedTab)`.

- [x] **Step 4: Keep import/edit action reachable**
  Move `EDIT` (photo picker) into the sheet's `ExportStudioPanel` header or keep a small icon in the tool row (`import_photo_button` tag preserved).

- [x] **Step 5: Compile and run unit tests**
  Run `:app:testDebugUnitTest` and `:app:compileDebugKotlin`; Expected: BUILD SUCCESSFUL, all tests pass.

### Task 4: Build, version bump, and verification

**Files:**
- Modify: `app/build.gradle.kts` (`versionCode = 3`, `versionName = "1.1"`)

- [x] **Step 1: Bump version for next release**
  `versionCode = 3`, `versionName = "1.1"`.

- [x] **Step 2: Run full verification**
  Run: `& "$env:USERPROFILE\.gradle\wrapper\dists\gradle-9.3.1-bin\23ovyewtku6u96viwx3xl3oks\gradle-9.3.1\bin\gradle.bat" :app:testDebugUnitTest :app:assembleRelease :app:bundleRelease --console=plain` with `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD` env vars.
  Expected: BUILD SUCCESSFUL; signed APK and AAB produced.

- [x] **Step 3: Copy outputs to `app/release/` and report paths**
  Copy `app-release.apk` and `app-release.aab`; verify package `com.lumencam.kpxvqr` and versionCode 3.
