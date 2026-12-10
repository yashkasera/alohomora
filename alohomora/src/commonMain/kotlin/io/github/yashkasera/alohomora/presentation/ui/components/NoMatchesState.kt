package io.github.yashkasera.alohomora.presentation.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.yashkasera.alohomora.ui.components.AlohomoraTextButton
import io.github.yashkasera.alohomora.ui.components.EmptyState
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.icons.Search

// A list's own empty state says "nothing captured yet"; under a filter that reads as broken setup.
@Composable
internal fun NoMatchesState(
    title: String,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EmptyState(
        icon = Icons.Search,
        title = title,
        subtitle = "Nothing matches the current search or filters",
        modifier = modifier,
        action = {
            AlohomoraTextButton(text = "Clear filters", onClick = onClearFilters)
        },
    )
}
