package io.github.sharadritu.flashstrip

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Random
import kotlin.math.max
import kotlin.math.roundToInt

class PhotoRenderer(context: Context) {
    private val typeface = ResourcesCompat.getFont(context, R.font.outfit_semibold)

    fun render(draft: Draft, longEdge: Int = draft.options.size.longEdge): Bitmap {
        val options = draft.options
        val composition =
            when (draft.photos) {
                is SinglePhoto -> photoComposition(longEdge)
                is BoothPhotos -> boothComposition(options.layout, longEdge)
            }
        val result =
            Bitmap.createBitmap(composition.width, composition.height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(result)
            canvas.drawColor(options.border.argb)
            draft.photos.sources.zip(composition.frames).forEachIndexed { index, (file, frame) ->
                val bitmap = decode(file, max(frame.width, frame.height).roundToInt() * 2)
                try {
                    drawPhoto(canvas, bitmap, frame, options.look, index)
                    if (options.timestamp) drawStamp(canvas, frame, draft.photos.createdAt)
                } finally {
                    bitmap.recycle()
                }
            }
            if (draft.photos is BoothPhotos) {
                val bottom = composition.frames.last().bottom
                val area =
                    RectF(
                        composition.width * .045f,
                        bottom,
                        composition.width * .955f,
                        composition.height.toFloat(),
                    )
                val text = options.caption.trim().ifEmpty { "Flashstrip" }
                drawText(
                    canvas,
                    text,
                    area,
                    composition.width * if (options.layout == BoothLayout.Strip) .038f else .026f,
                    0xFF353044.toInt(),
                    true,
                )
            }
            return result
        } catch (error: Throwable) {
            result.recycle()
            throw error
        }
    }

    fun decode(file: File, maxEdge: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) {
            "This file is not a supported photo."
        }
        val settings =
            BitmapFactory.Options().apply {
                inSampleSize = 1
                while (
                    max(bounds.outWidth, bounds.outHeight) / (inSampleSize * 2) >= maxEdge
                ) inSampleSize *= 2
            }
        val raw =
            requireNotNull(BitmapFactory.decodeFile(file.path, settings)) {
                "The photo could not be decoded."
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
        if (matrix.isIdentity) return raw
        return try {
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        } finally {
            raw.recycle()
        }
    }

    private fun drawPhoto(canvas: Canvas, bitmap: Bitmap, frame: PhotoRect, look: Look, seed: Int) {
        val crop = centerCrop(bitmap.width, bitmap.height, frame)
        val source =
            Rect(
                crop.left.roundToInt(),
                crop.top.roundToInt(),
                crop.right.roundToInt(),
                crop.bottom.roundToInt(),
            )
        val target = RectF(frame.left, frame.top, frame.right, frame.bottom)
        canvas.save()
        canvas.clipRect(target)
        canvas.drawBitmap(
            bitmap,
            source,
            target,
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(look.matrix)
            },
        )
        val random = Random(seed + 42L)
        val grain = Paint()
        repeat(if (look == Look.Digicam) 900 else 2600) {
            grain.color = if (random.nextBoolean()) 0x1AFFFFFF else 0x1A000000
            val side = frame.width / 500 * (1 + random.nextFloat())
            val x = frame.left + random.nextFloat() * frame.width
            val y = frame.top + random.nextFloat() * frame.height
            canvas.drawRect(x, y, x + side, y + side, grain)
        }
        val shade =
            Paint().apply {
                shader =
                    RadialGradient(
                        target.centerX(),
                        target.centerY(),
                        max(frame.width, frame.height) * .7f,
                        intArrayOf(
                            Color.TRANSPARENT,
                            if (look == Look.WarmFilm) 0x3D000000 else 0x1F000000,
                        ),
                        floatArrayOf(.45f, 1f),
                        Shader.TileMode.CLAMP,
                    )
            }
        canvas.drawRect(target, shade)
        canvas.restore()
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
