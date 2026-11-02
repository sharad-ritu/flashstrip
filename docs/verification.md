# Verification

## Version 0.6.0

The user requested more sticker collections, clearer sticker controls, faster capture, a tab indicator without an underline, and a new app icon and splash screen.

The old size slider covered 0.06 to 4 times the image's shorter edge. A thumb 30% along that slider selected 1.242, or 124.2% of the shorter edge. Size now starts at 25% and stays between 5% and 100%. The slider maps directly to that fraction, displays the percentage, and has minus, plus, and Reset controls. A thumbnail strip selects covered stickers. Duplicate, To front, Delete, and Done have text labels; Clear all stickers is in the overflow menu. The gallery remembers its last collection during review. Filled cherry pills identify the active editing tab.

Besties, Ocean, Party, and Retro add 48 illustrations, bringing the library to 144 across twelve collections. All 144 cutouts pass the production extractor check. The extracted contact sheet was inspected at `artifacts/sticker-library-0.6.png`. The built-in image-generation tool created the new artwork and corrected atlas spacing and background transparency. Final PNGs are in `app/src/main/assets/stickers`; generation prompts and bundled asset paths are in `sticker-artwork-prompts.json`.

Photo capture retains the highest available native resolution. Booth requests a smaller source budget based on the largest print frame, the full window's aspect ratio as a conservative viewfinder-crop bound, and a ten-percent margin. Hardware can choose a nearby supported resolution. Resolution changes occur before binding when the mode changes, not between booth shots. Flash and zoom survive mode changes. Shutter feedback follows the capture-start callback. CameraX already defaults to minimizing capture latency; setting that mode explicitly is not evidence of a speed increase.

The first review render no longer waits 150 ms. Its edge follows the measured display area within 480 to 960 pixels, replacing the fixed 1,100-pixel render. Later edits use an 80 ms debounce. Opening the enlarged view requests 1,600 pixels separately. Export-size changes and sticker gestures do not rerun the base treatment. Tests cover native photo policy, booth crop budgets across seven layouts and five window ratios, preview sizing, and the sticker-size regression. Actual shutter and review latency have not been measured on a phone.

A tilted photo strip, heart, and flash sparkle replace the old camera icon. Adaptive launcher resources include a monochrome layer; Android 7 has a rounded legacy icon. The matching splash uses AndroidX `core-splashscreen:1.2.0`, a static mark below Android 12, and a 360 ms settling animation on newer versions. No timer or second splash activity holds launch open. Host rendering of the production vector paths confirmed that all visible artwork fits the 66 dp safe circle, with a maximum radius of 32.06 dp. Circle, rounded-square, themed, and static splash artwork were inspected at `artifacts/flashstrip-branding-0.6.png`. This check does not execute Android drawables or animations.

On November 2, 2026, Kotlin formatting, Android lint, all 26 JVM tests, Android-test-source compilation, the native-preview architecture guard, and the optimized APK build passed. Lint reports no errors and 29 existing advisory warnings; the new window-size and monochrome-icon warnings were corrected. All twelve packaged atlases match the checked PNGs. Signature verification passes with the same signer as 0.5.0. The manifest declares version 0.6.0 and version code 9. Inspection of the APK's compiled resources confirms the legacy and adaptive icons, monochrome layer, static and animated splash variants, animation target, and starting theme. The removed custom preview processor remains absent.

No app, emulator, installation, or Android instrumentation tests were run. Touch interactions, final control layout, physical camera behavior, native splash playback, and Android-rendered exports remain unverified for this version. No system packages were installed; the splash library is the only new application dependency.

## Version 0.5.0

The user requested a larger illustrated sticker library inspired by pastel stationery references, and free placement and resizing instead of fixed corner/gap slots.

The replacement includes 96 original illustrations in eight bundled transparent PNG atlases. The built-in image-generation tool created the artwork and refined the atlas spacing. The production extractor isolates the principal die-cut silhouette and removes detached background flecks. All 96 assets pass a host check for nonempty, bounded artwork with transparency. A contact sheet rendered with those extracted pixels was inspected at `artifacts/sticker-library-0.5.png`. Generation prompts are recorded in `sticker-artwork-prompts.json`.

Stickers are independent instances with stable identifiers and normalized position, size, and rotation. They work on single photos and booth prints, can overlap photos or paper, and can be duplicated, reordered, resized, rotated, or deleted. The base photo rendering key excludes stickers, so gestures redraw overlays without reprocessing the photo. Gesture updates use the current draft by identifier; stale events cannot restore a deleted sticker or modify a replacement draft. Camera preference writes exclude sticker movements, and new captures start without the previous draft's stickers.

The JVM suite covers catalog completeness, silhouette cleanup and transparent holes, normalized preview/export scaling, pinch anchoring, rotated hit testing, transform limits, letterbox mapping, independent instances, and stale gesture events. Existing layout, camera-color, timing, crop, and caption checks remain. Android test sources now cover selecting from the illustrated gallery and free stickers appearing on photo and booth exports; they are compiled only.

On November 2, 2026, Kotlin formatting, Android lint, all 22 JVM tests, Android-test-source compilation, the native-preview architecture guard, and the optimized APK build passed. The host asset check passed for all 96 cutouts. The APK signature verifies, its manifest declares version 0.5.0 and version code 8, and all eight packaged atlases match the checked source PNGs. The removed custom preview shaders and thread remain absent.

No Android app, emulator, installation, or instrumentation tests were run. Actual touch dispatch, control layout, physical-device responsiveness, and Android-rendered export pixels remain unverified. The host asset check verifies extracted artwork, not the Android UI or camera.

## Version 0.4.2

The user reported a frozen first frame and recurring black previews after installing 0.4.1, and requested a different approach.

The custom processor stored its `Input` data class in a hash set. The generated hash included its mutable transform array and queue flag. After the first transform update, `created in inputs` returned false, so subsequent render callbacks skipped that active input. Cleanup used the same mutable key.

A temporary Kotlin/JVM harness compiled the unchanged `Input` definition from 0.4.1 with inert stand-ins for its two Android resource types. Set membership succeeded before the first transform and failed afterward with `After first transform: active input found = false`. This reproduced the tracking defect without running Android. The temporary harness was removed. It did not reproduce the phone's camera or GPU driver.

Version 0.4.2 removes the custom processor rather than retaining that frame-ownership mechanism. CameraX streams directly to PreviewView. A cached view paint previews colors; the full still-image renderer retains retro texture, grain, compression, lens effects, and tone curves for review and export. The custom GL thread, shader assets, and shader-check script are removed. The camera picker explains the preview's color-only treatment.

The new `scripts/check-native-preview.py` guard failed against the custom processor and passes after its removal. CI runs this guard to reject app-owned surface processors, GL contexts, and image analyzers. This verifies the architectural boundary, not continuous frame delivery on a phone.

Kotlin formatting, Android lint, all 12 JVM tests, Android-test-source compilation, and the optimized APK build pass on November 2, 2026. Signature verification passes for version 0.4.2, version code 7. Inspection of the packaged APK confirms that the custom shader assets and `FlashstripPreviewGL` thread are absent.

No app launch, emulator, installation, or Android instrumentation run was performed for this update. Physical-camera continuity, resume behavior, and preview colors remain unverified on the user's phone.

## Version 0.4.1

The user reported a nearly black styled preview and clipped letters in the camera picker after installing 0.4.0.

The preview shader multiplied screen dimensions by the detail edge before dividing by the longest dimension. With half-precision arithmetic, `640 * 525` already exceeds the finite range. The resulting infinite grid produces invalid texture coordinates. Reordering the expression to divide first avoids that intermediate overflow. The regression check evaluates the expression read from the production shader. It failed before the fix with `(inf, inf)` and passes afterward for 60 resolution, detail, and strength combinations. CI runs this arithmetic check without graphics dependencies.

`python3 scripts/check-preview-shaders.py --render-fixtures` also compiles and links the production shaders and passes a synthetic four-color EGLImage through their external-texture path. Original and active-style paths retain all four fixture colors at 640 × 480, 1080 × 1920, 1920 × 1080, and 2160 × 3840 uniform sizes. This is a host pixel test, not a physical-camera or phone-driver test.

The camera picker's rounded clip wrapped the entire card, including its last line of text. That cut glyphs where they touched the lower rounded corners. The rounded clip now applies only to the thumbnail; captions retain their full rectangular bounds.

Kotlin formatting, Android lint, all 12 JVM tests, Android-test-source compilation, and the optimized APK build pass on November 2, 2026. The APK signature verifies, its manifest declares version 0.4.1 and version code 6, and its shader assets match the checked source files.

No app launch, installation, emulator, or Android instrumentation run was performed for this correction. Read-only captured phone logs contained no matching GPU or CameraX error. The user's phone still needs to confirm the corrected preview and text appearance.

## Version 0.4.0

Checked locally on November 2, 2026.

- Kotlin formatting and `git diff --check` pass.
- Android lint, main and Android-test-source compilation, and the optimized preview APK build pass.
- All 12 JVM tests pass. Coverage includes every timer choice before all four booth shots, seven layout/orientation combinations, bounded sticker slots outside photo rectangles, and existing crop, color, and caption behavior.
- The host EGL/GLES compiler compiles and links both preview shaders. All eight uniforms and both vertex attributes used by Kotlin have active shader bindings. This check draws no frames and does not validate the phone's GPU driver.
- APK signature verification passes. The APK declares version 0.4.0, version code 5, and includes the checked shader assets.

The old live-preview source imposed a 125 ms frame interval and processed frames through bitmaps, JPEG encoding, and Compose state. The replacement keeps preview frames on GPU surfaces and removes that cap. This is a source-level diagnosis and implementation change; preview frame rate and latency have not been measured on a phone.

The Android test sources include sticker rendering, upright layout dimensions, unchanged photo pixels around stickers, and the booth editing flow. They compile but were not executed for this update. No app was launched, no emulator was started, and no APK was installed. Visual appearance, camera lifecycle behavior, GPU fallback, and physical-device smoothness remain unverified.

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
