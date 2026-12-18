package com.example.reacthack.domain.detection

import com.example.reacthack.domain.model.Config
import com.example.reacthack.domain.model.Region
import java.nio.ByteBuffer
import kotlin.math.abs

sealed interface Detection {
    data object Inactive : Detection

    data object Unknown : Detection

    data class Hit(val region: Region, val confidence: Float, val received: Long) : Detection
}

fun interface DetectionStrategy {
    fun detect(bytes: ByteBuffer, rowStride: Int, pixelStride: Int, received: Long): Detection
}

class FrameProcessor(
    config: Config,
    w: Int,
    h: Int,
    private val strategy: DetectionStrategy = ColorDetectionStrategy(config, config.regions(w, h)),
) {
    private val interval = 1_000_000_000L / config.rate
    private var next = 0L

    fun process(bytes: ByteBuffer, row: Int, pixel: Int, now: Long): Detection? {
        if (now < next) return null
        next = now + interval
        return strategy.detect(bytes, row, pixel, now)
    }
}

class ColorDetectionStrategy(private val config: Config, private val regions: List<Region>) :
    DetectionStrategy {
    private val red = config.color shr 16
    private val green = (config.color shr 8) and 255
    private val blue = config.color and 255
    private val targetHue = hue(red, green, blue)

    private fun hue(r: Int, g: Int, b: Int): Float {
        val high = maxOf(r, g, b)
        val delta = high - minOf(r, g, b)
        if (delta == 0) return 0f
        val angle =
            when (high) {
                r -> (g - b).toFloat() / delta
                g -> 2 + (b - r).toFloat() / delta
                else -> 4 + (r - g).toFloat() / delta
            }
        return if (angle < 0) 360 + 60 * angle else 60 * angle
    }

    private fun matches(r: Int, g: Int, b: Int, high: Int): Boolean {
        if (
            high * 100 < config.brightness * 255 ||
                (high - minOf(r, g, b)) * 100 < config.saturation * high
        )
            return false
        if (!config.hsv)
            return maxOf(abs(red - r), abs(green - g), abs(blue - b)) <= config.tolerance
        val distance = abs(targetHue - hue(r, g, b))
        return minOf(distance, 360 - distance) <= config.tolerance
    }

    override fun detect(
        bytes: ByteBuffer,
        rowStride: Int,
        pixelStride: Int,
        received: Long,
    ): Detection {
        if (pixelStride < 3 || rowStride <= 0) return Detection.Unknown
        var hit: Detection.Hit? = null
        var inactive = true
        for (area in regions) {
            val last =
                (area.y + area.half - 1L) * rowStride + (area.x + area.half - 1L) * pixelStride + 2
            if (
                last >= bytes.remaining() || (area.x + area.half).toLong() * pixelStride > rowStride
            )
                return Detection.Unknown
            var count = 0
            var gray = 0
            for (y in area.y - area.half until area.y + area.half) {
                var offset = bytes.position() + y * rowStride + (area.x - area.half) * pixelStride
                repeat(2 * area.half) {
                    val r = bytes[offset].toInt() and 255
                    val g = bytes[offset + 1].toInt() and 255
                    val b = bytes[offset + 2].toInt() and 255
                    val high = maxOf(r, g, b)
                    if (matches(r, g, b, high)) count++
                    else if (high in 20..110 && high - minOf(r, g, b) <= 28) gray++
                    offset += pixelStride
                }
            }
            val total = 4 * area.half * area.half
            if (gray * 100 < total * 90) inactive = false
            if (count * 100 >= config.threshold * total) {
                if (hit != null) return Detection.Unknown
                hit = Detection.Hit(area, count.toFloat() / total, received)
            }
        }
        return hit ?: if (inactive) Detection.Inactive else Detection.Unknown
    }
}
