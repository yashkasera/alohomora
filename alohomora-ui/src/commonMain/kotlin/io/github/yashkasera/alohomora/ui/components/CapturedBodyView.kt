package io.github.yashkasera.alohomora.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import io.github.yashkasera.alohomora.common.CapturedBodyState
import io.github.yashkasera.alohomora.ui.components.jsonviewer.JsonTreeView
import io.github.yashkasera.alohomora.ui.icons.AlertTriangle
import io.github.yashkasera.alohomora.ui.icons.Clock
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import io.github.yashkasera.alohomora.ui.theme.alohomoraColors
import io.github.yashkasera.alohomora.ui.theme.dimens

/**
 * A captured response body, or a notice saying why there is none. Needs a bounded height: the JSON
 * viewer is a lazy list.
 */
@Composable
fun CapturedBodyView(
    state: CapturedBodyState,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    selectAcrossScroll: Boolean = false,
    onSearchFocused: () -> Unit = {},
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
    ) {
        val truncated = (state as? CapturedBodyState.Json)?.truncated == true ||
            (state as? CapturedBodyState.Text)?.truncated == true
        if (truncated) {
            BodyNotice(
                title = "Truncated",
                detail = "The body was over the capture limit. Only its start is shown.",
                accent = MaterialTheme.alohomoraColors.warning,
            )
        }
        when (state) {
            is CapturedBodyState.Json -> Box(modifier = Modifier.weight(1f)) {
                JsonTreeView(
                    json = state.text,
                    listState = listState,
                    selectAcrossScroll = selectAcrossScroll,
                    onSearchFocused = onSearchFocused,
                )
            }

            is CapturedBodyState.Text -> AlohomoraCodeBlock(
                content = state.text,
                isScrollable = true,
                modifier = Modifier.weight(1f, fill = false),
            )

            CapturedBodyState.Pending -> BodyNotice(
                title = "Waiting for response",
                detail = null,
                accent = MaterialTheme.colorScheme.onSurfaceVariant,
                icon = Icons.Clock,
            )

            is CapturedBodyState.NoResponse -> BodyNotice(
                title = "No response",
                detail = state.reason ?: "The request failed before any response arrived.",
                accent = MaterialTheme.colorScheme.error,
            )

            CapturedBodyState.Empty -> BodyNotice(
                title = "No body",
                detail = null,
                accent = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            CapturedBodyState.Unreadable -> BodyNotice(
                title = "Binary or unreadable body",
                detail = "Not captured as text.",
                accent = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            CapturedBodyState.Streamed -> BodyNotice(
                title = "Streamed body",
                detail = "Read by the app as a stream, so it was not captured.",
                accent = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BodyNotice(
    title: String,
    detail: String?,
    accent: Color,
    icon: ImageVector = Icons.AlertTriangle,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(accent.copy(alpha = 0.12f))
            .padding(MaterialTheme.dimens.margin.md),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(MaterialTheme.dimens.icon.md),
        )
        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.xs)) {
            Text(text = title, style = MaterialTheme.typography.labelMedium, color = accent)
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Preview
@Composable
private fun CapturedBodyViewNoResponsePreview() {
    AppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            CapturedBodyView(
                state = CapturedBodyState.NoResponse("SocketTimeoutException: timeout"),
                modifier = Modifier.padding(MaterialTheme.dimens.margin.lg),
            )
        }
    }
}
