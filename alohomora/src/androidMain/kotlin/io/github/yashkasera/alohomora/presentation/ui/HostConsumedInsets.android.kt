package io.github.yashkasera.alohomora.presentation.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal actual fun hostConsumedInsets(): WindowInsets = WindowInsets(0, 0, 0, 0)

@Composable
internal actual fun Modifier.dismissKeyboardOnTapOutside(): Modifier = this
