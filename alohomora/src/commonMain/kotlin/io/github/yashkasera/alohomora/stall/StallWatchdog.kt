package io.github.yashkasera.alohomora.stall

import kotlin.concurrent.Volatile

internal interface MainThreadProbe {
    fun postDelayed(delayMillis: Long, block: () -> Unit)

    // Null where the platform cannot read another thread's stack.
    fun sampleStack(): List<String>?

    fun screenName(): String?

    // A debugger or the background can block the main thread without it being the app's fault.
    fun isPaused(): Boolean
}

internal data class StallReport(
    val durationMillis: Long,
    val thresholdMillis: Long,
    val screen: String?,
    val samples: List<List<String>>,
    val suppressedBefore: Int,
)

internal class StallWatchdog(
    private val probe: MainThreadProbe,
    private val clock: () -> Long,
    private val thresholdMillis: () -> Long,
    private val report: (StallReport) -> Unit,
) {
    // The main thread reposts its own heartbeat, so this thread wakes only to check it: a ping per
    // tick woke both threads, and each wake costs more than the check.
    private class Beat(val chain: Int, val dueAt: Long, val ranAt: Long)

    // Written on main. One reference each so a beat's chain and times never mix across chains.
    @Volatile
    private var lastBeat: Beat? = null

    @Volatile
    private var lateBeat: Beat? = null

    @Volatile
    private var stoppedChain = NO_CHAIN

    // Written only on the watchdog thread. A beat from any other chain stops without reposting.
    @Volatile
    private var chain = 0

    private var running = false
    private var firstDueAt = 0L
    private var lastStepAt = clock()
    private var plannedSleep = 0L
    private var consumedLate: Beat? = null
    private var lastSampleAt: Long? = null
    private var screen: String? = null
    private val samples = mutableListOf<List<String>>()
    private val reportedAt = ArrayDeque<Long>()
    private var suppressed = 0

    /** One check on the watchdog thread. Returns how long to sleep before the next. */
    fun step(): Long {
        val now = clock()
        val overslept = now - lastStepAt - plannedSleep
        lastStepAt = now
        val threshold = thresholdMillis()
        if (probe.isPaused()) {
            stop()
            return plan(BEAT_MILLIS)
        }
        // Waking this late means this thread was frozen too (process freezer, a stop-the-world
        // pause), so the whole process stopped and the main thread is not to blame.
        if (overslept > threshold) stop()
        if (!running || stoppedChain == chain) {
            start(now)
            return plan(BEAT_MILLIS + threshold / 2)
        }
        lateBeat?.takeIf { it.chain == chain && it !== consumedLate }?.let { late ->
            consumedLate = late
            emit(now, late.ranAt - late.dueAt, threshold)
            clearSamples()
        }
        val due = lastBeat?.takeIf { it.chain == chain }?.let { it.ranAt + BEAT_MILLIS } ?: firstDueAt
        val overdue = now - due
        // Sampling starts at half the threshold so a stall that only just crosses it still has a stack.
        if (overdue >= threshold / 2) {
            if (samples.size < MAX_SAMPLES && lastSampleAt.let { it == null || now - it >= SAMPLE_INTERVAL_MILLIS }) {
                if (screen == null) screen = probe.screenName()
                probe.sampleStack()?.let(samples::add)
                lastSampleAt = now
            }
            return plan(SAMPLE_INTERVAL_MILLIS)
        }
        // A beat has run since: whatever was sampled belonged to a block under the threshold.
        clearSamples()
        return plan((due + threshold / 2 - now).coerceIn(MIN_SLEEP_MILLIS, threshold / 2))
    }

    /** Stops the heartbeat. Its next beat sees a newer chain and does not repost. */
    fun stop() {
        chain++
        running = false
        clearSamples()
    }

    private fun start(now: Long) {
        val id = ++chain
        running = true
        firstDueAt = now + BEAT_MILLIS
        clearSamples()
        probe.postDelayed(BEAT_MILLIS) { onBeat(id, firstDueAt) }
    }

    // Runs on the main thread.
    private fun onBeat(id: Int, dueAt: Long) {
        if (id != chain) return
        val now = clock()
        val beat = Beat(id, dueAt, now)
        if (now - dueAt >= thresholdMillis()) lateBeat = beat
        lastBeat = beat
        if (probe.isPaused()) {
            stoppedChain = id
            return
        }
        probe.postDelayed(BEAT_MILLIS) { onBeat(id, now + BEAT_MILLIS) }
    }

    private fun plan(sleepMillis: Long): Long {
        plannedSleep = sleepMillis
        return sleepMillis
    }

    private fun emit(now: Long, duration: Long, threshold: Long) {
        while (reportedAt.isNotEmpty() && now - reportedAt.first() >= RATE_WINDOW_MILLIS) reportedAt.removeFirst()
        if (reportedAt.size >= MAX_REPORTS_PER_WINDOW) {
            suppressed++
            return
        }
        reportedAt.addLast(now)
        report(StallReport(duration, threshold, screen, samples.toList(), suppressed))
        suppressed = 0
    }

    private fun clearSamples() {
        screen = null
        samples.clear()
        lastSampleAt = null
    }

    companion object {
        const val BEAT_MILLIS = 50L
        const val MIN_SLEEP_MILLIS = 10L
        const val SAMPLE_INTERVAL_MILLIS = 100L
        const val MAX_SAMPLES = 50
        const val RATE_WINDOW_MILLIS = 60_000L
        const val MAX_REPORTS_PER_WINDOW = 20
        private const val NO_CHAIN = -1
    }
}
