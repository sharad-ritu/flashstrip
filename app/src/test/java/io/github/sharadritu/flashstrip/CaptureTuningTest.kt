package io.github.sharadritu.flashstrip

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class CaptureTuningTest {
    @Test
    fun thirtyPercentStickerMeansThirtyPercentOfTheImageShortEdge() {
        val sticker = PlacedSticker(StickerDesign.StrawberryCake, StickerTransform(size = .30f))
        val bounds = stickerBounds(sticker, 500f, 800f, 1f)
        assertEquals(150f, bounds.width, .001f)
        assertEquals(150f, bounds.height, .001f)
        assertEquals(.25f, StickerTransform().size, 0f)
        assertThrows(IllegalArgumentException::class.java) { StickerTransform(size = 1.242f) }
    }

    @Test
    fun photoCaptureKeepsTheNativeMaximumRatherThanReducingSourceDetail() {
        assertNull(captureResolution(false))
    }

    @Test
    fun boothCaptureBudgetCoversLargestPrintFramesAfterTheViewportCrop() {
        val edge = ExportSize.entries.maxOf { it.longEdge }
        listOf(.3f, .4f, .45f, 9f / 16, .75f).forEach { screenAspect ->
            val source = requireNotNull(captureResolution(true, screenAspect))
            val viewport =
                centerCrop(
                    source.height,
                    source.width,
                    PhotoRect(0f, 0f, screenAspect * 1000, 1000f),
                )
            listOf(
                    viewport.width.toInt() to viewport.height.toInt(),
                    viewport.height.toInt() to viewport.width.toInt(),
                )
                .forEach { (w, h) ->
                    BoothLayout.entries.forEach { layout ->
                        boothComposition(layout, edge).frames.forEach { frame ->
                            val crop = centerCrop(w, h, frame)
                            assertTrue(
                                "Source too narrow for $layout at $screenAspect",
                                crop.width + 1 >= frame.width,
                            )
                            assertTrue(
                                "Source too short for $layout at $screenAspect",
                                crop.height + 1 >= frame.height,
                            )
                        }
                    }
                }
        }
    }

    @Test
    fun reviewPreviewMatchesDisplayedImageInsteadOfAlwaysRendering1100Pixels() {
        val photo = SinglePhoto(File("unused.jpg"))
        val square = Draft(photo, EditOptions(ratio = PhotoRatio.Square))
        assertEquals(640, reviewPreviewEdge(square, 640, 800))
        assertEquals(0, reviewPreviewEdge(square, 0, 800))
        assertEquals(960, reviewPreviewEdge(square, 2400, 3000))
        assertEquals(480, reviewPreviewEdge(square, 200, 300))
        val oldPixels = 1100 * 1100
        val edge = reviewPreviewEdge(square, 640, 800)
        assertTrue(edge * edge < oldPixels / 2)
    }
}
