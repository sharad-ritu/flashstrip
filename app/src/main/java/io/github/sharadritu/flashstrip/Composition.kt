package io.github.sharadritu.flashstrip

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class PhotoRect(val left: Float, val top: Float, val width: Float, val height: Float) {
    val right
        get() = left + width

    val bottom
        get() = top + height
}

data class Composition(val width: Int, val height: Int, val frames: List<PhotoRect>)

fun compositionFor(draft: Draft, edge: Int): Composition =
    when (draft.photos) {
        is PhotoSequence -> boothComposition(draft.options.layout, edge)
        is SinglePhoto,
        is DoubleExposure -> photoComposition(edge, draft.options.ratio, draft.options.frame)
    }

fun photoComposition(
    edge: Int,
    ratio: PhotoRatio = PhotoRatio.Portrait,
    frame: PhotoFrame = PhotoFrame.None,
): Composition {
    if (frame == PhotoFrame.Instant) {
        val width = (edge * .8f).roundToInt()
        val margin = width * .055f
        return Composition(
            width,
            edge,
            listOf(PhotoRect(margin, margin, width - 2 * margin, width - 2 * margin)),
        )
    }
    val imageWidth = if (ratio.ratio > 1) edge.toFloat() else edge * ratio.ratio
    val imageHeight = if (ratio.ratio > 1) edge / ratio.ratio else edge.toFloat()
    val border = if (frame == PhotoFrame.Print) min(imageWidth, imageHeight) * .045f else 0f
    val scale = edge / max(imageWidth + 2 * border, imageHeight + 2 * border)
    return Composition(
        ((imageWidth + 2 * border) * scale).roundToInt(),
        ((imageHeight + 2 * border) * scale).roundToInt(),
        listOf(PhotoRect(border * scale, border * scale, imageWidth * scale, imageHeight * scale)),
    )
}

fun boothComposition(layout: BoothLayout, edge: Int): Composition {
    val width =
        when (layout) {
            BoothLayout.Strip -> edge / 3
            BoothLayout.Postcard -> (edge * .8f).roundToInt()
            else -> edge
        }
    val height = if (layout == BoothLayout.FilmStrip) (edge * .36f).roundToInt() else edge
    val margin = width * if (layout == BoothLayout.Postcard) .075f else .045f
    val gap = width * .022f
    val frames =
        when (layout) {
            BoothLayout.Strip -> {
                val w = width - 2 * margin
                val h = w * .75f
                Pose.entries.map { PhotoRect(margin, margin + it.ordinal * (h + gap), w, h) }
            }
            BoothLayout.Grid,
            BoothLayout.Postcard -> {
                val w = (width - 2 * margin - gap) / 2
                val h =
                    if (layout == BoothLayout.Postcard) w * 1.12f
                    else (height - margin - height * .1f - gap) / 2
                Pose.entries.map {
                    PhotoRect(
                        margin + (it.ordinal % 2) * (w + gap),
                        margin + (it.ordinal / 2) * (h + gap),
                        w,
                        h,
                    )
                }
            }
            BoothLayout.FilmStrip -> {
                val w = (width - 2 * margin - 3 * gap) / 4
                Pose.entries.map {
                    PhotoRect(margin + it.ordinal * (w + gap), width * .055f, w, w * .75f)
                }
            }
        }
    return Composition(width, height, frames)
}

/** Center crop expressed in source-image coordinates. */
fun centerCrop(sourceWidth: Int, sourceHeight: Int, target: PhotoRect): PhotoRect {
    val targetRatio = target.width / target.height
    return if (sourceWidth.toFloat() / sourceHeight > targetRatio) {
        val width = sourceHeight * targetRatio
        PhotoRect((sourceWidth - width) / 2, 0f, width, sourceHeight.toFloat())
    } else {
        val height = sourceWidth / targetRatio
        PhotoRect(0f, (sourceHeight - height) / 2, sourceWidth.toFloat(), height)
    }
}
