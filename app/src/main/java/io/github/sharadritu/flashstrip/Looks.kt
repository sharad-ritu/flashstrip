package io.github.sharadritu.flashstrip

data class ColorRecipe(
    val saturation: Float = 1f,
    val contrast: Float = 1f,
    val red: Float = 1f,
    val green: Float = 1f,
    val blue: Float = 1f,
    val lift: Float = 0f,
    val redOffset: Float = 0f,
    val greenOffset: Float = 0f,
    val blueOffset: Float = 0f,
) {
    fun matrix(strength: Float = 1f): FloatArray {
        val luma = floatArrayOf(.2126f, .7152f, .0722f)
        val gains = floatArrayOf(red, green, blue)
        val offsets = floatArrayOf(redOffset, greenOffset, blueOffset)
        return FloatArray(20).also { result ->
            for (row in 0..2) {
                for (column in 0..2) {
                    val identity = if (row == column) 1f else 0f
                    val value =
                        (luma[column] * (1 - saturation) + identity * saturation) *
                            gains[row] *
                            contrast
                    result[row * 5 + column] = identity + (value - identity) * strength
                }
                result[row * 5 + 4] = (128 * (1 - contrast) + lift + offsets[row]) * strength
            }
            result[18] = 1f
        }
    }
}

enum class ToneCurve {
    Linear,
    Film,
    Instant,
}

/** Camera signatures include optics, detail, compression, and texture, not only color. */
enum class Look(
    val label: String,
    val description: String,
    val color: ColorRecipe = ColorRecipe(),
    val detailEdge: Int = 1600,
    val jpegQuality: Int = 100,
    val grain: Float = 0f,
    val vignette: Float = 0f,
    val softness: Float = 0f,
    val edgeBlur: Float = 0f,
    val glow: Float = 0f,
    val fringing: Float = 0f,
    val levels: Int = 256,
    val scanlines: Boolean = false,
    val curve: ToneCurve = ToneCurve.Linear,
) {
    Original("Original", "Clean detail. No camera treatment."),
    Digicam(
        "Digicam",
        "Early digital: crunchy JPEG detail, cool flash color, sensor noise.",
        ColorRecipe(
            saturation = 1.28f,
            contrast = 1.20f,
            red = .98f,
            blue = 1.12f,
            blueOffset = 3f,
        ),
        detailEdge = 720,
        jpegQuality = 38,
        grain = .28f,
        vignette = .12f,
        levels = 48,
    ),
    OldPhone(
        "Old phone",
        "Low-resolution pixels, limited colors, heavy JPEG compression.",
        ColorRecipe(saturation = .78f, contrast = 1.15f, green = 1.04f, blue = 1.08f),
        detailEdge = 180,
        jpegQuality = 14,
        grain = .35f,
        vignette = .12f,
        levels = 12,
    ),
    Disposable(
        "Disposable",
        "Warm film grain, soft corners, glowing highlights, dark edges.",
        ColorRecipe(saturation = .90f, contrast = 1.12f, red = 1.08f, blue = .83f),
        grain = .72f,
        vignette = .62f,
        edgeBlur = .45f,
        glow = .42f,
        curve = ToneCurve.Film,
    ),
    Instant(
        "Instant",
        "Faded instant film with soft focus, creamy whites, and lifted blacks.",
        ColorRecipe(saturation = .66f, contrast = .94f, red = 1.05f, blue = .90f),
        grain = .24f,
        vignette = .22f,
        softness = .60f,
        glow = .20f,
        curve = ToneCurve.Instant,
    ),
    ToyCamera(
        "Toy camera",
        "A plastic lens: saturated center, smeared corners, color fringes.",
        ColorRecipe(saturation = 1.42f, contrast = 1.18f, red = 1.05f, green = 1.02f),
        detailEdge = 1000,
        grain = .22f,
        vignette = .82f,
        edgeBlur = .95f,
        fringing = .018f,
    ),
    Tape(
        "Camcorder",
        "A paused tape frame with color bleed, tracking lines, and scanlines.",
        ColorRecipe(saturation = .68f, contrast = .91f, lift = 4f, blue = 1.08f),
        detailEdge = 480,
        jpegQuality = 45,
        grain = .50f,
        vignette = .24f,
        softness = .22f,
        fringing = .012f,
        levels = 32,
        scanlines = true,
    ),
    Monochrome(
        "Black & white",
        "Grainy silver film, dense blacks, and a hard contrast curve.",
        ColorRecipe(saturation = 0f, contrast = 1.38f, lift = -4f),
        grain = .55f,
        vignette = .32f,
        curve = ToneCurve.Film,
    ),
}
