package io.github.yashkasera.alohomora.deeplink

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Works while the console is in front. From the background Android 10+ silently blocks the start,
// which is why the desktop fires through adb on Android and only asks the device to record it.
internal class AndroidDeepLinkOpener(private val context: Context) : DeepLinkOpener {
    override suspend fun open(url: String): String? = withContext(Dispatchers.Main) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
            null
        } catch (_: ActivityNotFoundException) {
            "No app handles this link"
        } catch (e: SecurityException) {
            e.message ?: "Not allowed to open this link"
        }
    }
}
