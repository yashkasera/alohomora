package io.github.yashkasera.alohomora.desktop.data.ios

import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import java.nio.file.Files
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UsbmuxConnectTimeoutTest {

    private val dir = Files.createTempDirectory("usbmux")
    private val socketPath = dir.resolve("usbmuxd").toString()
    private val server = ServerSocketChannel.open(StandardProtocolFamily.UNIX).apply {
        bind(UnixDomainSocketAddress.of(socketPath))
    }
    private val accepted = mutableListOf<SocketChannel>()

    @AfterTest
    fun tearDown() {
        accepted.forEach { runCatching { it.close() } }
        server.close()
        dir.toFile().deleteRecursively()
    }

    @Test
    fun `a usbmuxd that never answers times out instead of hanging`() {
        serve(reply = null)
        val started = System.nanoTime()

        assertFailsWith<UsbmuxTimeoutException> {
            UsbmuxClient(socketPath).connect(deviceId = 1, port = 53999, timeoutMillis = 300)
        }
        val elapsedMillis = (System.nanoTime() - started) / 1_000_000
        assertTrue(elapsedMillis < 3_000, "took $elapsedMillis ms")
    }

    @Test
    fun `an accepted tunnel stays open after the timeout would have fired`() {
        serve(reply = 0)

        val channel = assertNotNull(
            UsbmuxClient(socketPath).connect(deviceId = 1, port = 53999, timeoutMillis = 300),
        )
        Thread.sleep(600)
        assertTrue(channel.isOpen)
        channel.close()
    }

    @Test
    fun `a refusal is still null rather than a timeout`() {
        serve(reply = 3)

        assertNull(UsbmuxClient(socketPath).connect(deviceId = 1, port = 53999, timeoutMillis = 300))
    }

    /** Accepts one client and answers its Connect with [reply] as the result code, or not at all. */
    private fun serve(reply: Int?) {
        thread(isDaemon = true) {
            val client = server.accept()
            synchronized(accepted) { accepted += client }
            val header = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
            while (header.hasRemaining()) if (client.read(header) < 0) return@thread
            val body = ByteBuffer.allocate(header.getInt(0) - 16)
            while (body.hasRemaining()) if (client.read(body) < 0) return@thread
            if (reply == null) return@thread
            val payload = Plist.encode(mapOf("MessageType" to "Result", "Number" to reply))
            val out = ByteBuffer.allocate(16 + payload.size).order(ByteOrder.LITTLE_ENDIAN)
                .putInt(16 + payload.size).putInt(1).putInt(8).putInt(1).put(payload)
            out.flip()
            while (out.hasRemaining()) client.write(out)
        }
    }
}
