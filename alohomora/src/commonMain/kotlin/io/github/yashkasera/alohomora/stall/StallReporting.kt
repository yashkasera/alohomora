package io.github.yashkasera.alohomora.stall

import io.github.yashkasera.alohomora.common.Error
import io.github.yashkasera.alohomora.common.StallEventKeys
import io.github.yashkasera.alohomora.common.formatStallDuration
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

internal data class StackGroup(val frames: List<String>, val hits: Int)

// Most-sampled first; ties keep the order they were first seen in.
internal fun List<List<String>>.groupStacks(): List<StackGroup> =
    groupingBy { it }.eachCount().entries
        .sortedByDescending { it.value }
        .map { StackGroup(it.key, it.value) }

private val FRAMEWORK_PREFIXES = listOf(
    "android.", "androidx.", "com.android.", "dalvik.", "java.", "javax.", "jdk.", "kotlin.",
    "kotlinx.", "libcore.", "sun.", "com.google.android.",
)

// The first frame outside the platform and its libraries: usually the line that actually blocked.
internal fun firstAppFrame(frames: List<String>): String? =
    frames.firstOrNull { frame -> FRAMEWORK_PREFIXES.none(frame::startsWith) } ?: frames.firstOrNull()

private const val OTHER_STACK_LIMIT = 2

internal fun StallReport.toEventProperties(): JsonObject {
    val groups = samples.groupStacks()
    val hot = groups.firstOrNull()
    return buildJsonObject {
        put(StallEventKeys.DURATION_MS, durationMillis)
        put(StallEventKeys.THRESHOLD_MS, thresholdMillis)
        screen?.let { put(StallEventKeys.SCREEN, it) }
        hot?.let { firstAppFrame(it.frames) }?.let { put(StallEventKeys.FIRST_APP_FRAME, it) }
        put(StallEventKeys.SAMPLE_COUNT, samples.size)
        if (hot != null) {
            put(StallEventKeys.HOT_STACK_HITS, hot.hits)
            putJsonArray(StallEventKeys.HOT_STACK) { hot.frames.forEach { add(it) } }
        }
        val others = groups.drop(1).take(OTHER_STACK_LIMIT)
        if (others.isNotEmpty()) {
            putJsonArray(StallEventKeys.OTHER_STACKS) {
                others.forEach { group ->
                    addJsonObject {
                        put("hits", group.hits)
                        putJsonArray("frames") { group.frames.forEach { add(it) } }
                    }
                }
            }
        }
        if (suppressedBefore > 0) put(StallEventKeys.SUPPRESSED_BEFORE, suppressedBefore)
    }
}

internal fun StallReport.toError(time: Long): Error {
    val hot = samples.groupStacks().firstOrNull()
    return Error(
        place = hot?.let { firstAppFrame(it.frames) } ?: screen,
        reason = "MainThreadStall: blocked ${formatStallDuration(durationMillis)}" +
            (screen?.let { " on $it" } ?: ""),
        stackTrace = hot?.frames?.joinToString("\n") { "\tat $it" },
        time = time,
    )
}
