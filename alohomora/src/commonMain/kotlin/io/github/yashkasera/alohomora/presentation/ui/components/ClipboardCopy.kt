package io.github.yashkasera.alohomora.presentation.ui.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.launch

private const val MAX_CLIPBOARD_CHARS = 200_000

// Android 13+ shows its own "Copied" confirmation, so a success snackbar would be a second one.
internal expect val systemConfirmsCopy: Boolean

internal data class ClipboardCopyState(
    val copy: (text: String) -> Unit,
    val snackbarHostState: SnackbarHostState,
)

@Suppress("DEPRECATION")
@Composable
internal fun rememberClipboardCopy(): ClipboardCopyState {
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    return remember(clipboard, snackbarHostState, scope) {
        ClipboardCopyState(
            copy = { text ->
                // A clip travels in one Binder transaction (about 1 MB, shared by the process), so a
                // full 1 MB body threw TransactionTooLargeException inside the host app.
                val message = if (text.length > MAX_CLIPBOARD_CHARS) {
                    "Too large to copy (${text.length / 1024} KB). Use Share instead."
                } else if (runCatching { clipboard.setText(AnnotatedString(text)) }.isSuccess) {
                    if (systemConfirmsCopy) null else "Copied to clipboard"
                } else {
                    "Could not copy to clipboard"
                }
                if (message != null) scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
                }
            },
            snackbarHostState = snackbarHostState,
        )
    }
}
