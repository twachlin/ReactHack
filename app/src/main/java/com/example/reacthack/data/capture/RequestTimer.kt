package com.example.reacthack.data.capture

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Wait off the UI thread without rounding the remaining interval to whole milliseconds. */
internal class RequestTimer : AutoCloseable {
    private val main = Handler(Looper.getMainLooper())
    private val timer =
        Executors.newSingleThreadScheduledExecutor { task -> Thread(task, "RequestTimer") }

    fun schedule(deadlineNs: Long, finalRound: Boolean, action: (Long) -> Unit) {
        fun enqueue() {
            val posted = SystemClock.elapsedRealtimeNanos()
            main.post { action(posted) }
        }
        val remaining = deadlineNs - SystemClock.elapsedRealtimeNanos()
        if (remaining <= 0L) {
            enqueue()
            return
        }
        // Only the last request cannot be corrected by a later one. Allow up to 5 ms
        // of cooperative fine timing on the worker to absorb variable wake-up delays.
        val lead = if (finalRound) 5_000_000L else 0L
        timer.schedule(
            Runnable {
                while (finalRound && SystemClock.elapsedRealtimeNanos() < deadlineNs) {
                    if (Thread.currentThread().isInterrupted) return@Runnable
                    Thread.yield()
                }
                enqueue()
            },
            (remaining - lead).coerceAtLeast(0L),
            TimeUnit.NANOSECONDS,
        )
    }

    override fun close() {
        timer.shutdownNow()
        main.removeCallbacksAndMessages(null)
    }
}
