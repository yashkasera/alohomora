package io.github.yashkasera.alohomora.stall

import kotlin.concurrent.Volatile

internal interface MainThreadProbe {
    fun post(ping: () -> Unit)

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
    private class Answer(val generation: Long, val at: Long)

    // One volatile reference, not two fields: a ping left over from an abandoned stall can still run
    // later, and its generation and time must never mix with the current ping's.
    @Volatile
    private var answer: Answer? = null

    private var generation = 0L
    private var pendingSince: Long? = null
    private var lastStepAt = clock()
    private var lastSampleAt: Long? = null
    private var screen: String? = null
    private val samples = mutableListOf<List<String>>()
    private val reportedAt = ArrayDeque<Long>()
    private var suppressed = 0

    fun step() {
        val now = clock()
        val gap = now - lastStepAt
        lastStepAt = now
        val threshold = thresholdMillis()
        // A gap longer than the threshold means this thread was frozen too (process freezer, a
        // stop-the-world pause), so the whole process stopped and the main thread is not to blame.
        if (probe.isPaused() || gap > threshold) {
            abandon()
            return
        }
        val since = pendingSince
        if (since == null) {
            ping(now)
            return
        }
        val answered = answer?.takeIf { it.generation == generation }
        if (answered != null) {
            val duration = answered.at - since
            if (duration >= threshold) emit(now, duration, threshold)
            clear()
            ping(now)
            return
        }
        // Sampling starts at half the threshold so a stall that only just crosses it still has a stack.
        val waited = now - since
        if (
            waited >= threshold / 2 && samples.size < MAX_SAMPLES &&
            lastSampleAt.let { it == null || now - it >= SAMPLE_INTERVAL_MILLIS }
        ) {
            if (screen == null) screen = probe.screenName()
            probe.sampleStack()?.let(samples::add)
            lastSampleAt = now
        }
    }

    private fun ping(now: Long) {
        val current = ++generation
        pendingSince = now
        probe.post { answer = Answer(current, clock()) }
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

    private fun clear() {
        pendingSince = null
        screen = null
        samples.clear()
        lastSampleAt = null
    }

    private fun abandon() {
        clear()
        generation++
    }

    companion object {
        const val TICK_MILLIS = 50L
        const val SAMPLE_INTERVAL_MILLIS = 100L
        const val MAX_SAMPLES = 50
        const val RATE_WINDOW_MILLIS = 60_000L
        const val MAX_REPORTS_PER_WINDOW = 20
    }
}
