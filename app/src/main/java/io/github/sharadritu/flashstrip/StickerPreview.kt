package io.github.sharadritu.flashstrip

import android.graphics.Bitmap
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.hypot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class StickerImages(
    val bitmaps: Map<StickerDesign, Bitmap> = emptyMap(),
    val failed: Boolean = false,
)

@Composable
internal fun StickerPreview(
    bitmap: Bitmap,
    stickers: List<PlacedSticker>,
    renderer: PhotoRenderer,
    modifier: Modifier = Modifier,
    description: String = "Finished photo",
    editable: Boolean = false,
    selected: StickerId? = null,
    onSelect: (StickerId?) -> Unit = {},
    onTransform: (StickerId, StickerTransform) -> Unit = { _, _ -> },
    onTap: (() -> Unit)? = null,
) {
    val designs = stickers.map { it.design }.distinct()
    val assets by
        produceState(StickerImages(), designs, renderer) {
            value =
                withContext(Dispatchers.IO) {
                    val images = mutableMapOf<StickerDesign, Bitmap>()
                    var failed = false
                    designs.forEach { design ->
                        try {
                            images[design] = renderer.stickerBitmap(design)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            failed = true
                        }
                    }
                    StickerImages(images, failed)
                }
        }
    var optimistic by remember { mutableStateOf<Pair<StickerId, StickerTransform>?>(null) }
    val latestStickers by rememberUpdatedState(stickers)
    val latestImages by rememberUpdatedState(assets.bitmaps)
    val latestSelected by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    val transform by rememberUpdatedState(onTransform)
    val touchRadius = with(LocalDensity.current) { 24.dp.toPx() }
    val outline = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Cherry.toArgb()
            style = Paint.Style.STROKE
        }
    }
    val handle = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    }
    val photoPaint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
    val interaction =
        if (!editable) {
            if (onTap == null) Modifier else Modifier.clickable { onTap() }
        } else
            Modifier.pointerInput(bitmap.width, bitmap.height, touchRadius) {
                try {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val w = bitmap.width.toFloat()
                        val h = bitmap.height.toFloat()
                        val viewport =
                            fittedPhoto(w, h, size.width.toFloat(), size.height.toFloat())
                        val scale = viewport.width / w
                        fun imagePoint(offset: Offset) =
                            StickerPoint(
                                (offset.x - viewport.left) / scale,
                                (offset.y - viewport.top) / scale,
                            )
                        val point = imagePoint(down.position)
                        val active = latestStickers.firstOrNull { it.id == latestSelected }
                        val activeArt = active?.let { latestImages[it.design] }
                        val handlePoint =
                            if (active != null && activeArt != null) {
                                val bounds =
                                    stickerBounds(
                                        active,
                                        w,
                                        h,
                                        activeArt.width.toFloat() / activeArt.height,
                                    )
                                val relative =
                                    rotatePoint(
                                        StickerPoint(bounds.width / 2, bounds.height / 2),
                                        active.transform.rotation,
                                    )
                                StickerPoint(
                                    active.transform.x * w + relative.x,
                                    active.transform.y * h + relative.y,
                                )
                            } else null
                        val resizing =
                            handlePoint != null &&
                                hypot(point.x - handlePoint.x, point.y - handlePoint.y) <=
                                    touchRadius / scale
                        val hit =
                            if (resizing) active
                            else
                                latestStickers.asReversed().firstOrNull { sticker ->
                                    latestImages[sticker.design]?.let {
                                        stickerContains(
                                            sticker,
                                            point,
                                            w,
                                            h,
                                            it.width.toFloat() / it.height,
                                            8f / scale,
                                        )
                                    } ?: false
                                }
                        if (hit == null) {
                            select(null)
                            return@awaitEachGesture
                        }
                        select(hit.id)
                        var pose = hit.transform
                        var previous = point
                        do {
                            val event = awaitPointerEvent()
                            var next: StickerTransform? = null
                            if (resizing) {
                                event.changes
                                    .firstOrNull { it.id == down.id && it.pressed }
                                    ?.let { change ->
                                        val current = imagePoint(change.position)
                                        val center = StickerPoint(pose.x * w, pose.y * h)
                                        val oldDistance =
                                            hypot(previous.x - center.x, previous.y - center.y)
                                        val newDistance =
                                            hypot(current.x - center.x, current.y - center.y)
                                        if (oldDistance > 1f && newDistance > 1f) {
                                            val angle =
                                                Math.toDegrees(
                                                        (atan2(
                                                                current.y - center.y,
                                                                current.x - center.x,
                                                            ) -
                                                                atan2(
                                                                    previous.y - center.y,
                                                                    previous.x - center.x,
                                                                ))
                                                            .toDouble(),
                                                    )
                                                    .toFloat()
                                            next =
                                                pose.gesture(
                                                    w,
                                                    h,
                                                    center,
                                                    StickerPoint(0f, 0f),
                                                    newDistance / oldDistance,
                                                    angle,
                                                )
                                        }
                                        previous = current
                                    }
                            } else {
                                val pivot = event.calculateCentroid(useCurrent = false)
                                val pan = event.calculatePan()
                                val zoom = event.calculateZoom()
                                val angle = event.calculateRotation()
                                if (
                                    pivot.x.isFinite() &&
                                        pivot.y.isFinite() &&
                                        pan.x.isFinite() &&
                                        pan.y.isFinite() &&
                                        zoom.isFinite() &&
                                        zoom > 0f &&
                                        angle.isFinite() &&
                                        (pan != Offset.Zero || zoom != 1f || angle != 0f)
                                ) {
                                    next =
                                        pose.gesture(
                                            w,
                                            h,
                                            imagePoint(pivot),
                                            StickerPoint(pan.x / scale, pan.y / scale),
                                            zoom,
                                            angle,
                                        )
                                }
                            }
                            next?.let {
                                pose = it
                                optimistic = hit.id to it
                                transform(hit.id, it)
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        } while (event.changes.any { it.pressed })
                        optimistic = null
                    }
                } finally {
                    optimistic = null
                }
            }
    Box(modifier.clipToBounds()) {
        Canvas(
            Modifier.fillMaxSize().then(interaction).semantics { contentDescription = description },
        ) {
            val w = bitmap.width.toFloat()
            val h = bitmap.height.toFloat()
            val viewport = fittedPhoto(w, h, size.width, size.height)
            val scale = viewport.width / w
            val canvas = drawContext.canvas.nativeCanvas
            val visible = stickers.map { sticker ->
                optimistic
                    ?.takeIf { it.first == sticker.id }
                    ?.let { sticker.copy(transform = it.second) } ?: sticker
            }
            canvas.save()
            canvas.clipRect(viewport.left, viewport.top, viewport.right, viewport.bottom)
            canvas.translate(viewport.left, viewport.top)
            canvas.scale(scale, scale)
            canvas.drawBitmap(bitmap, 0f, 0f, photoPaint)
            visible.forEach { sticker ->
                assets.bitmaps[sticker.design]?.let { drawStickerBitmap(canvas, it, sticker, w, h) }
            }
            canvas.restore()
            if (editable)
                visible
                    .firstOrNull { it.id == selected }
                    ?.let { sticker ->
                        assets.bitmaps[sticker.design]?.let { art ->
                            val bounds =
                                stickerBounds(sticker, w, h, art.width.toFloat() / art.height)
                            canvas.save()
                            canvas.translate(viewport.left, viewport.top)
                            canvas.scale(scale, scale)
                            canvas.rotate(
                                sticker.transform.rotation,
                                sticker.transform.x * w,
                                sticker.transform.y * h,
                            )
                            outline.strokeWidth = 1.5.dp.toPx() / scale
                            outline.pathEffect =
                                DashPathEffect(
                                    floatArrayOf(6.dp.toPx() / scale, 4.dp.toPx() / scale),
                                    0f,
                                )
                            canvas.drawRect(
                                RectF(bounds.left, bounds.top, bounds.right, bounds.bottom),
                                outline,
                            )
                            outline.pathEffect = null
                            val radius = 12.dp.toPx() / scale
                            canvas.drawCircle(bounds.right, bounds.bottom, radius, handle)
                            canvas.drawCircle(bounds.right, bounds.bottom, radius, outline)
                            val d = radius * .43f
                            canvas.drawLine(
                                bounds.right - d,
                                bounds.bottom + d,
                                bounds.right + d,
                                bounds.bottom - d,
                                outline,
                            )
                            canvas.drawLine(
                                bounds.right + d,
                                bounds.bottom - d,
                                bounds.right + d,
                                bounds.bottom,
                                outline,
                            )
                            canvas.drawLine(
                                bounds.right + d,
                                bounds.bottom - d,
                                bounds.right,
                                bounds.bottom - d,
                                outline,
                            )
                            canvas.restore()
                        }
                    }
        }
        if (assets.failed)
            Text(
                "A sticker couldn't load. Remove it and try adding it again.",
                Modifier.align(Alignment.BottomCenter).padding(12.dp),
                color = Cherry,
                style = MaterialTheme.typography.bodySmall,
            )
    }
}
