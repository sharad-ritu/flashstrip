# Flashstrip

A native Android camera for retro photos and four-shot photo booths. Built with Kotlin, Jetpack Compose, and CameraX. Photos stay on the device.

## Try the app

Choose **Photo** for a single shot or **Photo booth** for four shots with three-second countdowns. Pick Digicam, Warm film, or Black & white. You can also import a photo with Android's photo picker.

In review, change the look, toggle a date stamp, and select a 1,600- or 2,400-pixel export. Booths support vertical strips, 2×2 collages, border colors, captions, and individual retakes. **Save photo** writes a PNG to Pictures/Flashstrip. **Share** opens Android's share sheet.

The camera previews the color transformation. Finished images add grain, vignette, and optional stamps. The same renderer produces the review image and export. Original files stay unchanged.

## Build and install

Use Java 17, Android SDK platform 36, and Android SDK build tools. Android Studio can open this repository directly. The Gradle wrapper downloads Gradle 8.13 automatically.

For command-line builds, set `ANDROID_HOME` to your Android SDK directory or create an ignored `local.properties` file containing `sdk.dir=/path/to/Android/Sdk`.

```sh
./gradlew assembleDebug
adb devices
adb -s YOUR_DEVICE_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
```

The APK is at `app/build/outputs/apk/debug/app-debug.apk`. It supports Android 7.0 and newer. This is a development build signed with the local debug key.

## Run checks

```sh
scripts/format-kotlin.sh --dry-run --set-exit-if-changed
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The formatter script downloads ktfmt 0.65 into the ignored `.tools` directory. Run it without arguments to format Kotlin source and Gradle scripts.

To test capture and export on an emulator, start one with camera support, find its serial with `adb devices`, then run:

```sh
scripts/check-emulator.sh emulator-5554
```

The script refuses physical phones. It builds and installs the app and test APK, grants camera permission, and runs the Android tests. The tests check actual rendered pixels, EXIF orientation, gallery files, share payloads, capture, booth cancellation, and individual retakes. Test photos remain in the emulator gallery. The instrumentation report is at `artifacts/android-instrumentation.txt`.

## Project structure

- `app/src/main/java/io/github/sharadritu/flashstrip/CameraScreen.kt` owns capture controls and the CameraX preview.
- `ReviewScreen.kt` owns review controls. `FlashstripViewModel.kt` keeps the current draft and retakes across activity recreation.
- `Composition.kt` computes crops and layouts. `PhotoRenderer.kt` draws finished images.
- `PhotoStorage.kt` imports photos, saves through MediaStore, and shares through FileProvider.
- [First-version decisions](docs/first-version.md) describe scope and limitations.
- [System setup](docs/system-setup.md) records the development setup used for this version.
- [Verification](docs/verification.md) records checks and remaining device testing.
- [Original concept](docs/original-spec.md) preserves the starting specification.

The bundled Outfit typeface uses the [SIL Open Font License](docs/Outfit-OFL.txt).
