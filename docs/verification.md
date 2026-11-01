# Version 0.2 verification

Verified locally on November 1, 2026.

## Automated checks

- Kotlin formatting and Android lint pass.
- Ten JVM tests pass. They check crops, every photo shape and sequence layout, capture timing, color-matrix intensity, and captions containing emoji.
- Twelve Android instrumentation tests pass on the Pixel_8 emulator running Android 16.
- Camera flows capture and save a photo, search the look catalog, compare original colors, cancel a countdown, capture a booth, retake one frame, choose a pink grid, enter a caption, and save it.
- A second flow captures a burst, exports a horizontal film strip, takes a guided double exposure, changes its blend, adds an instant frame and caption, and saves it.
- Rendering tests inspect all 25 look samples, zero-strength behavior, all layouts, print frames, light leaks, double-exposure pixels, date and caption overlays, EXIF rotation and mirroring, bounded image decoding, gallery PNGs, share permissions, imported bytes, and source preservation.

The tests caught a partial-opacity defect in the Darken blend. The renderer now multiplies opaque images before mixing the result with the first exposure. The regression test checks the actual red/blue result and verifies that zero second-exposure strength preserves the first photo.

## Artifact checks

The camera interface and actual exported PNGs were inspected directly. The pink captioned grid is 1,600×1,600; the horizontal film strip is 1,600×576, with four photos, sprocket holes, and a caption. Typography uses bundled regular and semibold Outfit assets.

The `preview` build enables code and resource shrinking and uses the local debug signing key. The APK manifest requests camera permission and storage permission only on Android 9 and older. It includes AndroidX's internal signature permission and requests no internet, network-state, or microphone access.

Local reports, screenshots, and sample exports are in the ignored `artifacts` directory. The instrumentation report ends with `OK (12 tests)`. JVM results are under `app/build/test-results/testDebugUnitTest`; lint results are under `app/build/reports`.

## Test environment and remaining checks

Headless testing used the existing Pixel_8 virtual device with emulated cameras and a reduced physical resolution at the same logical screen size. Initial runs encountered emulator System UI stalls and an instrumentation startup timeout during cold boot. Tests passed after the system had settled. The emulator's display overrides are restored after testing.

Photo-picker and share-sheet interaction still need verification on a physical device. Import byte copying, PNG sharing, and URI permissions pass instrumentation. Hardware flash, selfie behavior, lighting, and lower-end phone performance also need device checks. Presets need comparison with the sister's reference photos.

Version 0.2 was not installed on a physical phone: the user requested an APK only for this update. This is a development build, not a Play Store release.
