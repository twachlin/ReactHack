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
    private val post: (() -> Unit) -> Unit,
    private val dispatcher: GestureDispatcher,
) {
    private enum class State {
        Ready,
        Queued,
        Pending,
        WaitForGray,
        Stopped,
    }

    private var state = State.Ready
    private var current: Int? = null
    private var clearedDuringGesture = false

    @Synchronized
    fun stop() {
        state = State.Stopped
    }

    @Synchronized
    fun accept(result: Detection) {
        if (mode != Mode.Auto || state == State.Stopped) return
        current = (result as? Detection.Hit)?.region?.id
        // The board can turn gray on ACTION_DOWN, before Android confirms ACTION_UP.
        if (state == State.Pending) clearedDuringGesture = result == Detection.Inactive
        if (state == State.WaitForGray && result == Detection.Inactive) state = State.Ready
        if (state != State.Ready || result !is Detection.Hit) return
        clearedDuringGesture = false
        state = State.Queued
        post { send(result) }
    }

    @Synchronized
    private fun valid(hit: Detection.Hit) =
        state == State.Queued &&
            current == hit.region.id &&
            clock() - hit.received in 0..150_000_000L

    private fun send(hit: Detection.Hit) {
        if (!valid(hit)) {
            tracker.blocked(Dispatch.Stale)
            finish()
            return
        }
        var sent = 0L
        val outcome =
            dispatcher.tap(
                hit,
                {
                    synchronized(this) {
                        if (!valid(hit)) false
                        else {
                            state = State.Pending
                            sent = clock()
                            tracker.request(sent - hit.received)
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
            else -> {
                tracker.blocked(outcome)
                finish()
            }
        }
    }

    @Synchronized
    private fun finish() {
        if (state != State.Stopped)
            state = if (clearedDuringGesture) State.Ready else State.WaitForGray
    }
}
