package io.github.yashkasera.alohomora.desktop.presentation.ui.panels

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.yashkasera.alohomora.common.BinaryBodyPreview
import io.github.yashkasera.alohomora.common.CapturedBodyState
import io.github.yashkasera.alohomora.common.DateUtils
import io.github.yashkasera.alohomora.common.formatByteCount
import io.github.yashkasera.alohomora.common.formatDuration
import io.github.yashkasera.alohomora.common.requestBodyState
import io.github.yashkasera.alohomora.common.responseBodyState
import io.github.yashkasera.alohomora.common.statusLabel
import io.github.yashkasera.alohomora.common.TrafficEntry
import io.github.yashkasera.alohomora.desktop.app.DesktopBuildConfig
import io.github.yashkasera.alohomora.desktop.presentation.model.TrafficUiState
import io.github.yashkasera.alohomora.desktop.presentation.model.trafficSubtitle
import io.github.yashkasera.alohomora.desktop.presentation.ui.components.AlohomoraSideSheet
import io.github.yashkasera.alohomora.desktop.presentation.ui.components.ClearCapturedDialog
import io.github.yashkasera.alohomora.desktop.presentation.ui.components.KeyValueRow
import io.github.yashkasera.alohomora.desktop.presentation.ui.components.LocalCopyFeedback
import io.github.yashkasera.alohomora.desktop.presentation.ui.components.SectionLabel
import io.github.yashkasera.alohomora.desktop.presentation.ui.components.SlackShareDialog
import io.github.yashkasera.alohomora.desktop.presentation.ui.components.TrafficExportDialog
import io.github.yashkasera.alohomora.desktop.presentation.ui.components.TrafficItem
import io.github.yashkasera.alohomora.desktop.presentation.viewmodel.DevToolsViewModel
import io.github.yashkasera.alohomora.desktop.presentation.viewmodel.NetworkRulesViewModel
import io.github.yashkasera.alohomora.desktop.presentation.viewmodel.TrafficViewModel
import io.github.yashkasera.alohomora.desktop.util.pickSavePath
import io.github.yashkasera.alohomora.replay.replayBlockedReason
import io.github.yashkasera.alohomora.replay.replayDroppedHeaderNames
import io.github.yashkasera.alohomora.replay.toReplayRequest
import io.github.yashkasera.alohomora.ui.components.AlohomoraChip
import io.github.yashkasera.alohomora.ui.components.AlohomoraCodeBlock
import io.github.yashkasera.alohomora.ui.components.AlohomoraDropdownMenu
import io.github.yashkasera.alohomora.ui.components.AlohomoraDropdownMenuItem
import io.github.yashkasera.alohomora.ui.components.AlohomoraFilterChip
import io.github.yashkasera.alohomora.ui.components.AlohomoraHeaderList
import io.github.yashkasera.alohomora.ui.components.AlohomoraHorizontalDivider
import io.github.yashkasera.alohomora.ui.components.CapturedBodyView
import io.github.yashkasera.alohomora.ui.components.CollapsingHeaderLayout
import io.github.yashkasera.alohomora.ui.components.toHeaderText
import io.github.yashkasera.alohomora.ui.components.AlohomoraIconButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraOutlinedButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraPrimaryTabRow
import io.github.yashkasera.alohomora.ui.components.AlohomoraSearchTextField
import io.github.yashkasera.alohomora.ui.components.AlohomoraTab
import io.github.yashkasera.alohomora.ui.components.AlohomoraTextButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraTopBar
import io.github.yashkasera.alohomora.ui.components.AlohomoraTriStateCheckbox
import io.github.yashkasera.alohomora.ui.components.EmptyState
import io.github.yashkasera.alohomora.ui.components.FollowNewest
import io.github.yashkasera.alohomora.ui.components.MethodBadge
import io.github.yashkasera.alohomora.ui.components.ScrollToTopButton
import io.github.yashkasera.alohomora.ui.components.TopBarLayout
import io.github.yashkasera.alohomora.ui.components.fabClearanceItem
import io.github.yashkasera.alohomora.ui.components.jsonviewer.JsonTreeView
import io.github.yashkasera.alohomora.ui.icons.ChevronDown
import io.github.yashkasera.alohomora.ui.icons.ChevronRight
import io.github.yashkasera.alohomora.ui.icons.Copy
import io.github.yashkasera.alohomora.ui.icons.Download
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.icons.Repeat
import io.github.yashkasera.alohomora.ui.icons.Route
import io.github.yashkasera.alohomora.ui.icons.Save
import io.github.yashkasera.alohomora.ui.icons.ScrollText
import io.github.yashkasera.alohomora.ui.icons.Search
import io.github.yashkasera.alohomora.ui.icons.Server
import io.github.yashkasera.alohomora.ui.icons.Slack
import io.github.yashkasera.alohomora.ui.icons.Terminal
import io.github.yashkasera.alohomora.ui.icons.Trash
import io.github.yashkasera.alohomora.ui.icons.Upload
import io.github.yashkasera.alohomora.ui.icons.X
import io.github.yashkasera.alohomora.ui.theme.alohomoraColors
import io.github.yashkasera.alohomora.ui.theme.dimens
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TrafficPanel(
    trafficViewModel: TrafficViewModel,
    networkRulesViewModel: NetworkRulesViewModel,
    onLogClick: (TrafficEntry) -> Unit,
    onOpenMockRules: () -> Unit = {},
    searchFocusTrigger: Long = 0L,
) {
    val uiState by trafficViewModel.uiState.collectAsState()
    val query by trafficViewModel.query.collectAsState()
    val lazyListState = rememberLazyListState()
    var showClearConfirmation by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            AlohomoraTopBar(
                title = "Traffic",
                layout = TopBarLayout.START_ALIGNED,
                subtitle = trafficSubtitle(uiState),
                actions = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NetworkRulesActions(
                            viewModel = networkRulesViewModel,
                            onOpenMockRules = onOpenMockRules,
                        )
                        AlohomoraFilterChip(
                            label = if (uiState.selectionMode && uiState.selectedCount > 0)
                                "${uiState.selectedCount} selected"
                            else "Select",
                            selected = uiState.selectionMode,
                            uppercase = false,
                            onClick = trafficViewModel::toggleSelectionMode,
                        )
                    }
                    AlohomoraIconButton(onClick = { showClearConfirmation = true }) {
                        Icon(
                            imageVector = Icons.Trash,
                            contentDescription = "Clear all traffic",
                        )
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            AnimatedVisibility(uiState.selectionMode) {
                SelectionToolbar(
                    selectedCount = uiState.selectedCount,
                    totalCount = uiState.entries.size,
                    allSelected = uiState.allFilteredSelected,
                    onSelectAll = trafficViewModel::selectAll,
                    onDeselectAll = trafficViewModel::deselectAll,
                    onExport = {
                        showExportDialog = true
                    },
                )
            }

            TrafficFilters(
                state = uiState,
                query = query,
                onQueryChange = trafficViewModel::onQueryChange,
                onMethodToggle = trafficViewModel::onMethodToggle,
                onErrorsOnlyChange = trafficViewModel::onErrorsOnlyChange,
                onClearFilters = trafficViewModel::clearFilters,
                searchFocusTrigger = searchFocusTrigger,
            )
            AlohomoraHorizontalDivider()

            Box(modifier = Modifier.fillMaxSize()) {
                if (uiState.entries.isEmpty()) {
                    TrafficEmptyState(uiState, onClearFilters = trafficViewModel::clearFilters)
                } else {
                    LazyColumn(
                        state = lazyListState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
                        contentPadding = PaddingValues(
                            MaterialTheme.dimens.margin.md,
                        ),
                    ) {
                        items(uiState.entries, key = { log -> log.id }) { log ->
                            TrafficItem(
                                call = log,
                                onClick = {
                                    trafficViewModel.markViewed(log)
                                    onLogClick(log)
                                },
                                selectionMode = uiState.selectionMode,
                                selected = log.id in uiState.selectedIds,
                                onSelectionToggle = { trafficViewModel.toggleSelected(log.id) },
                                onLongClick = {
                                    if (!uiState.selectionMode) {
                                        trafficViewModel.startSelectionWith(log.id)
                                    }
                                },
                            )
                        }
                        fabClearanceItem()
                    }
                    ScrollToTopButton(lazyListState)
                }
            }
        }
        FollowNewest(lazyListState, newestKey = uiState.entries.firstOrNull()?.id)
    }

    if (showClearConfirmation) {
        ClearCapturedDialog(
            title = "Clear all traffic?",
            message = "Captured traffic will be deleted from the device. This cannot be undone.",
            onConfirm = {
                trafficViewModel.clearTraffic()
                showClearConfirmation = false
            },
            onDismiss = { showClearConfirmation = false },
        )
    }

    if (showExportDialog) {
        TrafficExportDialog(
            entryCount = uiState.exportableCount,
            onExport = { format ->
                showExportDialog = false
                val timestamp = java.time.LocalDateTime.now()
                    .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
                val path = pickSavePath(
                    defaultName = "traffic-export-$timestamp${format.extension}",
                    dialogTitle = format.dialogTitle,
                    extension = format.extension,
                )
                if (path != null) {
                    trafficViewModel.exportTraffic(format, path, DesktopBuildConfig.version)
                }
            },
            onDismiss = { showExportDialog = false },
        )
    }
}

@Composable
private fun SelectionToolbar(
    selectedCount: Int,
    totalCount: Int,
    allSelected: Boolean,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onExport: () -> Unit,
) {
    Surface {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = MaterialTheme.dimens.margin.xxl,
                    vertical = MaterialTheme.dimens.margin.sm,
                ),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val triState = when {
                selectedCount == 0 -> ToggleableState.Off
                allSelected -> ToggleableState.On
                else -> ToggleableState.Indeterminate
            }
            AlohomoraTriStateCheckbox(
                state = triState,
                onClick = { if (allSelected) onDeselectAll() else onSelectAll() },
            )
            Text(
                text = "$selectedCount of $totalCount selected",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.weight(1f),
            )
            AlohomoraTextButton(text = "Select All", onClick = onSelectAll, enabled = !allSelected, uppercase = false)
            AlohomoraTextButton(
                text = "Deselect All",
                onClick = onDeselectAll,
                enabled = selectedCount != 0,
                uppercase = false,
            )
            AlohomoraOutlinedButton(
                text = "Export",
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Download,
                        contentDescription = "Export traffic",
                        modifier = Modifier.size(MaterialTheme.dimens.icon.sm)
                    )
                },
                onClick = onExport,
                enabled = selectedCount != 0,
                uppercase = false,
            )
        }
    }
}

@Composable
private fun TrafficFilters(
    state: TrafficUiState,
    query: String,
    onQueryChange: (String) -> Unit,
    onMethodToggle: (String) -> Unit,
    onErrorsOnlyChange: (Boolean) -> Unit,
    onClearFilters: () -> Unit,
    searchFocusTrigger: Long = 0L,
) {
    val searchFocus = remember { FocusRequester() }
    LaunchedEffect(searchFocusTrigger) {
        if (searchFocusTrigger > 0) searchFocus.requestFocus()
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = MaterialTheme.dimens.margin.xxl,
                    vertical = MaterialTheme.dimens.margin.sm,
                ),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlohomoraSearchTextField(
                query = query,
                onQueryChange = onQueryChange,
                onClear = { onQueryChange("") },
                modifier = Modifier.weight(1f).focusRequester(searchFocus),
            )
            // Counted in the label so the chip reports whether pressing it will show anything, rather than
            // making the user press it to find out.
            AlohomoraFilterChip(
                label = if (state.errorCount > 0) "Errors · ${state.errorCount}" else "Errors",
                selected = state.filters.errorsOnly,
                uppercase = false,
                onClick = { onErrorsOnlyChange(!state.filters.errorsOnly) },
            )
            if (state.filters.hasFilter) {
                AlohomoraFilterChip(
                    label = "Clear filters",
                    selected = false,
                    onClick = onClearFilters,
                    uppercase = false,
                )
            }
        }

        if (state.methods.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = MaterialTheme.dimens.margin.xxl,
                        end = MaterialTheme.dimens.margin.xxl,
                        bottom = MaterialTheme.dimens.margin.sm,
                    ),
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(state.methods, key = { it }) { method ->
                    // An include set, so nothing selected shows everything: with no chip lit the list is
                    // unfiltered rather than empty.
                    AlohomoraFilterChip(
                        label = "$method · ${state.methodCounts[method] ?: 0}",
                        selected = method in state.filters.methods,
                        uppercase = false,
                        onClick = { onMethodToggle(method) },
                    )
                }
            }
        }
    }
}

/**
 * Distinguishes "nothing captured" from "the filters hid it all", the way the Traces panel does — the two
 * need opposite actions from the reader.
 */
@Composable
private fun TrafficEmptyState(state: TrafficUiState, onClearFilters: () -> Unit) {
    if (state.totalCount == 0) {
        EmptyState(
            icon = Icons.Server,
            title = "No traffic yet",
            subtitle = "Requests appear here as the connected app makes them.",
            setup = "OkHttpClient.Builder()\n    .addInterceptor(TrafficInterceptor())\n    .build()",
        )
    } else {
        EmptyState(
            icon = Icons.Search,
            title = "No requests match",
            subtitle = "${state.totalCount} captured. Clear the filters to see them.",
            action = {
                AlohomoraOutlinedButton(text = "Clear filters", onClick = onClearFilters, uppercase = false)
            },
        )
    }
}

/**
 * Narrower than the Traces sheet: three tabs of key-value rows and a JSON tree need far less
 * horizontal room than a waterfall, where width buys time resolution.
 */
private const val TRAFFIC_SHEET_WIDTH_FRACTION = 0.5f

@Composable
fun TrafficDetailsSideSheet(
    traffic: TrafficEntry?,
    devToolsViewModel: DevToolsViewModel,
    networkRulesViewModel: NetworkRulesViewModel? = null,
    onOpenMockRules: () -> Unit = {},
    onOpenTraffic: (TrafficEntry) -> Unit = {},
    onDismiss: () -> Unit,
) {
    // Keyed on the entry, not bare `remember`: this composable is reused as the selection changes,
    // so an un-keyed flag stays true across the switch and the dialog reopens for whichever entry
    // was clicked next. For replay that means a request the user never composed, pre-filled and one
    // click from being sent for real.
    var showSlackShareDialog by remember(traffic?.id) { mutableStateOf(false) }
    var showReplayDialog by remember(traffic?.id) { mutableStateOf(false) }
    var showCopyMenu by remember(traffic?.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val slackShareError by devToolsViewModel.slackShareError.collectAsState()
    val buildInfo by devToolsViewModel.buildInfo.collectAsState()
    val replayState by devToolsViewModel.replayState.collectAsState()
    val isSlackConfigured = buildInfo?.slackWebhookUrl.isNullOrBlank().not()

    // Null when the device cannot replay at all, or when this particular entry cannot be
    // reproduced — a truncated or uncaptured body, or a binary one the app's handler cannot send.
    // All of these hide the action rather than offering one that would send wrong data.
    val replayRequest = traffic
        ?.takeIf { replayState.supported }
        ?.toReplayRequest(replayState.binarySupported)
    val replayBlockedReason = traffic?.replayBlockedReason(replayState.binarySupported)

    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val copyFeedback = LocalCopyFeedback.current

    AlohomoraSideSheet(
        visible = traffic != null,
        onDismiss = onDismiss,
        widthFraction = TRAFFIC_SHEET_WIDTH_FRACTION,
        header = {
            if (traffic != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = MaterialTheme.dimens.margin.xl,
                            vertical = MaterialTheme.dimens.margin.md,
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = traffic.path ?: traffic.url ?: "-",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = traffic.host ?: "-",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (replayState.supported) {
                        AlohomoraIconButton(
                            onClick = { showReplayDialog = true },
                            enabled = replayRequest != null &&
                                !replayState.isInFlight(traffic.id),
                        ) {
                            Icon(
                                imageVector = Icons.Repeat,
                                contentDescription = replayBlockedReason?.message
                                    ?: "Replay this request",
                            )
                        }
                    }
                    Box {
                        AlohomoraIconButton(onClick = { showCopyMenu = true }) {
                            Icon(
                                imageVector = Icons.Copy,
                                contentDescription = "Copy or save this request",
                            )
                        }
                        TrafficCopyMenu(
                            expanded = showCopyMenu,
                            traffic = traffic,
                            onCopy = { text, feedback ->
                                clipboardManager.setText(AnnotatedString(text))
                                copyFeedback(feedback)
                            },
                            onSaveAsFile = {
                                val path = pickSavePath(
                                    defaultName = "request_${traffic.id}.txt",
                                    dialogTitle = "Save request as text",
                                    extension = ".txt",
                                )
                                if (path != null) {
                                    val text = traffic.generateTransactionText()
                                    scope.launch {
                                        val saved = withContext(Dispatchers.IO) {
                                            runCatching { File(path).writeText(text) }
                                        }
                                        copyFeedback(
                                            if (saved.isSuccess) "Saved ${File(path).name}" else "Couldn't save file",
                                        )
                                    }
                                }
                            },
                            onDismiss = { showCopyMenu = false },
                        )
                    }
                    if (networkRulesViewModel != null) {
                        val networkRulesSupported by networkRulesViewModel.networkRulesSupported.collectAsState()
                        if (networkRulesSupported) {
                            AlohomoraIconButton(
                                onClick = {
                                    networkRulesViewModel.addRuleFromTraffic(traffic)
                                    onOpenMockRules()
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Route,
                                    contentDescription = "Create mock from this request",
                                )
                            }
                        }
                    }
                    if (isSlackConfigured) {
                        AlohomoraIconButton(onClick = { showSlackShareDialog = true }) {
                            Icon(
                                imageVector = Icons.Slack,
                                contentDescription = "Share to Slack",
                            )
                        }
                    }
                    AlohomoraIconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.X, contentDescription = "Close")
                    }
                }
            }
        },
    ) {
        if (traffic != null) {
            val allTraffic by devToolsViewModel.traffic.collectAsState()
            val replaySource = remember(traffic.replayOf, allTraffic) {
                traffic.replayOf?.let { id -> allTraffic.firstOrNull { it.id == id } }
            }
            DesktopTrafficDetailsContent(
                traffic = traffic,
                replaySource = replaySource,
                onOpenTraffic = onOpenTraffic,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    // Closes the dialog once a replay comes back clean, so success needs no extra click. A failure
    // leaves it open with the error and the user's edits intact — the usual cause is something in
    // the form itself.
    val replayInFlight = traffic != null && replayState.isInFlight(traffic.id)
    val replayError = traffic?.let { replayState.errorFor(it.id) }
    LaunchedEffect(replayInFlight, replayError) {
        if (showReplayDialog && !replayInFlight && replayError == null) showReplayDialog = false
    }

    if (replayRequest != null) {
        ReplayRequestSideSheet(
            visible = showReplayDialog,
            initial = replayRequest,
            inFlight = replayState.isInFlight(traffic.id),
            droppedHeaders = remember(traffic.id) { traffic.replayDroppedHeaderNames() },
            error = replayState.errorFor(traffic.id),
            onDismiss = {
                showReplayDialog = false
                devToolsViewModel.dismissReplayError(traffic.id)
            },
            onSend = devToolsViewModel::replayTraffic,
        )
    }

    traffic?.let {
        if (showSlackShareDialog) {
            SlackShareDialog(
                isConfigured = isSlackConfigured,
                currentWebhookUrl = buildInfo?.slackWebhookUrl,
                shareError = slackShareError,
                onDismiss = {
                    showSlackShareDialog = false
                    devToolsViewModel.clearSlackShareError()
                },
                onShareCurl = { email ->
                    devToolsViewModel.shareCurlToSlack(traffic, email) {
                        showSlackShareDialog = false
                    }
                },
                onShareText = { email ->
                    devToolsViewModel.shareTextToSlack(traffic, email) {
                        showSlackShareDialog = false
                    }
                },
                onClearError = devToolsViewModel::clearSlackShareError,
            )
        }
    }
}

// Mirrors the mobile console's share sheet (cURL / text / file), plus the two bodies on their own.
@Composable
private fun TrafficCopyMenu(
    expanded: Boolean,
    traffic: TrafficEntry,
    onCopy: (text: String, feedback: String) -> Unit,
    onSaveAsFile: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlohomoraDropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        TrafficCopyMenuItem("Copy as cURL", Icons.Terminal) {
            onDismiss()
            onCopy(traffic.curlCommand(), "Copied as cURL")
        }
        TrafficCopyMenuItem("Copy as text", Icons.ScrollText) {
            onDismiss()
            onCopy(traffic.generateTransactionText(), "Copied as text")
        }
        TrafficCopyMenuItem(
            label = "Copy request body",
            icon = Icons.Upload,
            enabled = traffic.requestBodyBase64 == null && !traffic.requestBody.isNullOrBlank(),
        ) {
            onDismiss()
            onCopy(traffic.requestBody.orEmpty(), "Copied request body")
        }
        TrafficCopyMenuItem(
            label = "Copy response body",
            icon = Icons.Download,
            enabled = !traffic.responseBody.isNullOrBlank(),
        ) {
            onDismiss()
            onCopy(traffic.responseBody.orEmpty(), "Copied response body")
        }
        TrafficCopyMenuItem("Save as .txt file", Icons.Save) {
            onDismiss()
            onSaveAsFile()
        }
    }
}

@Composable
private fun TrafficCopyMenuItem(
    label: String,
    icon: ImageVector,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    AlohomoraDropdownMenuItem(
        text = { Text(label, style = MaterialTheme.typography.bodyMedium) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(MaterialTheme.dimens.icon.md),
            )
        },
        enabled = enabled,
        onClick = onClick,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DesktopTrafficDetailsContent(
    traffic: TrafficEntry,
    modifier: Modifier = Modifier,
    replaySource: TrafficEntry? = null,
    onOpenTraffic: (TrafficEntry) -> Unit = {},
) {
    val tabs = listOf("Overview", "Request", "Response")
    val pagerState = rememberPagerState(pageCount = { tabs.size })
    val scope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val copyFeedback = LocalCopyFeedback.current
    val copyText: (String) -> Unit = { text ->
        clipboardManager.setText(AnnotatedString(text))
        copyFeedback("Copied")
    }

    Column(modifier = modifier) {
        AlohomoraPrimaryTabRow(
            selectedTabIndex = pagerState.currentPage,
            modifier = Modifier.fillMaxWidth(),
        ) {
            tabs.forEachIndexed { index, tab ->
                AlohomoraTab(
                    selected = pagerState.currentPage == index,
                    onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                    text = tab,
                    uppercase = false,
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            // Tabs switch only from the tab row; a trackpad swipe while reading JSON flipped pages.
            userScrollEnabled = false,
        ) { page ->
            when (page) {
                0 -> DesktopOverviewTab(traffic = traffic, replaySource = replaySource, onOpenTraffic = onOpenTraffic)
                1 -> DesktopRequestTab(traffic = traffic, onCopy = copyText)
                else -> DesktopResponseTab(traffic = traffic, onCopy = copyText)
            }
        }
    }
}

@Composable
private fun DesktopOverviewTab(
    traffic: TrafficEntry,
    replaySource: TrafficEntry?,
    onOpenTraffic: (TrafficEntry) -> Unit,
) {
    val scroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(
                horizontal = MaterialTheme.dimens.margin.xl,
                vertical = MaterialTheme.dimens.margin.lg,
            ),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MethodBadge(traffic.method.orEmpty())
            if (traffic.mockedBy != null) {
                AlohomoraChip(
                    label = "Mocked",
                    uppercase = false,
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary,
                )
            }
            if (traffic.replayOf != null) {
                AlohomoraChip(label = "Replay", uppercase = false)
            }
            if (traffic.requestBodyTruncated || traffic.responseBodyTruncated) {
                AlohomoraChip(
                    label = "Truncated",
                    uppercase = false,
                    contentColor = MaterialTheme.alohomoraColors.warning,
                )
            }
        }
        SelectionContainer {
            Text(
                text = traffic.url ?: traffic.pathWithQuery(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        AlohomoraHorizontalDivider(modifier = Modifier.padding(vertical = MaterialTheme.dimens.margin.sm))
        OverviewStatRow(
            status = traffic.statusLabel(),
            statusColor = traffic.statusColor(),
            duration = formatDuration(traffic.duration),
            size = formatByteCount(traffic.responseSize),
        )
        if (traffic.replayOf != null) {
            ReplayOfRow(source = replaySource, onOpen = onOpenTraffic)
        }
        if (traffic.status == TrafficEntry.STATUS_NO_RESPONSE) {
            KeyValueRow("Failure", traffic.message?.takeIf { it.isNotBlank() } ?: "No response")
        }
        KeyValueRow("Host", traffic.host ?: "-")
        KeyValueRow("Scheme", traffic.scheme ?: "-")
        KeyValueRow("Query", traffic.query ?: "-")
        KeyValueRow("Request size", formatByteCount(traffic.requestSize))
        KeyValueRow(
            "Timestamp",
            traffic.time?.let { DateUtils.format(it, DateUtils.Format.ISO_DATE_TIME) } ?: "-",
        )
    }
}

@Composable
private fun DesktopRequestTab(traffic: TrafficEntry, onCopy: (String) -> Unit) {
    var headersExpanded by remember(traffic.id) { mutableStateOf(true) }
    val headers = traffic.requestHeaders.orEmpty()
    // A binary body has no text to show; requestBody holds only the placeholder.
    val binary = traffic.requestBodyBase64
    val bodyState = traffic.requestBodyState().takeIf { binary == null }
    val body = traffic.requestBody

    CollapsingHeaderLayout(
        modifier = Modifier.fillMaxSize().padding(horizontal = MaterialTheme.dimens.margin.xl),
        header = {
            Column(
                modifier = Modifier.padding(top = MaterialTheme.dimens.margin.lg),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
            ) {
                MethodBadge(traffic.method.orEmpty())
                SelectionContainer {
                    Text(
                        text = traffic.url ?: "-",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                CollapsibleSection(
                    title = "Headers",
                    count = headers.values.sumOf { it.size },
                    expanded = headersExpanded,
                    onToggle = { headersExpanded = !headersExpanded },
                    onCopy = if (headers.isEmpty()) null else ({ onCopy(headers.toHeaderText()) }),
                ) {
                    if (headers.isEmpty()) {
                        EmptyLine("No headers")
                    } else {
                        AlohomoraHeaderList(headers = headers, onCopyHeader = onCopy)
                    }
                }
                BodySectionHeader(
                    title = "Body",
                    onCopy = if (bodyState != null && body != null) ({ onCopy(body) }) else null,
                )
            }
        },
    ) { expandBody ->
        when {
            binary != null -> AlohomoraCodeBlock(
                isScrollable = false,
                content = BinaryBodyPreview.describe(binary, traffic.requestContentType),
            )

            bodyState == null -> EmptyLine("No request body")

            else -> CapturedBodyView(
                state = bodyState,
                selectAcrossScroll = true,
                onSearchFocused = expandBody,
                modifier = Modifier.padding(bottom = MaterialTheme.dimens.margin.lg),
            )
        }
    }
}

@Composable
private fun EmptyLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun BodySectionHeader(title: String, onCopy: (() -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionLabel(title, modifier = Modifier.weight(1f))
        if (onCopy != null) CopyButton(description = "Copy ${title.lowercase()}", onClick = onCopy)
    }
}

@Composable
private fun CopyButton(description: String, onClick: () -> Unit) {
    AlohomoraIconButton(onClick = onClick) {
        Icon(
            imageVector = Icons.Copy,
            contentDescription = description,
            modifier = Modifier.size(MaterialTheme.dimens.icon.md),
        )
    }
}

/**
 * A section whose body folds away behind a chevron, so a long headers block can be closed instead
 * of scrolled past.
 */
@Composable
private fun CollapsibleSection(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int = 0,
    onCopy: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .clickable(onClick = onToggle)
                .padding(vertical = MaterialTheme.dimens.margin.xs),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (expanded) Icons.ChevronDown else Icons.ChevronRight,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(MaterialTheme.dimens.icon.md),
            )
            SectionLabel(title, modifier = Modifier.weight(1f))
            if (count > 0) {
                AlohomoraChip(label = count.toString(), uppercase = false)
            }
            if (onCopy != null) CopyButton(description = "Copy all ${title.lowercase()}", onClick = onCopy)
        }
        AnimatedVisibility(visible = expanded) {
            content()
        }
    }
}

@Composable
private fun DesktopResponseTab(traffic: TrafficEntry, onCopy: (String) -> Unit) {
    var headersExpanded by remember(traffic.id) { mutableStateOf(false) }
    val headers = traffic.responseHeaders.orEmpty()
    val bodyState = traffic.responseBodyState()

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = MaterialTheme.dimens.margin.xl,
                    vertical = MaterialTheme.dimens.margin.md,
                ),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.xl),
        ) {
            Text(
                text = "Status: ${traffic.statusLabel()}",
                style = MaterialTheme.typography.labelMedium,
                color = traffic.statusColor(),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "Size: ${formatByteCount(traffic.responseSize)}",
                style = MaterialTheme.typography.labelMedium,
            )
            Text(
                text = "Duration: ${formatDuration(traffic.duration)}",
                style = MaterialTheme.typography.labelMedium,
            )
        }
        AlohomoraHorizontalDivider()
        val copyable = (bodyState as? CapturedBodyState.Json)?.text
            ?: (bodyState as? CapturedBodyState.Text)?.text
        CollapsingHeaderLayout(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = MaterialTheme.dimens.margin.xl),
            header = {
                Column(
                    modifier = Modifier.padding(top = MaterialTheme.dimens.margin.lg),
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
                ) {
                    if (headers.isNotEmpty()) {
                        CollapsibleSection(
                            title = "Headers",
                            count = headers.values.sumOf { it.size },
                            expanded = headersExpanded,
                            onToggle = { headersExpanded = !headersExpanded },
                            onCopy = { onCopy(headers.toHeaderText()) },
                        ) {
                            AlohomoraHeaderList(headers = headers, onCopyHeader = onCopy)
                        }
                    }
                    BodySectionHeader(title = "Body", onCopy = copyable?.let { text -> { onCopy(text) } })
                }
            },
        ) { expandBody ->
            CapturedBodyView(
                state = bodyState,
                selectAcrossScroll = true,
                onSearchFocused = expandBody,
                modifier = Modifier.padding(bottom = MaterialTheme.dimens.margin.lg),
            )
        }
    }
}

@Composable
private fun OverviewStatRow(status: String, statusColor: Color, duration: String, size: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.lg),
    ) {
        KeyValueColumn("Status", status, Modifier.weight(1f), valueColor = statusColor)
        KeyValueColumn("Latency", duration, Modifier.weight(1f))
        KeyValueColumn("Response size", size, Modifier.weight(1f))
    }
}

@Composable
private fun KeyValueColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = Color.Unspecified,
) {
    Column(modifier = modifier) {
        SectionLabel(label)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = valueColor)
    }
}

@Composable
private fun TrafficEntry.statusColor(): Color = when {
    isFailed() || status == TrafficEntry.STATUS_NO_RESPONSE -> MaterialTheme.colorScheme.error
    isSuccessful() -> MaterialTheme.alohomoraColors.success
    else -> Color.Unspecified
}

@Composable
private fun ReplayOfRow(source: TrafficEntry?, onOpen: (TrafficEntry) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Replay of",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.weight(1f),
        )
        if (source == null) {
            // The original was cleared or evicted; the replay itself is still valid.
            Text(
                text = "Original no longer captured",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val time = source.time?.let { DateUtils.format(it, DateUtils.Format.HH_MM_SS_3MS) }
            AlohomoraTextButton(
                text = listOfNotNull(source.method, source.path, time).joinToString(" "),
                onClick = { onOpen(source) },
                uppercase = false,
            )
        }
    }
}

