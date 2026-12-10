package io.github.yashkasera.alohomora.devtools

import io.ktor.network.selector.SelectorManager
import io.ktor.network.sockets.InetSocketAddress
import io.ktor.network.sockets.ServerSocket
import io.ktor.network.sockets.Socket
import io.ktor.network.sockets.aSocket
import io.ktor.network.sockets.awaitClosed
import io.ktor.network.sockets.openReadChannel
import io.ktor.network.sockets.openWriteChannel
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.readFully
import io.ktor.utils.io.writeFully
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

private object DevToolsSocketSelector {
    val manager: SelectorManager = SelectorManager(Dispatchers.IO)
}

/** The only address the DevTools server may bind. See the bind call in [DevToolsTcpServer]. */
internal const val LOOPBACK_HOST = "127.0.0.1"

/**
 * The byte transport underneath the DevTools protocol.
 *
 * Abstracted because the protocol is transport-agnostic but reaching a device is not:
 *  - Android and iOS in-app servers, and the desktop talking to an `adb forward` or an iOS
 *    Simulator, are plain TCP ([KtorByteChannel]).
 *  - A physical iOS device is reached through a usbmuxd tunnel over USB, which is a Unix
 *    domain socket the desktop app has already handshaked — not a TCP socket at all.
 */
interface DevToolsByteChannel {
    /** Fills [length] bytes into [dest] at [offset]. Returns false on clean EOF. */
    suspend fun readFully(dest: ByteArray, offset: Int, length: Int): Boolean

    suspend fun write(bytes: ByteArray)

    fun close()
}

/** [DevToolsByteChannel] over a Ktor TCP socket. */
private class KtorByteChannel(private val socket: Socket) : DevToolsByteChannel {
    private val input: ByteReadChannel = socket.openReadChannel()
    private val output: ByteWriteChannel = socket.openWriteChannel(autoFlush = false)

    override suspend fun readFully(dest: ByteArray, offset: Int, length: Int): Boolean =
        try {
            input.readFully(dest, offset, length)
            true
        } catch (e: Exception) {
            // Catch all exceptions (EOFException, ClosedChannelException, socket errors, etc.)
            // to cleanly close the connection on any read failure.
            false
        }

    override suspend fun write(bytes: ByteArray) {
        try {
            output.writeFully(bytes, 0, bytes.size)
            output.flush()
        } catch (e: Exception) {
            // Log and propagate write failures so the reader loop detects socket closure.
            println("[Alohomora] Write failed: ${e.message}")
            throw e
        }
    }

    override fun close() {
        socket.close()
    }
}

class DevToolsSocket internal constructor(
    private val channel: DevToolsByteChannel,
) {
    internal constructor(socket: Socket) : this(KtorByteChannel(socket))

    suspend fun readExact(byteCount: Int): ByteArray? {
        if (byteCount <= 0) return ByteArray(0)
        val buffer = ByteArray(byteCount)
        return if (channel.readFully(buffer, 0, byteCount)) buffer else null
    }

    suspend fun write(bytes: ByteArray) {
        if (bytes.isEmpty()) return
        channel.write(bytes)
    }

    fun close() {
        channel.close()
    }

    companion object {
        /**
         * Wraps a caller-supplied transport.
         *
         * Exists so the desktop app can drive an already-established usbmuxd tunnel, whose
         * bytes are a raw pipe rather than a Ktor socket.
         */
        fun over(channel: DevToolsByteChannel): DevToolsSocket = DevToolsSocket(channel)
    }
}

class DevToolsTcpServer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // @Volatile so reads/writes from different threads (main, IO) are consistent.
    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var serverJob: Job? = null

    /** The last job started, kept after [stop] so the next start can wait for it to let go of the port. */
    @Volatile
    private var previousJob: Job? = null

    /**
     * Binds [port] and accepts clients.
     *
     * [onBindResult] reports the *actual* bind outcome once it is known. The bind runs on the IO
     * dispatcher (see below), so the `Boolean` return is optimistic and cannot distinguish a clean
     * start from "port already in use"; the callback can. A caller that needs to reflect a failed
     * bind in its own state must use it — [DevToolsRuntime] does, to keep `serverState` honest.
     * Invoked at most once per `start` call: `true` on a successful listener or when one is already
     * starting or bound, `false` when the bind throws, and not at all when [stop] cancels the start.
     */
    fun start(
        port: Int,
        onBindResult: ((Boolean) -> Unit)? = null,
        onClient: (DevToolsSocket) -> Unit,
    ): Boolean {
        // A job that has ended, from a failed bind, must not count: the caller is retrying.
        if (serverJob?.isActive == true) {
            onBindResult?.invoke(true)
            return true
        }
        val previous = previousJob
        // All heavy work — SelectorManager init, TCP bind, accept loop — runs on the IO
        // dispatcher. On iOS, accessing SelectorManager or calling runBlocking from the main
        // thread before the run loop starts aborts the process; launching on scope avoids this.
        val job = scope.launch {
            // A stop() just before this start may still be closing its listener on the same port.
            previous?.join()
            val server = try {
                // Loopback ONLY, never 0.0.0.0. The desktop client always reaches this
                // through `adb forward`, which originates on the device's loopback, so
                // binding the wildcard address bought nothing and put the debug server —
                // captured request/response bodies, auth headers, arbitrary app-DB table
                // dumps — on the LAN behind a 4-digit OTP.
                bindRetryingWhileInUse(port)
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                if (e.isAddressInUse()) {
                    println("Alohomora DevTools server not started; port $port already in use.")
                } else {
                    println("Alohomora DevTools server failed to start on port $port: ${e.message}")
                }
                onBindResult?.invoke(false)
                return@launch
            }
            try {
                // bind() completes even when stop() cancelled it mid-flight; this listener must
                // then be closed below rather than left holding the port.
                currentCoroutineContext().ensureActive()
                serverSocket = server
                onBindResult?.invoke(true)
                while (true) {
                    val socket = try {
                        server.accept()
                    } catch (_: Throwable) {
                        break
                    }
                    onClient(DevToolsSocket(socket))
                }
            } finally {
                if (serverSocket === server) serverSocket = null
                withContext(NonCancellable) {
                    server.close()
                    withTimeoutOrNull(CLOSE_TIMEOUT_MILLIS.milliseconds) { server.awaitClosed() }
                }
            }
        }
        serverJob = job
        previousJob = job
        return true
    }

    // Ktor's close() returns before the OS releases the socket: the selector thread closes it on its
    // next pass, so a rebind right after a stop can still see the old listener.
    private suspend fun bindRetryingWhileInUse(port: Int): ServerSocket {
        val deadline = TimeSource.Monotonic.markNow() + IN_USE_RETRY_MILLIS.milliseconds
        while (true) {
            try {
                return aSocket(DevToolsSocketSelector.manager).tcp()
                    .bind(InetSocketAddress(LOOPBACK_HOST, port)) {
                        // Kotlin/Native leaves this off, unlike the JVM: a connection this side
                        // closed sits in TIME_WAIT on the port and blocks the rebind for ~30 s.
                        reuseAddress = true
                    }
            } catch (e: Throwable) {
                if (e is CancellationException || !e.isAddressInUse() || deadline.hasPassedNow()) throw e
                delay(IN_USE_RETRY_INTERVAL_MILLIS.milliseconds)
            }
        }
    }

    private fun Throwable.isAddressInUse(): Boolean = message.orEmpty().let {
        it.contains("address already in use", ignoreCase = true) || it.contains("eaddrinuse", ignoreCase = true)
    }

    fun stop() {
        serverJob?.cancel()
        serverJob = null
        serverSocket?.close()
        serverSocket = null
    }

    private companion object {
        const val CLOSE_TIMEOUT_MILLIS = 1_000L
        const val IN_USE_RETRY_MILLIS = 2_000L
        const val IN_USE_RETRY_INTERVAL_MILLIS = 50L
    }
}

class DevToolsTcpClient(
    private val selector: SelectorManager = DevToolsSocketSelector.manager,
) {
    suspend fun connect(
        host: String,
        port: Int,
        timeoutMillis: Long = 3000,
    ): DevToolsSocket {
        val socket = withTimeout(timeoutMillis.milliseconds) {
            aSocket(selector).tcp().connect(InetSocketAddress(host, port))
        }
        return DevToolsSocket(socket)
    }
}
