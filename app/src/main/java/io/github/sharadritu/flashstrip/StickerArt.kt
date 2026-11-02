package io.github.sharadritu.flashstrip

import android.graphics.*
import kotlin.math.*

/** Bundled vector artwork: no downloads, uploads, or platform-dependent emoji fonts. */
internal object StickerArt {
    private const val pink = 0xFFE46796.toInt()
    private const val cherry = 0xFFAA3454.toInt()
    private const val gold = 0xFFF4C556.toInt()
    private const val green = 0xFF6DAB86.toInt()
    private const val blue = 0xFF88B8D5.toInt()
    private const val lilac = 0xFFAE94D0.toInt()
    private const val ink = 0xFF392832.toInt()

    fun icon(design: StickerDesign, size: Int = 100): Bitmap =
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
            draw(Canvas(it), design, PhotoRect(0f, 0f, size.toFloat(), size.toFloat()))
        }

    fun draw(canvas: Canvas, design: StickerDesign, bounds: PhotoRect) {
        canvas.save()
        canvas.translate(bounds.left, bounds.top)
        canvas.scale(bounds.width / 100, bounds.height / 100)
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
            }
        fun path(path: Path, color: Int) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 7f
            paint.color = Color.WHITE
            canvas.drawPath(path, paint)
            paint.style = Paint.Style.FILL
            paint.color = color
            canvas.drawPath(path, paint)
        }
        fun oval(rect: RectF, color: Int, outline: Boolean = true) {
            if (outline) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 6f
                paint.color = Color.WHITE
                canvas.drawOval(rect, paint)
            }
            paint.style = Paint.Style.FILL
            paint.color = color
            canvas.drawOval(rect, paint)
        }
        fun circle(x: Float, y: Float, r: Float, color: Int, outline: Boolean = true) =
            oval(RectF(x - r, y - r, x + r, y + r), color, outline)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float = 5f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = width
            paint.color = color
            canvas.drawLine(x1, y1, x2, y2, paint)
        }
        fun star(x: Float, y: Float, r: Float, points: Int, color: Int) {
            path(
                Path().apply {
                    repeat(points * 2) { i ->
                        val a = i * PI / points - PI / 2
                        val radius = if (i % 2 == 0) r else r * .43f
                        val px = x + cos(a).toFloat() * radius
                        val py = y + sin(a).toFloat() * radius
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                },
                color,
            )
        }
        when (design) {
            StickerDesign.Heart ->
                path(
                    Path().apply {
                        moveTo(50f, 88f)
                        cubicTo(4f, 59f, 3f, 22f, 25f, 17f)
                        cubicTo(38f, 12f, 48f, 24f, 50f, 30f)
                        cubicTo(54f, 17f, 69f, 10f, 81f, 19f)
                        cubicTo(105f, 38f, 76f, 72f, 50f, 88f)
                        close()
                    },
                    cherry,
                )
            StickerDesign.Star -> star(50f, 50f, 40f, 5, gold)
            StickerDesign.Sparkles -> {
                star(42f, 55f, 34f, 4, lilac)
                star(77f, 25f, 16f, 4, gold)
                star(77f, 79f, 11f, 4, pink)
            }
            StickerDesign.Flower -> {
                repeat(6) { i ->
                    val a = i * PI / 3
                    circle(50 + cos(a).toFloat() * 23, 50 + sin(a).toFloat() * 23, 19f, pink)
                }
                circle(50f, 50f, 17f, gold)
            }
            StickerDesign.Cherry -> {
                line(28f, 62f, 57f, 17f, Color.WHITE, 11f)
                line(70f, 65f, 57f, 17f, Color.WHITE, 11f)
                line(28f, 62f, 57f, 17f, green, 5f)
                line(70f, 65f, 57f, 17f, green, 5f)
                oval(RectF(51f, 10f, 83f, 29f), green)
                circle(29f, 68f, 21f, cherry)
                circle(71f, 72f, 21f, pink)
                line(21f, 59f, 26f, 56f, Color.WHITE, 4f)
                line(63f, 64f, 68f, 61f, Color.WHITE, 4f)
            }
            StickerDesign.Bow -> {
                path(
                    Path().apply {
                        moveTo(49f, 47f)
                        lineTo(29f, 91f)
                        lineTo(20f, 79f)
                        lineTo(8f, 80f)
                        lineTo(30f, 45f)
                        close()
                    },
                    cherry,
                )
                path(
                    Path().apply {
                        moveTo(54f, 47f)
                        lineTo(73f, 91f)
                        lineTo(80f, 79f)
                        lineTo(93f, 81f)
                        lineTo(73f, 44f)
                        close()
                    },
                    cherry,
                )
                path(
                    Path().apply {
                        moveTo(50f, 46f)
                        cubicTo(3f, -9f, -10f, 71f, 50f, 50f)
                        cubicTo(108f, 70f, 104f, -8f, 50f, 46f)
                        close()
                    },
                    pink,
                )
                circle(50f, 48f, 12f, cherry)
            }
            StickerDesign.Smile -> {
                circle(50f, 50f, 39f, gold)
                circle(36f, 41f, 4f, ink, false)
                circle(64f, 41f, 4f, ink, false)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 5f
                paint.color = ink
                canvas.drawArc(RectF(28f, 36f, 72f, 73f), 10f, 160f, false, paint)
            }
            StickerDesign.Rainbow -> {
                paint.style = Paint.Style.STROKE
                paint.strokeCap = Paint.Cap.BUTT
                listOf(Color.WHITE, pink, gold, green, blue).forEachIndexed { i, color ->
                    paint.color = color
                    paint.strokeWidth = if (i == 0) 20f else 10f
                    val inset = if (i == 0) 10f else 8f + i * 9
                    canvas.drawArc(
                        RectF(inset, inset + 8, 100 - inset, 108 - inset),
                        180f,
                        180f,
                        false,
                        paint,
                    )
                }
                circle(20f, 69f, 14f, Color.WHITE, false)
                circle(81f, 69f, 14f, Color.WHITE, false)
            }
            StickerDesign.Cloud -> {
                circle(31f, 54f, 22f, blue)
                circle(52f, 38f, 27f, blue)
                circle(75f, 55f, 21f, blue)
                path(
                    Path().apply {
                        addRoundRect(RectF(13f, 50f, 91f, 78f), 14f, 14f, Path.Direction.CW)
                    },
                    blue,
                )
                circle(41f, 60f, 3f, ink, false)
                circle(65f, 60f, 3f, ink, false)
            }
            StickerDesign.Sun -> {
                repeat(8) { i ->
                    val a = i * PI / 4
                    line(
                        50 + cos(a).toFloat() * 34,
                        50 + sin(a).toFloat() * 34,
                        50 + cos(a).toFloat() * 44,
                        50 + sin(a).toFloat() * 44,
                        Color.WHITE,
                        10f,
                    )
                    line(
                        50 + cos(a).toFloat() * 34,
                        50 + sin(a).toFloat() * 34,
                        50 + cos(a).toFloat() * 44,
                        50 + sin(a).toFloat() * 44,
                        gold,
                        5f,
                    )
                }
                circle(50f, 50f, 27f, gold)
            }
            StickerDesign.Moon -> {
                path(
                    Path().apply {
                        moveTo(68f, 12f)
                        cubicTo(14f, -1f, -5f, 79f, 50f, 89f)
                        cubicTo(69f, 94f, 88f, 83f, 91f, 70f)
                        cubicTo(43f, 83f, 28f, 28f, 68f, 12f)
                        close()
                    },
                    lilac,
                )
                star(77f, 31f, 12f, 4, gold)
            }
            StickerDesign.Butterfly -> {
                oval(RectF(6f, 14f, 49f, 58f), lilac)
                oval(RectF(51f, 14f, 94f, 58f), pink)
                oval(RectF(12f, 47f, 49f, 87f), pink)
                oval(RectF(51f, 47f, 88f, 87f), lilac)
                line(50f, 31f, 50f, 79f, ink, 7f)
                line(48f, 33f, 36f, 18f, ink, 3f)
                line(52f, 33f, 64f, 18f, ink, 3f)
            }
            StickerDesign.Lightning ->
                path(
                    Path().apply {
                        moveTo(55f, 8f)
                        lineTo(18f, 54f)
                        lineTo(45f, 54f)
                        lineTo(35f, 93f)
                        lineTo(85f, 37f)
                        lineTo(58f, 37f)
                        lineTo(72f, 8f)
                        close()
                    },
                    gold,
                )
            StickerDesign.Planet -> {
                circle(50f, 50f, 29f, lilac)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 9f
                paint.color = Color.WHITE
                canvas.save()
                canvas.rotate(-24f, 50f, 50f)
                canvas.drawOval(RectF(4f, 34f, 96f, 66f), paint)
                paint.color = gold
                paint.strokeWidth = 5f
                canvas.drawOval(RectF(4f, 34f, 96f, 66f), paint)
                canvas.restore()
                star(82f, 17f, 9f, 4, pink)
            }
            StickerDesign.Clover -> {
                line(50f, 49f, 70f, 91f, Color.WHITE, 11f)
                line(50f, 49f, 70f, 91f, green, 5f)
                listOf(33f to 30f, 67f to 30f, 33f to 62f, 67f to 62f).forEach { (x, y) ->
                    circle(x, y, 22f, green)
                }
                circle(50f, 46f, 9f, green, false)
            }
            StickerDesign.Camera -> {
                path(
                    Path().apply {
                        addRoundRect(RectF(8f, 28f, 92f, 82f), 11f, 11f, Path.Direction.CW)
                        addRect(RectF(25f, 17f, 49f, 35f), Path.Direction.CW)
                    },
                    pink,
                )
                circle(51f, 55f, 23f, Color.WHITE, false)
                circle(51f, 55f, 16f, ink, false)
                circle(46f, 50f, 6f, blue, false)
                circle(78f, 39f, 4f, gold, false)
            }
        }
        canvas.restore()
    }
}
