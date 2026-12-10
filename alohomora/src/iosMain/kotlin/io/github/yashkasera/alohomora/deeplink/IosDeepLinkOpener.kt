package io.github.yashkasera.alohomora.deeplink

import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.Foundation.NSURL
import platform.UIKit.UIApplication

internal class IosDeepLinkOpener : DeepLinkOpener {
    override suspend fun open(url: String): String? = withContext(Dispatchers.Main) {
        val nsUrl = NSURL.URLWithString(url) ?: return@withContext "Not a valid URL"
        suspendCancellableCoroutine<String?> { continuation ->
            UIApplication.sharedApplication.openURL(
                nsUrl,
                options = emptyMap<Any?, Any?>(),
                completionHandler = { success ->
                    continuation.resume(if (success) null else "No app handles this link")
                },
            )
        }
    }
}
