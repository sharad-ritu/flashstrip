package io.github.sharadritu.flashstrip

import org.junit.Assert.*
import org.junit.Test

class CompositionTest {
    @Test
    fun photoIsPortraitAndLargeExportHasMorePixels() {
        val standard = photoComposition(ExportSize.Standard.longEdge)
        val large = photoComposition(ExportSize.Large.longEdge)
        assertEquals(1200, standard.width)
        assertEquals(1600, standard.height)
        assertEquals(1800, large.width)
        assertEquals(2400, large.height)
    }

    @Test
    fun stripKeepsFourLandscapeFramesInOrderAndLeavesCaptionSpace() {
        val composition = boothComposition(BoothLayout.Strip, 2400)
        assertEquals(800, composition.width)
        assertEquals(4, composition.frames.size)
        composition.frames.forEach { frame ->
            assertEquals(4f / 3, frame.width / frame.height, .0001f)
            assertTrue(frame.left > 0)
            assertTrue(frame.right < composition.width)
        }
        composition.frames.zipWithNext { first, next -> assertTrue(first.bottom < next.top) }
        assertTrue(composition.frames.last().bottom < composition.height - 60)
    }

    @Test
    fun gridKeepsFourNonOverlappingFramesInsideSquare() {
        val composition = boothComposition(BoothLayout.Grid, 1600)
        val (first, second, third, fourth) = composition.frames
        assertEquals(composition.width, composition.height)
        assertTrue(first.right < second.left)
        assertTrue(first.bottom < third.top)
        assertEquals(first.top, second.top, .001f)
        assertEquals(third.top, fourth.top, .001f)
        assertTrue(fourth.right < composition.width)
        assertTrue(fourth.bottom < composition.height)
    }

    @Test
    fun portraitSourceIsCroppedEquallyAtTopAndBottomForBooth() {
        val crop = centerCrop(300, 400, PhotoRect(0f, 0f, 400f, 300f))
        assertEquals(0f, crop.left, .001f)
        assertEquals(87.5f, crop.top, .001f)
        assertEquals(300f, crop.width, .001f)
        assertEquals(225f, crop.height, .001f)
    }

    @Test
    fun landscapeSourceIsCroppedEquallyAtSidesForPortraitPhoto() {
        val crop = centerCrop(400, 300, PhotoRect(0f, 0f, 300f, 400f))
        assertEquals(87.5f, crop.left, .001f)
        assertEquals(0f, crop.top, .001f)
        assertEquals(225f, crop.width, .001f)
        assertEquals(300f, crop.height, .001f)
    }
}
