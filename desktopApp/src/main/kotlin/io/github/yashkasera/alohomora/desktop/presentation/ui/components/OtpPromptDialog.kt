package io.github.yashkasera.alohomora.desktop.presentation.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.yashkasera.alohomora.ui.components.AlohomoraAlertDialog
import io.github.yashkasera.alohomora.ui.components.AlohomoraTextButton
import io.github.yashkasera.alohomora.ui.theme.dimens

/**
 * Asks for the code the device is displaying.
 *
 * Exists because the only OTP field used to live in the launcher dialog. Once the desktop began
 * retrying a dropped connection in place, a reconnect landed the device window in AwaitingAuth
 * with the sidebar reading "Waiting for OTP" and nowhere to type one — the session could never
 * be recovered without closing the window.
 *
 * Not dismissable by clicking away: the connection is stuck until this is answered, and an
 * accidental dismissal would leave the same dead end. Cancel disconnects explicitly.
 */
@Composable
fun OtpPromptDialog(
    onSubmit: (String) -> Unit,
    onCancel: () -> Unit,
) {
    var otp by remember { mutableStateOf("") }

    AlohomoraAlertDialog(
        onDismissRequest = {},
        title = "Authentication required",
        content = {
            Column {
                Text(
                    "Enter the 4-digit code shown on the device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Spacer(Modifier.height(MaterialTheme.dimens.margin.lg))
                OtpField(
                    value = otp,
                    onValueChange = { otp = it },
                    onSubmit = { onSubmit(otp); otp = "" },
                )
            }
        },
        confirmButton = {
            AlohomoraTextButton(
                text = "Connect",
                onClick = { onSubmit(otp); otp = "" },
                enabled = otp.length == OTP_LENGTH,
                uppercase = false,
            )
        },
        dismissButton = {
            AlohomoraTextButton(text = "Cancel", onClick = { otp = ""; onCancel() }, uppercase = false)
        },
    )
}

