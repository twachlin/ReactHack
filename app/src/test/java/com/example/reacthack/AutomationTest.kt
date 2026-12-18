package com.example.reacthack

import com.example.reacthack.domain.automation.AutomationController
import com.example.reacthack.domain.automation.Dispatch
import com.example.reacthack.domain.detection.Detection
import com.example.reacthack.domain.metrics.PerformanceTracker
import com.example.reacthack.domain.metrics.Samples
import com.example.reacthack.domain.model.Config
import com.example.reacthack.domain.model.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationTest {
    private val hit = Detection.Hit(Config().regions(540, 1200)[4], 1f, 0L)
    private val tracker = PerformanceTracker(0)
    private var sent = 0
    private var now = 0L
    private lateinit var callback: (Boolean) -> Unit

    private fun make(
        mode: Mode = Mode.Auto,
        result: Dispatch = Dispatch.Accepted,
        post: (() -> Unit) -> Unit = { it() },
    ) =
        AutomationController(
            mode,
            tracker,
            { now },
            { _, _, action -> post { action(now) } },
            paced = false,
        ) { _, valid, done ->
            if (result != Dispatch.Blocked && valid()) {
                sent++
                callback = done
            }
            result
        }

    @Test
    fun onePerActivation() {
        val controller = make()
        controller.accept(hit)
        controller.accept(hit)
        controller.accept(Detection.Inactive)
        controller.accept(hit)
        assertEquals(1, sent)
        callback(true)
        controller.accept(Detection.Unknown)
        controller.accept(hit)
        assertEquals(1, sent)
        controller.accept(Detection.Inactive)
        controller.accept(hit)
        callback(false)
        controller.accept(hit)
        assertEquals(2, sent)
        val stats = tracker.snapshot(1000)
        assertEquals(1, stats.completed)
        assertEquals(1, stats.cancelled)
    }

    @Test
    fun grayOnPressBeforeGestureCompletionRearmsNextRound() {
        val controller = make()
        controller.accept(hit)
        controller.accept(Detection.Inactive)
        callback(true)
        controller.accept(hit)
        controller.accept(hit)
        assertEquals(2, sent)
    }

    @Test
    fun passiveModesNeverDispatch() {
        make(Mode.Observe).accept(hit)
        make(Mode.Benchmark).accept(hit)
        assertEquals(0, sent)
    }

    @Test
    fun stopOrStaleBeforeMainThread() {
        lateinit var run: () -> Unit
        val controller = make { run = it }
        controller.accept(hit)
        controller.stop()
        run()
        val other = make { run = it }
        other.accept(hit)
        now = 200_000_000
        run()
        assertEquals(0, sent)
    }

    @Test
    fun rejectedAndBlockedAreDifferent() {
        val denied = make(result = Dispatch.Rejected)
        denied.accept(hit)
        denied.accept(hit)
        make(result = Dispatch.Blocked).accept(hit)
        val stats = tracker.snapshot(10)
        assertEquals(1, stats.requested)
        assertEquals(1, stats.blocked)
        assertEquals(1, stats.rejected)
    }

    @Test
    fun nearestRankAndWindow() {
        val samples = Samples()
        assertNull(samples.summary())
        for (n in 1..100) samples.add(n * 1_000_000L)
        val summary = requireNotNull(samples.summary())
        assertEquals(50.0, summary.p50, 0.0)
        assertEquals(95.0, summary.p95, 0.0)
        assertEquals(99.0, summary.p99, 0.0)
        repeat(1024) { samples.add(200_000_000) }
        assertTrue(samples.summary()!!.min == 200.0)
    }
}
