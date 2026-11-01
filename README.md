# Flashstrip

A native Android camera for retro photos, photo booths, bursts, and double exposures. Built with Kotlin, Jetpack Compose, and CameraX. All image processing stays on the device; the app needs no account, server, or AI service.

## Try the app

The soft pink and cherry camera has four shooting modes:

- **Photo:** one shot with a timer, framing grid, zoom, flash, and four photo shapes.
- **Booth:** four poses, with three seconds before each shot.
- **Burst:** four quick shots that become a strip or collage.
- **Double:** take a first exposure, use its faint overlay to reframe, then take the second. Adjust the blend in review.

Browse **25 looks** across Digital, Film, Dream, and Mono. The catalog includes rendered sample images, search, favorites, and shuffle. Import existing photos with Android's photo picker.

In review, adjust filter strength, grain, vignette, and amber, rose, or prism light leaks. Add print or instant frames, or turn a booth or burst into a vertical strip, 2×2 grid, horizontal film strip, or postcard. Choose from eight paper colors, add a caption and date stamp, or retake an individual booth frame. Tap the image to enlarge it and pinch to zoom.

**Save** writes a PNG to Pictures/Flashstrip. **Share** opens Android's share sheet. Choose a 1,600- or 2,400-pixel long edge. CameraX still capture and device processing determine burst timing; it is not a video-speed burst.

The camera previews the color transformation. Texture, soft focus, glow, pixelation, and light leaks appear in review and export. The same renderer produces both. Original files stay unchanged. Double exposure currently layers two new camera shots.

## Build and install

Use Java 17, Android SDK platform 36, and Android SDK build tools. Android Studio can open this repository directly. The Gradle wrapper downloads Gradle 8.13 automatically.

For command-line builds, set `ANDROID_HOME` to your Android SDK directory or create an ignored `local.properties` file containing `sdk.dir=/path/to/Android/Sdk`.

```sh
./gradlew assemblePreview
adb devices
adb -s YOUR_DEVICE_SERIAL install -r app/build/outputs/apk/preview/app-preview.apk
```

The preview APK enables code and resource shrinking for a smaller app. It uses the local debug signing key, so it can update an existing development installation built on the same machine. It supports Android 7.0 and newer. This is a development build, not a Play Store release.

Use `./gradlew assembleDebug` for a debuggable APK at `app/build/outputs/apk/debug/app-debug.apk`.

## Run checks

```sh
scripts/format-kotlin.sh --dry-run --set-exit-if-changed
./gradlew testDebugUnitTest lintDebug assembleDebug assemblePreview
```

The formatter script downloads ktfmt 0.65 into the ignored `.tools` directory. Run it without arguments to format Kotlin source and Gradle scripts.

To test capture and export on an emulator, start one with camera support, find its serial with `adb devices`, then run:

```sh
scripts/check-emulator.sh emulator-5554
```

The script refuses physical phones. It builds and installs the app and test APK, grants camera permission, and runs the Android tests. Tests cover rendered pixels, effect intensity, blends, layouts, source preservation, EXIF orientation, gallery and share files, capture, booth cancellation, retakes, burst, and double exposure. Test photos remain in the emulator gallery. The report is at `artifacts/android-instrumentation.txt`.

## Project structure

- `CameraScreen.kt` owns capture controls and the CameraX preview.
- `ReviewScreen.kt` owns editing and preview controls. `FlashstripViewModel.kt` keeps drafts and retakes across activity recreation.
- `LookPicker.kt` provides the catalog, search, favorites, and sample thumbnails. `Looks.kt` defines the effects.
- `Composition.kt` computes crops and layouts. `PhotoRenderer.kt` draws finished images. `SampleScene.kt` draws the catalog's fallback illustration.
- `PhotoStorage.kt` imports photos, saves through MediaStore, and shares through FileProvider.
- [Visual direction](docs/design.md) records the selected palette and layout.
- [First-version decisions](docs/first-version.md) preserve the initial scope.
- [System setup](docs/system-setup.md) records the development setup.
- [Verification](docs/verification.md) records checks and remaining device testing.
- [Original concept](docs/original-spec.md) preserves the starting specification.

The bundled Outfit typeface uses the [SIL Open Font License](docs/Outfit-OFL.txt).
