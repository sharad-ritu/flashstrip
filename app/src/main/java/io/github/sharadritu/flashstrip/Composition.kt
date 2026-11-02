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

data class Composition(
    val width: Int,
    val height: Int,
    val frames: List<PhotoRect>,
    val captionArea: PhotoRect? = null,
)

fun compositionFor(draft: Draft, edge: Int): Composition =
    when (draft.photos) {
        is PhotoSequence -> boothComposition(draft.options.layout, edge)
        is SinglePhoto -> photoComposition(edge, draft.options.ratio, draft.options.frame)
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
            PhotoRect(margin, width - margin, width - 2 * margin, (edge - width).toFloat()),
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
    val vertical = layout.orientation == BoothOrientation.Vertical
    val strip = layout.family == BoothFamily.Strip || layout.family == BoothFamily.Film
    val width =
        when {
            strip && vertical -> if (layout.isFilm) (edge * .36f).roundToInt() else edge / 3
            layout.family == BoothFamily.Postcard && vertical -> (edge * .8f).roundToInt()
            else -> edge
        }
    val height =
        when {
            strip && !vertical -> (edge * if (layout.isFilm) .36f else .30f).roundToInt()
            layout.family == BoothFamily.Postcard && !vertical -> (edge * .8f).roundToInt()
            else -> edge
        }
    val left: Float
    val top: Float
    val frames: List<PhotoRect>
    if (strip && vertical) {
        left = width * if (layout.isFilm) .13f else .075f
        top = width * if (layout.isFilm) .10f else .075f
        val gap = width * if (layout.isFilm) .10f else .08f
        val w = width - 2 * left
        val h = w * .75f
        frames = Pose.entries.map { PhotoRect(left, top + it.ordinal * (h + gap), w, h) }
    } else if (strip) {
        left = width * if (layout.isFilm) .045f else .035f
        top = width * if (layout.isFilm) .075f else .04f
        val gap = width * if (layout.isFilm) .03f else .04f
        val w = (width - 2 * left - 3 * gap) / 4
        frames = Pose.entries.map { PhotoRect(left + it.ordinal * (w + gap), top, w, w * .75f) }
    } else {
        left = width * .065f
        top = width * .065f
        val gap = width * .055f
        val w = (width - 2 * left - gap) / 2
        val footer = height * .115f
        val h = (height - top - footer - gap) / 2
        frames =
            Pose.entries.map {
                PhotoRect(
                    left + (it.ordinal % 2) * (w + gap),
                    top + (it.ordinal / 2) * (h + gap),
                    w,
                    h,
                )
            }
    }
    val bottom = frames.maxOf { it.bottom }
    val captionBottom = height - if (layout.isFilm && !vertical) width * .04f else 0f
    return Composition(
        width,
        height,
        frames,
        PhotoRect(width * .13f, bottom, width * .74f, captionBottom - bottom),
    )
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
