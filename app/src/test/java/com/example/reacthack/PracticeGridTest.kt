package com.example.reacthack

import com.example.reacthack.domain.detection.ColorDetectionStrategy
import com.example.reacthack.domain.detection.Detection
import com.example.reacthack.domain.model.Center
import com.example.reacthack.domain.model.Config
import java.nio.ByteBuffer
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeGridTest {
    private val xs = listOf(177, 360, 543)
    private val ys = listOf(802, 984, 1167)

    @Test
    fun normalizedCentersMatchScreenAndDownscaledFrames() {
        val config =
            Config(
                    target = "org.example.test",
                    calibrated = true,
                    color = 0x12eed0,
                    centers = mapOf(0 to Center(.5f, .5f)),
                    scale = 50,
                )
                .lowerPracticeGrid()
        assertEquals("org.example.test", config.target)
        assertEquals(0x12eed0, config.color)
        assertEquals(50, config.scale)
        assertFalse(config.calibrated)
        for (scale in listOf(25, 50, 75, 100)) {
            val regions = config.regions(1440 * scale / 100, 3120 * scale / 100)
            assertEquals(9, regions.size)
            regions.forEach { area ->
                val x = xs[area.id % 3] * 2
                val y = ys[area.id / 3] * 2
                assertEquals(x.toFloat(), area.center.x * 1440, .01f)
                assertEquals(y.toFloat(), area.center.y * 3120, .01f)
                assertTrue(abs(x * scale / 100f - area.x) <= 1)
                assertTrue(abs(y * scale / 100f - area.y) <= 1)
            }
        }
    }

    @Test
    fun inactiveBlueGrayAndOneSyntheticTargetAtEachMeasuredCenter() {
        val c = Config().lowerPracticeGrid()
        val detector = ColorDetectionStrategy(c, c.regions(720, 1560))
        val stride = 720 * 4 + 12
        val pixels = ByteBuffer.allocate(stride * 1560)
        fun detect() = detector.detect(pixels, stride, 4, 100)
        fun fill(i: Int, color: Int) {
            val x = xs[i % 3]
            val y = ys[i / 3]
            for (j in y - 40 until y + 40) for (k in x - 40 until x + 40) pixels.putInt(
                j * stride + k * 4,
                (color shl 8) or 255,
            )
        }
        repeat(9) { fill(it, 0x2d3647) }
        assertEquals(Detection.Inactive, detect())
        repeat(9) { id ->
            fill(id, c.color)
            assertEquals(id, (detect() as Detection.Hit).region.id)
            fill(id, 0x2d3647)
            assertEquals(Detection.Inactive, detect())
        }
    }
}
