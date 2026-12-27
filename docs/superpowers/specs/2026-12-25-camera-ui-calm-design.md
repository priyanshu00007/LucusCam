# Calm Camera UI (Option A) + Creator Preview Leak Fix

**Date:** 2026-12-25
**Status:** implemented (target versionCode 3 / versionName 1.1)

## Intent
LumenCam has many features, but `CameraScreen` currently exposes ~20 controls across 6
stacked bands at once. Make the default camera screen calm and cleanly aligned while
keeping every existing feature reachable, and fix Creator-mode overlays leaking into
other capture modes.

## Goals
- Default camera view shows **3 bands**: top bar, viewfinder, shutter deck (+ a compact
  mode strip). One expandable sheet holds all pro tools.
- Consistent 8 dp spacing grid, uniform chip/pill heights, consistent 52 dp touch targets,
  gold accent used only for active state.
- No mode-specific overlay or drawer leaks when switching modes.

## Non-goals / Anti-goals
- No removal of modes, filters, manual controls, overlays, export studio, teleprompter,
  or custom recipes.
- No changes to `CameraEngine`, filter matrices, media processing, gallery, darkroom
  editor, video player, or signing/Play configuration.
- No new dependencies.

## Bug root cause (Creator preview leaking)
In `CameraViewModel.selectMode()` (lines 214-239):
- `val newSafe = mode == CaptureMode.CREATOR || state.showSafeZones` is computed but
  **never used**; instead `showSafeZones = if (mode == CaptureMode.CREATOR) true else state.showSafeZones`.
  So the Creator "Reels Safe Zone" frame stays on permanently after visiting Creator.
- `activeDrawer` is preserved across mode changes (except PRO/PORTRAIT), so an open
  Creator drawer (or filter panel) stays open in other modes.
- `teleprompter.enabled` is already cleared when leaving CREATOR, so the teleprompter
  itself is not the leak.

**Fix:** make `showSafeZones` mode-scoped (auto-on in CREATOR, off when leaving unless the
user explicitly enabled it in Settings), close/reset `activeDrawer` on mode change, and
keep `teleprompter.enabled` strictly Creator-only.

## Layout (Option A)
1. **Top bar:** flash (left), single compact status chip showing active HDR/ratio/slow-mo
   indicators (center, tap opens Settings), grid + settings (right). Remove separate
   HDR+/RAW, ratio, and slow-mo pills from the top row.
2. **Viewfinder:** keep active-filter pill; gate histogram, horizon, zebra, date stamp,
   safe zones, and teleprompter behind explicit toggles in Settings / Creator mode.
   Keep zoom stops, AE/AF lock, and EXIF bar; align to the same 8 dp grid and shorten
   the EXIF bar to one line.
3. **Bottom:** one compact mode strip (all 6 `CaptureMode` entries), then one 3-button
   quick tool row: **Filters · Tune · More**, then shutter deck
   (gallery · pause-if-recording · shutter · flip).
4. **One tabbed sheet (`More` / `Filters` / `Tune`):** tabs = Filters, Tune, Manual,
   Portrait, Settings, Export. Tapping Filters or Tune opens that tab; `More` opens the
   tabbed sheet on the last used tab. Existing panel composables are reused inside the
   sheet without rewriting their controls.

## Files touched
- `app/src/main/java/com/example/ui/screens/CameraScreen.kt` — layout, top bar, mode
  strip, tool row, sheet host, overlay gating.
- `app/src/main/java/com/example/ui/components/ControlSheets.kt` — tabbed sheet shell
  wrapping existing panels.
- `app/src/main/java/com/example/ui/state/CameraViewModel.kt` — `selectMode` fix
  (`showSafeZones`, `activeDrawer`, `teleprompter`), sheet tab state.
- Tests: keep all existing `testTag`s working; add/adjust unit tests for mode switching
  if needed.

## Verification
- `./gradlew :app:testDebugUnitTest` and `:app:assembleRelease :app:bundleRelease`
- On-device check: cycle through all 6 modes, verify Creator safe zones/teleprompter
  disappear when leaving Creator, no drawer stays open across mode changes, all tools
  still reachable via the tabbed sheet.

## Constraint
versionCode 2 is currently in Play review. This work targets a later release (versionCode 3)
and does not modify the submitted AAB.
