package com.example.reacthack

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.example.reacthack.domain.automation.AutomationController
import com.example.reacthack.domain.automation.Dispatch
import com.example.reacthack.domain.detection.Detection
import com.example.reacthack.domain.metrics.PerformanceTracker
import com.example.reacthack.domain.model.Config
import com.example.reacthack.domain.model.Mode
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LatencyIntegrationTest {
    @Test
    fun realMainThreadWithSyntheticRequests() {
        val handler = Handler(Looper.getMainLooper())
        val region = Config().regions(540, 1200)[4]
        val tracker = PerformanceTracker(SystemClock.elapsedRealtimeNanos())
        val count = 40
        val sent = CountDownLatch(count)
        lateinit var controller: AutomationController
        fun activate() {
            controller.accept(Detection.Inactive)
            controller.accept(Detection.Hit(region, 1f, SystemClock.elapsedRealtimeNanos()))
        }
        controller =
            AutomationController(
                Mode.Auto,
                tracker,
                SystemClock::elapsedRealtimeNanos,
                { delay, action -> handler.postDelayed({ action() }, delay) },
                paced = true,
            ) { _, valid, done ->
                if (valid()) {
                    done(true)
                    sent.countDown()
                    if (sent.count > 0) handler.post { activate() }
                    Dispatch.Accepted
                } else Dispatch.Stale
            }
        activate()
        try {
            assertTrue(sent.await(15, TimeUnit.SECONDS))
            val summary =
                requireNotNull(tracker.snapshot(SystemClock.elapsedRealtimeNanos()).toRequest)
            Log.i("ReactHackTiming", "Solicitudes simuladas $summary")
            assertEquals(count, summary.count)
            // Allow ordinary device scheduling noise. Exact compensation is tested with a fake
            // clock.
            assertEquals(230.5, summary.mean, 3.0)
        } finally {
            controller.stop()
        }
    }
}
