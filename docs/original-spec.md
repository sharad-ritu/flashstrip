# RetroCam — Digital Camera Simulator App

**Document type:** Product Requirements Document (PRD) / App Specification  
**Version:** 1.0 (concept draft)  
**Status:** Proposed — decisions and technical details subject to validation

## 1. Product overview

RetroCam is a mobile-first camera application that allows users to capture and edit photographs with looks inspired by digital cameras, disposable cameras, film, and camcorders from different eras. Users select a camera preset, preview its effect, take a photo (or import an existing image), and save or share the result.

### Goals
- Make nostalgic camera aesthetics accessible without physical equipment.
- Offer recognizable, distinctive camera presets with a simple shooting experience.
- Enable fast capture, side-by-side comparison, and export.

### Target users
- Casual photographers and social media creators.
- Users interested in Y2K, retro, film, and vintage aesthetics.
- Anyone seeking stylized images without a complex editor.

## 2. Supported platforms

**Not yet decided:** Android, iOS, both, or web. The interface should be designed mobile-first; final technology choices depend on the selected platform.

## 3. Primary user journey

1. Launch the app and grant camera/photo permissions when needed.
2. Choose a camera preset from the filter selector.
3. View the preset on the camera preview (if live processing is supported).
4. Adjust flash, zoom, date stamp, and timer as needed.
5. Capture a photo, review the result, and optionally compare it to the unedited image.
6. Save the photo to the device or share it.
7. Revisit saved images through the gallery.

## 4. Camera presets

Each preset should define a coherent combination of color grading, sharpness, grain, blur, vignette, lighting, and optional overlays. Effects are stylistic simulations, not claims of exact physical camera reproduction.

| Preset | Intended appearance | Suggested effects |
|---|---|---|
| **2000s Digital Camera** | Y2K compact digicam | Strong flash look, slightly harsh highlights, mild noise, reduced resolution feel, optional timestamp |
| **Vintage Film Camera** | Aged consumer film | Warm cast, fine grain, lowered contrast, faded blacks |
| **Disposable Camera** | One-time-use point-and-shoot | Grain, vignette, flash-heavy look, occasional light leaks |
| **VHS Camcorder** | Analog video still frame | Scanlines/softness, chromatic distortion, timestamp, 4:3 framing |
| **Black & White Camera** | Monochrome photographic film | Grayscale tones, adjustable contrast, subtle film grain |
| **Soft Dream Camera** | Dreamy soft-focus photography | Pastel toning, diffusion/bloom, lowered clarity, gentle glow |

### Preset settings (future extensibility)
- `id`, `name`, `description`, `thumbnail`
- Color parameters: temperature, tint, saturation, contrast, curves
- Texture parameters: grain, noise, sharpen, blur, vignette
- Overlay parameters: timestamp, light leaks, scanlines, frame
- Whether settings are adjustable or fixed

## 5. Feature requirements

### 5.1 Core camera functionality
- Show device camera preview and capture photographs.
- Support front/back camera switching where available.
- Provide basic zoom controls where supported.
- Provide flash control where supported; simulate a flash-like post-processing effect when hardware flash is unavailable.
- Offer shutter feedback (sound, subject to user/device settings).
- Allow a 3-second and 10-second self-timer.
- Handle camera permission denial gracefully.

### 5.2 Camera effects
- Choose a preset before capture.
- Apply the selected effect to a captured image.
- Allow import of an existing image for processing.
- Preview the selected effect in real time **if performance and platform permit**; otherwise show it immediately after capture.
- Allow an original-versus-edited comparison.
- Support adjustable effect intensity (recommended; may be deferred from MVP).

### 5.3 Image decorations
- Toggle a date/time stamp, with customizable date format (optional).
- Choose from optional photo borders, including Polaroid-inspired and simple retro frames.
- Enable and disable simulated light leaks and other overlays when supported by the preset.

### 5.4 Gallery and export
- View saved photos within the app.
- Save final images to the device photo library with user permission.
- Share edited images through the device share sheet.
- Preserve original image where feasible to enable re-editing.
- Make export quality selectable in a later version.

### 5.5 Preset discovery and favorites
- Browse all available presets with sample thumbnails.
- Save favorite presets for quick access.
- Include a random-camera preset button (post-MVP candidate).

### 5.6 Settings
- Date stamp on/off and format.
- Shutter sound on/off, subject to OS behavior.
- Default camera/preset and export preferences (later iteration).
- Privacy information and permissions guidance.

## 6. Navigation and screens

**Proposed bottom navigation:** Camera, Filters, Gallery, Favorites, Settings.

### Screen A — Camera
- Main viewfinder preview.
- Selected camera preset name and quick switcher.
- Shutter control, camera switch, flash toggle, zoom, timer.
- Last photo thumbnail leading to review or gallery.

### Screen B — Filters
- Preset grid/list with preview thumbnails and descriptions.
- Select a preset to return to the camera.
- Favorite/unfavorite presets.

### Screen C — Gallery
- Grid of captured and edited images.
- Tap to view, share, and optionally re-edit an image.

### Screen D — Favorites
- Quick list of saved presets.
- Select a favorite to use it in Camera.

### Screen E — Settings
- Camera preferences, timestamp settings, sound, export, app information.

### Optional Screen F — Photo Review / Editor
- Large photo preview.
- Original/edited compare toggle.
- Change preset, border, date stamp, and intensity.
- Save and share actions.

## 7. MVP scope (recommended first release)

**In scope**
- Camera preview and photo capture.
- Import an image from the device.
- Six initial camera presets.
- Apply a preset after capture/import.
- Timestamp toggle.
- Photo review with original/edited comparison.
- Save to device and share.
- Simple Gallery and Settings screens.

**Defer until after MVP**
- Live real-time filter previews (if costly to implement).
- Full Favorites experience, random-camera mode.
- Advanced manual camera controls and complex adjustment sliders.
- Custom borders/light leaks beyond those integral to presets.
- Cloud sync, accounts, community feed, subscriptions, video recording.

## 8. Nonfunctional requirements

- **Responsiveness:** Capture and screen navigation should feel immediate on supported devices.
- **Image quality:** Export should preserve usable dimensions and visual detail while applying intentional retro effects.
- **Privacy:** Prefer on-device image processing; do not upload photos to servers without an explicit product need and consent.
- **Permissions:** Request camera and photo-library access only when needed; explain why access is requested.
- **Reliability:** Recover gracefully from interrupted capture, low storage, and permission denial.
- **Accessibility:** Adequate contrast, accessible controls, clear labels, scalable text where possible.
- **Compatibility:** Define minimum OS versions after platform selection and test multiple device classes.

## 9. Suggested technical architecture (platform-dependent)

- **Presentation layer:** Camera screen, filter browser, review/editor, gallery, settings.
- **Camera layer:** Native device camera APIs via the chosen platform framework.
- **Image processing layer:** Configurable filter pipeline for color transformations, grain, blur, vignette, and overlays. Prefer on-device GPU acceleration for previews when needed.
- **Persistence layer:** Local storage for preset preferences, metadata, and app gallery references.
- **Export layer:** Image encoding, saving to device, and system sharing integration.

**Potential implementations:** Native Android (Kotlin/CameraX), native iOS (Swift/AVFoundation), or cross-platform (Flutter/React Native with platform camera/image-processing components). Choose after confirming target platforms and performance needs.

## 10. Data model (conceptual)

### Preset
```json
{
  "id": "digicam_2000",
  "name": "2000s Digital Camera",
  "description": "Flash-heavy Y2K compact camera style",
  "parameters": {
    "grain": 0.25,
    "contrast": 0.15,
    "saturation": 0.05,
    "vignette": 0.10
  },
  "supportsTimestamp": true
}
```

*Numbers are illustrative only; define actual ranges during implementation.*

### Photo
```json
{
  "id": "photo_local_id",
  "createdAt": "ISO-8601 timestamp",
  "sourceUri": "local-file-uri",
  "exportUri": "local-file-uri",
  "presetId": "digicam_2000",
  "timestampEnabled": true
}
```

## 11. Acceptance criteria for MVP

1. User can capture an image after granting camera permission.
2. User can import an image and apply any of the six presets.
3. Each preset produces a visually distinct output.
4. User can enable/disable a visible timestamp before export.
5. User can compare the source and processed versions.
6. User can save the exported image to the device.
7. User can share the exported image through the system share UI.
8. The app remains usable if photo-library or camera permissions are denied (with appropriate limitations and guidance).
9. Captured/saved photos appear in the in-app gallery or are reliably linked there.

## 12. Future enhancements

- Real-time GPU-based filter preview.
- Lens-specific simulations and era-based camera collections.
- Polaroid-style frames, optional light leaks, and photo borders.
- Favorites and random preset roulette.
- Adjustable filter intensity and advanced controls.
- Custom export dimensions and quality.
- Video filters, including VHS-style recording.
- Optional cloud backup and preset packs.

## 13. Open product decisions

- Final app name: RetroCam, DigiDiary, OldRoll, ClickEra, Flashback, PixVintage, CamEra, 2000s Lens, Nostalgia Camera, DigiMood, or another name.
- Target platform(s): Android, iOS, both, web.
- Primary visual identity: nostalgic Y2K, classic film, minimalist, or mixed.
- Is live filter preview required for initial release?
- Should edits be nondestructive and support later re-editing?
- Is the app free, paid, or monetized with optional preset packs?
- Which minimum device OS versions should be supported?

---

*This is a feature and product specification suitable as a starting point for UI design, project planning, and engineering implementation. It is not yet a finalized technical design.*
