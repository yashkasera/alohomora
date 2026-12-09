package io.github.yashkasera.alohomora.device

import io.github.yashkasera.alohomora.Alohomora
import io.github.yashkasera.alohomora.AlohomoraImpl
import io.github.yashkasera.alohomora.common.AuthOtpRequiredMessage
import io.github.yashkasera.alohomora.common.AuthResponseMessage
import io.github.yashkasera.alohomora.common.DeepLinkResultMessage
import io.github.yashkasera.alohomora.common.DeepLinksSnapshotMessage
import io.github.yashkasera.alohomora.common.DevToolsMessage
import io.github.yashkasera.alohomora.common.DevToolsProtocol
import io.github.yashkasera.alohomora.common.EnvelopeRead
import io.github.yashkasera.alohomora.common.InitialStateMessage
import io.github.yashkasera.alohomora.common.RequestDeepLinkRemoveMessage
import io.github.yashkasera.alohomora.common.RequestOpenDeepLinkMessage
import io.github.yashkasera.alohomora.common.SetDeepLinkCatalogMessage
import io.github.yashkasera.alohomora.common.deeplink.DeepLinkDef
import io.github.yashkasera.alohomora.common.deeplink.DeepLinkOrigin
import io.github.yashkasera.alohomora.data.model.AppIdentity
import io.github.yashkasera.alohomora.data.model.toAlohomoraConfig
import io.github.yashkasera.alohomora.deeplink.DeepLinkStore
import io.github.yashkasera.alohomora.devtools.DevToolsRuntime
import io.github.yashkasera.alohomora.devtools.DevToolsSocket
import io.github.yashkasera.alohomora.devtools.DevToolsTcpClient
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

// Away from 53999 and from DevToolsServerTest's ports, for the same reasons given there.
private const val PORT = 61983
private const val TIMEOUT_MILLIS = 15_000L

/** The deep link sync over a real loopback session, as the desktop drives it. */
class DeepLinkSyncTest {

    @get:Rule(order = 0)
    val console = ConsoleTestRule()

    private val store: DeepLinkStore get() = console.koin.get()
    private val runtime: DevToolsRuntime get() = console.koin.get()

    @Before
    fun enableDevTools() {
        AlohomoraImpl.config =
            AppIdentity(null, null, null, null).toAlohomoraConfig(buildInfo = null, devToolsEnabled = true)
        Alohomora.stopDevToolsServer()
    }

    @After
    fun stopServer() {
        Alohomora.stopDevToolsServer()
    }

    @Test
    fun historyAndCatalogSyncBothWays(): Unit = runBlocking {
        store.record("app://seeded", DeepLinkOrigin.PHONE)
        assertTrue(Alohomora.startDevToolsServer(PORT))
        val socket = connect()
        try {
            withTimeout(TIMEOUT_MILLIS.milliseconds) {
                val initial = pair(socket)
                assertTrue(initial.payload.deepLinkSupported)
                assertEquals(listOf("app://seeded"), initial.payload.deepLinks.map { it.url })

                // Android desktop: fired over adb, the device only records it, error included.
                socket.send(RequestOpenDeepLinkMessage(url = "app://adb", open = false, error = "No app handles this link"))
                val recorded = socket.awaitHistory { history -> history.any { it.url == "app://adb" } }
                val adbVisit = recorded.first()
                assertEquals("app://adb", adbVisit.url)
                assertEquals(DeepLinkOrigin.DESKTOP, adbVisit.origin)
                assertEquals("No app handles this link", adbVisit.error)

                // iOS desktop: the device opens it and reports the failure back.
                socket.send(RequestOpenDeepLinkMessage(url = "alohomora-test-nohandler://sync", open = true))
                val result = assertNotNull(socket.readUntil { it is DeepLinkResultMessage } as? DeepLinkResultMessage)
                assertEquals(false, result.opened)
                assertEquals("No app handles this link", result.error)

                // Opened on the phone: reaches the desktop without any request.
                store.open("app://from-phone-console")
                socket.awaitHistory { history -> history.firstOrNull()?.url == "app://from-phone-console" }

                val def = DeepLinkDef(id = "saved", name = "Saved", module = "m", uriTemplate = "app://saved")
                socket.send(SetDeepLinkCatalogMessage(catalog = listOf(def)))
                awaitTrue("catalog never reached the store") { store.catalog.value == listOf(def) }

                socket.send(RequestDeepLinkRemoveMessage(url = "app://adb"))
                socket.awaitHistory { history -> history.none { it.url == "app://adb" } }

                socket.send(RequestDeepLinkRemoveMessage(url = null))
                socket.awaitHistory { it.isEmpty() }
            }
        } finally {
            socket.close()
        }
    }

    private suspend fun pair(socket: DevToolsSocket): InitialStateMessage {
        socket.send(AuthResponseMessage(otp = "", token = null))
        assertNotNull(socket.readUntil { it is AuthOtpRequiredMessage }, "no AUTH_OTP_REQUIRED")
        val otp = assertNotNull(runtime.serverState.value.pendingOtp, "no pairing code on the device")
        socket.send(AuthResponseMessage(otp = otp, token = null))
        return assertNotNull(socket.readUntil { it is InitialStateMessage } as? InitialStateMessage, "no INITIAL_STATE")
    }

    private suspend fun DevToolsSocket.awaitHistory(
        predicate: (List<io.github.yashkasera.alohomora.common.deeplink.DeepLinkVisit>) -> Boolean,
    ) = assertNotNull(
        readUntil { it is DeepLinksSnapshotMessage && predicate(it.history) } as? DeepLinksSnapshotMessage,
        "no matching SNAPSHOT_DEEP_LINKS",
    ).history

    private suspend fun DevToolsSocket.send(message: DevToolsMessage) =
        write(DevToolsProtocol.encodeEnvelope(message))

    private suspend fun DevToolsSocket.readUntil(predicate: (DevToolsMessage) -> Boolean): DevToolsMessage? {
        repeat(64) {
            val read = DevToolsProtocol.readEnvelope(this)
            if (read !is EnvelopeRead.Message) return null
            if (predicate(read.message)) return read.message
        }
        return null
    }

    private suspend fun connect(): DevToolsSocket {
        val deadline = System.currentTimeMillis() + 10_000L
        while (true) {
            try {
                return DevToolsTcpClient().connect("127.0.0.1", PORT, 2_000L)
            } catch (e: Exception) {
                if (System.currentTimeMillis() >= deadline) throw e
                delay(50)
            }
        }
    }

    private suspend fun awaitTrue(message: String, condition: () -> Boolean) {
        repeat(100) {
            if (condition()) return
            delay(50)
        }
        throw AssertionError(message)
    }
}
