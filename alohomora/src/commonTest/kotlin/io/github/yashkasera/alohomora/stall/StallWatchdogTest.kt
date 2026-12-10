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

    private class FakeProbe : MainThreadProbe {
        val queued = mutableListOf<() -> Unit>()
        var paused = false
        var stack: List<String>? = listOf("com.app.Slow.work(Slow.kt:10)", "android.os.Looper.loop(Looper.java:1)")
        var sampled = 0

        override fun post(ping: () -> Unit) { queued += ping }
        override fun sampleStack(): List<String>? = stack.also { sampled++ }
        override fun screenName(): String? = "HomeActivity"
        override fun isPaused(): Boolean = paused

        fun runMain() {
            val pings = queued.toList()
            queued.clear()
            pings.forEach { it() }
        }
    }

    private var now = 0L
    private val probe = FakeProbe()
    private val reports = mutableListOf<StallReport>()
    private lateinit var watchdog: StallWatchdog

    @BeforeTest
    fun setUp() {
        now = 1_000
        watchdog = StallWatchdog(probe, { now }, { 250L }, reports::add)
    }

    private fun tick(times: Int = 1) = repeat(times) {
        now += StallWatchdog.TICK_MILLIS
        watchdog.step()
    }

    @Test
    fun `a ping answered under the threshold reports nothing`() {
        tick()
        now += 100
        probe.runMain()
        tick(2)
        assertTrue(reports.isEmpty())
    }

    @Test
    fun `a stall over the threshold reports its duration and stack`() {
        tick()
        val postedAt = now
        tick(8)
        probe.runMain()
        tick()

        val report = reports.single()
        assertEquals(now - StallWatchdog.TICK_MILLIS - postedAt, report.durationMillis)
        assertEquals(250L, report.thresholdMillis)
        assertEquals("HomeActivity", report.screen)
        assertTrue(report.samples.isNotEmpty())
    }

    @Test
    fun `sampling starts at half the threshold`() {
        tick()
        tick(2)
        assertEquals(0, probe.sampled)
        tick()
        assertEquals(1, probe.sampled)
    }

    @Test
    fun `a frozen watchdog thread abandons the stall`() {
        tick()
        tick(3)
        now += 1_000
        watchdog.step()
        probe.runMain()
        tick()
        assertTrue(reports.isEmpty())
    }

    @Test
    fun `a stale ping from an abandoned stall does not end the next one`() {
        tick()
        probe.paused = true
        tick()
        probe.paused = false
        tick()
        val stale = probe.queued.first()
        stale()
        tick(8)
        assertTrue(reports.isEmpty())
        probe.runMain()
        tick()
        assertEquals(1, reports.size)
    }

    @Test
    fun `nothing is posted while paused`() {
        probe.paused = true
        tick(10)
        assertTrue(probe.queued.isEmpty())
    }

    @Test
    fun `reports past the per minute cap are counted and carried by the next one`() {
        repeat(StallWatchdog.MAX_REPORTS_PER_WINDOW + 3) {
            tick()
            tick(6)
            probe.runMain()
            tick()
        }
        assertEquals(StallWatchdog.MAX_REPORTS_PER_WINDOW, reports.size)

        // The jump also freezes the watchdog, which abandons the pending ping before a fresh stall.
        now += StallWatchdog.RATE_WINDOW_MILLIS
        watchdog.step()
        tick()
        tick(6)
        probe.runMain()
        tick()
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
