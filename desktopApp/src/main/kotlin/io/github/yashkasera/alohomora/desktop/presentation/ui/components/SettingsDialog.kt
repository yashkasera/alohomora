package io.github.yashkasera.alohomora.desktop.presentation.ui.components

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.github.yashkasera.alohomora.desktop.app.ThemeMode
import io.github.yashkasera.alohomora.desktop.app.isShortcutModifier
import io.github.yashkasera.alohomora.desktop.mcp.AlohomoraMcpServer
import io.github.yashkasera.alohomora.desktop.mcp.McpClient
import io.github.yashkasera.alohomora.desktop.mcp.McpClientConfig
import io.github.yashkasera.alohomora.desktop.mcp.McpServerStatus
import io.github.yashkasera.alohomora.desktop.util.pickDirectory
import io.github.yashkasera.alohomora.desktop.util.pickLoadPath
import io.github.yashkasera.alohomora.desktop.data.config.ConfigRepoStatus
import io.github.yashkasera.alohomora.desktop.presentation.model.ConfigRepoUiState
import io.github.yashkasera.alohomora.desktop.presentation.model.TeamConfigCopy
import io.github.yashkasera.alohomora.desktop.presentation.ui.panels.ConfigSetupWizard
import io.github.yashkasera.alohomora.ui.components.AlohomoraAlertDialog
import io.github.yashkasera.alohomora.ui.components.AlohomoraCodeBlock
import io.github.yashkasera.alohomora.ui.components.AlohomoraFilledButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraHorizontalDivider
import io.github.yashkasera.alohomora.ui.components.AlohomoraIconButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraOutlinedButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraRadioButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraSingleChoiceToggleGroup
import io.github.yashkasera.alohomora.ui.components.AlohomoraSwitch
import io.github.yashkasera.alohomora.ui.components.AlohomoraTextButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraTextField
import io.github.yashkasera.alohomora.ui.components.AlohomoraToggleItem
import io.github.yashkasera.alohomora.ui.icons.Android
import io.github.yashkasera.alohomora.ui.icons.Check
import io.github.yashkasera.alohomora.ui.icons.Copy
import io.github.yashkasera.alohomora.ui.icons.Database
import io.github.yashkasera.alohomora.ui.icons.GitGraph
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.icons.Server
import io.github.yashkasera.alohomora.ui.icons.Settings
import io.github.yashkasera.alohomora.ui.icons.SlidersHorizontal
import io.github.yashkasera.alohomora.ui.icons.X
import io.github.yashkasera.alohomora.ui.theme.AlohomoraColorTheme
import kotlinx.coroutines.delay
import io.github.yashkasera.alohomora.ui.theme.AlohomoraThemes
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import io.github.yashkasera.alohomora.ui.theme.dimens

@Composable
fun SettingsDialog(
    isDark: Boolean,
    themeId: String,
    themeMode: ThemeMode,
    onThemeIdChange: (String) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    screenshotDir: String,
    screenshotShowToast: Boolean,
    onScreenshotDirChange: (String) -> Unit,
    onScreenshotShowToastChange: (Boolean) -> Unit,
    adbPath: String,
    adbResolvedPath: String?,
    onAdbPathChange: (String) -> Unit,
    onClearTrustTokens: () -> Unit,
    onClearMutedEvents: () -> Unit,
    onResetPreferences: () -> Unit,
    mcpEnabled: Boolean,
    mcpPort: Int,
    mcpStatus: McpServerStatus,
    mcpWriteEnabled: Boolean,
    onMcpEnabledChange: (Boolean) -> Unit,
    onMcpPortChange: (Int) -> Unit,
    onMcpWriteEnabledChange: (Boolean) -> Unit,
    configRepo: ConfigRepoUiState,
    onConfigRepoUrlChange: (String) -> Unit,
    onConfigRepoPatChange: (String) -> Unit,
    onConfigRepoConnect: () -> Unit,
    onConfigRepoInitialize: () -> Unit,
    onConfigRepoDisconnect: () -> Unit,
    onConfigRepoSync: () -> Unit,
    onDeveloperModeChange: (Boolean) -> Unit,
    onRevealRepo: () -> Unit,
    onDismiss: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f))
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Escape -> {
                        onDismiss(); true
                    }
                    Key.W if event.isShortcutModifier() -> {
                        onDismiss(); true
                    }
                    else -> false
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        var section by remember { mutableStateOf(SettingsSection.APPEARANCE) }

        Surface(
            modifier = Modifier
                .width(780.dp)
                .height(580.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = MaterialTheme.dimens.margin.xl,
                            end = MaterialTheme.dimens.margin.md,
                            top = MaterialTheme.dimens.margin.lg,
                            bottom = MaterialTheme.dimens.margin.md,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Preferences",
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                    )
                    AlohomoraIconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.X,
                            contentDescription = "Close",
                            modifier = Modifier.size(MaterialTheme.dimens.icon.lg),
                        )
                    }
                }

                AlohomoraHorizontalDivider()

                Row(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .width(200.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(MaterialTheme.dimens.margin.md),
                        verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.xs),
                    ) {
                        SettingsSection.entries.forEach { item ->
                            SettingsNavItem(
                                label = item.label,
                                icon = item.icon,
                                selected = item == section,
                                onClick = { section = item },
                            )
                        }
                    }

                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    val contentScroll = rememberScrollState()
                    val fadeColor = MaterialTheme.colorScheme.surfaceColorAtElevation(6.dp)
                    val fadeHeight = MaterialTheme.dimens.margin.xxxl
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            // Sections such as MCP run past the fixed height; the fade says so.
                            .drawWithContent {
                                drawContent()
                                if (contentScroll.canScrollForward) {
                                    val h = fadeHeight.toPx()
                                    drawRect(
                                        Brush.verticalGradient(listOf(Color.Transparent, fadeColor), startY = size.height - h, endY = size.height),
                                        topLeft = Offset(0f, size.height - h),
                                        size = size.copy(height = h),
                                    )
                                }
                            }
                            .verticalScroll(contentScroll)
                            .padding(MaterialTheme.dimens.margin.xl),
                    ) {
                        SectionHeader(section.label)
                        Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.lg))

                        when (section) {
                            SettingsSection.APPEARANCE -> AppearanceSection(
                                themeId = themeId,
                                isDark = isDark,
                                themeMode = themeMode,
                                onThemeIdChange = onThemeIdChange,
                                onThemeModeChange = onThemeModeChange,
                            )

                            SettingsSection.GENERAL -> GeneralSection(
                                screenshotDir = screenshotDir,
                                screenshotShowToast = screenshotShowToast,
                                onScreenshotDirChange = onScreenshotDirChange,
                                onScreenshotShowToastChange = onScreenshotShowToastChange,
                            )

                            SettingsSection.ADB -> AdbSection(
                                adbPath = adbPath,
                                resolvedPath = adbResolvedPath,
                                onAdbPathChange = onAdbPathChange,
                            )

                            SettingsSection.MCP -> McpServerSection(
                                enabled = mcpEnabled,
                                port = mcpPort,
                                status = mcpStatus,
                                writeEnabled = mcpWriteEnabled,
                                onEnabledChange = onMcpEnabledChange,
                                onPortChange = onMcpPortChange,
                                onWriteEnabledChange = onMcpWriteEnabledChange,
                            )

                            SettingsSection.TEAM -> TeamConfigSection(
                                state = configRepo,
                                onUrlChange = onConfigRepoUrlChange,
                                onPatChange = onConfigRepoPatChange,
                                onConnect = onConfigRepoConnect,
                                onInitialize = onConfigRepoInitialize,
                                onDisconnect = onConfigRepoDisconnect,
                                onSync = onConfigRepoSync,
                                onDeveloperModeChange = onDeveloperModeChange,
                                onRevealRepo = onRevealRepo,
                            )

                            SettingsSection.DATA -> DataSection(
                                onClearTrustTokens = onClearTrustTokens,
                                onClearMutedEvents = onClearMutedEvents,
                                onResetPreferences = onResetPreferences,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun McpServerSection(
    enabled: Boolean,
    port: Int,
    status: McpServerStatus,
    writeEnabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onPortChange: (Int) -> Unit,
    onWriteEnabledChange: (Boolean) -> Unit,
) {
    Text(
        text = "Serve data captured from your connected devices to your own AI agent (Claude Code, " +
            "Cursor) over an MCP endpoint on loopback. One server for the whole app. Reads only, " +
            "unless you turn on write tools below. Off by default.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.lg))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = enabled, role = Role.Switch, onValueChange = onEnabledChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = "Enable MCP server", style = MaterialTheme.typography.bodyMedium)
        AlohomoraSwitch(checked = enabled, onCheckedChange = null)
    }

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.lg))

    // Local text so a half-typed port doesn't fight the parsed value; only a valid port is pushed up.
    var portText by remember(port) { mutableStateOf(port.toString()) }
    AlohomoraTextField(
        value = portText,
        onValueChange = { raw ->
            val digits = raw.filter(Char::isDigit).take(5)
            portText = digits
            digits.toIntOrNull()?.let { if (it in 1..65535) onPortChange(it) }
        },
        label = "Port",
        singleLine = true,
        enabled = !enabled,
        modifier = Modifier.width(160.dp),
    )

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.lg))

    LabeledCopyBlock(label = "Endpoint", content = AlohomoraMcpServer.endpointUrl(port))

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.sm))

    val (statusText, statusColor) = when (status) {
        McpServerStatus.Stopped -> "Stopped" to MaterialTheme.colorScheme.onSurfaceVariant
        is McpServerStatus.Listening -> {
            val clients = when (status.connectedClients) {
                0 -> "no agent connected"
                1 -> "1 agent connected"
                else -> "${status.connectedClients} agents connected"
            }
            "Listening on 127.0.0.1:${status.port} · $clients" to MaterialTheme.colorScheme.primary
        }

        is McpServerStatus.Error -> "Error: ${status.message}" to MaterialTheme.colorScheme.error
    }
    Text(text = statusText, style = MaterialTheme.typography.bodySmall, color = statusColor)

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xl))
    AlohomoraHorizontalDivider()
    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xl))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = writeEnabled, enabled = enabled, role = Role.Switch, onValueChange = onWriteEnabledChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = "Allow write tools", style = MaterialTheme.typography.bodyMedium)
        AlohomoraSwitch(
            checked = writeEnabled,
            onCheckedChange = null,
            enabled = enabled,
        )
    }

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xs))

    Text(
        text = "Lets the agent replay requests, set mock rules and throttling, and clear captured data. " +
            "Clearing data always asks you to confirm here first.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xl))

    Text(
        text = "Connect your agent",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.sm))

    var selectedClient by remember { mutableStateOf(McpClient.CLAUDE_CODE) }

    AlohomoraSingleChoiceToggleGroup(
        items = McpClient.entries.map { AlohomoraToggleItem(id = it.name, label = it.label) },
        selectedId = selectedClient.name,
        onSelectedIdChange = { selectedClient = McpClient.valueOf(it) },
    )

    McpClientConfig.command(selectedClient, port)?.let { command ->
        Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.md))
        LabeledCopyBlock(label = "Command", content = command)
    }

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.md))

    LabeledCopyBlock(label = "Config", content = McpClientConfig.config(selectedClient, port))

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.sm))

    Text(
        text = McpClientConfig.hint(selectedClient),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** A right-aligned copy affordance over a code block, so the action reads as a button, not a stray label. */
@Composable
@Suppress("DEPRECATION")
private fun LabeledCopyBlock(label: String, content: String) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AlohomoraIconButton(onClick = {
            clipboard.setText(AnnotatedString(content))
            copied = true
        }) {
            Icon(
                imageVector = if (copied) Icons.Check else Icons.Copy,
                contentDescription = "Copy $label",
                modifier = Modifier.size(MaterialTheme.dimens.icon.md),
                tint = if (copied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xs))
    AlohomoraCodeBlock(content = content, isScrollable = false)
}

@Composable
private fun TeamConfigSection(
    state: ConfigRepoUiState,
    onUrlChange: (String) -> Unit,
    onPatChange: (String) -> Unit,
    onConnect: () -> Unit,
    onInitialize: () -> Unit,
    onDisconnect: () -> Unit,
    onSync: () -> Unit,
    onDeveloperModeChange: (Boolean) -> Unit,
    onRevealRepo: () -> Unit,
) {
    val status = state.status
    var showWizard by remember { mutableStateOf(false) }
    Text(
        text = "Share journeys, mock sets, and deep links with your team. Your personal config always " +
            "works with no setup — this is only for the shared ones.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.lg))

    when (status) {
        is ConfigRepoStatus.Connected -> {
            Text(text = "Connected", style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xs))
            Text(
                text = status.url,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.lg))
            Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md)) {
                AlohomoraFilledButton(text = "Sync", onClick = onSync, enabled = !state.busy, uppercase = false)
                AlohomoraOutlinedButton(text = "Disconnect", onClick = onDisconnect, enabled = !state.busy, uppercase = false)
            }
            val syncText = TeamConfigCopy.syncSummary(state.syncStatus).orEmpty()
            if (syncText.isNotEmpty()) {
                Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.sm))
                Text(
                    text = syncText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        else -> {
            if (status is ConfigRepoStatus.Error) {
                Text(
                    text = TeamConfigCopy.friendlyError(status.message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.md))
            }
            AlohomoraFilledButton(
                text = "Set up Team config",
                onClick = { showWizard = true },
                enabled = !state.busy,
                uppercase = false,
            )
        }
    }

    if (showWizard) {
        ConfigSetupWizard(
            state = state,
            onUrlChange = onUrlChange,
            onPatChange = onPatChange,
            onConnect = onConnect,
            onInitialize = onInitialize,
            onDismiss = { showWizard = false },
        )
    }

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xl))
    AlohomoraHorizontalDivider()
    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xl))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = state.developerMode, role = Role.Switch, onValueChange = onDeveloperModeChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "Developer mode", style = MaterialTheme.typography.bodyMedium)
            Text(
                text = "Exposes raw git controls for the config repo. Never bypasses branch protection.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AlohomoraSwitch(checked = state.developerMode, onCheckedChange = null)
    }
    if (state.developerMode && status is ConfigRepoStatus.Connected) {
        Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.md))
        AlohomoraTextButton(text = "Reveal repo folder", onClick = onRevealRepo, uppercase = false)
        Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xs))
        Text(
            text = status.clonePath,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private enum class SettingsSection(val label: String, val icon: ImageVector) {
    APPEARANCE("Appearance", Icons.SlidersHorizontal),
    GENERAL("General", Icons.Settings),
    ADB("ADB", Icons.Android),
    MCP("MCP server", Icons.Server),
    TEAM("Team config", Icons.GitGraph),
    DATA("Data", Icons.Database),
}

private const val PLATFORM_TOOLS_URL = "https://developer.android.com/tools/releases/platform-tools"

@Composable
private fun AdbSection(
    adbPath: String,
    resolvedPath: String?,
    onAdbPathChange: (String) -> Unit,
) {
    Text(
        text = "Alohomora uses the Android Debug Bridge (adb) to talk to devices. It is found " +
            "automatically from ANDROID_HOME, the usual SDK locations, and your PATH. Set a path " +
            "here if it can't be found — common for the installed app, which has no shell PATH.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.lg))

    // Status: reflects the live path being previewed (custom value, else auto-detected).
    val found = resolvedPath != null
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
    ) {
        Icon(
            imageVector = if (found) Icons.Check else Icons.X,
            contentDescription = null,
            modifier = Modifier.size(MaterialTheme.dimens.icon.md),
            tint = if (found) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
        Text(
            text = if (found) "adb found" else "adb not found",
            style = MaterialTheme.typography.bodyMedium,
            color = if (found) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
    }
    if (resolvedPath != null) {
        Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xs))
        Text(
            text = resolvedPath,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.lg))

    Text(
        text = "Custom adb path",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xs))
    Text(
        text = "Point at the adb binary, its platform-tools folder, or an SDK root.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.md))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlohomoraTextField(
            value = adbPath,
            onValueChange = onAdbPathChange,
            placeholder = "Auto-detect",
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(MaterialTheme.dimens.margin.sm))
        AlohomoraTextButton(
            text = "Browse",
            onClick = {
                val picked = pickLoadPath("Select the adb executable")
                if (picked != null) onAdbPathChange(picked)
            },
            uppercase = false,
        )
        if (adbPath.isNotBlank()) {
            Spacer(modifier = Modifier.width(MaterialTheme.dimens.margin.xs))
            AlohomoraTextButton(
                text = "Clear",
                onClick = { onAdbPathChange("") },
                contentColor = MaterialTheme.colorScheme.error,
                uppercase = false,
            )
        }
    }

    if (!found) {
        Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xl))
        AlohomoraHorizontalDivider()
        Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xl))

        Text(
            text = "Install adb",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.sm))
        Text(
            text = "1. Download the Android SDK Platform-Tools for your OS.\n" +
                "2. Unzip it somewhere permanent (e.g. your home folder).\n" +
                "3. Set the path above to the unzipped platform-tools folder (or the adb binary " +
                "inside it) — or add it to your PATH / set ANDROID_HOME and reopen the app.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.md))
        LabeledCopyBlock(label = "Download", content = PLATFORM_TOOLS_URL)
    }
}

@Composable
private fun SettingsNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val background =
        if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val contentColor =
        if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(background)
            .clickable(onClick = onClick)
            .padding(
                horizontal = MaterialTheme.dimens.margin.md,
                vertical = MaterialTheme.dimens.margin.sm,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(MaterialTheme.dimens.icon.md),
            tint = contentColor,
        )
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = contentColor)
    }
}

@Composable
private fun AppearanceSection(
    themeId: String,
    isDark: Boolean,
    themeMode: ThemeMode,
    onThemeIdChange: (String) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
) {
    Text(
        text = "Theme",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.sm))

    ThemePicker(selectedId = themeId, isDark = isDark, onSelect = onThemeIdChange)

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.lg))

    Text(
        text = "Mode",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.sm))

    ThemeMode.entries.forEach { mode ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .clickable { onThemeModeChange(mode) }
                .padding(vertical = MaterialTheme.dimens.margin.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlohomoraRadioButton(
                selected = themeMode == mode,
                onClick = { onThemeModeChange(mode) },
            )
            Spacer(modifier = Modifier.width(MaterialTheme.dimens.margin.sm))
            Text(
                text = when (mode) {
                    ThemeMode.SYSTEM -> "System"
                    ThemeMode.LIGHT -> "Light"
                    ThemeMode.DARK -> "Dark"
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun GeneralSection(
    screenshotDir: String,
    screenshotShowToast: Boolean,
    onScreenshotDirChange: (String) -> Unit,
    onScreenshotShowToastChange: (Boolean) -> Unit,
) {
    Text(
        text = "Screenshots",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.sm))

    Text(
        text = "Set a default save location to skip the file picker. Leave empty to always ask.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.md))

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlohomoraTextField(
            value = screenshotDir,
            onValueChange = onScreenshotDirChange,
            placeholder = "No default directory (always ask)",
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(MaterialTheme.dimens.margin.sm))
        AlohomoraTextButton(
            text = "Browse",
            onClick = {
                val dir =
                    pickDirectory("Select screenshot directory", screenshotDir.ifBlank { null })
                if (dir != null) onScreenshotDirChange(dir)
            },
            uppercase = false,
        )
        if (screenshotDir.isNotBlank()) {
            Spacer(modifier = Modifier.width(MaterialTheme.dimens.margin.xs))
            AlohomoraTextButton(
                text = "Clear",
                onClick = { onScreenshotDirChange("") },
                contentColor = MaterialTheme.colorScheme.error,
                uppercase = false,
            )
        }
    }

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.lg))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = screenshotShowToast, role = Role.Switch, onValueChange = onScreenshotShowToastChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = "Show notification on capture", style = MaterialTheme.typography.bodyMedium)
        AlohomoraSwitch(
            checked = screenshotShowToast,
            onCheckedChange = null,
        )
    }
}

@Composable
private fun DataSection(
    onClearTrustTokens: () -> Unit,
    onClearMutedEvents: () -> Unit,
    onResetPreferences: () -> Unit,
) {
    ClearAction(
        label = "Clear trusted devices",
        description = "Removes saved auth tokens. You will need to re-pair with each device.",
        confirmTitle = "Clear trusted devices?",
        confirmMessage = "All saved auth tokens will be removed. You will need to re-enter the OTP code when reconnecting to each device.",
        onConfirm = onClearTrustTokens,
    )

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.md))

    ClearAction(
        label = "Clear muted events",
        description = "Unmutes all event names across all devices.",
        confirmTitle = "Clear muted events?",
        confirmMessage = "All muted event names will be restored. Previously hidden events will appear again.",
        onConfirm = onClearMutedEvents,
    )

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.md))

    ClearAction(
        label = "Reset all preferences",
        description = "Resets theme, mode, trusted devices, and muted events.",
        confirmTitle = "Reset all preferences?",
        confirmMessage = "Theme will revert to System default, all trusted devices and muted events will be cleared.",
        onConfirm = onResetPreferences,
    )
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
private fun ThemePicker(
    selectedId: String,
    isDark: Boolean,
    onSelect: (String) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
    ) {
        AlohomoraThemes.ids.forEach { id ->
            val theme =
                if (isDark) AlohomoraThemes.darkPreview(id) else AlohomoraThemes.lightPreview(id)
            val isSelected = id == selectedId
            ThemeCard(
                theme = theme,
                isSelected = isSelected,
                onClick = { onSelect(id) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ThemeCard(
    theme: AlohomoraColorTheme,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor =
        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val borderWidth =
        if (isSelected) MaterialTheme.dimens.stroke.medium else MaterialTheme.dimens.stroke.small

    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .border(
                borderWidth,
                borderColor,
                MaterialTheme.shapes.small,
            )
            .clickable(onClick = onClick)
            .background(theme.materialColorScheme.surface)
            .padding(MaterialTheme.dimens.margin.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.xs),
        ) {
            ColorDot(theme.accent)
            ColorDot(theme.success)
            ColorDot(theme.warning)
            ColorDot(theme.info)
            ColorDot(theme.fatal)
        }
        Text(
            text = theme.displayName,
            style = MaterialTheme.typography.labelSmall,
            color = theme.materialColorScheme.onSurface,
        )
    }
}

@Composable
private fun ColorDot(color: Color) {
    Box(
        modifier = Modifier
            .size(MaterialTheme.dimens.icon.xs)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
private fun ClearAction(
    label: String,
    description: String,
    confirmTitle: String,
    confirmMessage: String,
    onConfirm: () -> Unit,
) {
    var showConfirm by remember { mutableStateOf(false) }

    if (showConfirm) {
        AlohomoraAlertDialog(
            onDismissRequest = { showConfirm = false },
            title = confirmTitle,
            content = { Text(text = confirmMessage, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                AlohomoraTextButton(
                    text = "Clear",
                    onClick = {
                        onConfirm()
                        showConfirm = false
                    },
                    contentColor = MaterialTheme.colorScheme.error,
                    uppercase = false,
                )
            },
            dismissButton = {
                AlohomoraTextButton(text = "Cancel", onClick = { showConfirm = false }, uppercase = false)
            },
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(MaterialTheme.dimens.margin.md))
        AlohomoraTextButton(
            text = "Clear",
            onClick = { showConfirm = true },
            contentColor = MaterialTheme.colorScheme.error,
            uppercase = false,
        )
    }
}
