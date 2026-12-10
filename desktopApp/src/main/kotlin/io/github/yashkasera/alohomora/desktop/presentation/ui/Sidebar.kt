package io.github.yashkasera.alohomora.desktop.presentation.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.yashkasera.alohomora.desktop.app.isMacOs
import io.github.yashkasera.alohomora.desktop.app.shortcutLabel
import io.github.yashkasera.alohomora.desktop.domain.model.DevToolsConnection
import io.github.yashkasera.alohomora.desktop.domain.model.DeviceState
import io.github.yashkasera.alohomora.desktop.presentation.model.DeviceUi
import io.github.yashkasera.alohomora.ui.components.AlohomoraButtonSize
import io.github.yashkasera.alohomora.ui.components.AlohomoraIconButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraOutlinedButton
import io.github.yashkasera.alohomora.ui.components.ConnectionDotState
import io.github.yashkasera.alohomora.ui.components.ConnectionStatusDot
import io.github.yashkasera.alohomora.ui.icons.AlohomoraFull
import io.github.yashkasera.alohomora.ui.icons.Android
import io.github.yashkasera.alohomora.ui.icons.Apple
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.icons.RefreshCw
import io.github.yashkasera.alohomora.ui.icons.Search
import io.github.yashkasera.alohomora.ui.icons.X
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import io.github.yashkasera.alohomora.desktop.presentation.ui.theme.AlohomoraMotion
import io.github.yashkasera.alohomora.ui.theme.dimens

private val SidebarTopInsetMac = 40.dp

@Composable
private fun CommandPaletteSearchPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(
                horizontal = MaterialTheme.dimens.margin.md,
                vertical = MaterialTheme.dimens.margin.sm,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Search,
            contentDescription = null,
            modifier = Modifier.size(MaterialTheme.dimens.icon.sm),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(MaterialTheme.dimens.margin.sm))
        Text(
            text = "Search",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = shortcutLabel("K"),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun ColumnScope.Sidebar(
    activeSection: DesktopSection,
    onDisconnect: () -> Unit,
    onReconnect: () -> Unit,
    onSectionClick: (DesktopSection) -> Unit,
    connection: DevToolsConnection,
    devices: List<DeviceUi>,
    selectedDeviceId: String?,
    appName: String? = null,
    onOpenCommandPalette: () -> Unit = {},
    isModifierHeld: Boolean = false,
    visibleSections: List<DesktopSection> = emptyList(),
) {
    Icon(
        imageVector = Icons.AlohomoraFull,
        contentDescription = "Alohomora",
        modifier = Modifier
            .padding(top = if (isMacOs) SidebarTopInsetMac else MaterialTheme.dimens.margin.xxl)
            .padding(horizontal = MaterialTheme.dimens.margin.xxl)
            .width(148.dp),
    )

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.lg))

    CommandPaletteSearchPill(
        onClick = onOpenCommandPalette,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.dimens.margin.lg),
    )

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.lg))

    SidebarConnectionCard(
        connection = connection,
        devices = devices,
        selectedDeviceId = selectedDeviceId,
        appName = appName,
        onDisconnect = onDisconnect,
        onReconnect = onReconnect,
    )
    val navListState = rememberLazyListState()
    val fadeColor = MaterialTheme.colorScheme.surface
    val fadeHeight = MaterialTheme.dimens.margin.xxxl
    LazyColumn(
        state = navListState,
        modifier = Modifier
            .weight(1f)
            // 13 Android sections overflow a 900 px window; the fades say there is more to scroll.
            .drawWithContent {
                drawContent()
                val h = fadeHeight.toPx()
                if (navListState.canScrollBackward) {
                    drawRect(Brush.verticalGradient(listOf(fadeColor, Color.Transparent), endY = h), size = size.copy(height = h))
                }
                if (navListState.canScrollForward) {
                    drawRect(
                        Brush.verticalGradient(listOf(Color.Transparent, fadeColor), startY = size.height - h, endY = size.height),
                        topLeft = Offset(0f, size.height - h),
                        size = size.copy(height = h),
                    )
                }
            },
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.xs),
        contentPadding = PaddingValues(MaterialTheme.dimens.margin.lg),
    ) {
        itemsIndexed(visibleSections, key = { _, section -> section.title }) { index, section ->
            NavigationDrawerItem(
                label = {
                    Text(
                        text = section.title,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                },
                selected = activeSection == section,
                icon = {
                    Icon(
                        section.icon,
                        contentDescription = null,
                        modifier = Modifier.size(MaterialTheme.dimens.icon.md),
                    )
                },
                badge = {
                    // The shortcut number pops in when the modifier is held and eases back out on
                    // release — a full-expressive scale spring rather than the old instant appear.
                    AnimatedVisibility(
                        visible = isModifierHeld && index < 9,
                        enter = scaleIn(AlohomoraMotion.selectionIndicator) + fadeIn(),
                        exit = scaleOut(AlohomoraMotion.selectionIndicator) + fadeOut(),
                    ) {
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .background(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.shapes.extraSmall,
                                )
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                },
                onClick = { onSectionClick(section) },
                modifier = Modifier.height(MaterialTheme.dimens.margin.huge),
            )
        }
    }
}

@Composable
private fun SidebarConnectionCard(
    connection: DevToolsConnection,
    devices: List<DeviceUi>,
    selectedDeviceId: String?,
    appName: String? = null,
    onDisconnect: () -> Unit,
    onReconnect: () -> Unit,
) {
    val selectedOnlineDevice =
        devices.firstOrNull { it.id == selectedDeviceId && it.state == DeviceState.DEVICE }

    Column(
        modifier = Modifier
            .padding(horizontal = MaterialTheme.dimens.margin.lg)
            .border(
                MaterialTheme.dimens.stroke.small,
                MaterialTheme.colorScheme.outline,
                MaterialTheme.shapes.small,
            )
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.small)
            .fillMaxWidth()
            .padding(MaterialTheme.dimens.margin.md),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
    ) {
        if (selectedOnlineDevice == null) {
            Text(
                text = "No device connected",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val dotState = when (connection) {
                    DevToolsConnection.Disconnected -> ConnectionDotState.Disconnected
                    is DevToolsConnection.Connecting -> ConnectionDotState.Reconnecting
                    is DevToolsConnection.AwaitingAuth -> ConnectionDotState.Reconnecting
                    is DevToolsConnection.Connected -> ConnectionDotState.Connected
                    is DevToolsConnection.Reconnecting -> ConnectionDotState.Reconnecting
                    is DevToolsConnection.Failed -> ConnectionDotState.Disconnected
                }
                ConnectionStatusDot(state = dotState)
                Spacer(modifier = Modifier.width(MaterialTheme.dimens.margin.sm))
                val connectionText = when (connection) {
                    DevToolsConnection.Disconnected -> "Disconnected"
                    is DevToolsConnection.Connecting -> "Connecting ${connection.host}:${connection.port}"
                    is DevToolsConnection.AwaitingAuth ->
                        if (connection.otpRequired) "Waiting for OTP" else "Authenticating…"
                    is DevToolsConnection.Connected -> "Connected"
                    is DevToolsConnection.Reconnecting -> "Reconnecting (${connection.attempt})"

                    is DevToolsConnection.Failed -> "Connection failed"
                }
                Text(
                    text = connectionText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (connection is DevToolsConnection.Failed) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.secondary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!appName.isNullOrBlank()) {
                Text(
                    text = appName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(
                        horizontal = MaterialTheme.dimens.margin.md,
                        vertical = MaterialTheme.dimens.margin.sm,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector =
                        if (selectedOnlineDevice.platform.isIos)
                            Icons.Apple
                        else Icons.Android,
                    contentDescription = if (selectedOnlineDevice.platform.isIos) "iOS" else "Android",
                    modifier = Modifier.size(MaterialTheme.dimens.icon.standard),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(MaterialTheme.dimens.margin.sm))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedOnlineDevice.model ?: selectedOnlineDevice.id,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = selectedOnlineDevice.id,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (connection !is DevToolsConnection.Disconnected) {
                    AlohomoraIconButton(onClick = onDisconnect) {
                        Icon(Icons.X, contentDescription = "Disconnect")
                    }
                }
            }
            // A suspended iOS app accepts from its listen backlog and never answers the probe, so a
            // session can sit in AwaitingAuth with no prompt; it needs a way out too.
            val stuckAuthenticating = connection is DevToolsConnection.AwaitingAuth && !connection.otpRequired
            if (connection is DevToolsConnection.Disconnected || connection is DevToolsConnection.Failed ||
                stuckAuthenticating
            ) {
                AlohomoraOutlinedButton(
                    text = "Reconnect",
                    onClick = onReconnect,
                    size = AlohomoraButtonSize.SMALL,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.RefreshCw,
                            contentDescription = null,
                            modifier = Modifier.size(MaterialTheme.dimens.icon.sm),
                        )
                    },
                    uppercase = false,
                )
            }
        }
    }
}

@Preview
@Composable
private fun SidebarConnectionCardPreview() {
    AppTheme {
        SidebarConnectionCard(
            connection = DevToolsConnection.Disconnected,
            devices = listOf(),
            selectedDeviceId = null,
            appName = "Famapp",
            onDisconnect = { },
            onReconnect = { },
        )
    }
}
