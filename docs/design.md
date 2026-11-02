# Flashstrip visual direction

Version 0.5 keeps the user's soft pink and cherry palette and makes the camera the primary interface.

## Palette and type

Blush #F6E7EB, photo paper #FFF9F5, plum ink #392832, cherry #AA3454, muted plum #806773, rim #D8B9C5. Bundled Outfit regular and semibold provide the type.

## Camera first

The viewfinder occupies at least 78% of the usable screen. The default photo shape is a tall 9:16 frame. Only Photo and Booth appear above the shutter. Flash, Reset, and Tools overlay the viewfinder; the selected camera opens a separate style sheet. Timer, crop, and grid controls live in Tools. Photo import is removed in version 0.3.1; the last-photo shortcut only reopens the current camera draft.

There is no main-page filter carousel, catalog toolbar, brand heading, or shooting-mode explanation. Smaller photo shapes and booth framing appear over a dimmed live camera background so the crop remains clear.

Reset on the camera restores Original, full shape, no frame, normal strength, standard export, flash off, Photo timer off, Booth timer 3 seconds, grid off, and 1× zoom. It selects Photo and retains the current lens. Photo and Booth have separate Off/3/5/10-second timer choices; Booth applies its choice before every photo. Reset in review clears edits, captions, and stickers while retaining the source photo or four booth frames.

## Camera signatures

Eight cameras replace the larger color-preset catalog. Digicam uses a detail ceiling, JPEG artifacts, quantization, and sensor noise. Old phone has much lower resolution and stronger compression. Disposable adds a film response curve, grain, soft corners, highlight bloom, and vignette. Instant fades blacks and softens focus. Toy camera has radial edge blur and separated color edges. Camcorder adds tracking displacement, color bleed, and scanlines. Monochrome uses a silver-film response and neutral grain. Original bypasses those effects.

Live preview uses CameraX's native PreviewView with a lightweight hardware view color filter. It shows the selected camera's colors. Full texture, grain, lens effects, and tone curves appear after capture in review and export. The camera picker explains this difference beside its finished-photo samples. There is no custom surface processor, per-frame bitmap conversion, or app-imposed frame-rate cap. Saved images retain the chosen export size. Only style strength is exposed; grain, lens treatment, vignette, and glow stay part of the preset. These are creative simulations, not calibrated reproductions of specific camera hardware.

Date stamps, Burst, Double Exposure, and automatic watermark text have been removed. Blank captions leave blank paper. Only text the user enters is printed.

## Booth prints

Photo strip, film strip, and postcard each offer vertical and horizontal versions. Grid has one square version. There is one orientation selector within Frame, shown only for layouts that support it. Photographs stay upright rather than rotating with the paper.

Stickers are available on both photos and booth prints. The studio contains 96 original pastel illustrations in eight collections, with white die-cut edges, detailed shading, and expressive characters. Artwork is the focus of the gallery; category chips and three-column browsing keep it manageable on the phone. Captions beneath thumbnails have rectangular bounds so their letters do not get clipped by rounded artwork frames.

Adding a sticker selects it at the image center. The user can drag it anywhere over photos, paper, or captions. Pinch gestures and a visible corner handle resize and rotate it; a size slider is also available. A cherry dashed outline identifies the selection. Duplicate, bring-to-front, delete, and clear controls operate on independent sticker instances. The outline and handle never appear in exports. The old corner/gap slots are removed.

Positions are fractions of the finished image, and size is a fraction of its shorter edge. The preview and exporter share geometry and aspect handling. Gesture changes redraw sticker overlays over the cached photograph instead of re-running the photo treatment. Stickers belong to a draft and survive retakes, but do not automatically carry into a new capture. Empty captions print no automatic text or branding.
