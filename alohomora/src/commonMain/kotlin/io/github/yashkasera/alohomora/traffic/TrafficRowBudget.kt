package io.github.yashkasera.alohomora.traffic

import io.github.yashkasera.alohomora.common.TrafficEntry

// Android reads rows through a 2 MB CursorWindow, and one row over it makes every query that
// reaches it throw. The rest of the window is left for headers and the other columns.
internal const val ROW_BODY_BUDGET_BYTES = 1_500_000
internal const val MAX_BODY_BYTES = 1_000_000

/**
 * Trims the bodies so the whole row fits [ROW_BODY_BUDGET_BYTES], measured in UTF-8. The request
 * is fitted first because replay needs it whole; a base64 body that does not fit is dropped and
 * the request marked truncated, so replay refuses it instead of sending part of it.
 */
internal fun TrafficEntry.fittedToRowBudget(): TrafficEntry {
    var remaining = ROW_BODY_BUDGET_BYTES
    val base64 = requestBodyBase64?.takeIf { it.length <= minOf(remaining, MAX_BODY_BYTES) }
    remaining -= base64?.length ?: 0
    val request = requestBody?.fitUtf8(minOf(remaining, MAX_BODY_BYTES))
    remaining -= request?.bytes ?: 0
    val response = responseBody?.fitUtf8(minOf(remaining, MAX_BODY_BYTES))

    val droppedBase64 = requestBodyBase64 != null && base64 == null
    if (!droppedBase64 && request?.truncated != true && response?.truncated != true) return this
    return copy(
        requestBody = request?.text,
        requestBodyBase64 = base64,
        requestBodyTruncated = requestBodyTruncated || droppedBase64 || request?.truncated == true,
        responseBody = response?.text,
        responseBodyTruncated = responseBodyTruncated || response?.truncated == true,
    )
}

private class FittedText(val text: String, val bytes: Int, val truncated: Boolean)

private fun String.fitUtf8(maxBytes: Int): FittedText {
    var bytes = 0
    var i = 0
    while (i < length) {
        val c = this[i]
        val (charBytes, width) = when {
            c.code < 0x80 -> 1 to 1
            c.code < 0x800 -> 2 to 1
            c.isHighSurrogate() && i + 1 < length && this[i + 1].isLowSurrogate() -> 4 to 2
            else -> 3 to 1
        }
        if (bytes + charBytes > maxBytes) return FittedText(substring(0, i), bytes, truncated = true)
        bytes += charBytes
        i += width
    }
    return FittedText(this, bytes, truncated = false)
}
