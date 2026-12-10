package io.github.yashkasera.alohomora.deeplink

internal fun interface DeepLinkOpener {
    /** Opens [url] through the OS; returns why it failed, or null once it was handed off. */
    suspend fun open(url: String): String?
}
