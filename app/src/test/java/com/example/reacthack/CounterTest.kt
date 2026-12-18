package com.example.reacthack

import com.example.reacthack.data.capture.clearOfGrid
import com.example.reacthack.data.capture.counterText
import com.example.reacthack.domain.detection.Detection
import com.example.reacthack.domain.metrics.PerformanceTracker
import com.example.reacthack.domain.model.Config
import com.example.reacthack.domain.model.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CounterTest {
    private val config = Config()
    private val areas = config.regions(540, 1200)
    private val hit = Detection.Hit(areas[4], 1f, 0L)
    private val tracker = PerformanceTracker(0)

    @Test
    fun oneDetectionPerAppearanceAcrossSnapshots() {
        fun frame(result: Detection?) = tracker.frame(result, 1, 2, 3)
        repeat(50) { frame(hit) }
        assertEquals(1L, tracker.snapshot(100).detections)
        frame(Detection.Unknown)
        frame(null)
        frame(hit)
        assertEquals(1L, tracker.snapshot(200).detections)
        frame(Detection.Inactive)
        frame(hit)
        frame(hit.copy(region = areas[6]))
        val s = tracker.snapshot(300)
        assertEquals(3L, s.detections)
        assertEquals(0, s.completed)
        assertTrue(s.counterText(Mode.Observe).contains("Región 7"))
        assertTrue(s.counterText(Mode.Auto, true).contains("Esperando app"))
    }

    @Test
    fun cancelledAndRejectedAreNotCountedAsClicks() {
        tracker.request(1)
        tracker.complete(2, true)
        tracker.request(1)
        tracker.complete(2, false)
        tracker.request(1)
        tracker.rejected()
        val s = tracker.snapshot(10)
        assertTrue(s.counterText(Mode.Auto).contains("Envíos 3 · Clics 1"))
    }

    @Test
    fun overlayMustFitOnScreenAndOutsideGrid() {
        assertTrue(clearOfGrid(config, 1080, 2400, 50, 90, 980, 160))
        assertTrue(clearOfGrid(config, 1080, 2400, 50, 1900, 980, 160))
        assertFalse(clearOfGrid(config, 1080, 2400, 50, 600, 980, 160))
        assertFalse(clearOfGrid(config, 1080, 2400, 50, 2300, 980, 160))
        assertFalse(clearOfGrid(config.copy(top = 0, height = 100), 1080, 2400, 50, 30, 980, 160))
    }
}
