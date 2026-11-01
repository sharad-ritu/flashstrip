package io.github.sharadritu.flashstrip

data class PhotoRect(val left: Float, val top: Float, val width: Float, val height: Float) {
    val right
        get() = left + width

    val bottom
        get() = top + height
}

data class Composition(val width: Int, val height: Int, val frames: List<PhotoRect>)

fun photoComposition(edge: Int) =
    Composition(
        (edge * .75f).toInt(),
        edge,
        listOf(PhotoRect(0f, 0f, (edge * .75f).toInt().toFloat(), edge.toFloat())),
    )

fun boothComposition(layout: BoothLayout, edge: Int): Composition {
    val width = if (layout == BoothLayout.Strip) edge / 3 else edge
    val margin = width * .045f
    val gap = width * .022f
    val frames =
        when (layout) {
            BoothLayout.Strip -> {
                val frameWidth = width - 2 * margin
                val frameHeight = frameWidth * .75f
                Pose.entries.map {
                    PhotoRect(
                        margin,
                        margin + it.ordinal * (frameHeight + gap),
                        frameWidth,
                        frameHeight,
                    )
                }
            }
            BoothLayout.Grid -> {
                val frameWidth = (width - 2 * margin - gap) / 2
                val frameHeight = (edge - margin - edge * .1f - gap) / 2
                Pose.entries.map {
                    PhotoRect(
                        margin + (it.ordinal % 2) * (frameWidth + gap),
                        margin + (it.ordinal / 2) * (frameHeight + gap),
                        frameWidth,
                        frameHeight,
                    )
                }
            }
        }
    return Composition(width, edge, frames)
}

/** Center crop expressed in source-image coordinates. */
fun centerCrop(sourceWidth: Int, sourceHeight: Int, target: PhotoRect): PhotoRect {
    val targetRatio = target.width / target.height
    val sourceRatio = sourceWidth.toFloat() / sourceHeight
    return if (sourceRatio > targetRatio) {
        val width = sourceHeight * targetRatio
        PhotoRect((sourceWidth - width) / 2, 0f, width, sourceHeight.toFloat())
    } else {
        val height = sourceWidth / targetRatio
        PhotoRect(0f, (sourceHeight - height) / 2, sourceWidth.toFloat(), height)
    }
}
