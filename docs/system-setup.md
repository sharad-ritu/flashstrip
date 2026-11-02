# Development setup

## Existing tools

The machine already had Android Studio, Android SDK platforms including API 36, build tools, Java 17, adb, the Android emulator, and a Pixel_8 virtual device. GitHub CLI was already authenticated as `sharad-ritu`. No operating-system packages were installed for this version.

## Project setup

- Created and cloned the GitHub repository `sharad-ritu/flashstrip`.
- Replaced the unpushed Flutter draft with a native Android Gradle project after the Kotlin decision.
- Archived the Flutter source outside the repository.
- Used the Gradle wrapper to download Gradle 8.13 and project dependencies into the usual user caches. Kotlin is a project dependency, not a separate global installation.
- Added ktfmt 0.65 as an on-demand formatter in the ignored `.tools` folder.
- Installed FontTools 4.68.0 in a project-local Python environment under `.tools/fonttools-env`. It generated static Outfit weights 400 and 600 for readable Android text. No global Python packages were changed.
- Added an ignored `local.properties` file pointing at the local Android SDK.
- Started the existing Pixel_8 emulator for testing. The emulator test script selects an explicit emulator serial and refuses physical phones. Temporary display-size and density overrides were removed after testing.

The project does not need Flutter, Node, a backend, an API key, or an AI service. Existing Flutter and other system tools were left installed.

## Version 0.2 update

The redesign uses the existing Kotlin and Android tools. No additional system packages or global tools were installed. A `preview` Gradle build enables R8 code shrinking and resource shrinking while retaining the local debug signing key for development updates. Catalog sample images are drawn by Android Canvas in the app.

## Version 0.3 update

No system packages or application dependencies were added. CameraX's existing image analysis API feeds a bounded live preview through the same native Bitmap processor used for export. Version 0.3 is built and tested on an emulator; it is not installed on the user's phone without a new request.

## Version 0.4 update

No system packages or app dependencies were added. GPU preview uses Android's EGL/GLES APIs and the existing CameraX SurfaceProcessor API. A host shader compile/link check uses the machine's existing EGL/GLES libraries without rendering frames or starting Android. The update is build-only: no device/emulator launch, installation, or instrumentation run is authorized by this task.

## Version 0.4.2 update

No packages or dependencies were added. The custom GPU preview, shader assets, and host shader tooling were removed. CameraX now streams directly to PreviewView with a view color filter. A Python standard-library check enforces that app code does not add custom surface processors, GL contexts, or image analyzers. No app launch or installation was performed for this correction.

## Version 0.5 update

No system packages or application dependencies were added. The built-in image-generation tool produced eight original illustrated sticker atlases and refined their layout for extraction. Final transparent PNGs are copied into `app/src/main/assets/stickers`; their prompts are in `docs/sticker-artwork-prompts.json`. The app uses bundled artwork without calling an image-generation service.

Host verification uses the existing Java 17 image decoder and Python standard library. It calls the compiled Kotlin cutout algorithm and can save a contact sheet under ignored `artifacts/`. The Android app and emulator were not launched, and no APK was installed for this update.

## Version 0.6 update

No system packages were installed. AndroidX `core-splashscreen:1.2.0` is the only new app dependency; Gradle downloads it into the existing cache. Native vector drawables supply adaptive, monochrome, and legacy launcher icons plus the splash mark. Four more illustrated atlases were generated and packaged with the built-in image-generation tool. Prompts and final asset paths are recorded in `docs/sticker-artwork-prompts.json`. The existing CameraX resolution selector and capture-start callback support capture tuning and feedback. JVM and host artwork checks run without starting Android; installation and app testing still require an explicit request.
