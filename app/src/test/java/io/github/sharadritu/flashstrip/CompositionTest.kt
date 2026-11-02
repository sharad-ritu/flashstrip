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

class ExpandedOptionsTest {
    @Test
    fun everyPhotoShapeKeepsItsImageRatioAndFitsTheExport() {
        PhotoRatio.entries.forEach { ratio ->
            PhotoFrame.entries.forEach { frame ->
                val composition = photoComposition(1600, ratio, frame)
                val image = composition.frames.single()
                assertEquals(1600, maxOf(composition.width, composition.height))
                assertEquals(
                    if (frame == PhotoFrame.Instant) 1f else ratio.ratio,
                    image.width / image.height,
                    .001f,
                )
                assertTrue(image.left >= 0 && image.top >= 0)
                assertTrue(
                    image.right <= composition.width + 1 && image.bottom <= composition.height + 1,
                )
                if (frame == PhotoFrame.Instant)
                    assertTrue(composition.height - image.bottom > image.top * 2)
            }
        }
    }

    @Test
    fun allSequenceLayoutsHaveFourSeparateFramesAndCaptionSpace() {
        BoothLayout.entries.forEach { layout ->
            val composition = boothComposition(layout, 1600)
            assertEquals(4, composition.frames.size)
            composition.frames.forEach { image ->
                assertTrue(image.left > 0 && image.top > 0)
                assertTrue(image.right < composition.width && image.bottom < composition.height)
            }
            composition.frames.forEachIndexed { index, first ->
                composition.frames.drop(index + 1).forEach { second ->
                    assertTrue(
                        first.right < second.left ||
                            second.right < first.left ||
                            first.bottom < second.top ||
                            second.bottom < first.top,
                    )
                }
            }
            assertTrue(
                "Caption space in $layout",
                composition.frames.maxOf { it.bottom } < composition.height * .96f,
            )
        }
    }

    @Test
    fun boothAllowsThreeSecondsForEveryPose() {
        assertEquals(listOf(3, 3, 3, 3), captureSteps(CaptureMode.Booth, ShotTimer.Three))
        assertEquals(listOf(10), captureSteps(CaptureMode.Photo, ShotTimer.Ten))
    }

    @Test
    fun zeroStrengthIsIdentityAndRecipesKeepAlphaIntact() {
        val identity =
            floatArrayOf(
                1f,
                0f,
                0f,
                0f,
                0f,
                0f,
                1f,
                0f,
                0f,
                0f,
                0f,
                0f,
                1f,
                0f,
                0f,
                0f,
                0f,
                0f,
                1f,
                0f,
            )
        Look.entries.forEach { look ->
            assertArrayEquals(identity, look.color.matrix(0f), 0f)
            assertTrue(look.color.matrix().all { it.isFinite() })
            assertEquals(1f, look.color.matrix()[18], 0f)
        }
    }

    @Test
    fun captionLimitKeepsWholeEmojiCharacters() {
        val caption = "🌸".repeat(40)
        val shortened = shortCaption(caption)
        assertEquals(36, shortened.codePointCount(0, shortened.length))
        assertEquals("🌸".repeat(36), shortened)
    }

    @Test
    fun boothTimerAppliesBeforeEveryShot() {
        ShotTimer.entries.forEach { timer ->
            assertEquals(List(4) { timer.seconds }, captureSteps(CaptureMode.Booth, timer))
            assertEquals(listOf(timer.seconds), captureSteps(CaptureMode.Photo, timer))
        }
    }

    @Test
    fun allOrientationsKeepPhotosUprightAndDecorationSlotsOnPaper() {
        BoothLayout.entries.forEach { layout ->
            val composition = boothComposition(layout, 1600)
            assertEquals(1600, maxOf(composition.width, composition.height))
            assertEquals(7, composition.stickerSlots.size)
            assertTrue(requireNotNull(composition.captionArea).height > 0)
            composition.stickerSlots.values.forEach { slot ->
                assertTrue(
                    slot.left >= 0 &&
                        slot.top >= 0 &&
                        slot.right <= composition.width &&
                        slot.bottom <= composition.height,
                )
                composition.frames.forEach { frame ->
                    assertTrue(
                        "$layout sticker overlaps a photo",
                        slot.right <= frame.left ||
                            frame.right <= slot.left ||
                            slot.bottom <= frame.top ||
                            frame.bottom <= slot.top,
                    )
                }
            }
        }
        assertEquals(listOf(BoothLayout.Grid), BoothFamily.Grid.layouts)
        BoothFamily.entries
            .filter { it != BoothFamily.Grid }
            .forEach { family ->
                assertEquals(
                    setOf(BoothOrientation.Vertical, BoothOrientation.Horizontal),
                    family.layouts.map { it.orientation }.toSet(),
                )
            }
    }
}
