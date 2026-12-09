package io.github.yashkasera.alohomora.traffic

import io.github.yashkasera.alohomora.common.TrafficEntry
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSource

/** A gzipped or chunked response reports no Content-Length; its size must not read as zero or blank. */
class TrafficInterceptorResponseSizeTest {

    private class RecordingSink : TrafficWriteSink {
        val response = CompletableFuture<TrafficEntry>()
        override suspend fun insertIfAbsent(entry: TrafficEntry) = Unit
        override suspend fun upsert(entry: TrafficEntry) {
            response.complete(entry)
        }
    }

    private fun fetch(body: ResponseBody): TrafficEntry {
        val sink = RecordingSink()
        val client = OkHttpClient.Builder()
            .addInterceptor(TrafficInterceptor(TrafficCollector(showNotification = false, sink = sink)))
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body)
                    .build()
            }
            .build()
        client.newCall(Request.Builder().url("https://example.com/posts").build()).execute().close()
        return sink.response.get(5, TimeUnit.SECONDS)
    }

    private val json = """[{"id":1,"title":"chai"}]"""

    @Test
    fun `an unknown content length falls back to the captured bytes`() {
        val unknownLength = object : ResponseBody() {
            override fun contentType(): MediaType = "application/json".toMediaType()
            override fun contentLength(): Long = -1
            override fun source(): BufferedSource = Buffer().writeUtf8(json)
        }

        assertEquals(json.encodeToByteArray().size.toLong(), fetch(unknownLength).responseSize)
    }

    @Test
    fun `a reported content length is kept`() {
        val body = json.toResponseBody("application/json".toMediaType())
        assertEquals(json.length.toLong(), fetch(body).responseSize)
    }
}
