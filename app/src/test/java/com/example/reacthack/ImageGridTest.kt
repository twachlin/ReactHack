package com.example.reacthack

import com.example.reacthack.domain.model.Center
import com.example.reacthack.domain.model.Config
import com.example.reacthack.domain.model.gridFromImage
import com.example.reacthack.domain.model.matchesPortraitScreen
import com.example.reacthack.domain.model.moveImagePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageGridTest {
    private val first = Center(177 / 720f, 802 / 1560f)
    private val last = Center(543 / 720f, 1167 / 1560f)

    @Test
    fun fullPortraitOnly() {
        assertTrue(matchesPortraitScreen(720, 1560, 1440, 3120))
        assertTrue(matchesPortraitScreen(1181, 2560, 1440, 3120))
        assertFalse(matchesPortraitScreen(720, 1400, 1440, 3120))
        assertFalse(matchesPortraitScreen(1560, 720, 1440, 3120))
    }

    @Test
    fun measuredCentersScaleIndependentlyOfCaptureResolution() {
        val before =
            Config(
                scale = 50,
                color = 0x39f2aa,
                tolerance = 15,
                hsv = true,
                target = "org.example.test",
                calibrated = true,
            )
        val c = requireNotNull(before.gridFromImage(first, last))
        assertEquals(
            before.copy(
                left = c.left,
                top = c.top,
                width = c.width,
                height = c.height,
                centers = c.centers,
                calibrated = false,
            ),
            c,
        )
        val points = c.regions(720, 1560)
        for (i in 0..8) {
            val x = listOf(177, 360, 543)[i % 3]
            val y = listOf(802, 984, 1167)[i / 3]
            assertEquals(x.toFloat(), points[i].x.toFloat(), 1f)
            assertEquals(y.toFloat(), points[i].y.toFloat(), 1f)
            assertEquals(x * 2f, c.center(i).x * 1440, .01f)
            assertEquals(y * 2f, c.center(i).y * 3120, 1.01f)
        }
        val moved = c.moveImagePoint(4, Center(.47f, .62f))
        repeat(9) { if (it != 4) assertEquals(c.center(it), moved.center(it)) }
        assertEquals(Center(.47f, .62f), moved.center(4))
        assertTrue(runCatching { c.moveImagePoint(4, first).regions(720, 1560) }.isFailure)
    }

    @Test
    fun handlesSingleAxisAndRejectsReversedPoints() {
        assertNull(Config().gridFromImage(last, first))
        val vertical = requireNotNull(Config(columns = 1).gridFromImage(first, last))
        assertEquals(first.x, vertical.center(2).x)
        vertical.regions(720, 1560)
        val horizontal = requireNotNull(Config(rows = 1).gridFromImage(first, last))
        assertEquals(first.y, horizontal.center(2).y)
        horizontal.regions(720, 1560)
        Config(rows = 1, columns = 1).moveImagePoint(0, Center(.5f, .6f)).regions(720, 1560)
    }
}
