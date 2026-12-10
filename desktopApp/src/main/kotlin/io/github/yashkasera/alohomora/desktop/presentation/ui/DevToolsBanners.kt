package io.github.yashkasera.alohomora.desktop.presentation.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import io.github.yashkasera.alohomora.ui.components.AlohomoraOutlinedButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraTextButton
import io.github.yashkasera.alohomora.ui.components.ConnectionDotState
import io.github.yashkasera.alohomora.ui.components.ConnectionStatusDot
import io.github.yashkasera.alohomora.ui.components.EmptyState
import io.github.yashkasera.alohomora.ui.icons.HardDrive
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.theme.dimens

@Composable
internal fun NoDevicePanel(
    onRefresh: () -> Unit,
) {
    EmptyState(
        icon = Icons.HardDrive,
        title = "No device connected",
        subtitle = "Connect an Android device over USB or adb tcpip, or an iPhone over USB, then refresh.",
        action = {
            AlohomoraOutlinedButton(text = "Refresh devices", onClick = onRefresh, uppercase = false)
        },
    )
}

@Composable
internal fun DeviceErrorBanner(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.dimens.margin.lg, vertical = MaterialTheme.dimens.margin.sm),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        tonalElevation = MaterialTheme.dimens.margin.xs,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = MaterialTheme.dimens.margin.md,
                vertical = MaterialTheme.dimens.margin.sm,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
        ) {
            BannerMessage(text = message, modifier = Modifier.weight(1f))
            AlohomoraTextButton(
                text = "Dismiss",
                onClick = onDismiss,
                uppercase = false,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

@Composable
internal fun ReconnectingBanner(
    attempt: Int,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.dimens.margin.lg, vertical = MaterialTheme.dimens.margin.sm),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        tonalElevation = MaterialTheme.dimens.margin.xs,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = MaterialTheme.dimens.margin.md,
                vertical = MaterialTheme.dimens.margin.sm,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
        ) {
            ConnectionStatusDot(state = ConnectionDotState.Reconnecting)
            Text(
                text = "Reconnecting (attempt $attempt)…",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
internal fun ConnectionFailedBanner(
    reason: String,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.dimens.margin.lg, vertical = MaterialTheme.dimens.margin.sm),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        tonalElevation = MaterialTheme.dimens.margin.xs,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = MaterialTheme.dimens.margin.md,
                vertical = MaterialTheme.dimens.margin.sm,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
        ) {
            BannerMessage(
                text = "Connection failed: $reason. Data below is from the last session.",
                modifier = Modifier.weight(1f),
            )
            AlohomoraTextButton(
                text = "Reconnect",
                onClick = onReconnect,
                uppercase = false,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

// Two lines by default: a raw exception message can run to five, and two stacked banners then
// pushed the panel off a 600 px window. A click shows the rest.
@Composable
private fun BannerMessage(text: String, modifier: Modifier = Modifier) {
    var expanded by remember(text) { mutableStateOf(false) }
    var overflows by remember(text) { mutableStateOf(false) }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = if (expanded) Int.MAX_VALUE else 2,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow },
        modifier = modifier.then(
            if (overflows || expanded) Modifier.clickable(onClickLabel = if (expanded) "Collapse" else "Show full message") { expanded = !expanded } else Modifier,
        ),
    )
}
