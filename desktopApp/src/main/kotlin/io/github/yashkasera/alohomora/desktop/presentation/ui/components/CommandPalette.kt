package io.github.yashkasera.alohomora.desktop.presentation.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import io.github.yashkasera.alohomora.desktop.presentation.ui.theme.AlohomoraMotion
import io.github.yashkasera.alohomora.desktop.app.navigationShortcutDigit
import io.github.yashkasera.alohomora.desktop.app.shortcutLabel
import io.github.yashkasera.alohomora.desktop.presentation.ui.DesktopSection
import io.github.yashkasera.alohomora.ui.components.AlohomoraHorizontalDivider
import io.github.yashkasera.alohomora.ui.components.AlohomoraSearchTextField
import io.github.yashkasera.alohomora.ui.icons.Activity
import io.github.yashkasera.alohomora.ui.icons.Camera
import io.github.yashkasera.alohomora.ui.icons.CircleHelp
import io.github.yashkasera.alohomora.ui.icons.Globe
import io.github.yashkasera.alohomora.ui.icons.GitGraph
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.icons.Link
import io.github.yashkasera.alohomora.ui.icons.Play
import io.github.yashkasera.alohomora.ui.icons.RefreshCw
import io.github.yashkasera.alohomora.ui.icons.Route
import io.github.yashkasera.alohomora.ui.icons.Search
import io.github.yashkasera.alohomora.ui.icons.Server
import io.github.yashkasera.alohomora.ui.icons.Settings
import io.github.yashkasera.alohomora.ui.icons.Trash
import io.github.yashkasera.alohomora.ui.icons.X
import io.github.yashkasera.alohomora.ui.icons.ZoomIn
import io.github.yashkasera.alohomora.ui.icons.ZoomOut
import io.github.yashkasera.alohomora.ui.theme.dimens

enum class ActionCategory(val label: String) {
    NAVIGATION("Navigation"),
    GENERAL("General"),
    DEVICE("Device"),
    DATA("Data"),
    GIT("Git"),
}

data class CommandAction(
    val id: String,
    val label: String,
    val category: ActionCategory,
    val icon: ImageVector,
    val shortcutDisplay: String? = null,
    val enabled: Boolean = true,
    val action: () -> Unit,
)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun CommandPalette(
    actions: List<CommandAction>,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedIndex by remember { mutableIntStateOf(0) }
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()

    val filtered = remember(query, actions) {
        if (query.isBlank()) {
            actions
        } else {
            actions.filter { it.label.contains(query, ignoreCase = true) }
        }
    }

    LaunchedEffect(filtered.size) {
        selectedIndex = selectedIndex.coerceIn(0, (filtered.size - 1).coerceAtLeast(0))
    }

    // Lazy item index of each action: category headers are items too, so the action index alone
    // scrolled to the wrong row once a second category appeared.
    val itemIndexOfAction = remember(filtered) {
        var headers = 0
        var lastCategory: ActionCategory? = null
        filtered.mapIndexed { index, action ->
            if (action.category != lastCategory) {
                lastCategory = action.category
                headers++
            }
            headers + index
        }
    }

    LaunchedEffect(selectedIndex, itemIndexOfAction) {
        val target = itemIndexOfAction.getOrNull(selectedIndex) ?: return@LaunchedEffect
        val info = listState.layoutInfo
        val visible = info.visibleItemsInfo.any {
            it.index == target && it.offset >= info.viewportStartOffset &&
                it.offset + it.size <= info.viewportEndOffset
        }
        if (!visible) listState.animateScrollToItem((target - 1).coerceAtLeast(0))
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    // Entrance: the palette is composed only while open (no exit to animate), so a transition state
    // flipped true on first frame springs the surface up and fades the scrim in rather than popping.
    val appear = remember { MutableTransitionState(false) }
    appear.targetState = true
    val scrimAlpha by animateFloatAsState(
        targetValue = if (appear.targetState) 0.6f else 0f,
        animationSpec = AlohomoraMotion.scrimFade,
        label = "commandPaletteScrim",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = scrimAlpha))
            .focusable()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        val gradientBrush = Brush.verticalGradient(
            colors = listOf(
                MaterialTheme.colorScheme.surfaceContainer,
                MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
        )
        AnimatedVisibility(
            visibleState = appear,
            enter = fadeIn(AlohomoraMotion.scrimFade) +
                scaleIn(AlohomoraMotion.selectionIndicator, initialScale = 0.92f) +
                slideInVertically(AlohomoraMotion.sheetEnter) { -it / 8 },
            exit = fadeOut(AlohomoraMotion.scrimFade),
        ) {
        Surface(
            modifier = Modifier
                .padding(top = 96.dp)
                .width(640.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = MaterialTheme.shapes.extraLarge,
            color = Color.Transparent,
            shadowElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier
                    .border(
                        width = MaterialTheme.dimens.stroke.small,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = MaterialTheme.shapes.extraLarge,
                    )
                    .background(gradientBrush, MaterialTheme.shapes.extraLarge)
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (event.key) {
                            Key.Escape -> {
                                onDismiss()
                                true
                            }

                            Key.DirectionDown -> {
                                if (filtered.isNotEmpty()) {
                                    selectedIndex =
                                        (selectedIndex + 1).coerceAtMost(filtered.size - 1)
                                }
                                true
                            }

                            Key.DirectionUp -> {
                                if (filtered.isNotEmpty()) {
                                    selectedIndex = (selectedIndex - 1).coerceAtLeast(0)
                                }
                                true
                            }

                            Key.Enter -> {
                                filtered.getOrNull(selectedIndex)?.let {
                                    if (it.enabled) {
                                        onDismiss(); it.action()
                                    }
                                }
                                true
                            }

                            else -> false
                        }
                    },
            ) {
                AlohomoraSearchTextField(
                    query = query,
                    onQueryChange = {
                        query = it
                        selectedIndex = 0
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(MaterialTheme.dimens.margin.lg)
                        .focusRequester(focusRequester),
                )
                AlohomoraHorizontalDivider()
                if (filtered.isEmpty()) {
                    Text(
                        "No matching commands",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(MaterialTheme.dimens.margin.xl),
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .heightIn(max = 400.dp)
                            .padding(
                                horizontal = MaterialTheme.dimens.margin.sm,
                                vertical = MaterialTheme.dimens.margin.xs,
                            ),
                    ) {
                        var lastCategory: ActionCategory? = null
                        filtered.forEachIndexed { index, action ->
                            if (action.category != lastCategory) {
                                lastCategory = action.category
                                item(key = "header_${action.category.name}") {
                                    Text(
                                        text = action.category.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(
                                            start = MaterialTheme.dimens.margin.md,
                                            top = MaterialTheme.dimens.margin.lg,
                                            bottom = MaterialTheme.dimens.margin.xs,
                                        ),
                                    )
                                }
                            }
                            item(key = action.id) {
                                CommandActionRow(
                                    action = action,
                                    isSelected = index == selectedIndex,
                                    onClick = {
                                        if (action.enabled) {
                                            onDismiss()
                                            action.action()
                                        }
                                    },
                                )
                            }
                        }
                    }

                    AlohomoraHorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = MaterialTheme.dimens.margin.xl,
                                vertical = MaterialTheme.dimens.margin.md,
                            ),
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.lg),
                    ) {
                        FooterHint("↑↓", "Navigate")
                        FooterHint("↵", "Select")
                        FooterHint("Esc", "Close")
                    }
                }

            }
        }
        }
    }
}

@Composable
private fun FooterHint(key: String, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.xs),
    ) {
        ShortcutChip(key)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CommandActionRow(
    action: CommandAction,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(
                if (isSelected) MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                else Color.Transparent,
            )
            .clickable(enabled = action.enabled, onClick = onClick)
            .padding(
                horizontal = MaterialTheme.dimens.margin.xl,
                vertical = MaterialTheme.dimens.margin.md,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
    ) {
        Icon(
            imageVector = action.icon,
            contentDescription = null,
            modifier = Modifier.size(MaterialTheme.dimens.icon.lg),
            tint = if (action.enabled) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = action.label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (action.enabled) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (action.shortcutDisplay != null) {
            ShortcutChip(action.shortcutDisplay)
        }
    }
}

@Composable
fun ShortcutChip(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .background(
                MaterialTheme.colorScheme.surfaceContainerHigh,
                MaterialTheme.shapes.extraSmall,
            )
            .padding(horizontal = MaterialTheme.dimens.margin.sm, vertical = MaterialTheme.dimens.margin.xs),
    )
}

fun buildCommandActions(
    visibleSections: List<DesktopSection>,
    onSectionChange: (DesktopSection) -> Unit,
    isConnected: Boolean,
    packageName: String?,
    selectedDeviceId: String?,
    isAndroid: Boolean,
    onShowSettings: () -> Unit,
    onShowHelp: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onResetZoom: () -> Unit,
    onClearTraffic: () -> Unit,
    onClearTraces: () -> Unit,
    onClearEvents: () -> Unit,
    onForceStop: () -> Unit,
    onLaunchApp: () -> Unit,
    onClearAppData: () -> Unit,
    onTakeScreenshot: () -> Unit,
    onRebootDevice: () -> Unit,
    onToggleWifi: () -> Unit,
    onToggleMobileData: () -> Unit,
    onClearLogcat: () -> Unit,
    onOpenDeepLinkBuilder: () -> Unit,
    onFocusSearch: () -> Unit,
    onOpenMockRules: () -> Unit,
    onOpenJourneys: () -> Unit,
    onOpenDeepLinkCatalog: () -> Unit,
    developerMode: Boolean,
    onGitSync: () -> Unit,
    onRevealRepo: () -> Unit,
    onClearErrors: () -> Unit,
): List<CommandAction> {
    val actions = mutableListOf<CommandAction>()

    visibleSections.forEachIndexed { index, section ->
        actions += CommandAction(
            id = "nav_${section.name}",
            label = section.title,
            category = ActionCategory.NAVIGATION,
            icon = section.icon,
            shortcutDisplay = navigationShortcutDigit(index)?.let { shortcutLabel("$it") },
            enabled = true,
            action = { onSectionChange(section) },
        )
    }

    actions += CommandAction(
        id = "general_settings",
        label = "Preferences",
        category = ActionCategory.GENERAL,
        icon = Icons.Settings,
        shortcutDisplay = shortcutLabel(","),
        action = onShowSettings,
    )
    actions += CommandAction(
        id = "general_help",
        label = "Keyboard shortcuts",
        category = ActionCategory.GENERAL,
        icon = Icons.CircleHelp,
        shortcutDisplay = shortcutLabel("/"),
        action = onShowHelp,
    )
    actions += CommandAction(
        id = "general_zoom_in",
        label = "Zoom in",
        category = ActionCategory.GENERAL,
        icon = Icons.ZoomIn,
        shortcutDisplay = shortcutLabel("+"),
        action = onZoomIn,
    )
    actions += CommandAction(
        id = "general_zoom_out",
        label = "Zoom out",
        category = ActionCategory.GENERAL,
        icon = Icons.ZoomOut,
        shortcutDisplay = shortcutLabel("-"),
        action = onZoomOut,
    )
    actions += CommandAction(
        id = "general_reset_zoom",
        label = "Reset zoom",
        category = ActionCategory.GENERAL,
        icon = Icons.ZoomIn,
        shortcutDisplay = shortcutLabel("0"),
        action = onResetZoom,
    )
    actions += CommandAction(
        id = "general_focus_search",
        label = "Focus search",
        category = ActionCategory.GENERAL,
        icon = Icons.Search,
        shortcutDisplay = shortcutLabel("F"),
        action = onFocusSearch,
    )

    if (isAndroid) {
        val hasPackage = !packageName.isNullOrBlank()
        val deviceReady = isConnected && !selectedDeviceId.isNullOrBlank()

        actions += CommandAction(
            id = "device_screenshot",
            label = "Take screenshot",
            category = ActionCategory.DEVICE,
            icon = Icons.Camera,
            shortcutDisplay = shortcutLabel("S", shift = true),
            enabled = deviceReady,
            action = onTakeScreenshot,
        )
        actions += CommandAction(
            id = "device_force_stop",
            label = "Force stop app",
            category = ActionCategory.DEVICE,
            icon = Icons.X,
            enabled = deviceReady && hasPackage,
            action = onForceStop,
        )
        actions += CommandAction(
            id = "device_launch",
            label = "Launch app",
            category = ActionCategory.DEVICE,
            icon = Icons.Play,
            enabled = deviceReady && hasPackage,
            action = onLaunchApp,
        )
        actions += CommandAction(
            id = "device_clear_data",
            label = "Clear app data",
            category = ActionCategory.DEVICE,
            icon = Icons.Trash,
            enabled = deviceReady && hasPackage,
            action = onClearAppData,
        )
        actions += CommandAction(
            id = "device_reboot",
            label = "Reboot device",
            category = ActionCategory.DEVICE,
            icon = Icons.RefreshCw,
            enabled = deviceReady,
            action = onRebootDevice,
        )
        actions += CommandAction(
            id = "device_wifi",
            label = "Toggle Wi-Fi",
            category = ActionCategory.DEVICE,
            icon = Icons.Globe,
            enabled = deviceReady,
            action = onToggleWifi,
        )
        actions += CommandAction(
            id = "device_data",
            label = "Toggle mobile data",
            category = ActionCategory.DEVICE,
            icon = Icons.Activity,
            enabled = deviceReady,
            action = onToggleMobileData,
        )
        actions += CommandAction(
            id = "device_clear_logcat",
            label = "Clear logcat",
            category = ActionCategory.DEVICE,
            icon = Icons.Trash,
            enabled = deviceReady,
            action = onClearLogcat,
        )
        actions += CommandAction(
            id = "device_deep_link",
            label = "Deep Link Builder",
            category = ActionCategory.DEVICE,
            icon = Icons.Link,
            shortcutDisplay = shortcutLabel("L"),
            enabled = deviceReady,
            action = onOpenDeepLinkBuilder,
        )
    }

    actions += CommandAction(
        id = "data_mock_rules",
        label = "Mock Rules",
        category = ActionCategory.DATA,
        icon = Icons.Server,
        shortcutDisplay = shortcutLabel("M", shift = true),
        enabled = isConnected,
        action = onOpenMockRules,
    )

    actions += CommandAction(
        id = "data_event_journeys",
        label = "Event Journeys",
        category = ActionCategory.DATA,
        icon = Icons.Route,
        shortcutDisplay = shortcutLabel("J", shift = true),
        // Journeys are LOCAL-first and need no device connection to author.
        enabled = true,
        action = onOpenJourneys,
    )

    actions += CommandAction(
        id = "data_deeplink_catalog",
        label = "Deep Link Catalog",
        category = ActionCategory.DATA,
        icon = Icons.Link,
        enabled = true,
        action = onOpenDeepLinkCatalog,
    )

    actions += CommandAction(
        id = "data_clear_traffic",
        label = "Clear traffic",
        category = ActionCategory.DATA,
        icon = Icons.Trash,
        enabled = isConnected,
        action = onClearTraffic,
    )
    actions += CommandAction(
        id = "data_clear_traces",
        label = "Clear traces",
        category = ActionCategory.DATA,
        icon = Icons.Trash,
        enabled = isConnected,
        action = onClearTraces,
    )
    actions += CommandAction(
        id = "data_clear_events",
        label = "Clear events",
        category = ActionCategory.DATA,
        icon = Icons.Trash,
        enabled = isConnected,
        action = onClearEvents,
    )
    actions += CommandAction(
        id = "data_clear_errors",
        label = "Clear errors",
        category = ActionCategory.DATA,
        icon = Icons.Trash,
        enabled = isConnected,
        action = onClearErrors,
    )

    // GIT: git/repo mechanics, shown only in developer mode (unhides guardrails, never new capability).
    if (developerMode) {
        actions += CommandAction(
            id = "git_sync",
            label = "Sync config repo",
            category = ActionCategory.GIT,
            icon = Icons.RefreshCw,
            enabled = true,
            action = onGitSync,
        )
        actions += CommandAction(
            id = "git_reveal_repo",
            label = "Reveal config repo",
            category = ActionCategory.GIT,
            icon = Icons.GitGraph,
            enabled = true,
            action = onRevealRepo,
        )
    }
    return actions
}
