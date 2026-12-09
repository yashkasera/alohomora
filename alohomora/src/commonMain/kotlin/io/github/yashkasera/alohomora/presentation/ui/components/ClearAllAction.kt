package io.github.yashkasera.alohomora.presentation.ui.components

import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.github.yashkasera.alohomora.ui.components.AlohomoraIconButton
import io.github.yashkasera.alohomora.ui.components.ConfirmationBottomSheet
import io.github.yashkasera.alohomora.ui.components.ConfirmationConfig
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.icons.Trash
import io.github.yashkasera.alohomora.ui.testing.AlohomoraTestTags

/** Top-bar trash action that asks first, hidden when there is nothing to clear. Matches Traffic. */
@Composable
internal fun ClearAllAction(
    noun: String,
    hasItems: Boolean,
    onConfirm: () -> Unit,
) {
    if (!hasItems) return
    var confirming by remember { mutableStateOf(false) }
    AlohomoraIconButton(
        onClick = { confirming = true },
        modifier = Modifier.testTag(AlohomoraTestTags.Chrome.CLEAR_ALL),
    ) {
        Icon(
            Icons.Trash,
            contentDescription = "Clear all $noun",
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
    if (confirming) {
        ConfirmationBottomSheet(
            config = ConfirmationConfig(
                title = "Clear all $noun",
                message = "This deletes every captured ${noun.removeSuffix("s")} on this device. It cannot be undone.",
                confirmButtonText = "Clear all",
                isDestructive = true,
            ),
            onConfirm = {
                confirming = false
                onConfirm()
            },
            onDismiss = { confirming = false },
        )
    }
}
