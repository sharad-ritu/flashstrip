# Verification

## Version 0.3.1

Checked locally on November 2, 2026. Photo import is removed from the camera, Tools, result handling, and storage API. The last-photo shortcut only opens the current camera draft.

Kotlin formatting, Android lint, Android-test-source compilation, and the optimized APK build pass. The obsolete import assertion was removed from the sharing test. No app, emulator, or Android instrumentation tests were run for this update, and no APK was installed.

## Version 0.3

Checked locally on November 2, 2026.

### Completed checks

- Kotlin formatting, Android lint, debug compilation, and the optimized preview build pass.
- Ten JVM tests pass for crop geometry, all photo shapes and booth layouts, capture timing, color matrices, and Unicode caption limits.
- Fourteen Android tests completed successfully during development. They cover capture, cancellation, booth retakes, saving a captioned grid, camera/reset controls, the viewfinder occupying at least 78% of the screen, and removed controls being absent.
- Image tests verify eight distinct cameras, the loss of fine detail in old digital styles, toy-lens color separation, matching live/export processing, zero-strength behavior, blank print footers, optional captions, light leaks, EXIF handling, bounded decoding, gallery PNGs, and share/import payloads.
- The reset test also checks that choosing a camera after setting strength to zero restores its full treatment.

The final instrumentation report is `artifacts/v03-instrumentation.txt` and ends with `OK (14 tests)`. JVM results are under `app/build/test-results/testDebugUnitTest`; lint reports are under `app/build/reports`. These generated artifacts are ignored by Git.

### Runtime scope

The camera interface and camera sheet were inspected on the Android 16 Pixel_8 emulator during development. The emulator and app were stopped when the user requested no further app runs. No additional app launches or installations followed that instruction. The optimized APK was built and checked as a file; it was not launched.

The user's phone was not updated during this change. Physical-device performance, hardware flash, selfie framing, and system picker/share-sheet behavior remain unverified for version 0.3.

### Build-only default

See [AGENTS.md](../AGENTS.md) for the user's workflow preference. Future work builds the APK and uses static checks by default. Device/emulator installation, app launches, and Android instrumentation require an explicit request.

The preview APK uses code/resource shrinking and the existing local debug signing key. It is a development build rather than a Play Store release. There are no new application dependencies or system packages.
