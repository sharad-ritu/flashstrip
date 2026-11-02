package io.github.sharadritu.flashstrip

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoRendererTest {
    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val renderer
        get() = PhotoRenderer(context)

    private fun photo(color: Int): File {
        val bitmap =
            Bitmap.createBitmap(80, 100, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
        val file = File(context.cacheDir, "test-${UUID.randomUUID()}.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return file
    }

    @Test
    fun looksAffectExportAndMonochromeHasEqualChannels() {
        val source = photo(0xFFAC6246.toInt())
        try {
            val colors =
                Look.entries.associateWith { look ->
                    val bitmap =
                        renderer.render(
                            Draft(
                                SinglePhoto(source),
                                EditOptions(look = look, ratio = PhotoRatio.Portrait),
                            ),
                            240,
                        )
                    try {
                        assertEquals(180, bitmap.width)
                        assertEquals(240, bitmap.height)
                        bitmap.getPixel(90, 120)
                    } finally {
                        bitmap.recycle()
                    }
                }
            assertNotEquals(colors.getValue(Look.Original), colors.getValue(Look.Digicam))
            assertNotEquals(colors.getValue(Look.Digicam), colors.getValue(Look.Disposable))
            val mono = colors.getValue(Look.Monochrome)
            assertEquals(Color.red(mono), Color.green(mono))
            assertEquals(Color.green(mono), Color.blue(mono))
        } finally {
            source.delete()
        }
    }

    @Test
    fun everyLayoutExportsAllFourPhotosAndPinkBorder() {
        val files = listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW).map(::photo)
        try {
            val session = PhotoSequence(files[0], files[1], files[2], files[3])
            BoothLayout.entries.forEach { layout ->
                val bitmap =
                    renderer.render(
                        Draft(session, EditOptions(layout = layout, border = FrameTone.Pink)),
                        600,
                    )
                try {
                    assertEquals(FrameTone.Pink.argb, bitmap.getPixel(0, 0))
                    val expected =
                        when (layout) {
                            BoothLayout.Strip -> 200 to 600
                            BoothLayout.HorizontalStrip -> 600 to 180
                            BoothLayout.VerticalFilmStrip -> 216 to 600
                            BoothLayout.LandscapePostcard -> 600 to 480
                            BoothLayout.Grid -> 600 to 600
                            BoothLayout.FilmStrip -> 600 to 216
                            BoothLayout.Postcard -> 480 to 600
                        }
                    assertEquals(expected.first, bitmap.width)
                    assertEquals(expected.second, bitmap.height)
                    val colors =
                        boothComposition(layout, 600).frames.map {
                            bitmap.getPixel(
                                (it.left + it.width / 2).toInt(),
                                (it.top + it.height / 2).toInt(),
                            )
                        }
                    assertTrue(Color.red(colors[0]) > 220 && Color.green(colors[0]) < 30)
                    assertTrue(Color.green(colors[1]) > 220 && Color.red(colors[1]) < 30)
                    assertTrue(Color.blue(colors[2]) > 220 && Color.red(colors[2]) < 30)
                    assertTrue(Color.red(colors[3]) > 220 && Color.green(colors[3]) > 220)
                } finally {
                    bitmap.recycle()
                }
            }
        } finally {
            files.forEach { it.delete() }
        }
    }

    @Test
    fun captionsAreOptionalAndEmptyFramesHaveNoWatermark() {
        val source = photo(Color.GRAY)
        try {
            val session = PhotoSequence(source, source, source, source)
            BoothLayout.entries.forEach { layout ->
                val plain = renderer.render(Draft(session, EditOptions(layout = layout)), 600)
                val captioned =
                    renderer.render(
                        Draft(session, EditOptions(layout = layout, caption = "Our photos")),
                        600,
                    )
                try {
                    assertFalse(plain.sameAs(captioned))
                    val composition = boothComposition(layout, 600)
                    val captionArea = requireNotNull(composition.captionArea)
                    val footerTop = captionArea.top.toInt() + 2
                    val footerBottom = captionArea.bottom.toInt()
                    for (y in footerTop until footerBottom) for (x in
                        (plain.width * .15f).toInt() until
                            (plain.width * .85f).toInt()) assertEquals(
                        "Empty caption must leave blank paper",
                        FrameTone.Pearl.argb,
                        plain.getPixel(x, y),
                    )
                } finally {
                    plain.recycle()
                    captioned.recycle()
                }
            }
        } finally {
            source.delete()
        }
    }

    @Test
    fun exifRotationAndMirroringAreApplied() {
        val file = File(context.cacheDir, "exif-${UUID.randomUUID()}.jpg")
        val raw = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888)
        Canvas(raw).apply {
            drawColor(Color.BLUE)
            drawRect(0f, 0f, 100f, 100f, Paint().apply { color = Color.RED })
        }
        file.outputStream().use { raw.compress(Bitmap.CompressFormat.JPEG, 100, it) }
        raw.recycle()
        try {
            ExifInterface(file).apply {
                setAttribute(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_ROTATE_90.toString(),
                )
                saveAttributes()
            }
            val rotated = renderer.decode(file, 400)
            try {
                assertEquals(100, rotated.width)
                assertEquals(200, rotated.height)
                assertTrue(Color.red(rotated.getPixel(50, 30)) > 240)
                assertTrue(Color.blue(rotated.getPixel(50, 170)) > 240)
            } finally {
                rotated.recycle()
            }
            ExifInterface(file).apply {
                setAttribute(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL.toString(),
                )
                saveAttributes()
            }
            val mirrored = renderer.decode(file, 400)
            try {
                assertTrue(Color.blue(mirrored.getPixel(30, 50)) > 240)
                assertTrue(Color.red(mirrored.getPixel(170, 50)) > 240)
            } finally {
                mirrored.recycle()
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun galleryAndShareContainTheRenderedPng() {
        val source = photo(Color.CYAN)
        val storage = PhotoStorage(context)
        val bitmap =
            renderer.render(Draft(SinglePhoto(source), EditOptions(look = Look.Disposable)), 240)
        try {
            val uri = storage.save(bitmap)
            try {
                val saved =
                    context.contentResolver.openInputStream(uri).use {
                        requireNotNull(BitmapFactory.decodeStream(it))
                    }
                try {
                    assertTrue(bitmap.sameAs(saved))
                } finally {
                    saved.recycle()
                }
                context.contentResolver
                    .query(uri, arrayOf(MediaStore.Images.Media.MIME_TYPE), null, null, null)!!
                    .use {
                        assertTrue(it.moveToFirst())
                        assertEquals("image/png", it.getString(0))
                    }
            } finally {
                context.contentResolver.delete(uri, null, null)
            }
            val intent = storage.shareIntent(bitmap)
            assertEquals(Intent.ACTION_SEND, intent.action)
            assertEquals("image/png", intent.type)
            assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
            val shareUri = intent.clipData!!.getItemAt(0).uri
            assertEquals("content", shareUri.scheme)
            val shared =
                context.contentResolver.openInputStream(shareUri).use {
                    requireNotNull(BitmapFactory.decodeStream(it))
                }
            try {
                assertTrue(bitmap.sameAs(shared))
            } finally {
                shared.recycle()
            }
        } finally {
            bitmap.recycle()
            source.delete()
        }
    }

    @Test
    fun zeroStrengthRemovesEveryLookIncludingTextureAndGlow() {
        val source = File(context.cacheDir, "strength-${UUID.randomUUID()}.png")
        val sample = SampleScene.draw()
        source.outputStream().use { sample.compress(Bitmap.CompressFormat.PNG, 100, it) }
        sample.recycle()
        val original =
            renderer.render(Draft(SinglePhoto(source), EditOptions(look = Look.Original)), 300)
        try {
            Look.entries.forEach { look ->
                val disabled =
                    renderer.render(
                        Draft(SinglePhoto(source), EditOptions(look = look, strength = 0f)),
                        300,
                    )
                try {
                    assertTrue("${look.name} at zero strength", original.sameAs(disabled))
                } finally {
                    disabled.recycle()
                }
            }
        } finally {
            original.recycle()
            source.delete()
        }
    }

    @Test
    fun catalogSamplesAreRenderedAndDistinct() {
        val samples = renderer.samples()
        try {
            assertEquals(8, samples.size)
            val signatures =
                samples.values.map { bitmap ->
                    assertEquals(240, bitmap.width)
                    assertEquals(300, bitmap.height)
                    val pixels = IntArray(bitmap.width * bitmap.height)
                    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                    pixels.contentHashCode()
                }
            assertEquals(8, signatures.toSet().size)
        } finally {
            samples.values.forEach { it.recycle() }
        }
    }

    @Test
    fun printFramesUseTheSelectedPaper() {
        val source = photo(Color.GRAY)
        try {
            PhotoFrame.entries
                .filter { it != PhotoFrame.None }
                .forEach { frame ->
                    val image =
                        renderer.render(
                            Draft(
                                SinglePhoto(source),
                                EditOptions(frame = frame, border = FrameTone.Cherry),
                            ),
                            300,
                        )
                    try {
                        assertEquals(FrameTone.Cherry.argb, image.getPixel(0, 0))
                    } finally {
                        image.recycle()
                    }
                }
        } finally {
            source.delete()
        }
    }

    @Test
    fun decodeLimitsMemoryForLargeSourceImages() {
        val source = File(context.cacheDir, "large-${UUID.randomUUID()}.jpg")
        val large =
            Bitmap.createBitmap(3000, 4000, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.CYAN)
            }
        source.outputStream().use { large.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        large.recycle()
        try {
            val small = renderer.decode(source, 200)
            try {
                assertEquals(150, small.width)
                assertEquals(200, small.height)
            } finally {
                small.recycle()
            }
        } finally {
            source.delete()
        }
    }

    @Test
    fun rasterSamplesAndExportsUseIdenticalCameraTreatment() {
        val source = File(context.cacheDir, "pipeline-${UUID.randomUUID()}.png")
        val scene = SampleScene.draw()
        source.outputStream().use { scene.compress(Bitmap.CompressFormat.PNG, 100, it) }
        try {
            Look.entries.forEach { look ->
                val options = EditOptions(look = look, ratio = PhotoRatio.Portrait)
                val live = renderer.preview(scene, options, PhotoRatio.Portrait.ratio, 400)
                val saved = renderer.render(Draft(SinglePhoto(source), options), 400)
                try {
                    assertTrue("Live/export mismatch for ${look.name}", live.sameAs(saved))
                } finally {
                    live.recycle()
                    saved.recycle()
                }
            }
        } finally {
            scene.recycle()
            source.delete()
        }
    }

    @Test
    fun oldDigitalCamerasLoseFineDetailAndToyLensSplitsColorEdges() {
        val scene = Bitmap.createBitmap(900, 900, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(scene)
        canvas.drawColor(Color.BLACK)
        val paint = Paint().apply { color = Color.WHITE }
        for (x in 0 until 900 step 2) canvas.drawRect(x.toFloat(), 0f, x + 1f, 900f, paint)
        fun transitions(look: Look): Int {
            val image =
                renderer.preview(
                    scene,
                    EditOptions(look = look),
                    1f,
                    900,
                )
            return try {
                (1 until image.width).count { x ->
                    kotlin.math.abs(
                        Color.red(image.getPixel(x, 450)) - Color.red(image.getPixel(x - 1, 450)),
                    ) > 40
                }
            } finally {
                image.recycle()
            }
        }
        try {
            val original = transitions(Look.Original)
            assertTrue(original > 850)
            assertTrue("Old phone must lose fine detail", transitions(Look.OldPhone) < original / 3)
            assertTrue(
                "Digicam must have a lower detail ceiling",
                transitions(Look.Digicam) < original * .9,
            )
            canvas.drawColor(Color.BLACK)
            canvas.drawRect(300f, 0f, 600f, 900f, paint)
            val toy =
                renderer.preview(
                    scene,
                    EditOptions(
                        look = Look.ToyCamera,
                    ),
                    1f,
                    900,
                )
            try {
                val fringes =
                    (250..650).count { x ->
                        val c = toy.getPixel(x, 450)
                        kotlin.math.abs(Color.red(c) - Color.blue(c)) > 35
                    }
                assertTrue("Plastic lens should visibly split red/blue edges", fringes > 10)
            } finally {
                toy.recycle()
            }
        } finally {
            scene.recycle()
        }
    }

    @Test
    fun instantPrintHasNoAutomaticText() {
        val source = photo(Color.GRAY)
        try {
            val options = EditOptions(frame = PhotoFrame.Instant, border = FrameTone.Cherry)
            val image = renderer.render(Draft(SinglePhoto(source), options), 500)
            val frame = compositionFor(Draft(SinglePhoto(source), options), 500).frames.single()
            try {
                for (y in frame.bottom.toInt() + 2 until image.height) for (x in
                    10 until image.width - 10) assertEquals(
                    FrameTone.Cherry.argb,
                    image.getPixel(x, y),
                )
            } finally {
                image.recycle()
            }
        } finally {
            source.delete()
        }
    }

    @Test
    fun builtInStickersDrawOnlyOnThePaperForEveryOrientation() {
        val source = photo(Color.CYAN)
        try {
            val photos = PhotoSequence(source, source, source, source)
            BoothLayout.entries.forEach { layout ->
                val options =
                    EditOptions(
                        layout = layout,
                        stickers =
                            StickerSpot.entries.associateWith {
                                StickerDesign.entries[it.ordinal % StickerDesign.entries.size]
                            },
                    )
                val plain = renderer.render(Draft(photos, options.copy(stickers = emptyMap())), 500)
                val decorated = renderer.render(Draft(photos, options), 500)
                try {
                    assertFalse("Stickers should be visible in $layout", plain.sameAs(decorated))
                    boothComposition(layout, 500).frames.forEach { frame ->
                        for (y in frame.top.toInt() + 1 until frame.bottom.toInt() - 1) for (x in
                            frame.left.toInt() + 1 until frame.right.toInt() - 1) assertEquals(
                            "A sticker covered a photo in $layout",
                            plain.getPixel(x, y),
                            decorated.getPixel(x, y),
                        )
                    }
                } finally {
                    plain.recycle()
                    decorated.recycle()
                }
            }
            StickerDesign.entries.forEach { design ->
                val icon = StickerArt.icon(design)
                try {
                    val pixels = IntArray(icon.width * icon.height)
                    icon.getPixels(pixels, 0, icon.width, 0, 0, icon.width, icon.height)
                    assertTrue("Empty sticker: $design", pixels.any { Color.alpha(it) > 0 })
                } finally {
                    icon.recycle()
                }
            }
        } finally {
            source.delete()
        }
    }
}
