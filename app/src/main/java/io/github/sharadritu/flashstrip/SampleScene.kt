package io.github.sharadritu.flashstrip

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

/** An illustrated still life, used only when a captured photo is not available. */
internal object SampleScene {
    fun draw(): Bitmap {
        val bitmap = Bitmap.createBitmap(240, 300, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        fun rect(l: Float, t: Float, r: Float, b: Float, color: Int) {
            paint.color = color
            canvas.drawRect(l, t, r, b, paint)
        }
        fun circle(x: Float, y: Float, r: Float, color: Int) {
            paint.color = color
            canvas.drawCircle(x, y, r, paint)
        }
        canvas.drawColor(0xFFB1CDD0.toInt())
        rect(0f, 211f, 240f, 300f, 0xFFD6A49A.toInt())
        rect(16f, 20f, 94f, 164f, 0xFFFFF2D1.toInt())
        rect(24f, 28f, 86f, 156f, 0xFFD4DFAE.toInt())
        circle(71f, 52f, 20f, 0xFFF4CB76.toInt())
        rect(52f, 28f, 58f, 156f, 0xFFFFF2D1.toInt())
        rect(24f, 88f, 86f, 94f, 0xFFFFF2D1.toInt())
        val shadow =
            Path().apply {
                moveTo(24f, 164f)
                lineTo(102f, 164f)
                lineTo(195f, 268f)
                lineTo(112f, 268f)
                close()
            }
        paint.color = 0x24FFF5CE
        canvas.drawPath(shadow, paint)
        paint.color = 0xFF6D8F6A.toInt()
        paint.strokeWidth = 4f
        canvas.drawLine(149f, 194f, 164f, 81f, paint)
        canvas.drawLine(149f, 190f, 124f, 104f, paint)
        paint.color = 0xFF719C77.toInt()
        canvas.drawOval(RectF(139f, 122f, 169f, 137f), paint)
        canvas.drawOval(RectF(114f, 144f, 146f, 162f), paint)
        for ((x, y) in listOf(164f to 81f, 124f to 104f)) {
            for (angle in 0..5) {
                val radians = Math.toRadians(angle * 60.0)
                circle(
                    x + kotlin.math.cos(radians).toFloat() * 12,
                    y + kotlin.math.sin(radians).toFloat() * 12,
                    10f,
                    0xFFF2BD4C.toInt(),
                )
            }
            circle(x, y, 7f, 0xFF98694E.toInt())
        }
        paint.color = 0xFF497F91.toInt()
        canvas.drawRoundRect(RectF(123f, 178f, 174f, 253f), 12f, 12f, paint)
        rect(128f, 178f, 169f, 186f, 0xFF34657C.toInt())
        circle(65f, 254f, 24f, 0xFFE7944A.toInt())
        circle(96f, 267f, 18f, 0xFFF4B05A.toInt())
        paint.color = 0xFF69866A.toInt()
        canvas.drawOval(RectF(58f, 229f, 75f, 237f), paint)
        return bitmap
    }
}
