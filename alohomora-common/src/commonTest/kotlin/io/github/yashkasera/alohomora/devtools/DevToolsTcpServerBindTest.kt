package io.github.yashkasera.alohomora.devtools

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/**
 * Guards the honest-bind contract [DevToolsTcpServer.start] added for the Flutter plugin: the bind
 * runs on the IO dispatcher, so the `Boolean` return is optimistic and callers that must reflect a
 * failed bind (a port an add-to-app host already owns) rely on `onBindResult` instead. Without it,
 * `DevToolsRuntime.serverState` would keep claiming `isRunning = true` for a listener that never came
 * up, and the plugin could never tell "started" from "someone else has the port".
 */
class DevToolsTcpServerBindTest {

    private val servers = mutableListOf<DevToolsTcpServer>()

    private fun server(): DevToolsTcpServer = DevToolsTcpServer().also { servers += it }

    @AfterTest
    fun tearDown() {
        servers.forEach { it.stop() }
        servers.clear()
    }

    @Test
    fun reportsSuccessWhenThePortIsFree() = runBlocking {
        val bound = CompletableDeferred<Boolean>()
        server().start(PORT_FREE, onBindResult = { bound.complete(it) }) { it.close() }
        assertEquals(true, withTimeout(BIND_TIMEOUT_MILLIS) { bound.await() })
    }

    @Test
    fun reportsFailureWhenThePortIsTaken() = runBlocking {
        val incumbentBound = CompletableDeferred<Boolean>()
        server().start(PORT_TAKEN, onBindResult = { incumbentBound.complete(it) }) { it.close() }
        // Only race a second bind once the first listener is actually up.
        assertEquals(true, withTimeout(BIND_TIMEOUT_MILLIS) { incumbentBound.await() })

        val secondBound = CompletableDeferred<Boolean>()
        server().start(PORT_TAKEN, onBindResult = { secondBound.complete(it) }) { it.close() }
        assertEquals(false, withTimeout(BIND_TIMEOUT_MILLIS) { secondBound.await() })
    }

    @Test
    fun retriesTheBindAfterAnEarlierOneFailed() = runBlocking {
        val incumbentBound = CompletableDeferred<Boolean>()
        val incumbent = server()
        incumbent.start(PORT_RETRY, onBindResult = { incumbentBound.complete(it) }) { it.close() }
        assertEquals(true, withTimeout(BIND_TIMEOUT_MILLIS) { incumbentBound.await() })

        val retrying = server()
        val failed = CompletableDeferred<Boolean>()
        retrying.start(PORT_RETRY, onBindResult = { failed.complete(it) }) { it.close() }
        assertEquals(false, withTimeout(BIND_TIMEOUT_MILLIS) { failed.await() })

        incumbent.stop()
        val retried = CompletableDeferred<Boolean>()
        retrying.start(PORT_RETRY, onBindResult = { retried.complete(it) }) { it.close() }
        assertEquals(true, withTimeout(BIND_TIMEOUT_MILLIS) { retried.await() })
    }

    @Test
    fun rebindsWhenStoppedWhileTheFirstBindIsStillInFlight() = runBlocking {
        // DevToolsRuntime.rebindAfterForeground does exactly this, and on iOS didBecomeActive lands
        // right after launch, while the first bind is often still running.
        val server = server()
        repeat(REBIND_ROUNDS) { round ->
            server.start(PORT_REBIND) { it.close() }
            server.stop()
            val bound = CompletableDeferred<Boolean>()
            server.start(PORT_REBIND, onBindResult = { bound.complete(it) }) { it.close() }
            assertEquals(true, withTimeout(BIND_TIMEOUT_MILLIS) { bound.await() }, "round $round")
            server.stop()
        }
    }

    @Test
    fun rebindsWhileAClosedConnectionIsInTimeWait() = runBlocking {
        val server = server()
        val bound = CompletableDeferred<Boolean>()
        // The server closes first, which leaves its side of the connection in TIME_WAIT on the port.
        server.start(PORT_TIME_WAIT, onBindResult = { bound.complete(it) }) { it.close() }
        assertEquals(true, withTimeout(BIND_TIMEOUT_MILLIS) { bound.await() })
        val client = DevToolsTcpClient().connect(LOOPBACK_HOST, PORT_TIME_WAIT)
        assertNull(withTimeout(BIND_TIMEOUT_MILLIS) { client.readExact(1) })
        client.close()

        server.stop()
        val rebound = CompletableDeferred<Boolean>()
        server.start(PORT_TIME_WAIT, onBindResult = { rebound.complete(it) }) { it.close() }
        assertEquals(true, withTimeout(BIND_TIMEOUT_MILLIS) { rebound.await() })
    }

    private companion object {
        // High, fixed ports rather than 0: the second bind must collide with the first to exercise
        // the failure path, and an OS-chosen port cannot be re-requested.
        const val PORT_FREE = 54711
        const val PORT_TAKEN = 54712
        const val PORT_REBIND = 54713
        const val PORT_TIME_WAIT = 54714
        const val PORT_RETRY = 54715
        const val REBIND_ROUNDS = 25
        const val BIND_TIMEOUT_MILLIS = 5000L
    }
}
