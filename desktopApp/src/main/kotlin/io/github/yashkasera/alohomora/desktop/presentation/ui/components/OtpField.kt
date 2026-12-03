package io.github.yashkasera.alohomora.desktop.presentation.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import io.github.yashkasera.alohomora.ui.components.AlohomoraTextField

internal const val OTP_LENGTH = 4

/** The pairing-code field: digits only, focused on open, and Enter submits once the code is complete. */
@Composable
internal fun OtpField(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    AlohomoraTextField(
        value = value,
        // Filtered rather than validated on submit: the code is always four digits,
        // so anything else is a typo the user should not be able to make.
        onValueChange = { input ->
            if (input.length <= OTP_LENGTH && input.all(Char::isDigit)) onValueChange(input)
        },
        placeholder = "0000",
        singleLine = true,
        modifier = modifier
            .width(160.dp)
            .focusRequester(focus)
            .onPreviewKeyEvent { event ->
                val isEnter = event.key == Key.Enter || event.key == Key.NumPadEnter
                if (!isEnter || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (value.length == OTP_LENGTH) onSubmit()
                true
            },
    )
}
