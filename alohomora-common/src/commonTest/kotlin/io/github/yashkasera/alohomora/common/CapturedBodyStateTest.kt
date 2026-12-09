package io.github.yashkasera.alohomora.common

import io.github.yashkasera.alohomora.replay.replayDroppedHeaderNames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CapturedBodyStateTest {
    private fun entry(
        status: Int? = 200,
        body: String? = null,
        contentType: String? = null,
        message: String? = null,
    ) = TrafficEntry(id = "t", status = status, responseBody = body, responseContentType = contentType, message = message)

    @Test
    fun `a row still in flight is pending rather than empty`() {
        assertEquals(CapturedBodyState.Pending, entry(status = null).responseBodyState())
    }

    @Test
    fun `no response carries the failure reason`() {
        val state = entry(status = TrafficEntry.STATUS_NO_RESPONSE, message = "SocketTimeoutException: timeout")
            .responseBodyState()
        assertEquals(CapturedBodyState.NoResponse("SocketTimeoutException: timeout"), state)
    }

    @Test
    fun `a missing body is empty and not an empty object`() {
        assertEquals(CapturedBodyState.Empty, entry(body = null).responseBodyState())
        assertEquals(CapturedBodyState.Json("{}", truncated = false), entry(body = "{}").responseBodyState())
    }

    @Test
    fun `placeholders map to their own states`() {
        assertEquals(CapturedBodyState.Unreadable, entry(body = TrafficEntry.UNABLE_PARSE_MESSAGE).responseBodyState())
        assertEquals(CapturedBodyState.Streamed, entry(body = CapturedBody.STREAMED_PLACEHOLDER).responseBodyState())
    }

    @Test
    fun `html under an html content type is text`() {
        val state = entry(body = "<html></html>", contentType = "text/html").responseBodyState()
        assertEquals(CapturedBodyState.Text("<html></html>", truncated = false), state)
    }

    @Test
    fun `truncation is carried through`() {
        val state = TrafficEntry(id = "t", status = 200, responseBody = "[1", responseBodyTruncated = true)
            .responseBodyState()
        assertEquals(CapturedBodyState.Json("[1", truncated = true), state)
    }

    @Test
    fun `a get has no request body state`() {
        assertNull(TrafficEntry(id = "t", method = "GET").requestBodyState())
    }

    @Test
    fun `byte counts are unknown rather than zero when missing`() {
        assertEquals("—", formatByteCount(null))
        assertEquals("—", formatByteCount(-1))
        assertEquals("0 B", formatByteCount(0))
        assertEquals("27 KB", formatByteCount(27_648))
        assertEquals("26.9 KB", formatByteCount(27_520))
        assertEquals("1.5 MB", formatByteCount(1_572_864))
    }

    @Test
    fun `status labels name the two non codes`() {
        assertEquals("Pending", TrafficEntry(id = "t", status = null).statusLabel())
        assertEquals("No response", TrafficEntry(id = "t", status = -1).statusLabel())
        assertEquals("404", TrafficEntry(id = "t", status = 404).statusLabel())
    }
}

class ReplayDroppedHeadersTest {
    @Test
    fun `redacted and client computed headers are listed as dropped`() {
        val entry = TrafficEntry(
            id = "t",
            requestHeaders = mapOf(
                "Authorization" to listOf(HeaderRedaction.REDACTED),
                "Content-Length" to listOf("12"),
                "X-Device-Id" to listOf("abc"),
            ),
        )
        assertEquals(
            listOf("Authorization", "Content-Length"),
            entry.replayDroppedHeaderNames(),
        )
    }
}
