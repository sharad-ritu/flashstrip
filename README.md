# Flashstrip

A native Android camera for camera-style photos and four-shot photo booths. Built with Kotlin, Jetpack Compose, and CameraX. Processing stays on the device; no account, server, or AI service is needed.

## Take a photo

The viewfinder takes most of the screen. Choose **Photo** or **Booth**, tap the camera-name button to choose a style, then use the shutter. Booth counts down three seconds before each of four shots. **Tools** contains the timer, photo shape, and framing grid. Flash and **Reset** sit over the viewfinder.

Choose from eight cameras:

- **Original:** clean detail without a camera treatment.
- **Digicam:** an early digital detail ceiling, crunchy JPEG compression, cool color, and sensor noise.
- **Old phone:** much lower resolution, a limited palette, and heavy JPEG artifacts.
- **Disposable:** warm film response, grain, soft corners, highlight bloom, and dark edges.
- **Instant:** soft focus, faded blacks, and creamy whites.
- **Toy camera:** saturated color, a sharper center, blurred corners, and color fringes.
- **Camcorder:** color bleed, tracking displacement, and scanlines.
- **Black & white:** neutral film grain and a dense contrast curve.

These are creative camera simulations, not calibrated reproductions of specific hardware. Original uses the native camera preview. Other cameras use the same processing in live preview, style samples, review, and export. Styled live frames are capped at 640 pixels and eight frames per second to limit processing on entry-level phones. Export resolution is independent of that preview limit.

## Edit and reset

In review, change the camera or its strength, adjust grain and vignette, and add optional light leaks. Choose a print or instant frame, or turn a booth into a vertical strip, grid, film strip, or postcard. Retake an individual booth photo without replacing the other three. Tap the photo to enlarge it.

**Reset** on the camera restores Original, the tall Full photo shape, normal strength, standard export, and no frame or leak. It turns off the timer, flash, and grid, returns zoom to 1×, and selects Photo. It retains the front/back lens you are using. **Reset edits** in review clears the treatment, frames, and caption while keeping the source photo or booth shots.

Photos come from the camera; there is no photo import. There are no date stamps, automatic watermarks, Burst mode, or Double Exposure mode. Blank captions leave blank paper. Only captions you enter appear on prints.

**Save** writes a PNG to Pictures/Flashstrip. **Share** opens Android's share sheet. Standard exports have a 1,600-pixel long edge; Large exports have a 2,400-pixel long edge. Original files stay unchanged. The last-photo shortcut retains the current draft while the app process survives.

## Build the APK

Use Java 17, Android SDK platform 36, and Android SDK build tools. Android Studio can open the repository directly. The wrapper downloads Gradle 8.13.

Set `ANDROID_HOME` to your Android SDK directory or create an ignored `local.properties` containing `sdk.dir=/path/to/Android/Sdk`.

```sh
./gradlew assemblePreview
```

The optimized development APK is at `app/build/outputs/apk/preview/app-preview.apk`. It supports Android 7.0 and newer, uses code and resource shrinking, and is signed with the local debug key. A matching signing key allows an update over a previous development installation. Store distribution requires release signing.

Use `./gradlew assembleDebug` for a debuggable APK at `app/build/outputs/apk/debug/app-debug.apk`.

## Run checks

```sh
scripts/format-kotlin.sh --dry-run --set-exit-if-changed
./gradlew testDebugUnitTest lintDebug assembleDebug
```

For an explicitly requested emulator test run:

```sh
scripts/check-emulator.sh emulator-5554
```

The formatter downloads ktfmt 0.65 into the ignored `.tools` directory. Run it without arguments to format Kotlin source and Gradle scripts. The emulator script refuses physical phones. It builds and installs the debug app and test APK on the selected emulator, then checks capture, retakes, reset, viewfinder size, camera effects, exported pixels, captions, blank frames, gallery files, and share permissions.

## Project structure

- `CameraScreen.kt` owns the camera layout, controls, and capture flow.
- `LiveCameraPreview.kt` connects CameraX analysis to the shared image processor.
- `CameraEffects.kt` implements detail, compression, tone response, lens effects, and texture. `Looks.kt` defines the eight camera signatures.
- `LookPicker.kt` shows the camera sheet. `SampleScene.kt` draws its fallback illustration.
- `ReviewScreen.kt` owns editing. `FlashstripViewModel.kt` retains the current draft and retakes across activity recreation.
- `Composition.kt` computes crops and layouts. `PhotoRenderer.kt` composes previews and final images. `PhotoStorage.kt` saves through MediaStore and shares through FileProvider.

See [visual direction](docs/design.md), [verification](docs/verification.md), [system setup](docs/system-setup.md), and the [archived first-version decisions](docs/first-version.md). The [original concept](docs/original-spec.md) preserves the starting specification.

The bundled Outfit typeface uses the [SIL Open Font License](docs/Outfit-OFL.txt).
