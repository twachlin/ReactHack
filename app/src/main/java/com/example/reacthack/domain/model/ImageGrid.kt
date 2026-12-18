package com.example.reacthack.domain.model

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

fun matchesPortraitScreen(
    imageWidth: Int,
    imageHeight: Int,
    screenWidth: Int,
    screenHeight: Int,
): Boolean {
    if (
        imageWidth <= 0 ||
            screenWidth <= 0 ||
            imageWidth >= imageHeight ||
            screenWidth >= screenHeight
    )
        return false
    val ratio = imageWidth.toDouble() * screenHeight / (imageHeight.toDouble() * screenWidth)
    return abs(ratio - 1.0) <= .01
}

/** Two center points, not the outer edges of the grid. */
fun Config.gridFromImage(first: Center, last: Center): Config? {
    if ((columns > 1 && last.x <= first.x) || (rows > 1 && last.y <= first.y)) return null
    val dx = if (columns > 1) (last.x - first.x) / (columns - 1) else 0f
    val dy = if (rows > 1) (last.y - first.y) / (rows - 1) else 0f
    return withImagePoints(
        List(rows * columns) { i ->
            Center(first.x + (i % columns) * dx, first.y + (i / columns) * dy)
        }
    )
}

fun Config.moveImagePoint(index: Int, center: Center): Config =
    withImagePoints(List(rows * columns) { if (it == index) center else this.center(it) })

private fun Config.withImagePoints(points: List<Center>): Config {
    // The envelope is rounded outwards for the percentage controls. Touch coordinates
    // stay at the original subpixel precision, independent of the envelope.
    fun bounds(low: Float, high: Float, count: Int, previous: Int): IntRange {
        if (count == 1) {
            val span = maxOf(previous, ceil((high - low) * 100).toInt() + 4).coerceAtMost(100)
            val start = ((low + high) * 50 - span / 2f).roundToInt().coerceIn(0, 100 - span)
            return start..start + span
        }
        val margin = (high - low) / (2 * (count - 1))
        val start = floor((low - margin) * 100).toInt().coerceIn(0, 95)
        val end = ceil((high + margin) * 100).toInt().coerceIn(start + 5, 100)
        return start..end
    }
    val x = bounds(points.minOf { it.x }, points.maxOf { it.x }, columns, width)
    val y = bounds(points.minOf { it.y }, points.maxOf { it.y }, rows, height)
    return copy(
        left = x.first,
        top = y.first,
        width = x.last - x.first,
        height = y.last - y.first,
        centers = points.indices.associateWith { points[it] },
        calibrated = false,
    )
}
