package io.github.yashkasera.alohomora.presentation.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// Insets the presenting host already keeps clear of, which the console must not pad for again.
@Composable
internal expect fun hostConsumedInsets(): WindowInsets

// Clears focus on a tap nothing else handled. Only iOS needs it: Android has Back, and the iOS
// number pad and multiline fields have no key that puts the keyboard away.
@Composable
internal expect fun Modifier.dismissKeyboardOnTapOutside(): Modifier
