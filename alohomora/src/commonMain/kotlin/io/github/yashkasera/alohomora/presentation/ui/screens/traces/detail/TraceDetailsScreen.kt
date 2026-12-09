package io.github.yashkasera.alohomora.presentation.ui.screens.traces.detail

import androidx.compose.material3.SnackbarHost
import io.github.yashkasera.alohomora.common.countLabel
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yashkasera.alohomora.common.DateUtils
import io.github.yashkasera.alohomora.common.Span
import io.github.yashkasera.alohomora.common.SpanEvent
import io.github.yashkasera.alohomora.common.durationNanos
import io.github.yashkasera.alohomora.common.startEpochMillis
import io.github.yashkasera.alohomora.common.trace.TraceSummary
import io.github.yashkasera.alohomora.common.trace.formatDuration
import io.github.yashkasera.alohomora.common.trace.selfTimeNanos
import io.github.yashkasera.alohomora.presentation.ui.components.CopyIconButton
import io.github.yashkasera.alohomora.presentation.ui.components.rememberClipboardCopy
import io.github.yashkasera.alohomora.ui.components.AlohomoraBottomSheetModal
import io.github.yashkasera.alohomora.ui.components.AlohomoraChip
import io.github.yashkasera.alohomora.ui.components.AlohomoraFilterChip
import io.github.yashkasera.alohomora.ui.components.AlohomoraHorizontalDivider
import io.github.yashkasera.alohomora.ui.components.AlohomoraIconButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraTextButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraTopBar
import io.github.yashkasera.alohomora.ui.components.fabClearanceItem
import io.github.yashkasera.alohomora.ui.components.waterfall.TraceWaterfall
import io.github.yashkasera.alohomora.ui.icons.ArrowLeft
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.icons.Waypoints
import io.github.yashkasera.alohomora.ui.testing.AlohomoraTestTags
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import io.github.yashkasera.alohomora.ui.theme.alohomoraColors
import io.github.yashkasera.alohomora.ui.theme.dimens
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.buildJsonObject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import io.github.yashkasera.alohomora.presentation.ui.components.ConsoleScaffold

/** Discrete zoom steps for the waterfall mode. */
private val ZoomSteps = listOf(1f, 2f, 4f)

/**
 * One trace, on a phone.
 *
 * **List-first, not a shrunken waterfall**, and that is a deliberate product call rather than a
 * limitation. At 360-430dp a name column wide enough to read leaves roughly 220dp of track, a 5-deep
 * span loses its name to indentation, and there is no hover to recover either. So the default view is
 * the span tree with a mini bar lane — which keeps position and extent, the two things a waterfall
 * actually contributes — and the real waterfall is a toggle for when someone wants it.
 *
 * The phone console answers "did this trace happen, and was it slow". Comparative latency analysis is
 * the desktop's job.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TraceDetailsScreen(
    traceId: String,
    onBackClick: () -> Unit,
) {
    val viewModel = koinViewModel<TraceDetailsViewModel> { parametersOf(traceId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lazyListState = rememberLazyListState()

    ConsoleScaffold(
        topBar = {
            AlohomoraTopBar(
                // The root span name, which is data rather than a re-title of the section.
                title = state.summary?.rootSpanName ?: "Trace",
                subtitle = state.summary?.let { countLabel(it.spanCount, "span").uppercase() },
                navigationIcon = {
                    AlohomoraIconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag(AlohomoraTestTags.Chrome.BACK),
                    ) {
                        Icon(Icons.ArrowLeft, contentDescription = "back")
                    }
                },
                actions = {
                    // Words, not a chart icon: the two modes are both waterfalls, and the icon gave
                    // no hint which one it switched to.
                    AlohomoraTextButton(
                        text = if (state.showWaterfall) "List" else "Timeline",
                        onClick = viewModel::toggleWaterfall,
                        modifier = Modifier.testTag(AlohomoraTestTags.TraceDetails.VIEW_TOGGLE),
                    )
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            TraceHeader(state)
            AlohomoraHorizontalDivider()

            if (state.showWaterfall) {
                WaterfallMode(state = state, viewModel = viewModel)
            } else {
                SpanListAxis(window = state.window)
                AlohomoraHorizontalDivider()
                val anyExpandable = state.rows.any { it.hasChildren }
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = lazyListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag(AlohomoraTestTags.TraceDetails.SPAN_LIST),
                    ) {
                        items(state.rows, key = { it.span.spanId }) { row ->
                            TraceSpanRow(
                                row = row,
                                window = state.window,
                                isSelected = row.span.spanId == state.selectedSpanId,
                                onToggleCollapse = { viewModel.toggleCollapse(row.span.spanId) },
                                onSelect = { viewModel.selectSpan(row.span.spanId) },
                                reserveToggle = anyExpandable,
                            )
                            AlohomoraHorizontalDivider()
                        }
                        fabClearanceItem()
                    }
                }
            }
        }
    }

    state.selectedSpan?.let { span ->
        AlohomoraBottomSheetModal(onDismissRequest = { viewModel.selectSpan(null) }) {
            SpanDetailSheet(
                span = span,
                children = state.selectedSpanChildren,
                traceStartNanos = state.window.startNanos,
            )
        }
    }
}

@Composable
private fun TraceHeader(state: TraceDetailsState) {
    val summary = state.summary ?: return
    val statusColor = if (summary.hasError)
        MaterialTheme.colorScheme.error
    else
        MaterialTheme.alohomoraColors.success

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(AlohomoraTestTags.TraceDetails.HEADER)
            .padding(
                horizontal = MaterialTheme.dimens.margin.lg,
                vertical = MaterialTheme.dimens.margin.md,
            ),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(MaterialTheme.dimens.icon.xs)
                .background(statusColor, CircleShape),
        )
        Text(
            text = formatDuration(summary.durationNanos),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = DateUtils.format(summary.startMillis, DateUtils.Format.HH_MM_SS_2MS),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (summary.hasError) {
            AlohomoraChip(
                label = "error",
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
        if (!summary.isComplete) {
            AlohomoraChip(
                label = "partial",
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The real waterfall, horizontally scrollable at a fixed zoom.
 *
 * Discrete zoom steps rather than pinch: pinch inside a vertically scrolling list needs custom
 * nested-scroll plus transform gestures, and getting that wrong makes the whole list feel broken —
 * a worse outcome than having no continuous zoom.
 */
@Composable
private fun WaterfallMode(state: TraceDetailsState, viewModel: TraceDetailsViewModel) {
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(
                horizontal = MaterialTheme.dimens.margin.lg,
                vertical = MaterialTheme.dimens.margin.xs,
            ),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
        ) {
            ZoomSteps.forEach { step ->
                AlohomoraFilterChip(
                    label = "${step.toInt()}x",
                    selected = state.zoom == step,
                    onClick = { viewModel.setZoom(step) },
                    uppercase = false,
                )
            }
        }
        // BoxWithConstraints, not LocalWindowInfo: `containerSize` is in *pixels*, and feeding it
        // to `.dp` sized the waterfall by density rather than by the space it actually has — wrong
        // on every screen and wrong again after rotation. `maxWidth` is the real available width
        // in dp, so 1x always fills the viewport exactly and zoom multiplies from there.
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val waterfallWidth = maxWidth * state.zoom
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(AlohomoraTestTags.TraceDetails.WATERFALL)
                    .horizontalScroll(rememberScrollState()),
            ) {
                TraceWaterfall(
                    rows = state.rows,
                    window = state.window,
                    selectedSpanId = state.selectedSpanId,
                    // A wider name column than the desktop's 0.4: at this width a truncated span
                    // name is useless, and the horizontal scroll means the track is not competing
                    // for the space.
                    nameFraction = 0.45f,
                    onNameFractionChange = {},
                    onToggleCollapse = viewModel::toggleCollapse,
                    onSelectSpan = viewModel::selectSpan,
                    modifier = Modifier.width(waterfallWidth),
                )
            }
        }
    }
}

/** Span detail, in a bottom sheet — the touch equivalent of the desktop's hover plus detail pane. */
@Composable
private fun SpanDetailSheet(span: Span, children: List<Span>, traceStartNanos: Long) {
    val iconTint = if (span.statusCode.equals("ERROR", ignoreCase = true))
        MaterialTheme.colorScheme.error
    else
        MaterialTheme.colorScheme.tertiary
    val clipboardCopy = rememberClipboardCopy()

    Box {
        // The sheet already pads its sides; a second horizontal inset made this one narrower than the rest.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(AlohomoraTestTags.TraceDetails.SPAN_SHEET)
                .verticalScroll(rememberScrollState())
                .padding(bottom = MaterialTheme.dimens.margin.lg),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(MaterialTheme.dimens.icon.xl)
                        .background(iconTint.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Waypoints,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(MaterialTheme.dimens.icon.lg),
                    )
                }
                Text(
                    text = span.name,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
            }
            SheetRow("Kind", span.kind)
            SheetRow("Status", span.statusCode + (span.statusDescription?.let { " · $it" } ?: ""))
            SheetRow("Start", "+${formatDuration(span.startEpochNanos - traceStartNanos)}")
            SheetRow(
                "Wall clock",
                DateUtils.format(span.startEpochMillis(), DateUtils.Format.HH_MM_SS_3MS),
            )
            SheetRow("Duration", formatDuration(span.durationNanos()))
            // The same derived figure the desktop shows: separates a slow dependency from a slow parent.
            SheetRow("Self time", formatDuration(selfTimeNanos(span, children)))
            SheetRow("Trace id", span.traceId, onCopy = { clipboardCopy.copy(span.traceId) })
            SheetRow("Span id", span.spanId, onCopy = { clipboardCopy.copy(span.spanId) })
            SheetRow("Parent", span.parentSpanId ?: "— (root)")
            span.scopeName?.let { SheetRow("Scope", it) }

            span.attributes?.let { attributes ->
                AlohomoraHorizontalDivider()
                Text(
                    text = "Attributes",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                )
                // Rows like the fields above; raw JSON only for an adapter that sent a non-object.
                (attributes as? JsonObject)?.forEach { (key, value) ->
                    SheetRow(key, (value as? JsonPrimitive)?.contentOrNull ?: value.toString())
                } ?: Text(text = attributes.toString(), style = MaterialTheme.typography.bodySmall)
            }

            if (span.events.isNotEmpty()) {
                AlohomoraHorizontalDivider()
                Text(
                    text = "Events",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                )
                span.events.forEach { event ->
                    SheetRow(
                        event.name,
                        "+${formatDuration(event.epochNanos - traceStartNanos)}",
                    )
                    event.attributes?.forEach { (key, value) ->
                        Text(
                            text = "  $key = $value",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        SnackbarHost(clipboardCopy.snackbarHostState, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun SheetRow(label: String, value: String, onCopy: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.End,
            modifier = Modifier
                .weight(1f)
                .padding(start = MaterialTheme.dimens.margin.md),
        )
        onCopy?.let { CopyIconButton(description = "Copy $label", onClick = it) }
    }
}

@Preview
@Composable
private fun TraceHeaderPreview() {
    AppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            TraceHeader(
                state = TraceDetailsState(
                    summary = TraceSummary(
                        traceId = "abcdef1234567890abcdef1234567890",
                        rootSpanName = "GET /api/v1/users",
                        startMillis = 1724234567000L,
                        durationNanos = 245_000_000L,
                        spanCount = 5,
                        hasError = true,
                        isComplete = false,
                        isViewed = false,
                        scopeName = "io.ktor.client",
                    ),
                ),
            )
        }
    }
}

@Preview
@Composable
private fun TraceHeaderHealthyPreview() {
    AppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            TraceHeader(
                state = TraceDetailsState(
                    summary = TraceSummary(
                        traceId = "11111111111111111111111111111111",
                        rootSpanName = "POST /api/v1/orders",
                        startMillis = 1724234590000L,
                        durationNanos = 82_000_000L,
                        spanCount = 3,
                        hasError = false,
                        isComplete = true,
                        isViewed = true,
                        scopeName = "io.ktor.client",
                    ),
                ),
            )
        }
    }
}

@Preview
@Composable
private fun SpanDetailSheetPreview() {
    AppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            SpanDetailSheet(
                span = Span(
                    id = 1,
                    traceId = "abcdef1234567890abcdef1234567890",
                    spanId = "1234567890abcdef",
                    parentSpanId = null,
                    name = "GET /api/v1/users",
                    kind = "CLIENT",
                    startEpochNanos = 1_000_000_000L,
                    endEpochNanos = 1_245_000_000L,
                    statusCode = "OK",
                    attributes = buildJsonObject {
                        put("http.method", JsonPrimitive("GET"))
                        put("http.status_code", JsonPrimitive(200))
                    },
                    events = listOf(
                        SpanEvent(
                            name = "dns.resolve",
                            epochNanos = 1_010_000_000L,
                        ),
                    ),
                ),
                children = emptyList(),
                traceStartNanos = 1_000_000_000L,
            )
        }
    }
}

@Preview
@Composable
private fun SheetRowPreview() {
    AppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            SheetRow(label = "Duration", value = "245.00ms")
        }
    }
}
