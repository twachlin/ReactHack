package com.example.reacthack

import com.example.reacthack.domain.detection.ColorDetectionStrategy
import com.example.reacthack.domain.detection.Detection
import com.example.reacthack.domain.detection.FrameProcessor
import com.example.reacthack.domain.model.Center
import com.example.reacthack.domain.model.Config
import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectionTest {
    private val config = Config()
    private val regions = config.regions(540, 1200)
    private val stride = 540 * 4 + 28
    private val buffer = ByteBuffer.wrap(ByteArray(stride * 1200) { 50 })

    private fun paint(id: Int, rgb: Int = config.color, percent: Int = 100) {
        val a = regions[id]
        var remaining = 4 * a.half * a.half * percent / 100
        for (y in a.y - a.half until a.y + a.half) for (x in a.x - a.half until a.x + a.half) {
            if (remaining-- == 0) return
            buffer.putInt(y * stride + x * 4, rgb shl 8)
        }
    }

    private fun read(c: Config = config) =
        ColorDetectionStrategy(c, regions).detect(buffer, stride, 4, 1L)

    @Test
    fun allPositionsAndAmbiguity() {
        assertEquals(Detection.Inactive, read())
        for (i in 0..8) {
            paint(i)
            for (hsv in listOf(true, false)) {
                val hit = read(config.copy(hsv = hsv)) as Detection.Hit
                assertEquals(i, hit.region.id)
                assertEquals(1f, hit.confidence)
            }
            paint(i, 0x303030)
        }
        paint(0)
        paint(1, percent = 75)
        assertEquals(Detection.Unknown, read())
        buffer.limit(22)
        assertEquals(Detection.Unknown, read())
    }

    @Test
    fun thresholdAndHueWrap() {
        paint(4, 0xff0004, 75)
        val c = config.copy(hsv = true, color = 0xff0400, tolerance = 3)
        assertEquals(.75f, (read(c) as Detection.Hit).confidence)
        assertEquals(Detection.Unknown, read(c.copy(threshold = 76)))
    }

    @Test
    fun coordinatesAndLimits() {
        assertEquals(270, regions[4].x)
        assertEquals(540, config.regions(1080, 2400)[4].x)
        assertTrue(
            runCatching { config.copy(centers = mapOf(0 to Center(0f, .5f))).regions(540, 1200) }
                .isFailure
        )
        val processor = FrameProcessor(config, 540, 1200)
        processor.process(buffer, stride, 4, 1)
        assertNull(processor.process(buffer, stride, 4, 2))
    }
}
