package io.github.yashkasera.alohomora.stall

import io.github.yashkasera.alohomora.common.StallEventKeys
import io.github.yashkasera.alohomora.common.exceptionTypeName
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.long

class StallWatchdogTest {

    private class FakeProbe(private val clock: () -> Long) : MainThreadProbe {
        val queued = mutableListOf<Pair<Long, () -> Unit>>()
        var paused = false
        var stack: List<String>? = listOf("com.app.Slow.work(Slow.kt:10)", "android.os.Looper.loop(Looper.java:1)")
        var sampled = 0

        override fun postDelayed(delayMillis: Long, block: () -> Unit) {
            queued += (clock() + delayMillis) to block
        }

        override fun sampleStack(): List<String>? = stack.also { sampled++ }
        override fun screenName(): String? = "HomeActivity"
        override fun isPaused(): Boolean = paused

        fun runDue(now: Long) {
            while (true) {
                val next = queued.filter { it.first <= now }.minByOrNull { it.first } ?: return
                queued.remove(next)
                next.second()
            }
        }
    }

    private var now = 0L
    private val probe = FakeProbe { now }
    private val reports = mutableListOf<StallReport>()
    private lateinit var watchdog: StallWatchdog
    private var nextStepAt = 0L
    private var steps = 0

    @BeforeTest
    fun setUp() {
        now = 1_000
        nextStepAt = now
        watchdog = StallWatchdog(probe, { now }, { 250L }, reports::add)
    }

    // Advances a millisecond at a time: main runs due beats unless blocked, and the watchdog thread
    // steps whenever the sleep it asked for runs out.
    private fun run(millis: Long, mainBlocked: Boolean = false) {
        val end = now + millis
        while (now < end) {
            now++
            if (!mainBlocked) probe.runDue(now)
            if (now >= nextStepAt) {
                nextStepAt = now + watchdog.step()
                steps++
            }
        }
    }

    // Both threads stop, as under the process freezer.
    private fun freeze(millis: Long) {
        now += millis
    }

    @Test
    fun `a responsive main thread reports nothing`() {
        run(2_000)
        assertTrue(reports.isEmpty())
    }

    @Test
    fun `a healthy watchdog wakes far less than once per beat`() {
        run(500)
        steps = 0
        run(1_000)
        assertTrue(steps <= 8, "stepped $steps times in a second")
    }

    @Test
    fun `a stall over the threshold reports its duration and stack`() {
        run(500)
        run(700, mainBlocked = true)
        run(200)

        val report = reports.single()
        assertTrue(report.durationMillis in 650..700, "duration ${report.durationMillis}")
        assertEquals(250L, report.thresholdMillis)
        assertEquals("HomeActivity", report.screen)
        assertTrue(report.samples.isNotEmpty())
    }

    @Test
    fun `a block under the threshold reports nothing and drops its samples`() {
        run(500)
        run(220, mainBlocked = true)
        run(300)
        assertTrue(reports.isEmpty())

        run(600, mainBlocked = true)
        run(200)
        val sampledDuringSecond = reports.single().samples.size
        assertTrue(sampledDuringSecond in 1..5, "samples $sampledDuringSecond")
    }

    @Test
    fun `sampling starts at half the threshold`() {
        run(500)
        run(110, mainBlocked = true)
        assertEquals(0, probe.sampled)
        run(150, mainBlocked = true)
        assertTrue(probe.sampled >= 1)
    }

    @Test
    fun `a stall that is already running when the watchdog starts is caught`() {
        run(400, mainBlocked = true)
        run(200)
        assertEquals(1, reports.size)
    }

    @Test
    fun `a frozen process is not reported as a stall`() {
        run(500)
        freeze(1_000)
        run(500)
        assertTrue(reports.isEmpty())
    }

    @Test
    fun `the heartbeat stops while paused and restarts after`() {
        run(500)
        probe.paused = true
        run(500)
        assertTrue(probe.queued.isEmpty())

        probe.paused = false
        run(500)
        run(600, mainBlocked = true)
        run(200)
        assertEquals(1, reports.size)
    }

    @Test
    fun `stop leaves no beat reposting`() {
        run(500)
        watchdog.stop()
        probe.runDue(now + StallWatchdog.BEAT_MILLIS)
        assertTrue(probe.queued.isEmpty())
    }

    @Test
    fun `reports past the per minute cap are counted and carried by the next one`() {
        run(500)
        repeat(StallWatchdog.MAX_REPORTS_PER_WINDOW + 3) {
            run(400, mainBlocked = true)
            run(300)
        }
        assertEquals(StallWatchdog.MAX_REPORTS_PER_WINDOW, reports.size)

        freeze(StallWatchdog.RATE_WINDOW_MILLIS)
        run(500)
        run(400, mainBlocked = true)
        run(300)
        assertEquals(StallWatchdog.MAX_REPORTS_PER_WINDOW + 1, reports.size)
        assertEquals(3, reports.last().suppressedBefore)
    }

    @Test
    fun `stacks are grouped by how often they were sampled`() {
        val a = listOf("a")
        val b = listOf("b")
        val groups = listOf(b, a, a, b, a).groupStacks()
        assertEquals(listOf(StackGroup(a, 3), StackGroup(b, 2)), groups)
    }

    @Test
    fun `the first app frame skips platform and library frames`() {
        val frames = listOf(
            "java.lang.Thread.sleep(Native Method)",
            "kotlinx.coroutines.BlockingCoroutine.joinBlocking(Builders.kt:1)",
            "com.app.Repo.load(Repo.kt:42)",
            "android.os.Handler.dispatchMessage(Handler.java:1)",
        )
        assertEquals("com.app.Repo.load(Repo.kt:42)", firstAppFrame(frames))
        assertEquals("java.lang.Thread.sleep(Native Method)", firstAppFrame(frames.take(2)))
    }

    @Test
    fun `a report becomes event properties with the hot stack first`() {
        val hot = listOf("com.app.Repo.load(Repo.kt:42)")
        val other = listOf("com.app.Parse.run(Parse.kt:7)")
        val props = StallReport(820, 250, "HomeActivity", listOf(other, hot, hot), 2).toEventProperties()

        assertEquals(820, (props[StallEventKeys.DURATION_MS] as JsonPrimitive).long)
        assertEquals(2, (props[StallEventKeys.HOT_STACK_HITS] as JsonPrimitive).int)
        assertEquals("com.app.Repo.load(Repo.kt:42)", (props[StallEventKeys.FIRST_APP_FRAME] as JsonPrimitive).content)
        assertEquals(1, (props[StallEventKeys.OTHER_STACKS] as JsonArray).size)
        assertEquals(2, (props[StallEventKeys.SUPPRESSED_BEFORE] as JsonPrimitive).int)
    }

    @Test
    fun `a report with no samples has no stack keys`() {
        val props = StallReport(300, 250, null, emptyList(), 0).toEventProperties()
        assertNull(props[StallEventKeys.HOT_STACK])
        assertNull(props[StallEventKeys.SUPPRESSED_BEFORE])
    }

    @Test
    fun `an ANR level report becomes an error titled MainThreadStall`() {
        val error = StallReport(5_234, 250, "HomeActivity", listOf(listOf("com.app.Repo.load(Repo.kt:42)")), 0)
            .toError(time = 7)
        assertEquals("MainThreadStall", error.exceptionTypeName())
        assertEquals("MainThreadStall: blocked 5.2 s on HomeActivity", error.reason)
        assertEquals("\tat com.app.Repo.load(Repo.kt:42)", error.stackTrace)
        assertEquals("com.app.Repo.load(Repo.kt:42)", error.place)
    }
}
