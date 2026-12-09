package io.github.yashkasera.alohomora.presentation.ui.screens.traffic.replay

import io.github.yashkasera.alohomora.replay.replayDroppedHeaderNames
import io.github.yashkasera.alohomora.ui.components.AlohomoraFilterChip
import io.github.yashkasera.alohomora.ui.components.AlohomoraAlertDialog
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yashkasera.alohomora.common.BinaryBodyPreview
import io.github.yashkasera.alohomora.common.TrafficEntry
import io.github.yashkasera.alohomora.replay.ReplayBlockedReason
import io.github.yashkasera.alohomora.replay.ReplayHeaderRow
import io.github.yashkasera.alohomora.replay.ReplayHeaderText
import io.github.yashkasera.alohomora.replay.buildReplayHeaderMap
import io.github.yashkasera.alohomora.replay.toReplayHeaderRows
import io.github.yashkasera.alohomora.ui.components.AlohomoraButtonSize
import io.github.yashkasera.alohomora.ui.components.AlohomoraCard
import io.github.yashkasera.alohomora.ui.components.AlohomoraCodeBlock
import io.github.yashkasera.alohomora.ui.components.AlohomoraCardDefaults
import io.github.yashkasera.alohomora.ui.components.AlohomoraChip
import io.github.yashkasera.alohomora.ui.components.AlohomoraCircularProgressIndicator
import io.github.yashkasera.alohomora.ui.components.AlohomoraFilledButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraIconButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraTextButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraTextField
import io.github.yashkasera.alohomora.ui.components.AlohomoraTopBar
import io.github.yashkasera.alohomora.ui.components.jsoneditor.JsonEditor
import io.github.yashkasera.alohomora.ui.components.jsoneditor.JsonEditorState
import io.github.yashkasera.alohomora.ui.icons.AlertTriangle
import io.github.yashkasera.alohomora.ui.icons.ArrowLeft
import io.github.yashkasera.alohomora.ui.icons.Check
import io.github.yashkasera.alohomora.ui.icons.EyeOff
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.icons.Play
import io.github.yashkasera.alohomora.ui.icons.Plus
import io.github.yashkasera.alohomora.ui.icons.Repeat
import io.github.yashkasera.alohomora.ui.icons.Trash
import io.github.yashkasera.alohomora.ui.testing.AlohomoraTestTags
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import io.github.yashkasera.alohomora.ui.theme.alohomoraColors
import io.github.yashkasera.alohomora.ui.theme.dimens
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private enum class BodyMode(val label: String) {
    JSON("JSON"),
    TEXT("Text"),
}

private enum class HeaderMode(val label: String) {
    ROWS("Rows"),
    RAW("Raw"),
}

@Composable
internal fun ReplayScreen(
    trafficId: String,
    onBackClick: () -> Unit,
    onOpenResult: (String) -> Unit,
) {
    val viewModel = koinViewModel<ReplayViewModel> { parametersOf(trafficId) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    // No silent auto-pop. On success the screen shows an "opening result" state, then either opens
    // the replayed entry directly (the handler stamped the `replayOf` link) or falls back to the
    // source entry, where ReplayResultBanner still catches a slow or desktop-triggered replay.
    LaunchedEffect(state.resultTraceId, state.replayTimedOut) {
        val resultId = state.resultTraceId
        if (resultId != null) {
            onOpenResult(resultId)
        } else if (state.replayTimedOut) {
            onBackClick()
        }
    }

    // Snapshotted once the source loads; any later difference is an edit the user would lose.
    val loaded = remember(state.sourceTrace?.id, state.isLoading) {
        listOf(state.method, state.url, state.headers, state.body)
    }
    val edited = !state.isLoading && !state.replaySent &&
        listOf(state.method, state.url, state.headers, state.body) != loaded
    var confirmDiscard by remember { mutableStateOf(false) }
    val requestBack = { if (edited) confirmDiscard = true else onBackClick() }

    // Deprecated for navigationevent-compose, which ships no iOS artifact at the version Navigation pulls in.
    @Suppress("DEPRECATION")
    @OptIn(ExperimentalComposeUiApi::class)
    BackHandler(enabled = edited) { confirmDiscard = true }

    if (confirmDiscard) {
        AlohomoraAlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = "Discard edits?",
            content = { Text("Your changes to this request will be lost.") },
            confirmButton = {
                AlohomoraTextButton(
                    text = "Discard",
                    onClick = {
                        confirmDiscard = false
                        onBackClick()
                    },
                )
            },
            dismissButton = {
                AlohomoraTextButton(text = "Keep editing", onClick = { confirmDiscard = false })
            },
        )
    }

    ReplayScreenContent(
        state = state,
        onBackClick = requestBack,
        onMethodChange = viewModel::updateMethod,
        onUrlChange = viewModel::updateUrl,
        onHeadersChange = viewModel::updateHeaders,
        onBodyChange = viewModel::updateBody,
        onSend = viewModel::send,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReplayScreenContent(
    state: ReplayState,
    onBackClick: () -> Unit,
    onMethodChange: (String) -> Unit,
    onUrlChange: (String) -> Unit,
    onHeadersChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    Scaffold(
        topBar = {
            AlohomoraTopBar(
                title = "Replay",
                navigationIcon = {
                    AlohomoraIconButton(onClick = onBackClick) {
                        Icon(Icons.ArrowLeft, contentDescription = "back")
                    }
                },
            )
        },
        bottomBar = {
            // `sourceTrace != null` keeps Send off the "Traffic entry not found" state, where the
            // old top-bar button still rendered with nothing to send.
            if (!state.isLoading && state.blockedReason == null && state.sourceTrace != null) {
                SendBar(
                    isReplaying = state.isReplaying,
                    isSent = state.replaySent,
                    enabled = !state.isReplaying
                        && !state.replaySent
                        && state.url.isNotBlank()
                        && state.method.isNotBlank(),
                    onSend = onSend,
                )
            }
        },
    ) { padding ->
        when {
            state.isLoading -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                AlohomoraCircularProgressIndicator()
            }

            state.sourceTrace == null -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Traffic entry not found.",
                    color = MaterialTheme.colorScheme.error,
                )
            }

            state.blockedReason != null -> BlockedContent(
                reason = state.blockedReason,
                modifier = Modifier.fillMaxSize().padding(padding),
            )

            else -> EditorContent(
                state = state,
                onMethodChange = onMethodChange,
                onUrlChange = onUrlChange,
                onHeadersChange = onHeadersChange,
                onBodyChange = onBodyChange,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            )
        }
    }
}

/**
 * Sticky bottom Send bar. A `bottomBar` rather than a content overlay so the Scaffold reserves its
 * height — the field-heavy editor can never scroll beneath it — and `imePadding` keeps it riding
 * above the keyboard.
 */
@Composable
private fun SendBar(
    isReplaying: Boolean,
    isSent: Boolean,
    enabled: Boolean,
    onSend: () -> Unit,
) {
    val busy = isReplaying || isSent
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = MaterialTheme.dimens.margin.lg)
            .padding(vertical = MaterialTheme.dimens.margin.md),
    ) {
        AlohomoraFilledButton(
            text = when {
                isSent -> "Sent — opening result…"
                isReplaying -> "Sending…"
                else -> "Send"
            },
            onClick = onSend,
            enabled = enabled,
            size = AlohomoraButtonSize.LARGE,
            leadingIcon = if (busy) {
                {
                    AlohomoraCircularProgressIndicator(
                        modifier = Modifier.size(MaterialTheme.dimens.icon.md),
                        strokeWidth = MaterialTheme.dimens.stroke.medium,
                    )
                }
            } else {
                {
                    Icon(
                        Icons.Play,
                        contentDescription = null,
                        modifier = Modifier.size(MaterialTheme.dimens.icon.md),
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag(AlohomoraTestTags.ReplaySheet.SEND),
        )
    }
}

@Composable
private fun BlockedContent(
    reason: ReplayBlockedReason,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        AlohomoraCard(
            shape = MaterialTheme.shapes.extraLarge,
            colors = AlohomoraCardDefaults.colors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
            modifier = Modifier.padding(MaterialTheme.dimens.margin.xxxl),
        ) {
            Column(
                modifier = Modifier.padding(MaterialTheme.dimens.margin.xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.lg),
            ) {
                Box(
                    modifier = Modifier
                        .size(MaterialTheme.dimens.icon.xl)
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(MaterialTheme.colorScheme.error),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.AlertTriangle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(MaterialTheme.dimens.icon.lg),
                    )
                }
                Text(
                    text = "Replay unavailable",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = when (reason) {
                        ReplayBlockedReason.INCOMPLETE_TRACE ->
                            "This request is missing its URL or method and cannot be replayed."

                        ReplayBlockedReason.UNPARSEABLE_BODY ->
                            "The request body was streaming, one-shot or over the capture limit, and cannot be reconstructed."

                        ReplayBlockedReason.TRUNCATED_BODY ->
                            "The request body exceeded the capture limit. Replaying would send corrupted data."

                        ReplayBlockedReason.BINARY_REPLAY_UNSUPPORTED ->
                            "The request body is binary, and this app's replay handler can only send text."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EditorContent(
    state: ReplayState,
    onMethodChange: (String) -> Unit,
    onUrlChange: (String) -> Unit,
    onHeadersChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trimmedBody = state.body.trimStart()
    // A GET has no body and so no content type; JSON is still what the user will most likely type.
    val isJsonContent = state.contentType.orEmpty().contains("json", ignoreCase = true) ||
        trimmedBody.isEmpty() || trimmedBody.startsWith("{") || trimmedBody.startsWith("[")
    var bodyMode by remember { mutableStateOf(if (isJsonContent) BodyMode.JSON else BodyMode.TEXT) }
    // Without onTextChange, edits made in JSON mode never reached the view model and Send replayed
    // the original body.
    val jsonBodyState = remember { JsonEditorState(state.body, onTextChange = onBodyChange) }
    var textBody by remember { mutableStateOf(state.body) }

    Column(
        modifier = modifier
            .testTag(AlohomoraTestTags.ReplaySheet.ROOT)
            .verticalScroll(rememberScrollState())
            // A focused field rises above the keyboard rather than hiding under it — the Send bar
            // is no longer the only part that reacts to the IME.
            .imePadding()
            .padding(horizontal = MaterialTheme.dimens.margin.lg),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.lg),
    ) {
        Spacer(Modifier.height(MaterialTheme.dimens.margin.xs))

        // Hero: method + URL
        AlohomoraCard(
            shape = MaterialTheme.shapes.extraLarge,
            colors = AlohomoraCardDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            Column(
                modifier = Modifier.padding(MaterialTheme.dimens.margin.lg),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
                ) {
                    Box(
                        modifier = Modifier
                            .size(MaterialTheme.dimens.icon.standard)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Repeat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(MaterialTheme.dimens.icon.sm),
                        )
                    }
                    Text(
                        text = "Request",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                MethodPicker(
                    method = state.method,
                    enabled = !state.isReplaying,
                    onMethodChange = onMethodChange,
                    modifier = Modifier.testTag(AlohomoraTestTags.ReplaySheet.METHOD),
                )
                AlohomoraTextField(
                    value = state.url,
                    onValueChange = onUrlChange,
                    label = "URL",
                    singleLine = false,
                    enabled = !state.isReplaying,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(AlohomoraTestTags.ReplaySheet.URL),
                )
            }
        }

        // Headers section
        SectionHeader(title = "Headers")
        HeadersEditor(
            initialHeaders = state.headers,
            enabled = !state.isReplaying,
            onHeadersChange = onHeadersChange,
        )
        val dropped = remember(state.sourceTrace) { state.sourceTrace?.replayDroppedHeaderNames().orEmpty() }
        if (dropped.isNotEmpty()) {
            Text(
                text = "Not carried over: ${dropped.joinToString()}. The app's own client adds these when it sends.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // The captured content type, not the edited header: the boundary that matters is the one
        // the body's bytes were written with.
        if (BinaryBodyPreview.hasMultipartBoundary(state.contentType)) {
            Text(
                text = BinaryBodyPreview.BOUNDARY_WARNING,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.alohomoraColors.warning,
            )
        }

        // Body section
        SectionHeader(title = "Body")
        val binaryBody = state.bodyBase64
        if (binaryBody != null) {
            // Shown, not edited: no text form of a binary body survives being edited, and the
            // view model sends bodyBase64 untouched.
            AlohomoraCodeBlock(
                content = BinaryBodyPreview.describe(binaryBody, state.contentType),
                isScrollable = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(AlohomoraTestTags.ReplaySheet.BODY),
            )
            Text(
                text = BinaryBodyPreview.READ_ONLY_NOTE,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                BodyMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = bodyMode == mode,
                        enabled = !state.isReplaying,
                        onClick = {
                            if (bodyMode != mode) {
                                if (mode == BodyMode.JSON) jsonBodyState.setText(textBody)
                                else textBody = jsonBodyState.text
                                bodyMode = mode
                                val currentText = when (mode) {
                                    BodyMode.JSON -> jsonBodyState.text
                                    BodyMode.TEXT -> textBody
                                }
                                onBodyChange(currentText)
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = BodyMode.entries.size,
                            baseShape = MaterialTheme.shapes.small,
                        ),
                    ) {
                        Text(mode.label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            when (bodyMode) {
                // Only one body editor composes at a time, so the shared BODY tag is unambiguous.
                BodyMode.JSON -> JsonEditor(
                    state = jsonBodyState,
                    readOnly = state.isReplaying,
                    // The editor box sizes by weight, which is zero inside this unbounded scroll, so
                    // this min height is the only height it gets: about 14 lines plus the toolbar.
                    minLines = 14,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 320.dp)
                        .testTag(AlohomoraTestTags.ReplaySheet.BODY),
                )

                BodyMode.TEXT -> AlohomoraTextField(
                    value = textBody,
                    onValueChange = {
                        textBody = it
                        onBodyChange(it)
                    },
                    placeholder = "Request body",
                    singleLine = false,
                    enabled = !state.isReplaying,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp)
                        .testTag(AlohomoraTestTags.ReplaySheet.BODY),
                )
            }
        }

        // Error banner
        AnimatedVisibility(
            visible = !state.replayError.isNullOrBlank(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            AlohomoraCard(
                shape = MaterialTheme.shapes.large,
                colors = AlohomoraCardDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
                modifier = Modifier.testTag(AlohomoraTestTags.ReplaySheet.ERROR),
            ) {
                Row(
                    modifier = Modifier.padding(MaterialTheme.dimens.margin.lg),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.AlertTriangle,
                        contentDescription = null,
                        modifier = Modifier.size(MaterialTheme.dimens.icon.lg),
                    )
                    Text(
                        text = state.replayError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        // The bottomBar reserves its own height, so only a modest trailing gap is needed.
        Spacer(Modifier.height(MaterialTheme.dimens.margin.lg))
    }
}

private val ReplayMethods = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS")

@Composable
private fun MethodPicker(
    method: String,
    enabled: Boolean,
    onMethodChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.xs)) {
        Text(
            text = "Method",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // A captured method outside the list (e.g. a custom verb) stays selectable.
        val options = (ReplayMethods + method.uppercase()).filter { it.isNotBlank() }.distinct()
        LazyRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm)) {
            items(options) { option ->
                AlohomoraFilterChip(
                    label = option,
                    selected = option.equals(method, ignoreCase = true),
                    enabled = enabled,
                    onClick = { onMethodChange(option) },
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.tertiary,
    )
}

/**
 * Structured header editor shared in shape with the desktop replay sheet.
 *
 * Owns the editable rows locally, seeded once from [initialHeaders] (already sanitised: every
 * `[REDACTED]` and recomputed header was dropped by `toReplayRequest`). Every edit renders the rows
 * straight back to `Name: value` text through [onHeadersChange], so the view model's `send()` keeps
 * parsing one header string and the sanitise guarantee holds unchanged — nothing here re-introduces a
 * dropped value. A Raw tab keeps the plain textarea as an escape hatch for pasting a bulk block.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HeadersEditor(
    initialHeaders: String,
    enabled: Boolean,
    onHeadersChange: (String) -> Unit,
) {
    var nextKey by remember { mutableStateOf(0L) }
    val allocKey = { nextKey++ }
    val rows = remember {
        ReplayHeaderText.parse(initialHeaders).toReplayHeaderRows(allocKey).toMutableStateList()
    }
    var headerMode by remember { mutableStateOf(HeaderMode.ROWS) }
    var rawHeaders by remember { mutableStateOf(initialHeaders) }

    fun pushRows() = onHeadersChange(ReplayHeaderText.render(buildReplayHeaderMap(rows)))

    fun switchHeaderMode(target: HeaderMode) {
        if (headerMode == target) return
        if (target == HeaderMode.RAW) {
            rawHeaders = ReplayHeaderText.render(buildReplayHeaderMap(rows))
        } else {
            val parsed = ReplayHeaderText.parse(rawHeaders).toReplayHeaderRows(allocKey)
            rows.clear()
            rows.addAll(parsed)
            pushRows()
        }
        headerMode = target
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            HeaderMode.entries.forEachIndexed { index, mode ->
                val tag = when (mode) {
                    HeaderMode.ROWS -> AlohomoraTestTags.ReplaySheet.HEADER_MODE_ROWS
                    HeaderMode.RAW -> AlohomoraTestTags.ReplaySheet.HEADER_MODE_RAW
                }
                SegmentedButton(
                    selected = headerMode == mode,
                    onClick = { switchHeaderMode(mode) },
                    enabled = enabled,
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = HeaderMode.entries.size,
                        baseShape = MaterialTheme.shapes.small,
                    ),
                    modifier = Modifier.testTag(tag),
                ) {
                    Text(mode.label, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        when (headerMode) {
            HeaderMode.ROWS -> {
                if (rows.isEmpty()) {
                    Text(
                        "No headers. Add one, or let the app supply them.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                rows.forEachIndexed { index, row ->
                    HeaderRowEditor(
                        row = row,
                        enabled = enabled,
                        onToggle = {
                            rows[index] = row.copy(included = !row.included)
                            pushRows()
                        },
                        onNameChange = {
                            rows[index] = row.copy(name = it)
                            pushRows()
                        },
                        onValueChange = {
                            rows[index] = row.copy(value = it)
                            pushRows()
                        },
                        onRemove = {
                            rows.removeAt(index)
                            pushRows()
                        },
                    )
                }
                AlohomoraTextButton(
                    text = "Add header",
                    onClick = {
                        rows.add(ReplayHeaderRow(allocKey(), "", "", included = true))
                    },
                    enabled = enabled,
                    leadingIcon = {
                        Icon(
                            Icons.Plus,
                            contentDescription = null,
                            modifier = Modifier.size(MaterialTheme.dimens.icon.md),
                        )
                    },
                    modifier = Modifier.testTag(AlohomoraTestTags.ReplaySheet.ADD_HEADER),
                )
            }

            HeaderMode.RAW -> {
                AlohomoraTextField(
                    value = rawHeaders,
                    onValueChange = {
                        rawHeaders = it
                        onHeadersChange(it)
                    },
                    placeholder = "Accept: application/json",
                    singleLine = false,
                    enabled = enabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(AlohomoraTestTags.ReplaySheet.HEADERS),
                )
            }
        }
    }
}

/**
 * One editable header row: an include/drop toggle, a name and value field, and a remove button.
 * Dropping a row (the eye-off state) is how the user hands a header back to the app's own client to
 * regenerate — auth, signatures, content-length — rather than forwarding the captured value.
 */
@Composable
private fun HeaderRowEditor(
    row: ReplayHeaderRow,
    enabled: Boolean,
    onToggle: () -> Unit,
    onNameChange: (String) -> Unit,
    onValueChange: (String) -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlohomoraIconButton(
            onClick = onToggle,
            enabled = enabled,
            modifier = Modifier.testTag(AlohomoraTestTags.ReplaySheet.headerToggle(row.key)),
        ) {
            if (row.included) {
                Icon(
                    Icons.Check,
                    contentDescription = "Included — tap to drop",
                    tint = MaterialTheme.alohomoraColors.success,
                    modifier = Modifier.size(MaterialTheme.dimens.icon.md),
                )
            } else {
                Icon(
                    Icons.EyeOff,
                    contentDescription = "Dropped — tap to include",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(MaterialTheme.dimens.icon.md),
                )
            }
        }
        val fieldAlpha = if (row.included) 1f else 0.5f
        // Stacked: side by side on a phone, each field was too narrow to read a real header.
        Column(
            modifier = Modifier.weight(1f).alpha(fieldAlpha),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.xs),
        ) {
            AlohomoraTextField(
                value = row.name,
                onValueChange = onNameChange,
                placeholder = "Header",
                singleLine = true,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(AlohomoraTestTags.ReplaySheet.headerName(row.key)),
            )
            AlohomoraTextField(
                value = row.value,
                onValueChange = onValueChange,
                placeholder = "value",
                singleLine = false,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(AlohomoraTestTags.ReplaySheet.headerValue(row.key)),
            )
        }
        AlohomoraIconButton(
            onClick = onRemove,
            enabled = enabled,
            modifier = Modifier.testTag(AlohomoraTestTags.ReplaySheet.headerRemove(row.key)),
        ) {
            Icon(
                Icons.Trash,
                contentDescription = "Remove header",
                modifier = Modifier.size(MaterialTheme.dimens.icon.md),
            )
        }
    }
}

// ── Previews ────────────────────────────────────────────────────────────────

private val previewTrace = TrafficEntry(
    id = "preview-1",
    method = "POST",
    url = "https://api.example.com/v2/users/profile",
    host = "api.example.com",
    path = "/v2/users/profile",
    status = 200,
)

@Preview
@Composable
private fun ReplayEditorPreview() {
    AppTheme {
        ReplayScreenContent(
            state = ReplayState(
                isLoading = false,
                sourceTrace = previewTrace,
                method = "POST",
                url = "https://api.example.com/v2/users/profile",
                headers = "Accept: application/json\nContent-Type: application/json",
                body = "{\"name\": \"Jane Doe\", \"email\": \"jane@example.com\"}",
                contentType = "application/json",
            ),
            onBackClick = {},
            onMethodChange = {},
            onUrlChange = {},
            onHeadersChange = {},
            onBodyChange = {},
            onSend = {},
        )
    }
}

@Preview
@Composable
private fun ReplayErrorPreview() {
    AppTheme {
        ReplayScreenContent(
            state = ReplayState(
                isLoading = false,
                sourceTrace = previewTrace,
                method = "GET",
                url = "https://api.example.com/v2/health",
                headers = "",
                body = "",
                replayError = "Connection refused: host unreachable",
            ),
            onBackClick = {},
            onMethodChange = {},
            onUrlChange = {},
            onHeadersChange = {},
            onBodyChange = {},
            onSend = {},
        )
    }
}

@Preview
@Composable
private fun ReplaySendingPreview() {
    AppTheme {
        ReplayScreenContent(
            state = ReplayState(
                isLoading = false,
                sourceTrace = previewTrace,
                method = "POST",
                url = "https://api.example.com/v2/users/profile",
                headers = "Accept: application/json",
                body = "{}",
                isReplaying = true,
            ),
            onBackClick = {},
            onMethodChange = {},
            onUrlChange = {},
            onHeadersChange = {},
            onBodyChange = {},
            onSend = {},
        )
    }
}

@Preview
@Composable
private fun ReplayBlockedPreview() {
    AppTheme {
        ReplayScreenContent(
            state = ReplayState(
                isLoading = false,
                sourceTrace = previewTrace,
                blockedReason = ReplayBlockedReason.TRUNCATED_BODY,
            ),
            onBackClick = {},
            onMethodChange = {},
            onUrlChange = {},
            onHeadersChange = {},
            onBodyChange = {},
            onSend = {},
        )
    }
}
