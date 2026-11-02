package io.github.sharadritu.flashstrip

import android.content.Context
import android.graphics.*
import android.os.Build
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import androidx.exifinterface.media.ExifInterface
import java.io.File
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
            draft.photos.sources.zip(composition.frames).forEachIndexed { index, (file, frame) ->
                val bitmap = decodeForFrame(file, frame)
                try {
                    drawLook(canvas, bitmap, frame, options, index)
                } finally {
                    bitmap.recycle()
                }
            }
            val hasCaption = draft.photos is PhotoSequence || options.frame == PhotoFrame.Instant
            if (hasCaption && options.caption.isNotBlank()) {
                val bottom = composition.frames.maxOf { it.bottom }
                val area =
                    RectF(
                        composition.width * .045f,
                        bottom,
                        composition.width * .955f,
                        composition.height.toFloat(),
                    )
                val text = options.caption.trim()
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
                val sample = Bitmap.createBitmap(240, 300, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(sample)
                canvas.drawColor(0xFFFFF9F5.toInt())
                drawLook(canvas, source, PhotoRect(0f, 0f, 240f, 300f), EditOptions(look = look), 0)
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

    fun preview(source: Bitmap, options: EditOptions, ratio: Float, edge: Int = 640): Bitmap {
        val width = if (ratio > 1f) edge else max(1, (edge * ratio).roundToInt())
        val height = if (ratio > 1f) max(1, (edge / ratio).roundToInt()) else edge
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            drawLook(
                Canvas(result),
                source,
                PhotoRect(0f, 0f, width.toFloat(), height.toFloat()),
                options,
                0,
            )
            return result
        } catch (error: Throwable) {
            result.recycle()
            throw error
        }
    }

    private fun drawLook(
        canvas: Canvas,
        bitmap: Bitmap,
        frame: PhotoRect,
        options: EditOptions,
        seed: Int,
    ) {
        val rendered =
            CameraEffects.render(
                bitmap,
                max(1, frame.width.roundToInt()),
                max(1, frame.height.roundToInt()),
                options,
                seed,
            )
        try {
            val target = RectF(frame.left, frame.top, frame.right, frame.bottom)
            canvas.save()
            canvas.clipRect(target)
            canvas.drawBitmap(
                rendered,
                null,
                target,
                Paint(Paint.FILTER_BITMAP_FLAG).apply {
                    isFilterBitmap = options.look != Look.OldPhone || options.strength == 0f
                },
            )
            drawLeak(canvas, target, options.leak)
            canvas.restore()
        } finally {
            rendered.recycle()
        }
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
