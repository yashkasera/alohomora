package io.github.yashkasera.alohomora.device

import androidx.compose.ui.test.junit4.createComposeRule
import io.github.yashkasera.alohomora.Alohomora
import io.github.yashkasera.alohomora.common.Error
import io.github.yashkasera.alohomora.common.Event
import io.github.yashkasera.alohomora.common.STALL_EVENT_NAME
import io.github.yashkasera.alohomora.common.StallEventKeys
import io.github.yashkasera.alohomora.domain.repository.ErrorRepository
import io.github.yashkasera.alohomora.domain.repository.EventsRepository
import io.github.yashkasera.alohomora.stall.StallWatchdogConfig
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Before
import org.junit.Rule
import org.junit.Test

private const val POLL_TIMEOUT_MILLIS = 10_000L
private const val POLL_INTERVAL_MILLIS = 50L

class StallWatchdogDeviceTest {

    @get:Rule(order = 0)
    val console = ConsoleTestRule()

    // Its Activity keeps the app in the foreground, which the watchdog requires before it pings.
    @get:Rule(order = 1)
    val compose = createComposeRule()

    @Before
    fun armWatchdog() {
        Alohomora.setStallWatchdog(enabled = true, thresholdMillis = StallWatchdogConfig.DEFAULT_THRESHOLD_MILLIS)
    }

    @Test
    fun aBlockedMainThreadIsRecordedWithItsStack() {
        compose.runOnUiThread { Thread.sleep(700) }

        val stall = awaitStall()
        val props = stall.properties as JsonObject
        val duration = (props[StallEventKeys.DURATION_MS] as JsonPrimitive).long
        assertTrue(duration >= 500, "duration was $duration")
    }

    @Test
    fun aStallUnderTheThresholdIsNotRecorded() {
        Alohomora.setStallWatchdog(enabled = true, thresholdMillis = 2_000)
        compose.runOnUiThread { Thread.sleep(700) }
        // Long enough for the watchdog to have noticed the ping come back.
        Thread.sleep(500)

        assertTrue(stallsFromThisTest().isEmpty())
    }

    @Test
    fun anAnrLevelStallAlsoLandsInErrors() {
        compose.runOnUiThread { Thread.sleep(StallWatchdogConfig.ANR_LEVEL_MILLIS + 200) }

        awaitStall()
        val deadline = System.currentTimeMillis() + POLL_TIMEOUT_MILLIS
        var errors: List<Error> = emptyList()
        while (System.currentTimeMillis() < deadline) {
            errors = runBlocking { console.koin.get<ErrorRepository>().list("", 0, 50).first() }
            if (errors.any { it.reason?.startsWith("MainThreadStall:") == true }) return
            Thread.sleep(POLL_INTERVAL_MILLIS)
        }
        throw AssertionError("no MainThreadStall error; saw ${errors.map { it.reason }}")
    }

    // Launching the test Activity can itself stall a slow device, so only stalls whose hot stack
    // runs through this class count.
    private fun stallsFromThisTest(): List<Event> =
        runBlocking { console.koin.get<EventsRepository>().list("", 0, 100).first() }
            .filter { it.name == STALL_EVENT_NAME }
            .filter { event ->
                val stack = (event.properties as? JsonObject)?.get(StallEventKeys.HOT_STACK) as? JsonArray
                stack?.any { (it as JsonPrimitive).content.contains(javaClass.simpleName) } == true
            }

    private fun awaitStall(): Event {
        val deadline = System.currentTimeMillis() + POLL_TIMEOUT_MILLIS
        while (System.currentTimeMillis() < deadline) {
            stallsFromThisTest().firstOrNull()?.let { return it }
            Thread.sleep(POLL_INTERVAL_MILLIS)
        }
        throw AssertionError("no App.Stall event with this test on its stack after ${POLL_TIMEOUT_MILLIS}ms")
    }
}
