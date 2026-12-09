package io.github.yashkasera.alohomora.traffic

/**
 * Told that traffic changed; the implementation decides when to read and post. Called once per
 * completed request, so it must return immediately.
 */
internal fun interface TrafficNotificationCallback {
    fun onTrafficChanged()
}
