package io.github.yashkasera.alohomora.traffic

import io.github.yashkasera.alohomora.common.TrafficEntry
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * A request that ends in an exception used to leave its row pending forever: nothing recorded the
 * outcome, so the failures most worth debugging showed as requests still in flight.
 */
class TrafficInterceptorFailureTest {

    private class RecordingSink : TrafficWriteSink {
        val upserts = mutableListOf<TrafficEntry>()
        val completed = CountDownLatch(1)

        override suspend fun insertIfAbsent(entry: TrafficEntry) = Unit

        override suspend fun upsert(entry: TrafficEntry) {
            synchronized(upserts) { upserts += entry }
            completed.countDown()
        }
    }

    private fun clientThrowing(sink: RecordingSink, failure: () -> Throwable) = OkHttpClient.Builder()
        .addInterceptor(TrafficInterceptor(TrafficCollector(showNotification = false, sink = sink)))
        .addInterceptor { throw failure() }
        .build()

    private val request = Request.Builder().url("https://example.com/upi/collect").build()

    @Test
    fun `a transport failure finalises the row and reaches the caller unchanged`() {
        val sink = RecordingSink()
        val timeout = SocketTimeoutException("timeout")

        val thrown = assertFailsWith<SocketTimeoutException> {
            clientThrowing(sink) { timeout }.newCall(request).execute()
        }

        assertSame(timeout, thrown)
        assertTrue(sink.completed.await(5, TimeUnit.SECONDS))
        val entry = sink.upserts.single()
        assertEquals(TrafficEntry.STATUS_NO_RESPONSE, entry.status)
        assertEquals("SocketTimeoutException: timeout", entry.message)
        assertTrue(entry.isFailed())
        assertTrue(entry.duration != null)
    }

    @Test
    fun `a canceled call is labelled as canceled`() {
        val sink = RecordingSink()
        val client = OkHttpClient.Builder()
            .addInterceptor(TrafficInterceptor(TrafficCollector(showNotification = false, sink = sink)))
            .addInterceptor { chain ->
                chain.call().cancel()
                throw IOException("Canceled")
            }
            .build()

        assertFailsWith<IOException> { client.newCall(request).execute() }

        assertTrue(sink.completed.await(5, TimeUnit.SECONDS))
        assertEquals(TrafficEntry.CANCELED_MESSAGE, sink.upserts.single().message)
    }
}
