package io.github.yashkasera.alohomora.stall

import kotlin.concurrent.Volatile

internal object StallWatchdogConfig {
    const val DEFAULT_THRESHOLD_MILLIS = 250L

    // Two beats: below that a stall cannot be told apart from the heartbeat's own scheduling slack.
    const val MIN_THRESHOLD_MILLIS = 2 * StallWatchdog.BEAT_MILLIS

    // Android's input-dispatch ANR timeout. A stall this long also goes to Errors.
    const val ANR_LEVEL_MILLIS = 5_000L

    @Volatile
    var enabled: Boolean = true

    @Volatile
    var thresholdMillis: Long = DEFAULT_THRESHOLD_MILLIS
}

// Starts or stops the watchdog to match StallWatchdogConfig.enabled. Callers gate on DevTools activation.
internal expect fun syncStallWatchdog()
