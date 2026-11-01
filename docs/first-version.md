# Flashstrip first version

This document records the initial 0.1 scope. See the [README](../README.md) for the current 0.2 features and [visual direction](design.md) for the redesign.

Flashstrip is an Android-first app for single retro photos and four-shot photo booths. This version uses native Kotlin, Jetpack Compose, and CameraX. The original concept is preserved in [original-spec.md](original-spec.md).

## Product decisions

Open into the camera. Offer Photo and Photo booth near the shutter, with Digicam, Warm film, and Black & white looks in both modes. Front and back cameras, hardware flash, basic zoom, three- and ten-second single-photo timers, and a date toggle are available where the device supports them.

Photo booth takes four photos with a three-second countdown before each shot. A countdown can be canceled. Review supports a vertical strip or a 2×2 collage, three border colors, a short caption, and an individual retake. Saving exports the complete composition as one PNG.

The live viewfinder previews the color transformation. Grain, vignette, and stamps appear in the finished image. The review and export use the same renderer at different resolutions. The stamp uses the session date, including for imports. Standard exports have a 1,600-pixel long edge. Large exports have a 2,400-pixel long edge. This is independent of the retro look.

Single photos use a 3:4 portrait crop. Booth strips use four 4:3 landscape crops. The square collage crops each photo to fit its cell. Switching layout can change the visible crop. A retake uses the current layout's framing.

## Native stack

- [Kotlin](https://developer.android.com/kotlin/first) is the application language.
- [Jetpack Compose](https://developer.android.com/compose) provides the interface.
- [CameraX](https://developer.android.com/media/camera/camerax) provides camera controls and lifecycle management.
- Android Bitmap, Canvas, and ColorMatrix APIs implement effects and compositions. ExifInterface handles rotation and mirroring before processing.
- The system photo picker imports images without broad gallery-read access. MediaStore saves exports. FileProvider grants temporary read access when sharing.
- ViewModel retains the draft during activity recreation. SharedPreferences stores the selected camera look and date toggle.

Versions are pinned in the Gradle scripts. The project uses Java 17, Kotlin 2.2.0, AGP 8.12.1, Gradle 8.13, Compose BOM 2025.08.01, and CameraX 1.6.0. Compile and target SDK are 36. Minimum SDK is 24.

## Storage and privacy

There is no backend, analytics SDK, or photo-upload code. The app does not request internet or microphone permission. Android backup is disabled. Android 9 and older require storage permission to save to the gallery. Newer Android versions use scoped storage.

Sources and share files use app cache storage. Rendering never modifies the original. Saved PNGs remain in the Android photo library. The last-photo shortcut retains the current draft only while the app process survives. There is no persistent in-app gallery or draft history in this version.

## Verification and remaining work

Unit tests check layout and crop geometry. Android tests inspect output pixels, overlay changes, source preservation, EXIF rotation and mirroring, saved PNGs, and share permissions. The camera flow test captures and saves a photo, cancels a booth countdown, captures four shots, retakes one, and exports a captioned collage.

Physical-device checks remain necessary for hardware flash, front-camera behavior, different lighting conditions, and performance on lower-end phones. Presets need tuning against the sister's reference photos. A full live grain and glow pipeline, persistent drafts, more looks, and iOS support are outside this first version.

Local APKs use debug signing. Store distribution requires release signing and store preparation.
