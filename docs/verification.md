# First-version verification

Verified locally on November 1, 2026.

## Automated checks

- `scripts/format-kotlin.sh --dry-run --set-exit-if-changed` passes.
- `scripts/check-emulator.sh emulator-5554` passes. It runs the debug build, Android lint, five JVM tests, and six Android instrumentation tests.
- The full camera flow captures and saves a photo, compares the original, cancels a countdown, captures four booth shots, retakes one shot, changes the layout and border, enters a caption, and saves the collage.
- Android rendering tests inspect actual pixels, date and caption overlays, EXIF rotation and mirroring, gallery PNGs, share payload permissions, imported bytes, and source preservation.

The emulator is the existing Pixel_8 virtual device on Android 16. Headless checks used a reduced display resolution with the same logical screen size. Physical phones were not modified.

## Artifact checks

The installed app and a gallery export were inspected directly. The captioned collage is a 1,600×1,600 PNG with four captured photos and the selected pink border. The camera screen uses bundled regular and semibold font assets.

The APK manifest requests camera permission and storage permission only on Android 9 and older. It also includes AndroidX's internal signature permission. It does not request internet, network-state, or microphone permission.

Local check output and screenshots are in the ignored `artifacts` directory. Android lint passes with recommendations about newer dependencies, portrait orientation, and Kotlin convenience APIs.

## Physical-device follow-up

A manual system photo-picker check hit an Android emulator System UI ANR. Import byte-copying and share-file permissions pass instrumentation, but photo-picker and share-sheet interaction still need physical-device verification. The app itself remained responsive during the system UI failure.

Check hardware flash, selfie behavior, lower-end phone performance, and the looks under different lighting. The presets are first-pass color treatments and need comparison with the sister's reference photos. This APK is a development build, not a Play Store release.
