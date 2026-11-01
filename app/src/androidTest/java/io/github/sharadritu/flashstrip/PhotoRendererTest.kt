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
                Look.entries.map { look ->
                    val bitmap =
                        renderer.render(Draft(SinglePhoto(source), EditOptions(look = look)), 240)
                    try {
                        assertEquals(180, bitmap.width)
                        assertEquals(240, bitmap.height)
                        bitmap.getPixel(90, 120)
                    } finally {
                        bitmap.recycle()
                    }
                }
            assertNotEquals(colors[0], colors[1])
            assertNotEquals(colors[1], colors[2])
            assertEquals(Color.red(colors[2]), Color.green(colors[2]))
            assertEquals(Color.green(colors[2]), Color.blue(colors[2]))
        } finally {
            source.delete()
        }
    }

    @Test
    fun bothLayoutsExportAllFourPhotosAndPinkBorder() {
        val files = listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW).map(::photo)
        try {
            val session = BoothPhotos(files[0], files[1], files[2], files[3])
            BoothLayout.entries.forEach { layout ->
                val bitmap =
                    renderer.render(
                        Draft(session, EditOptions(layout = layout, border = FrameTone.Pink)),
                        600,
                    )
                try {
                    assertEquals(FrameTone.Pink.argb, bitmap.getPixel(0, 0))
                    assertEquals(if (layout == BoothLayout.Strip) 200 else 600, bitmap.width)
                    assertEquals(600, bitmap.height)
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
    fun overlaysAppearInFinishedImageAndOriginalBytesStayUnchanged() {
        val source = photo(Color.GRAY)
        try {
            val original = source.readBytes()
            val session = SinglePhoto(source, 1793491200000L)
            val plain = renderer.render(Draft(session, EditOptions()), 600)
            val stamped = renderer.render(Draft(session, EditOptions(timestamp = true)), 600)
            val booth = BoothPhotos(source, source, source, source)
            val caption =
                renderer.render(Draft(booth, EditOptions(caption = "Saturday together")), 600)
            val noCaption = renderer.render(Draft(booth, EditOptions()), 600)
            try {
                assertFalse(plain.sameAs(stamped))
                assertFalse(caption.sameAs(noCaption))
                assertArrayEquals(original, source.readBytes())
            } finally {
                listOf(plain, stamped, caption, noCaption).forEach { it.recycle() }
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
            renderer.render(Draft(SinglePhoto(source), EditOptions(look = Look.WarmFilm)), 240)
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
            val imported = storage.importPhoto(shareUri)
            try {
                val expected =
                    context.contentResolver.openInputStream(shareUri)!!.use { it.readBytes() }
                assertArrayEquals(expected, imported.readBytes())
            } finally {
                imported.delete()
            }
        } finally {
            bitmap.recycle()
            source.delete()
        }
    }
}
