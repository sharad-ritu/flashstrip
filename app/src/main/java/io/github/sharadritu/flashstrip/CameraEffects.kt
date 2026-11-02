package io.github.sharadritu.flashstrip

import android.graphics.*
import java.io.ByteArrayOutputStream
import kotlin.math.*

/** The same camera simulation processes live frames, samples, review, and saved photos. */
internal object CameraEffects {
    // Immutable radial curves avoid expensive powers for every pixel on each live frame.
    private val blurFalloff = FloatArray(1025) { (it / 1024f).pow(1.6f) }
    private val vignetteFalloff = FloatArray(1025) { (it / 1024f).pow(1.25f) }

    fun render(source: Bitmap, width: Int, height: Int, options: EditOptions, seed: Int): Bitmap {
        val look = options.look
        val strength = options.strength
        val longest = max(width, height)
        val detail =
            if (look == Look.Original || strength == 0f) longest
            else (longest + (min(longest, look.detailEdge) - longest) * strength).roundToInt()
        val scale = detail.toFloat() / longest
        val w = max(1, (width * scale).roundToInt())
        val h = max(1, (height * scale).roundToInt())
        var image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        try {
            val crop =
                centerCrop(source.width, source.height, PhotoRect(0f, 0f, w.toFloat(), h.toFloat()))
            Canvas(image)
                .drawBitmap(
                    source,
                    Rect(
                        crop.left.roundToInt(),
                        crop.top.roundToInt(),
                        crop.right.roundToInt(),
                        crop.bottom.roundToInt(),
                    ),
                    Rect(0, 0, w, h),
                    Paint(Paint.FILTER_BITMAP_FLAG).apply {
                        colorFilter = ColorMatrixColorFilter(look.color.matrix(strength))
                    },
                )
            if (look == Look.Original || strength == 0f) return image
            val pixels = IntArray(w * h)
            image.getPixels(pixels, 0, w, 0, 0, w, h)
            val original = pixels.copyOf()
            val blurred =
                if (look.softness + look.edgeBlur + look.glow > 0f) blur(image, w, h) else original
            val lut =
                IntArray(256) { value ->
                    val curved =
                        when (look.curve) {
                            ToneCurve.Linear -> value.toFloat()
                            ToneCurve.Film -> (value / 255f).pow(.94f) * 244 + 4
                            ToneCurve.Instant -> (value / 255f).pow(.88f) * 211 + 23
                        }
                    (value + (curved - value) * strength).roundToInt().coerceIn(0, 255)
                }
            val step = 255f / (look.levels - 1)
            val fringe = (w * look.fringing * strength).roundToInt()
            val period = max(2, h / 160)
            for (y in 0 until h) {
                val tracking =
                    if (look.scanlines) (sin(y * 32.0 / h) * w * .006 * strength).roundToInt()
                    else 0
                val scan =
                    if (look.scanlines && y % period < max(1, (period * .3f).roundToInt()))
                        1 - .26f * strength
                    else 1f
                val dy = 2f * y / max(1, h - 1) - 1
                for (x in 0 until w) {
                    val index = y * w + x
                    val dx = 2f * x / max(1, w - 1) - 1
                    val radius = (((dx * dx + dy * dy) / 2) * 1024).roundToInt().coerceIn(0, 1024)
                    val smear =
                        ((look.softness + look.edgeBlur * blurFalloff[radius]) * strength).coerceIn(
                            0f,
                            .95f,
                        )
                    val c = original[index]
                    val b = blurred[index]
                    var r =
                        Color.red(original[y * w + (x + fringe + tracking).coerceIn(0, w - 1)])
                            .toFloat()
                    var g = Color.green(c).toFloat()
                    var blue =
                        Color.blue(original[y * w + (x - fringe + tracking).coerceIn(0, w - 1)])
                            .toFloat()
                    r += (Color.red(b) - r) * smear
                    g += (Color.green(b) - g) * smear
                    blue += (Color.blue(b) - blue) * smear
                    val bloom =
                        (max(Color.red(b), max(Color.green(b), Color.blue(b))) - 165).coerceAtLeast(
                            0,
                        ) * look.glow * strength
                    r += bloom
                    g += bloom * .80f
                    blue += bloom * .55f
                    val shade =
                        (1 -
                            if (options.vignetteEnabled)
                                look.vignette * strength * vignetteFalloff[radius]
                            else 0f) * scan
                    var hash = index * 1103515245 + seed * 12345 + 0x4F1BBCDC
                    hash = hash xor (hash ushr 16)
                    val noise =
                        if (options.grainEnabled)
                            (((hash ushr 8) and 255) / 255f - .5f) * look.grain * strength * 60
                        else 0f
                    fun channel(value: Float): Int {
                        val curved = lut[value.roundToInt().coerceIn(0, 255)]
                        val quantized = (curved / step).roundToInt() * step
                        return ((curved + (quantized - curved) * strength) * shade + noise)
                            .roundToInt()
                            .coerceIn(0, 255)
                    }
                    pixels[index] = Color.rgb(channel(r), channel(g), channel(blue))
                }
            }
            image.setPixels(pixels, 0, w, 0, 0, w, h)
            if (look.jpegQuality < 100) {
                val bytes = ByteArrayOutputStream()
                val quality = (100 + (look.jpegQuality - 100) * strength).roundToInt()
                check(image.compress(Bitmap.CompressFormat.JPEG, quality, bytes))
                val encoded = bytes.toByteArray()
                val jpeg = requireNotNull(BitmapFactory.decodeByteArray(encoded, 0, encoded.size))
                image.recycle()
                image = jpeg
            }
            return image
        } catch (error: Throwable) {
            image.recycle()
            throw error
        }
    }

    private fun blur(source: Bitmap, w: Int, h: Int): IntArray {
        val factor = 90f / max(w, h)
        val small =
            Bitmap.createScaledBitmap(
                source,
                max(1, (w * factor).roundToInt()),
                max(1, (h * factor).roundToInt()),
                true,
            )
        val expanded = Bitmap.createScaledBitmap(small, w, h, true)
        return try {
            IntArray(w * h).also { expanded.getPixels(it, 0, w, 0, 0, w, h) }
        } finally {
            if (expanded !== source) expanded.recycle()
            if (small !== source && small !== expanded) small.recycle()
        }
    }
}
