package io.github.yashkasera.alohomora.devtools

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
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

    private companion object {
        // High, fixed ports rather than 0: the second bind must collide with the first to exercise
        // the failure path, and an OS-chosen port cannot be re-requested.
        const val PORT_FREE = 54711
        const val PORT_TAKEN = 54712
        const val BIND_TIMEOUT_MILLIS = 5000L
    }
}
