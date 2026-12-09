package io.github.yashkasera.alohomora.traffic

import io.github.yashkasera.alohomora.common.TrafficEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TrafficRowBudgetTest {

    @Test
    fun `small bodies are left untouched`() {
        val entry = TrafficEntry(id = "a", requestBody = "{}", responseBody = "{\"ok\":true}")
        assertSame(entry, entry.fittedToRowBudget())
    }

    @Test
    fun `an oversized response is cut to the per-body cap and flagged`() {
        val entry = TrafficEntry(id = "a", responseBody = "x".repeat(MAX_BODY_BYTES + 10))

        val fitted = entry.fittedToRowBudget()

        assertEquals(MAX_BODY_BYTES, fitted.responseBody!!.length)
        assertTrue(fitted.responseBodyTruncated)
        assertFalse(fitted.requestBodyTruncated)
    }

    @Test
    fun `request and response together stay under the row budget`() {
        val entry = TrafficEntry(
            id = "a",
            requestBody = "r".repeat(MAX_BODY_BYTES),
            responseBody = "s".repeat(MAX_BODY_BYTES),
        )

        val fitted = entry.fittedToRowBudget()

        assertEquals(MAX_BODY_BYTES, fitted.requestBody!!.length)
        assertEquals(ROW_BODY_BUDGET_BYTES - MAX_BODY_BYTES, fitted.responseBody!!.length)
        assertTrue(fitted.responseBodyTruncated)
    }

    @Test
    fun `multibyte text is measured in UTF-8 and never split inside a character`() {
        val entry = TrafficEntry(id = "a", responseBody = "₹".repeat(MAX_BODY_BYTES))

        val fitted = entry.fittedToRowBudget()

        assertEquals(MAX_BODY_BYTES / 3, fitted.responseBody!!.length)
        assertTrue(fitted.responseBodyTruncated)
    }

    @Test
    fun `a base64 body that does not fit is dropped so replay refuses it`() {
        val entry = TrafficEntry(
            id = "a",
            requestBody = TrafficEntry.UNABLE_PARSE_MESSAGE,
            requestBodyBase64 = "A".repeat(MAX_BODY_BYTES + 4),
        )

        val fitted = entry.fittedToRowBudget()

        assertNull(fitted.requestBodyBase64)
        assertTrue(fitted.requestBodyTruncated)
    }
}
