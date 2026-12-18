package com.example.reacthack

import com.example.reacthack.domain.automation.AutomationController
import com.example.reacthack.domain.automation.Dispatch
import com.example.reacthack.domain.detection.Detection
import com.example.reacthack.domain.metrics.PerformanceTracker
import com.example.reacthack.domain.model.Config
import com.example.reacthack.domain.model.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LatencyTest {
    private val regions = Config().regions(540, 1200)
    private var now = 0L
    private val tracker = PerformanceTracker(0)
    private val queue = ArrayDeque<Pair<Long, () -> Unit>>()
    private val sent = mutableListOf<Int>()
    private val controller =
        AutomationController(
            Mode.Auto,
            tracker,
            { now },
            { delay, action -> queue.add(now + delay * 1_000_000 to action) },
            paced = true,
        ) { hit, valid, done ->
            now += 1_800_000 // window verification
            if (valid()) {
                sent.add(hit.region.id)
                now += 40_000_000
                done(true)
                Dispatch.Accepted
            } else Dispatch.Stale
        }

    private fun frame(id: Int = 0) {
        val received = now
        now += 2_000_000
        controller.accept(Detection.Hit(regions[id], 1f, received))
    }

    private fun runNext(jitter: Long = 0) {
        val (deadline, action) = queue.removeFirst()
        now = maxOf(now, deadline + jitter)
        action()
    }

    @Test
    fun compensatesProcessingSchedulingAndWindowChecks() {
        repeat(100) { i ->
            frame()
            repeat(5) {
                now += 16_000_000
                frame()
            }
            assertEquals(1, queue.size)
            runNext(if (i % 12 == 0) 8_000_000L else 600_000L)
            controller.accept(Detection.Inactive)
        }
        val samples = requireNotNull(tracker.snapshot(now).toRequest)
        assertEquals(100, samples.count)
        assertTrue(samples.mean in 230.0..231.0)
    }

    @Test
    fun previousTimerCannotSendAfterRegionChangesOrDisappears() {
        frame()
        now += 100_000_000
        frame(1)
        runNext()
        assertTrue(sent.isEmpty())
        runNext()
        assertEquals(listOf(1), sent)
        controller.accept(Detection.Inactive)
        frame()
        controller.accept(Detection.Inactive)
        runNext()
        assertEquals(1, sent.size)
    }

    @Test
    fun uncertaintyStopAndExcessiveLagPreventLateTaps() {
        frame()
        controller.accept(Detection.Unknown)
        runNext()
        frame()
        runNext(100_000_000)
        frame()
        controller.cancelQueued()
        runNext()
        frame()
        controller.stop()
        runNext()
        assertTrue(sent.isEmpty())
    }
}
