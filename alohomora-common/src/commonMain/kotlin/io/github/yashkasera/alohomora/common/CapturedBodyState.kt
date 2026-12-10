package io.github.yashkasera.alohomora.common

import kotlin.math.round

/**
 * What a console should show in place of a captured body.
 *
 * Both consoles used to hand any body straight to the JSON viewer with `?: "{}"`, so a request that
 * never got a response, an empty 204 and a genuine `{}` all looked the same.
 */
sealed interface CapturedBodyState {
    data object Pending : CapturedBodyState
    data class NoResponse(val reason: String?) : CapturedBodyState
    data object Empty : CapturedBodyState
    data object Unreadable : CapturedBodyState
    data object Streamed : CapturedBodyState
    data class Json(val text: String, val truncated: Boolean) : CapturedBodyState
    data class Text(val text: String, val truncated: Boolean) : CapturedBodyState
}

fun TrafficEntry.responseBodyState(): CapturedBodyState = when {
    isPending() -> CapturedBodyState.Pending
    status == TrafficEntry.STATUS_NO_RESPONSE -> CapturedBodyState.NoResponse(message?.takeIf { it.isNotBlank() })
    else -> bodyState(responseBody, responseContentType, responseBodyTruncated)
}

/** Null when there is no request body at all, which is the normal case for a GET. */
fun TrafficEntry.requestBodyState(): CapturedBodyState? {
    if (requestBody.isNullOrBlank()) return null
    return bodyState(requestBody, requestContentType, requestBodyTruncated)
}

private fun bodyState(body: String?, contentType: String?, truncated: Boolean): CapturedBodyState = when {
    body.isNullOrBlank() -> CapturedBodyState.Empty
    body == TrafficEntry.UNABLE_PARSE_MESSAGE -> CapturedBodyState.Unreadable
    body == CapturedBody.STREAMED_PLACEHOLDER -> CapturedBodyState.Streamed
    looksLikeJson(body, contentType) -> CapturedBodyState.Json(body, truncated)
    else -> CapturedBodyState.Text(body, truncated)
}

private fun looksLikeJson(body: String, contentType: String?): Boolean {
    val first = body.firstOrNull { !it.isWhitespace() }
    return first == '{' || first == '[' || contentType?.contains("json", ignoreCase = true) == true
}

/** Status as a short label: a pending row has no code, and -1 is not one a user should decode. */
fun TrafficEntry.statusLabel(): String = when {
    isPending() -> "Pending"
    status == TrafficEntry.STATUS_NO_RESPONSE -> "No response"
    else -> status.toString()
}

/** "—" when unknown, never "0 B": a body whose length was not reported is not empty. */
fun formatByteCount(bytes: Long?): String {
    if (bytes == null || bytes < 0) return "—"
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "${oneDecimal(kb)} KB"
    return "${oneDecimal(kb / 1024.0)} MB"
}

fun formatDuration(millis: Long?): String = when {
    millis == null || millis < 0 -> "—"
    millis < 1000 -> "$millis ms"
    else -> "${oneDecimal(millis / 1000.0)} s"
}

private fun oneDecimal(value: Double): String {
    val rounded = round(value * 10) / 10
    return if (rounded >= 100 || rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString()
}
