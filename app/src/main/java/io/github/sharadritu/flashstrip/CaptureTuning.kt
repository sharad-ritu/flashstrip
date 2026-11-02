package io.github.sharadritu.flashstrip

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class CaptureResolution(val width: Int, val height: Int)

/** Photo keeps native maximum detail; booth budgets include the controller's viewport crop. */
fun captureResolution(
    booth: Boolean,
    minimumViewfinderAspect: Float = 9f / 16,
): CaptureResolution? {
    if (!booth) return null
    require(minimumViewfinderAspect.isFinite() && minimumViewfinderAspect > 0)
    val edge = ExportSize.entries.maxOf { it.longEdge }
    val required =
        BoothLayout.entries.maxOf { layout ->
            boothComposition(layout, edge).frames.maxOf { max(it.width, it.height) }
        }
    val cropAspect = min(.75f, minimumViewfinderAspect)
    val longEdge = ceil(required / cropAspect * 1.1f / 64).toInt() * 64
    return CaptureResolution(longEdge, longEdge * 3 / 4)
}

fun reviewPreviewEdge(draft: Draft, availableWidth: Int, availableHeight: Int): Int {
    if (availableWidth <= 0 || availableHeight <= 0) return 0
    val composition = compositionFor(draft, 1000)
    val viewport =
        fittedPhoto(
            composition.width.toFloat(),
            composition.height.toFloat(),
            availableWidth.toFloat(),
            availableHeight.toFloat(),
        )
    return max(viewport.width, viewport.height).roundToInt().coerceIn(480, 960)
}
