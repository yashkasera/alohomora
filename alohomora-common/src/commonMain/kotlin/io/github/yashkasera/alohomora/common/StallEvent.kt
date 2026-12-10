package io.github.yashkasera.alohomora.common

import kotlin.math.roundToLong
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

const val STALL_EVENT_NAME = "App.Stall"

object StallEventKeys {
    const val DURATION_MS = "durationMs"
    const val THRESHOLD_MS = "thresholdMs"
    const val SCREEN = "screen"
    const val FIRST_APP_FRAME = "firstAppFrame"
    const val SAMPLE_COUNT = "sampleCount"
    const val HOT_STACK = "hotStack"
    const val HOT_STACK_HITS = "hotStackHits"
    const val OTHER_STACKS = "otherStacks"
    const val SUPPRESSED_BEFORE = "suppressedBefore"
}

val Event.isStallEvent: Boolean get() = name == STALL_EVENT_NAME

fun formatStallDuration(millis: Long): String =
    if (millis < 1_000) "$millis ms" else "${(millis / 100.0).roundToLong() / 10.0} s"

// "≥" because the watchdog only notices a stall on its next tick, so the true duration can be longer.
fun Event.stallSummary(): String? {
    if (!isStallEvent) return null
    val obj = properties as? JsonObject ?: return null
    val duration = (obj[StallEventKeys.DURATION_MS] as? JsonPrimitive)?.longOrNull ?: return null
    fun string(key: String) = (obj[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
    return buildList {
        add("Blocked ≥ ${formatStallDuration(duration)}")
        string(StallEventKeys.SCREEN)?.let(::add)
        string(StallEventKeys.FIRST_APP_FRAME)?.let { add("at $it") }
    }.joinToString(" · ")
}
