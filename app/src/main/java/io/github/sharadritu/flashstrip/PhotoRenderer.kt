package io.github.sharadritu.flashstrip

import android.content.Context
import android.graphics.*
import android.os.Build
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Random
import kotlin.math.*

class PhotoRenderer(context: Context) {
    private val typeface = ResourcesCompat.getFont(context, R.font.outfit_semibold)

    fun render(draft: Draft, longEdge: Int = draft.options.size.longEdge): Bitmap {
        val options = draft.options
        val composition = compositionFor(draft, longEdge)
        val result =
            Bitmap.createBitmap(composition.width, composition.height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(result)
            canvas.drawColor(options.border.argb)
            when (val photos = draft.photos) {
                is DoubleExposure -> {
                    val frame = composition.frames.single()
                    val layered = blend(photos, frame, options)
                    try {
                        drawLook(canvas, layered, frame, options, 0)
                    } finally {
                        layered.recycle()
                    }
                }
                is SinglePhoto,
                is PhotoSequence ->
                    photos.sources.zip(composition.frames).forEachIndexed { index, (file, frame) ->
                        val bitmap = decodeForFrame(file, frame)
                        try {
                            drawLook(canvas, bitmap, frame, options, index)
                        } finally {
                            bitmap.recycle()
                        }
                    }
            }
            if (options.timestamp)
                composition.frames.forEach { drawStamp(canvas, it, draft.photos.createdAt) }
            val hasCaption = draft.photos is PhotoSequence || options.frame == PhotoFrame.Instant
            if (hasCaption) {
                val bottom = composition.frames.maxOf { it.bottom }
                val area =
                    RectF(
                        composition.width * .045f,
                        bottom,
                        composition.width * .955f,
                        composition.height.toFloat(),
                    )
                val text = options.caption.trim().ifEmpty { "Flashstrip" }
                val fontSize =
                    composition.width *
                        when {
                            draft.photos !is PhotoSequence -> .045f
                            options.layout == BoothLayout.Strip -> .04f
                            options.layout == BoothLayout.FilmStrip -> .022f
                            else -> .028f
                        }
                drawText(
                    canvas,
                    text,
                    area,
                    fontSize,
                    if (options.border.dark) 0xFFFFF9F5.toInt() else 0xFF392832.toInt(),
                    true,
                )
            }
            if (draft.photos is PhotoSequence && options.layout == BoothLayout.FilmStrip)
                drawSprockets(canvas, composition, options.border.dark)
            return result
        } catch (error: Throwable) {
            result.recycle()
            throw error
        }
    }

    fun samples(file: File? = null): Map<Look, Bitmap> {
        val source = if (file == null) SampleScene.draw() else decode(file, 260)
        val output = linkedMapOf<Look, Bitmap>()
        try {
            Look.entries.forEach { look ->
                val sample = Bitmap.createBitmap(132, 166, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(sample)
                canvas.drawColor(0xFFFFF9F5.toInt())
                drawLook(canvas, source, PhotoRect(0f, 0f, 132f, 166f), EditOptions(look = look), 0)
                output[look] = sample
            }
            return output
        } catch (error: Throwable) {
            output.values.forEach { it.recycle() }
            throw error
        } finally {
            source.recycle()
        }
    }

    fun decode(file: File, maxEdge: Int): Bitmap =
        decodeSized(file) { width, height ->
            val scale = min(1f, maxEdge.toFloat() / max(width, height))
            Pair(max(1, (width * scale).roundToInt()), max(1, (height * scale).roundToInt()))
        }

    private fun decodeForFrame(file: File, frame: PhotoRect): Bitmap =
        decodeSized(file) { width, height ->
            val scale = min(1f, max(frame.width / width, frame.height / height))
            Pair(max(1, (width * scale).roundToInt()), max(1, (height * scale).roundToInt()))
        }

    private fun decodeSized(file: File, target: (Int, Int) -> Pair<Int, Int>): Bitmap {
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val (width, height) = target(info.size.width, info.size.height)
                decoder.setTargetSize(width, height)
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) {
            "This file is not a supported photo."
        }
        val orientation =
            try {
                ExifInterface(file)
                    .getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
            } catch (_: java.io.IOException) {
                ExifInterface.ORIENTATION_NORMAL
            }
        val rotated =
            orientation in
                listOf(
                    ExifInterface.ORIENTATION_TRANSPOSE,
                    ExifInterface.ORIENTATION_ROTATE_90,
                    ExifInterface.ORIENTATION_TRANSVERSE,
                    ExifInterface.ORIENTATION_ROTATE_270,
                )
        val (targetWidth, targetHeight) =
            target(
                if (rotated) bounds.outHeight else bounds.outWidth,
                if (rotated) bounds.outWidth else bounds.outHeight,
            )
        val limit = max(targetWidth, targetHeight)
        val settings =
            BitmapFactory.Options().apply {
                inSampleSize = 1
                while (
                    max(bounds.outWidth, bounds.outHeight) / (inSampleSize * 2) >= limit
                ) inSampleSize *= 2
            }
        var bitmap =
            requireNotNull(BitmapFactory.decodeFile(file.path, settings)) {
                "The photo could not be decoded."
            }
        val matrix =
            Matrix().apply {
                when (orientation) {
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
                    ExifInterface.ORIENTATION_TRANSPOSE -> {
                        setRotate(90f)
                        postScale(-1f, 1f)
                    }
                    ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
                    ExifInterface.ORIENTATION_TRANSVERSE -> {
                        setRotate(-90f)
                        postScale(-1f, 1f)
                    }
                    ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(-90f)
                }
            }
        if (!matrix.isIdentity) {
            val oriented =
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (oriented !== bitmap) bitmap.recycle()
            bitmap = oriented
        }
        if (bitmap.width != targetWidth || bitmap.height != targetHeight) {
            val scaled = Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
            if (scaled !== bitmap) bitmap.recycle()
            bitmap = scaled
        }
        return bitmap
    }

    private fun blend(photos: DoubleExposure, frame: PhotoRect, options: EditOptions): Bitmap {
        val bitmap =
            Bitmap.createBitmap(
                max(1, frame.width.roundToInt()),
                max(1, frame.height.roundToInt()),
                Bitmap.Config.ARGB_8888,
            )
        val canvas = Canvas(bitmap)
        val area = PhotoRect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat())
        try {
            photos.sources.forEachIndexed { index, file ->
                val source = decodeForFrame(file, area)
                try {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    if (index == 1 && options.blend == ExposureBlend.Multiply) {
                        // PorterDuff MULTIPLY multiplies alpha too. Blend opaque images first,
                        // then mix that result with the first exposure to keep the photo opaque.
                        val multiplied = bitmap.copy(Bitmap.Config.ARGB_8888, true)
                        try {
                            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
                            drawRaw(Canvas(multiplied), source, area, paint)
                            canvas.drawBitmap(
                                multiplied,
                                0f,
                                0f,
                                Paint().apply {
                                    alpha = (options.exposureBalance * 255).roundToInt()
                                },
                            )
                        } finally {
                            multiplied.recycle()
                        }
                    } else {
                        if (index == 1) {
                            paint.alpha = (options.exposureBalance * 255).roundToInt()
                            paint.xfermode =
                                when (options.blend) {
                                    ExposureBlend.Soft -> null
                                    ExposureBlend.Screen ->
                                        PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                                    ExposureBlend.Multiply -> null // Handled above at full opacity.
                                }
                        }
                        drawRaw(canvas, source, area, paint)
                    }
                } finally {
                    source.recycle()
                }
            }
            return bitmap
        } catch (error: Throwable) {
            bitmap.recycle()
            throw error
        }
    }

    private fun drawRaw(canvas: Canvas, bitmap: Bitmap, frame: PhotoRect, paint: Paint) {
        val crop = centerCrop(bitmap.width, bitmap.height, frame)
        val source =
            Rect(
                crop.left.roundToInt(),
                crop.top.roundToInt(),
                crop.right.roundToInt(),
                crop.bottom.roundToInt(),
            )
        canvas.drawBitmap(
            bitmap,
            source,
            RectF(frame.left, frame.top, frame.right, frame.bottom),
            paint,
        )
    }

    private fun drawLook(
        canvas: Canvas,
        bitmap: Bitmap,
        frame: PhotoRect,
        options: EditOptions,
        seed: Int,
    ) {
        val look = options.look
        val strength = options.strength
        val target = RectF(frame.left, frame.top, frame.right, frame.bottom)
        canvas.save()
        canvas.clipRect(target)
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(look.color.matrix(strength))
            }
        var pixelated: Bitmap? = null
        try {
            if (look.pixels && strength > 0f) {
                val longest = max(bitmap.width, bitmap.height)
                val edge = min(longest, (longest * (1 - strength) + 180 * strength).roundToInt())
                val scale = edge.toFloat() / longest
                pixelated =
                    Bitmap.createScaledBitmap(
                        bitmap,
                        max(1, (bitmap.width * scale).roundToInt()),
                        max(1, (bitmap.height * scale).roundToInt()),
                        false,
                    )
                paint.isFilterBitmap = false
            }
            drawRaw(canvas, pixelated ?: bitmap, frame, paint)
            if ((look.softness + look.glow) * strength > 0f) {
                val blurred = soften(bitmap)
                try {
                    paint.isFilterBitmap = true
                    paint.alpha = (look.softness * strength * .72f * 255).roundToInt()
                    if (paint.alpha > 0) drawRaw(canvas, blurred, frame, paint)
                    paint.alpha = (look.glow * strength * .48f * 255).roundToInt()
                    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                    if (paint.alpha > 0) drawRaw(canvas, blurred, frame, paint)
                } finally {
                    blurred.recycle()
                }
            }
        } finally {
            pixelated?.let { if (it !== bitmap) it.recycle() }
        }
        if (options.grainEnabled && look.grain * strength > 0) {
            val random = Random(seed + 42L)
            val grain = Paint()
            val count =
                (frame.width * frame.height / 48 * look.grain * strength)
                    .toInt()
                    .coerceAtMost(14000)
            repeat(count) {
                val alpha = (14 + random.nextInt(23))
                grain.color =
                    if (random.nextBoolean()) Color.argb(alpha, 255, 255, 255)
                    else Color.argb(alpha, 0, 0, 0)
                val side = max(.4f, frame.width / 850) * (1 + random.nextFloat())
                val x = frame.left + random.nextFloat() * frame.width
                val y = frame.top + random.nextFloat() * frame.height
                canvas.drawRect(x, y, x + side, y + side, grain)
            }
        }
        if (look.scanlines && strength > 0) {
            val line =
                Paint().apply {
                    color = Color.argb((45 * strength).roundToInt(), 16, 11, 30)
                    strokeWidth = max(1f, frame.height / 600)
                }
            val step = max(2, (frame.height / 150).roundToInt())
            for (y in 0..frame.height.toInt() step step) canvas.drawLine(
                frame.left,
                frame.top + y,
                frame.right,
                frame.top + y,
                line,
            )
        }
        if (options.vignetteEnabled && look.vignette * strength > 0) {
            val shade =
                Paint().apply {
                    shader =
                        RadialGradient(
                            target.centerX(),
                            target.centerY(),
                            max(frame.width, frame.height) * .7f,
                            intArrayOf(
                                Color.TRANSPARENT,
                                Color.argb((look.vignette * strength * 255).roundToInt(), 0, 0, 0),
                            ),
                            floatArrayOf(.4f, 1f),
                            Shader.TileMode.CLAMP,
                        )
                }
            canvas.drawRect(target, shade)
        }
        drawLeak(canvas, target, options.leak)
        canvas.restore()
    }

    private fun soften(source: Bitmap): Bitmap {
        val scale = min(1f, 120f / max(source.width, source.height))
        val small =
            Bitmap.createScaledBitmap(
                source,
                max(1, (source.width * scale).roundToInt()),
                max(1, (source.height * scale).roundToInt()),
                true,
            )
        val width = small.width
        val height = small.height
        var pixels = IntArray(width * height)
        small.getPixels(pixels, 0, width, 0, 0, width, height)
        if (small !== source) small.recycle()
        repeat(2) {
            val output = IntArray(pixels.size)
            for (y in 0 until height) for (x in 0 until width) {
                var r = 0
                var g = 0
                var b = 0
                var a = 0
                for (dy in -1..1) for (dx in -1..1) {
                    val color =
                        pixels[
                            (y + dy).coerceIn(0, height - 1) * width +
                                (x + dx).coerceIn(0, width - 1)]
                    r += Color.red(color)
                    g += Color.green(color)
                    b += Color.blue(color)
                    a += Color.alpha(color)
                }
                output[y * width + x] = Color.argb(a / 9, r / 9, g / 9, b / 9)
            }
            pixels = output
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    private fun drawLeak(canvas: Canvas, target: RectF, leak: LightLeak) {
        if (leak == LightLeak.None) return
        val colors =
            when (leak) {
                LightLeak.None -> return
                LightLeak.Amber -> intArrayOf(0xA8FFAD44.toInt(), 0x42FF5446, Color.TRANSPARENT)
                LightLeak.Rose -> intArrayOf(0xA8F267A0.toInt(), 0x42FF9D7D, Color.TRANSPARENT)
                LightLeak.Prism -> intArrayOf(0x8AFFA84A.toInt(), 0x65E876C9, 0x405A9AEA)
            }
        canvas.drawRect(
            target,
            Paint().apply {
                shader =
                    LinearGradient(
                        target.left,
                        target.bottom,
                        target.right,
                        target.top,
                        colors,
                        null,
                        Shader.TileMode.CLAMP,
                    )
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            },
        )
    }

    private fun drawSprockets(canvas: Canvas, composition: Composition, dark: Boolean) {
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (dark) 0xFFFFF9F5.toInt() else 0xFF392832.toInt()
            }
        val unit = composition.width / 22f
        repeat(20) { index ->
            val x = unit * (index + 1)
            canvas.drawRoundRect(
                x,
                composition.width * .012f,
                x + unit * .42f,
                composition.width * .031f,
                unit * .06f,
                unit * .06f,
                paint,
            )
            canvas.drawRoundRect(
                x,
                composition.height - composition.width * .031f,
                x + unit * .42f,
                composition.height - composition.width * .012f,
                unit * .06f,
                unit * .06f,
                paint,
            )
        }
    }

    private fun drawStamp(canvas: Canvas, frame: PhotoRect, timestamp: Long) {
        val text = SimpleDateFormat("dd MM ''yy", Locale.US).format(Date(timestamp))
        drawText(
            canvas,
            text,
            RectF(
                frame.left + frame.width * .06f,
                frame.bottom - frame.height * .12f,
                frame.right - frame.width * .06f,
                frame.bottom - frame.height * .05f,
            ),
            frame.width * .035f,
            0xFFFFAB5B.toInt(),
            false,
        )
    }

    private fun drawText(
        canvas: Canvas,
        value: String,
        area: RectF,
        size: Float,
        color: Int,
        centered: Boolean,
    ) {
        val paint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                this.color = color
                typeface = this@PhotoRenderer.typeface
                textAlign = if (centered) Paint.Align.CENTER else Paint.Align.RIGHT
                if (!centered) setShadowLayer(2f, 0f, 0f, Color.BLACK)
            }
        val text =
            TextUtils.ellipsize(value, paint, area.width(), TextUtils.TruncateAt.END).toString()
        canvas.drawText(
            text,
            if (centered) area.centerX() else area.right,
            area.centerY() - (paint.ascent() + paint.descent()) / 2,
            paint,
        )
    }
}
