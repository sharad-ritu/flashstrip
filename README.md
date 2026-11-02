# Flashstrip

A native Android camera for camera-style photos and four-shot photo booths. Built with Kotlin, Jetpack Compose, and CameraX. Processing stays on the device; no account, server, or AI service is needed.

The app icon pairs a tilted photo strip and a flash sparkle. A matching blush-and-cherry splash leads into the camera, with a short settling animation on Android 12 and newer and a static mark on older devices.

## Take a photo

The viewfinder takes most of the screen. Choose **Photo** or **Booth**, tap the camera-name button to choose a style, then use the shutter. In Tools, choose Off, 3, 5, or 10 seconds before every booth shot. Photo and Booth remember separate timer choices during the app session. **Tools** contains the timer, photo shape, and framing grid. Flash and **Reset** sit over the viewfinder.

Choose from eight cameras:

- **Original:** clean detail without a camera treatment.
- **Digicam:** an early digital detail ceiling, crunchy JPEG compression, cool color, and sensor noise.
- **Old phone:** much lower resolution, a limited palette, and heavy JPEG artifacts.
- **Disposable:** warm film response, grain, soft corners, highlight bloom, and dark edges.
- **Instant:** soft focus, faded blacks, and creamy whites.
- **Toy camera:** saturated color, a sharper center, blurred corners, and color fringes.
- **Camcorder:** color bleed, tracking displacement, and scanlines.
- **Black & white:** neutral film grain and a dense contrast curve.

These are creative camera simulations, not calibrated reproductions of specific hardware. CameraX streams directly to its native viewfinder. A lightweight view color filter previews the selected camera's colors. Grain, low-resolution texture, JPEG artifacts, lens effects, and tone curves appear after capture, in review and saved photos. Live frames do not pass through an app-owned surface processor, bitmap conversion, JPEG encoding, or Compose frame state. There is no app-imposed frame-rate cap. Physical-device smoothness remains unverified for this build.

## Edit and reset

In review, a filled cherry pill identifies the current Style, Frame, Stickers, or Finish tab. Change the camera and use the single strength slider. Grain, vignette, and lens effects belong to the selected camera and have no separate switches. Choose a print or instant frame, or turn a booth into a strip, grid, film strip, or postcard. Photo strips, film strips, and postcards support vertical and horizontal versions. Grid stays square. Photos remain upright when the layout changes. Retake an individual booth photo without replacing the other three.

The **Stickers** tab works on both photos and booth prints. Browse 144 illustrated stickers across Cuties, Sweets, Sips, Fruit, Love, Blooms, Getaways, Cozy, Besties, Ocean, Party, and Retro. Choose a design, then drag it anywhere over the photos or paper. Pinch to resize and rotate, or drag its corner handle. Size starts at 25% of the image's shorter edge and ranges from 5% to 100%. The slider shows that percentage directly; minus, plus, and Reset provide precise adjustments. Select a sticker on the photo or from the thumbnail strip, including stickers hidden behind others. Labelled controls offer **Duplicate**, **To front**, and **Delete**; **Done** clears the selection. The overflow menu contains **Clear all stickers**. The gallery remembers the last collection opened during review. There are no fixed positions, and the same design can be added more than once. No custom sticker import is supported. The full collection is listed in [the sticker catalog](docs/sticker-catalog.md).

Sticker movement redraws overlays over a cached photo, without reprocessing the camera style or writing camera preferences. Placement uses the finished image's coordinates, including its paper. Preview, enlarged view, and PNG export use the same placement geometry. New camera captures start without stickers; reopening a draft or retaking a booth photo retains its stickers. Outside the Stickers tab, tap the photo to enlarge it.

**Reset** on the camera restores Original, the tall Full photo shape, normal strength, standard export, and no frame. It restores Photo timer to Off and Booth timer to 3 seconds, turns off flash and grid, returns zoom to 1×, and selects Photo. It retains the front/back lens you are using. **Reset edits** in review clears the treatment, frames, stickers, and caption while keeping the source photo or booth shots.

Photos come from the camera; there is no photo import. There are no date stamps, automatic watermarks, Burst mode, or Double Exposure mode. Blank captions leave blank paper. Only captions you enter appear on prints.

**Save** writes a PNG to Pictures/Flashstrip. **Share** opens Android's share sheet. Standard exports have a 1,600-pixel long edge; Large exports have a 2,400-pixel long edge. Photo capture keeps the camera's highest available resolution. Booth capture requests a smaller source sized for the largest print, including CameraX's viewfinder crop; hardware may choose a nearby supported size. The first review preview has no artificial delay and renders at the displayed size, capped at 960 pixels. Opening the enlarged view requests a separate 1,600-pixel preview. Phone capture latency has not been measured for this version. Original files stay unchanged. The last-photo shortcut retains the current draft while the app process survives.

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
python3 scripts/check-native-preview.py
./gradlew lintDebug testDebugUnitTest compileDebugAndroidTestKotlin assemblePreview
python3 scripts/check-sticker-assets.py
```

The native-preview check rejects custom surface processors, GL contexts, and image-analysis callbacks in app code. CI runs the same check to keep frame delivery inside CameraX. This is an architecture check, not a device preview test. None of these commands starts an Android app or emulator. JVM tests execute locally; Android test sources are only compiled by these commands.

The sticker asset check uses Java 17's host image decoder and the compiled production cutout algorithm to verify all 144 illustrations. Use `python3 scripts/check-sticker-assets.py --preview artifacts/sticker-library-0.6.png` to produce a contact sheet without running Android. PNG atlases are decoded by collection on a background thread and their extracted cutouts use a bounded cache. Artwork is bundled, so the app needs no network or AI service to use stickers. The built-in image-generation tool created the artwork during development; prompts are recorded in [sticker-artwork-prompts.json](docs/sticker-artwork-prompts.json).

For an explicitly requested emulator test run:

```sh
scripts/check-emulator.sh emulator-5554
```

The formatter downloads ktfmt 0.65 into the ignored `.tools` directory. Run it without arguments to format Kotlin source and Gradle scripts. The emulator script refuses physical phones. It builds and installs the debug app and test APK on the selected emulator, then checks capture, retakes, reset, viewfinder size, camera effects, exported pixels, captions, blank frames, gallery files, and share permissions.

## Project structure

- `CameraScreen.kt` owns the camera layout, native CameraX preview, view color filter, controls, and capture flow. `CaptureTuning.kt` budgets booth source resolution and review preview size.
- `CameraEffects.kt` implements detail, compression, tone response, lens effects, and texture. `Looks.kt` defines the eight camera signatures.
- `LookPicker.kt` shows the camera sheet. `SampleScene.kt` draws its fallback illustration.
- `ReviewScreen.kt` owns editing. `FlashstripViewModel.kt` retains the draft, sticker transforms, and retakes across activity recreation.
- `Stickers.kt` defines the catalog, stable sticker identities, and normalized placement geometry. `StickerPicker.kt` presents the collections and `StickerControls.kt` owns selection and labelled actions; `StickerPreview.kt` draws overlays and handles gestures. `StickerArt.kt` loads and caches artwork, using the pure cutout algorithm in `StickerPixels.kt`.
- `Composition.kt` computes crops and captions for all seven layout/orientation combinations. `PhotoRenderer.kt` composes previews and final images with the same sticker geometry. `PhotoStorage.kt` saves through MediaStore and shares through FileProvider.

See [visual direction](docs/design.md), [verification](docs/verification.md), [system setup](docs/system-setup.md), and the [archived first-version decisions](docs/first-version.md). The [original concept](docs/original-spec.md) preserves the starting specification.

The bundled Outfit typeface uses the [SIL Open Font License](docs/Outfit-OFL.txt).
