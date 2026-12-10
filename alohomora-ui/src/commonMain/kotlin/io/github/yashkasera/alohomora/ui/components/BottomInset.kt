package io.github.yashkasera.alohomora.ui.components

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// The home indicator's height, for a screen whose list scrolls under it instead of stopping above
// it. fabClearanceItem and ScrollToTopButton add it; zero leaves both as before.
val LocalBottomInset = compositionLocalOf<Dp> { 0.dp }
