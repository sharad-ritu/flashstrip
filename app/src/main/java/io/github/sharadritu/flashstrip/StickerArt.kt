package io.github.sharadritu.flashstrip

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.LruCache

/** Decode a collection once on a background thread; cache only the extracted cutouts. */
internal class StickerArt(private val context: Context) {
    private val cache =
        object : LruCache<StickerDesign, Bitmap>(12 * 1024 * 1024) {
            override fun sizeOf(key: StickerDesign, value: Bitmap) = value.allocationByteCount
        }

    fun bitmap(design: StickerDesign): Bitmap =
        synchronized(cache) {
            cache.get(design) ?: decodeCollection(design)
        }

    private fun decodeCollection(requested: StickerDesign): Bitmap {
        val atlas =
            context.assets.open(requested.pack.asset).use { input ->
                requireNotNull(
                    BitmapFactory.decodeStream(
                        input,
                        null,
                        BitmapFactory.Options().apply {
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                        },
                    ),
                )
            }
        try {
            var result: Bitmap? = null
            StickerDesign.entries
                .filter { it.pack == requested.pack }
                .forEach { design ->
                    val column = design.cell % 4
                    val row = design.cell / 4
                    val left = column * atlas.width / 4
                    val top = row * atlas.height / 3
                    val width = (column + 1) * atlas.width / 4 - left
                    val height = (row + 1) * atlas.height / 3 - top
                    val pixels = IntArray(width * height)
                    atlas.getPixels(pixels, 0, width, left, top, width, height)
                    val cutout = stickerCutout(pixels, width, height)
                    val bitmap =
                        Bitmap.createBitmap(
                            cutout.pixels,
                            cutout.width,
                            cutout.height,
                            Bitmap.Config.ARGB_8888,
                        )
                    cache.put(design, bitmap)
                    if (design == requested) result = bitmap
                }
            return requireNotNull(result)
        } finally {
            atlas.recycle()
        }
    }
}

private val stickerPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

internal fun drawStickerBitmap(
    canvas: Canvas,
    bitmap: Bitmap,
    sticker: PlacedSticker,
    width: Float,
    height: Float,
) {
    val bounds = stickerBounds(sticker, width, height, bitmap.width.toFloat() / bitmap.height)
    canvas.save()
    canvas.rotate(
        sticker.transform.rotation,
        sticker.transform.x * width,
        sticker.transform.y * height,
    )
    canvas.drawBitmap(
        bitmap,
        null,
        RectF(bounds.left, bounds.top, bounds.right, bounds.bottom),
        stickerPaint,
    )
    canvas.restore()
}
