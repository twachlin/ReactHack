package com.example.reacthack.domain.automation

import com.example.reacthack.domain.detection.Detection
import com.example.reacthack.domain.metrics.PerformanceTracker
import com.example.reacthack.domain.model.Mode

enum class Dispatch {
    Blocked,
    LabHidden,
    TargetMismatch,
    Obstructed,
    Outside,
    Stale,
    Rejected,
    Accepted,
}

fun interface GestureDispatcher {
    fun tap(hit: Detection.Hit, valid: () -> Boolean, complete: (Boolean) -> Unit): Dispatch
}

class AutomationController(
    private val mode: Mode,
    private val tracker: PerformanceTracker,
    private val clock: () -> Long,
    private val schedule: (delayMs: Long, action: () -> Unit) -> Unit,
    private val paced: Boolean,
    private val dispatcher: GestureDispatcher,
) {
    companion object {
        const val TARGET_NS = 230_500_000L
        private const val MAX_ADJUSTMENT_NS = 20_000_000L
    }

    private enum class State {
        Ready,
        Queued,
        Pending,
        WaitForGray,
        Stopped,
    }

    private var state = State.Ready
    private var queued: Detection.Hit? = null
    private var clearedDuringGesture = false
    private var timingError = 0L

    @Synchronized
    fun stop() {
        queued = null
        state = State.Stopped
    }

    @Synchronized
    fun cancelQueued() {
        if (state != State.Queued) return
        queued = null
        state = State.Ready
        tracker.blocked(Dispatch.Stale)
    }

    @Synchronized
    fun accept(result: Detection) {
        if (mode != Mode.Auto || state == State.Stopped) return
        if (state == State.Queued) {
            // Keep the timestamp of the first matching frame, even if many more arrive.
            if (result is Detection.Hit && queued?.region?.id == result.region.id) return
            cancelQueued()
        }
        // The board can turn gray on ACTION_DOWN, before Android confirms ACTION_UP.
        if (state == State.Pending) clearedDuringGesture = result == Detection.Inactive
        if (state == State.WaitForGray && result == Detection.Inactive) state = State.Ready
        if (state != State.Ready || result !is Detection.Hit) return
        clearedDuringGesture = false
        state = State.Queued
        queued = result
        // Compensate for detection, main-thread scheduling and window checks. Bound any
        // single correction so one slow gesture cannot trigger an immediate follow-up.
        val budget =
            if (paced) TARGET_NS - timingError.coerceIn(-MAX_ADJUSTMENT_NS, MAX_ADJUSTMENT_NS)
            else 0L
        val remaining = (budget - (clock() - result.received)).coerceAtLeast(0L)
        schedule((remaining + 500_000L) / 1_000_000L) { send(result) }
    }

    @Synchronized
    private fun valid(hit: Detection.Hit): Boolean {
        if (state != State.Queued || queued !== hit) return false
        val age = clock() - hit.received
        val limit = if (paced) TARGET_NS + 50_000_000L else 150_000_000L
        if (age in 0..limit) return true
        cancelQueued()
        return false
    }

    private fun send(hit: Detection.Hit) {
        if (!valid(hit)) return
        var sent = 0L
        val outcome =
            dispatcher.tap(
                hit,
                {
                    synchronized(this) {
                        if (!valid(hit)) false
                        else {
                            state = State.Pending
                            queued = null
                            sent = clock()
                            val elapsed = sent - hit.received
                            if (paced)
                                timingError =
                                    (timingError + elapsed - TARGET_NS).coerceIn(
                                        -100_000_000L,
                                        100_000_000L,
                                    )
                            tracker.request(elapsed)
                            true
                        }
                    }
                },
            ) { success ->
                tracker.complete(clock() - sent, success)
                finish()
            }
        when (outcome) {
            Dispatch.Accepted -> Unit
            Dispatch.Rejected -> {
                tracker.rejected()
                finish()
            }
            else ->
                synchronized(this) {
                    if (queued === hit) {
                        queued = null
                        tracker.blocked(outcome)
                        finish()
                    }
                }
        }
    }

    @Synchronized
    private fun finish() {
        if (state != State.Stopped)
            state = if (clearedDuringGesture) State.Ready else State.WaitForGray
    }
}
