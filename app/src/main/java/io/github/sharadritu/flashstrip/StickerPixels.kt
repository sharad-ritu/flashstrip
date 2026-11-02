package io.github.sharadritu.flashstrip

internal class StickerPixels(val width: Int, val height: Int, val pixels: IntArray)

/** Extract a die-cut silhouette while discarding detached atlas/background flecks. */
internal fun stickerCutout(source: IntArray, width: Int, height: Int): StickerPixels {
    require(width > 0 && height > 0 && source.size == width * height)
    val labels = IntArray(source.size)
    val queue = IntArray(source.size)
    var component = 0
    var largest = 0
    var largestArea = 0
    for (start in source.indices) {
        if (labels[start] != 0 || source[start].ushr(24) < 128) continue
        component++
        var head = 0
        var tail = 1
        queue[0] = start
        labels[start] = component
        while (head < tail) {
            val pixel = queue[head++]
            val x = pixel % width
            val y = pixel / width
            fun visit(index: Int) {
                if (labels[index] == 0 && source[index].ushr(24) >= 128) {
                    labels[index] = component
                    queue[tail++] = index
                }
            }
            if (x > 0) visit(pixel - 1)
            if (x + 1 < width) visit(pixel + 1)
            if (y > 0) visit(pixel - width)
            if (y + 1 < height) visit(pixel + width)
        }
        if (tail > largestArea) {
            largestArea = tail
            largest = component
        }
    }
    require(largestArea > 0) { "Empty sticker artwork" }
    val pixels = IntArray(source.size)
    var left = width
    var top = height
    var right = -1
    var bottom = -1
    for (index in source.indices) {
        if (source[index].ushr(24) == 0) continue
        val x = index % width
        val y = index / width
        var keep = labels[index] == largest
        if (!keep) {
            for (dy in -1..1) for (dx in -1..1) {
                val nx = x + dx
                val ny = y + dy
                if (
                    nx in 0 until width &&
                        ny in 0 until height &&
                        labels[ny * width + nx] == largest
                )
                    keep = true
            }
        }
        if (keep) {
            pixels[index] = source[index]
            left = minOf(left, x)
            right = maxOf(right, x)
            top = minOf(top, y)
            bottom = maxOf(bottom, y)
        }
    }
    val w = right - left + 1
    val h = bottom - top + 1
    val cropped = IntArray(w * h)
    repeat(h) { row -> System.arraycopy(pixels, (top + row) * width + left, cropped, row * w, w) }
    return StickerPixels(w, h, cropped)
}
