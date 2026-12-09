package io.github.yashkasera.alohomora.presentation.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import io.github.yashkasera.alohomora.ui.components.LocalBottomInset

// A Scaffold whose body is not padded at the bottom: the inset goes to the screen's list through
// LocalBottomInset, so rows scroll under the home indicator instead of stopping at a band above it.
@Composable
internal fun ConsoleScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    containerColor: Color = MaterialTheme.colorScheme.background,
    contentColor: Color = contentColorFor(containerColor),
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = topBar,
        snackbarHost = snackbarHost,
        containerColor = containerColor,
        contentColor = contentColor,
    ) { insets ->
        val direction = LocalLayoutDirection.current
        val body = PaddingValues(
            start = insets.calculateStartPadding(direction),
            top = insets.calculateTopPadding(),
            end = insets.calculateEndPadding(direction),
        )
        CompositionLocalProvider(LocalBottomInset provides insets.calculateBottomPadding()) {
            content(body)
        }
    }
}
