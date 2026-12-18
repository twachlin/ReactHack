package com.example.reacthack.domain.metrics

import com.example.reacthack.domain.automation.Dispatch
import com.example.reacthack.domain.detection.Detection
import kotlin.math.ceil

data class Summary(
    val count: Int,
    val mean: Double,
    val min: Double,
    val max: Double,
    val p50: Double,
    val p95: Double,
    val p99: Double,
)

class Samples {
    private val values = LongArray(1024)
    private var size = 0
    private var cursor = 0

    fun add(nanos: Long) {
        values[cursor] = nanos
        cursor = (cursor + 1) % values.size
        size = minOf(size + 1, values.size)
    }

    fun summary(): Summary? {
        if (size == 0) return null
        val sorted = values.copyOf(size).apply { sort() }
        fun percentile(p: Double) = sorted[ceil(p * size).toInt() - 1] / 1e6
        return Summary(
            size,
            sorted.average() / 1e6,
            sorted.first() / 1e6,
            sorted.last() / 1e6,
            percentile(.5),
            percentile(.95),
            percentile(.99),
        )
    }
}

const val REQUESTS_PER_BLOCK = 5

data class Stats(
    val fps: Int = 0,
    val processed: Int = 0,
    val skipped: Long = 0,
    val last: Detection.Hit? = null,
    val live: Int? = null,
    val processing: Summary? = null,
    val toRequest: Summary? = null,
    val lastBlockMeanMs: Double? = null,
    val gesture: Summary? = null,
    val detection: Summary? = null,
    val detections: Long = 0,
    val requested: Int = 0,
    val completed: Int = 0,
    val cancelled: Int = 0,
    val rejected: Int = 0,
    val blocked: Int = 0,
    val lastBlock: Dispatch? = null,
    val tapX: Int? = null,
    val tapY: Int? = null,
) {
    val finishedBlocks
        get() = requested / REQUESTS_PER_BLOCK

    val inBlock
        get() = requested % REQUESTS_PER_BLOCK
}

class PerformanceTracker(private var start: Long) {
    private val processing = Samples()
    private val detection = Samples()
    private val requests = Samples()
    private val gestures = Samples()
    private var capture = 0
    private var processed = 0
    private var skipped = 0L
    private var detections = 0L
    private var activeRegion: Int? = null
    private var last: Detection.Hit? = null
    private var live: Int? = null
    private var stats = Stats()
    private var blockTotalNs = 0L

    // Use only the current five requests. A slow previous block never changes the next.
    @Synchronized
    fun nextRequestBudget(targetNs: Long): Long {
        val count = stats.requested % REQUESTS_PER_BLOCK
        return (REQUESTS_PER_BLOCK * targetNs - blockTotalNs) / (REQUESTS_PER_BLOCK - count)
    }

    @Synchronized
    fun frame(result: Detection?, begin: Long, detected: Long, end: Long) {
        capture++
        if (result == null) {
            skipped++
            return
        }
        processed++
        processing.add(end - begin)
        detection.add(detected - begin)
        when (result) {
            is Detection.Hit -> {
                if (activeRegion != result.region.id) detections++
                activeRegion = result.region.id
                last = result
            }
            Detection.Inactive -> activeRegion = null
            Detection.Unknown -> Unit
        }
        live = (result as? Detection.Hit)?.region?.id
    }

    @Synchronized
    fun request(delay: Long) {
        requests.add(delay)
        blockTotalNs += delay
        val count = stats.requested + 1
        val closed = count % REQUESTS_PER_BLOCK == 0
        stats =
            stats.copy(
                requested = count,
                lastBlockMeanMs =
                    if (closed) blockTotalNs / (REQUESTS_PER_BLOCK * 1e6) else stats.lastBlockMeanMs,
            )
        if (closed) blockTotalNs = 0
    }

    @Synchronized
    fun tapPosition(x: Int, y: Int) {
        stats = stats.copy(tapX = x, tapY = y)
    }

    @Synchronized
    fun blocked(reason: Dispatch) {
        stats = stats.copy(blocked = stats.blocked + 1, lastBlock = reason)
    }

    @Synchronized
    fun rejected() {
        stats = stats.copy(rejected = stats.rejected + 1)
    }

    @Synchronized
    fun complete(duration: Long, success: Boolean) {
        gestures.add(duration)
        stats =
            if (success) stats.copy(completed = stats.completed + 1)
            else stats.copy(cancelled = stats.cancelled + 1)
    }

    @Synchronized
    fun snapshot(now: Long): Stats {
        val factor = 1e9 / maxOf(1L, now - start)
        stats =
            stats.copy(
                fps = (capture * factor).toInt(),
                processed = (processed * factor).toInt(),
                processing = processing.summary(),
                detection = detection.summary(),
                toRequest = requests.summary(),
                gesture = gestures.summary(),
                skipped = skipped,
                detections = detections,
                last = last,
                live = if (processed == 0) null else live,
            )
        start = now
        capture = 0
        processed = 0
        return stats
    }
}
