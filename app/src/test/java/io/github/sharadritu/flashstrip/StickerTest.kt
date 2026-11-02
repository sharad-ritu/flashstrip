package io.github.sharadritu.flashstrip

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class StickerTest {
    @Test
    fun lateGestureUpdatesDoNotRestoreDeletedStickersOrChangeANewDraft() {
        val model = FlashstripViewModel()
        val sticker = PlacedSticker(StickerDesign.Heart)
        model.open(SinglePhoto(File("unused.jpg")), EditOptions(stickers = listOf(sticker)))
        model.transformSticker(sticker.id, sticker.transform.copy(x = .2f))
        assertEquals(.2f, requireNotNull(model.lastDraft).options.stickers.single().transform.x, 0f)
        model.update(EditOptions())
        model.transformSticker(sticker.id, sticker.transform.copy(x = .8f))
        assertTrue(requireNotNull(model.lastDraft).options.stickers.isEmpty())
        val other = PlacedSticker(StickerDesign.Camera)
        model.open(SinglePhoto(File("another.jpg")), EditOptions(stickers = listOf(other)))
        model.transformSticker(sticker.id, sticker.transform.copy(x = .8f))
        assertEquals(listOf(other), requireNotNull(model.lastDraft).options.stickers)
    }

    @Test
    fun catalogHasTwelveCompleteCollectionsAndUniqueCells() {
        assertEquals(12, StickerPack.entries.size)
        assertEquals(144, StickerDesign.entries.size)
        assertEquals(144, StickerDesign.entries.map { it.pack to it.cell }.toSet().size)
        StickerPack.entries.forEach { pack ->
            assertEquals(
                (0..11).toList(),
                StickerDesign.entries.filter { it.pack == pack }.map { it.cell },
            )
        }
    }

    @Test
    fun cutoutDiscardsDetachedFlecksAndPreservesTransparentHoles() {
        val pixels = IntArray(64)
        for (y in 2..5) for (x in 2..5) pixels[y * 8 + x] = 0xFFFFAACC.toInt()
        pixels[3 * 8 + 3] = 0
        pixels[0] = 0xFFFF0000.toInt()
        pixels[63] = 0xFF00FF00.toInt()
        val cutout = stickerCutout(pixels, 8, 8)
        assertEquals(4, cutout.width)
        assertEquals(4, cutout.height)
        assertEquals(0, cutout.pixels[5])
        assertFalse(cutout.pixels.any { it == pixels[0] || it == pixels[63] })
        assertEquals(15, cutout.pixels.count { it.ushr(24) > 0 })
    }

    @Test
    fun transparentAntialiasingNextToTheSilhouetteIsRetained() {
        val pixels = IntArray(36)
        for (y in 2..3) for (x in 2..3) pixels[y * 6 + x] = 0xFFFFAACC.toInt()
        pixels[2 * 6 + 1] = 0x10FFAACC
        val cutout = stickerCutout(pixels, 6, 6)
        assertTrue(cutout.pixels.any { it.ushr(24) == 16 })
    }

    @Test
    fun normalizedPlacementMatchesAtPreviewAndExportSizes() {
        val sticker = PlacedSticker(StickerDesign.Heart, StickerTransform(.23f, .71f, .4f, 25f))
        val small = stickerBounds(sticker, 1000f, 800f, .6f)
        val large = stickerBounds(sticker, 2000f, 1600f, .6f)
        assertEquals(small.left * 2, large.left, .001f)
        assertEquals(small.top * 2, large.top, .001f)
        assertEquals(small.width * 2, large.width, .001f)
        assertEquals(small.height * 2, large.height, .001f)
    }

    @Test
    fun pinchScalesAndRotatesAroundTheFingerCentroid() {
        val pose =
            StickerTransform()
                .gesture(1000f, 1000f, StickerPoint(400f, 400f), StickerPoint(20f, 30f), 1.5f, 90f)
        assertEquals(.27f, pose.x, .001f)
        assertEquals(.58f, pose.y, .001f)
        assertEquals(.375f, pose.size, .001f)
        assertEquals(90f, pose.rotation, .001f)
    }

    @Test
    fun hitTestingUsesTheRotatedStickerAndItsActualAspect() {
        val sticker =
            PlacedSticker(StickerDesign.Camera, StickerTransform(size = .5f, rotation = 90f))
        assertTrue(stickerContains(sticker, StickerPoint(200f, 290f), 400f, 400f, 2f))
        assertFalse(stickerContains(sticker, StickerPoint(290f, 200f), 400f, 400f, 2f))
    }

    @Test
    fun transformsClampMovementAndSizeAndKeepRotationBounded() {
        val large =
            StickerTransform()
                .gesture(
                    400f,
                    600f,
                    StickerPoint(200f, 300f),
                    StickerPoint(10000f, -10000f),
                    100f,
                    1000f,
                )
        assertEquals(1f, large.x, 0f)
        assertEquals(0f, large.y, 0f)
        assertEquals(StickerSizing.Max, large.size, 0f)
        assertTrue(large.rotation in -180f..180f)
        val small =
            large.gesture(400f, 600f, StickerPoint(400f, 0f), StickerPoint(0f, 0f), .00001f, 0f)
        assertEquals(StickerSizing.Min, small.size, 0f)
    }

    @Test
    fun letterboxedPreviewMapsToTheSameImageCoordinates() {
        val viewport = fittedPhoto(1000f, 500f, 400f, 400f)
        assertEquals(0f, viewport.left, 0f)
        assertEquals(100f, viewport.top, 0f)
        assertEquals(400f, viewport.width, 0f)
        assertEquals(200f, viewport.height, 0f)
        assertEquals(500f, (200f - viewport.left) / (viewport.width / 1000f), .001f)
        assertEquals(250f, (200f - viewport.top) / (viewport.width / 1000f), .001f)
    }

    @Test
    fun repeatedDesignsHaveIndependentIdentityAndTransforms() {
        val first = PlacedSticker(StickerDesign.Heart)
        val second = PlacedSticker(StickerDesign.Heart)
        assertNotEquals(first.id, second.id)
        assertEquals(first.id, first.copy(transform = first.transform.copy(x = .1f)).id)
        assertEquals(.5f, second.transform.x, 0f)
    }
}
