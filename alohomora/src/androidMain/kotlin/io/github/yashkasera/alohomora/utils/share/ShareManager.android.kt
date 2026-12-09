package io.github.yashkasera.alohomora.utils.share

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileWriter

internal actual class ShareManager(private val context: Context) {
    actual fun shareText(text: String) {
        // EXTRA_TEXT rides a Binder transaction capped near 1 MB; a large body goes as a file.
        if (text.length > MAX_EXTRA_TEXT_CHARS) {
            shareFile(text, "alohomora-share.txt")
            return
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(intent, "Share")
        context.startActivity(chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    actual fun shareFile(content: String, filename: String, mimeType: String) {
        val cacheDir = context.cacheDir
        val file = File(cacheDir, filename)
        FileWriter(file).use { writer ->
            writer.write(content)
        }

        val authority = "${context.packageName}.alohomora.fileprovider"
        val contentUri = FileProvider.getUriForFile(context, authority, file)

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share")
        context.startActivity(chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private const val MAX_EXTRA_TEXT_CHARS = 200_000
