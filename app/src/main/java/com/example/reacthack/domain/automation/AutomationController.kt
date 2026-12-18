package com.example.reacthack.domain.automation

import com.example.reacthack.domain.detection.Detection
import com.example.reacthack.domain.metrics.PerformanceTracker
import com.example.reacthack.domain.metrics.REQUESTS_PER_BLOCK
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
    private val schedule: (deadlineNs: Long, finalRound: Boolean, action: (Long) -> Unit) -> Unit,
    private val paced: Boolean,
    private val dispatcher: GestureDispatcher,
) {
    companion object {
        const val TARGET_NS = 230_500_000L
        private const val MIN_WAIT_NS = 150_000_000L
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
    private val overhead = LongArray(REQUESTS_PER_BLOCK)
    private var overheadCount = 0

    // Predict scheduling and window-check cost from this block only. The median
    // limits the effect of an isolated slow wake-up on the final request.
    private fun predictedOverhead(): Long {
        if (overheadCount == 0) return 0L
        val sorted = overhead.copyOf(overheadCount).apply { sort() }
        return (sorted[(overheadCount - 1) / 2] + sorted[overheadCount / 2]) / 2
    }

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
        val budget =
            if (paced) {
                (tracker.nextRequestBudget(TARGET_NS) - predictedOverhead()).coerceIn(
                    MIN_WAIT_NS,
                    TARGET_NS + 40_000_000L,
                )
            } else 0L
        val deadline = result.received + budget
        schedule(deadline, paced && overheadCount == REQUESTS_PER_BLOCK - 1) { posted ->
            send(result, posted)
        }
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

    private fun send(hit: Detection.Hit, posted: Long) {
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
                            if (paced) {
                                overhead[overheadCount] = (sent - posted).coerceAtLeast(0L)
                                overheadCount = (overheadCount + 1) % REQUESTS_PER_BLOCK
                            }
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
