package io.github.yashkasera.alohomora.traffic

import io.github.yashkasera.alohomora.common.CapturedBody
import io.github.yashkasera.alohomora.common.HeaderRedaction
import io.github.yashkasera.alohomora.common.TrafficEntry
import io.github.yashkasera.alohomora.devtools.NetworkRuleEngine
import io.github.yashkasera.alohomora.replay.ReplayMarker
import io.github.yashkasera.alohomora.replay.ReplayTag
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.RequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.Sink
import okio.Timeout
import okio.buffer

/**
 * OkHttp interceptor that records traffic into Alohomora.
 *
 * Governing rule: **instrumentation must never change the outcome of the host app's
 * request.** An exception from `chain.proceed` is recorded and rethrown unchanged, every
 * capture step is individually failure-tolerant, and no exception raised by this class is
 * allowed to propagate to the caller.
 */
class TrafficInterceptor(
    private val collector: TrafficCollector = TrafficCollector(),
) : Interceptor {

    @OptIn(ExperimentalUuidApi::class)
    override fun intercept(chain: Interceptor.Chain): Response {
        // A replay identifies itself with a tag, which never reaches the wire and so cannot disturb
        // a signature however this interceptor is ordered against the app's signing interceptor.
        // ReplayMarker.HEADER is honoured too, for custom handlers with no tag to set, and stripped
        // on the way out — that path does depend on ordering, which is why it is not the default.
        val original = chain.request()
        val taggedReplayOf = original.tag(ReplayTag::class.java)?.sourceTraceId
        val headerReplayOf = original.header(ReplayMarker.HEADER)
        val replayOf = taggedReplayOf ?: headerReplayOf
        val request = if (headerReplayOf == null) {
            original
        } else {
            original.newBuilder().removeHeader(ReplayMarker.HEADER).build()
        }

        // Capture is best-effort and fully isolated. Previously an OOM from the unbounded body
        // buffer, or Koin not being started, surfaced to the caller as a failed HTTP request.
        val trace = runCatching {
            val body = request.body?.snapshot()
            TrafficEntry(
                id = Uuid.random().toString(),
                // Stored encoded, exactly as sent, because replay and curl send this string back
                // as is. Decoded, `%2B` came back as `+` (a space to the server), `%26` split a
                // parameter, `%2F` moved the path, and a signed or presigned URL stopped matching
                // its signature. The Ktor and iOS paths already store the encoded form.
                url = request.url.toString(),
                method = request.method,
                scheme = request.url.scheme,
                host = request.url.host,
                path = request.url.encodedPath,
                query = request.url.query,
                requestBody = body?.text,
                time = Clock.System.now().toEpochMilliseconds(),
                requestHeaders = HeaderRedaction.redact(request.headers.toMultimap()),
                requestContentType = request.body?.contentType()?.toString(),
                requestSize = request.body?.contentLength(),
                requestBodyTruncated = body?.truncated == true,
                requestBodyBase64 = body?.base64,
                replayOf = replayOf,
            )
        }.onFailure { it.logCaptureFailure("request") }.getOrNull()

        trace?.let { runCatching { collector.onRequestSent(it) } }

        // A lookup that fails is treated as no match, so the request goes to the network as it
        // would without Alohomora. Uncaught, it was rethrown on OkHttp's dispatcher thread.
        val mockRule = runCatching { NetworkRuleEngine.findMatch(request.url.toString(), request.method) }
            .onFailure { it.logCaptureFailure("mock") }
            .getOrNull()
        if (mockRule != null && trace != null) {
            runCatching {
                trace.status = mockRule.statusCode
                trace.message = "Mocked"
                trace.responseBody = mockRule.responseBody.take(MAX_BODY_BYTES.toInt())
                trace.responseContentType = mockRule.contentType
                trace.responseSize = mockRule.responseBody.length.toLong()
                trace.duration = 0
                trace.mockedBy = mockRule.id
                collector.onResponseReceived(trace)
            }.onFailure { it.logCaptureFailure("mock") }
            return Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(mockRule.statusCode)
                .message("Mocked by Alohomora")
                .body(mockRule.responseBody.toResponseBody())
                .build()
        }

        // The catch only records and rethrows the same instance, so the caller still sees exactly
        // what it would without this interceptor. Unrecorded, the row stayed pending forever.
        val sentAtNanos = System.nanoTime()
        var response = try {
            chain.proceed(request)
        } catch (failure: Throwable) {
            if (trace != null) recordFailure(trace, failure, chain.call().isCanceled(), sentAtNanos)
            throw failure
        }

        if (trace == null) return response

        runCatching {
            var capturedBytes: Long? = null
            // Images, protobuf and the like are not read at all. Decoded as text they were corrupted
            // and, once JSON-escaped, inflated enough to push a snapshot past the frame cap.
            val contentType = response.body.contentType()?.toString()
            if (CapturedBody.isKnownBinary(contentType)) {
                trace.responseBody = TrafficEntry.UNABLE_PARSE_MESSAGE
            } else if (CapturedBody.isEventStream(contentType)) {
                // Not peeked. peekBody blocks until it has the requested bytes or the stream ends,
                // and an event stream does neither, so an EventSource saw no event until 1 MB had
                // arrived. HttpLoggingInterceptor skips this type for the same reason.
                trace.responseBody = CapturedBody.STREAMED_PLACEHOLDER
            } else {
                // One byte past the cap, so overflow is observed rather than inferred. Deriving it from
                // contentLength() is wrong for the common case: this runs as an application interceptor,
                // where a gzipped body has already been decompressed and its Content-Length stripped, so
                // any compressed response over the cap would be truncated and reported as complete.
                val peeked = response.peekBody(MAX_BODY_BYTES + 1).bytes()
                val text = CapturedBody.decodeText(peeked, MAX_BODY_BYTES.toInt())
                trace.responseBodyTruncated = text != null && peeked.size > MAX_BODY_BYTES
                trace.responseBody = text ?: TrafficEntry.UNABLE_PARSE_MESSAGE
                if (peeked.size <= MAX_BODY_BYTES) capturedBytes = peeked.size.toLong()
            }
            trace.status = response.code
            trace.message = response.message
            trace.duration = response.receivedResponseAtMillis - response.sentRequestAtMillis
            trace.responseHeaders = HeaderRedaction.redact(response.headers.toMultimap())
            trace.responseContentType = response.body.contentType()?.toString()
            // -1 for every gzipped or chunked response, which is most of them; the bytes just read are exact.
            trace.responseSize = response.body.contentLength().takeIf { it >= 0 } ?: capturedBytes
            collector.onResponseReceived(trace)
        }.onFailure { it.logCaptureFailure("response") }

        val throttle = NetworkRuleEngine.throttle
        if (throttle.latencyMs > 0) {
            runCatching { Thread.sleep(throttle.latencyMs) }
        }
        if (throttle.downloadBytesPerSec > 0) {
            runCatching {
                response = response.newBuilder()
                    .body(ThrottledResponseBody(response.body, throttle.downloadBytesPerSec))
                    .build()
            }
        }

        return response
    }

    /**
     * Reads a bounded snapshot of the request body for display and replay.
     *
     * One-shot and duplex bodies are skipped rather than read. `writeTo` consumes a one-shot
     * body, so tracing it meant the real request was sent empty or failed outright; and a
     * duplex body's `writeTo` blocks until the response is read, deadlocking the call. This
     * mirrors what OkHttp's own HttpLoggingInterceptor does.
     *
     * Every other body can be written again, `MultipartBody` included, so writing it here leaves
     * what goes on the wire untouched. A body that is not text keeps its bytes for replay.
     */
    private fun RequestBody.snapshot(): BodySnapshot {
        if (isDuplex() || isOneShot()) return BodySnapshot(TrafficEntry.UNABLE_PARSE_MESSAGE)
        val contentType = contentType()?.toString()
        // A binary upload over the cap would only be refused, so it is never materialised to find
        // that out. Content-Length is reliable here, unlike on a response: this is the body the
        // app built, before any transport encoding. -1 (unknown) falls through and is read.
        if (CapturedBody.isKnownBinary(contentType) && contentLength() > MAX_BODY_BYTES) {
            return BodySnapshot(TrafficEntry.UNABLE_PARSE_MESSAGE)
        }
        return try {
            // Keeps one byte past the cap (so decodeText can cut on a character boundary) and only
            // counts the rest. A Buffer took the whole body, so a 10 MB multipart upload sat in heap.
            val capped = CappedSink(MAX_BODY_BYTES + 1)
            capped.buffer().use { writeTo(it) }
            val size = capped.totalBytes
            val bytes = capped.kept.readByteArray()
            // Strict, unlike readUtf8: a lenient decode swapped invalid bytes for U+FFFD, so
            // replaying a binary body sent different bytes. Binary is kept as base64 instead.
            val captured = CapturedBody.requestBody(bytes, size, MAX_BODY_BYTES.toInt(), contentType)
            BodySnapshot(captured.text, captured.truncated, captured.base64)
        } catch (e: Exception) {
            BodySnapshot(TrafficEntry.UNABLE_PARSE_MESSAGE)
        }
    }

    /**
     * A captured body plus whether it is complete, and its bytes when it is not text.
     *
     * Carried alongside the text rather than inferred from the `…truncated` suffix, because replay
     * has to refuse a partial body and a real body may contain that text.
     */
    private data class BodySnapshot(
        val text: String,
        val truncated: Boolean = false,
        val base64: String? = null,
    )

    private fun recordFailure(trace: TrafficEntry, failure: Throwable, canceled: Boolean, sentAtNanos: Long) {
        runCatching {
            trace.status = TrafficEntry.STATUS_NO_RESPONSE
            trace.message = if (canceled) {
                TrafficEntry.CANCELED_MESSAGE
            } else {
                "${failure.javaClass.simpleName}: ${failure.message.orEmpty()}"
            }
            trace.duration = (System.nanoTime() - sentAtNanos) / 1_000_000
            collector.onResponseReceived(trace)
        }.onFailure { it.logCaptureFailure("failure") }
    }

    private class CappedSink(private val limit: Long) : Sink {
        val kept = Buffer()
        var totalBytes = 0L
            private set

        override fun write(source: Buffer, byteCount: Long) {
            val keep = minOf(byteCount, limit - kept.size).coerceAtLeast(0)
            if (keep > 0) kept.write(source, keep)
            source.skip(byteCount - keep)
            totalBytes += byteCount
        }

        override fun flush() = Unit
        override fun timeout(): Timeout = Timeout.NONE
        override fun close() = Unit
    }

    private fun Throwable.logCaptureFailure(stage: String) {
        println("[Alohomora] Failed to capture $stage trace: $message")
    }

    private companion object {
        const val MAX_BODY_BYTES = 1_000_000L
    }
}
