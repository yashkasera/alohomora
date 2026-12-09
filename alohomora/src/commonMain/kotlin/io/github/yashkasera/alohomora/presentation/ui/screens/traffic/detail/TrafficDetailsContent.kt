package io.github.yashkasera.alohomora.presentation.ui.screens.traffic.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import io.github.yashkasera.alohomora.common.BinaryBodyPreview
import io.github.yashkasera.alohomora.common.CapturedBodyState
import io.github.yashkasera.alohomora.common.formatByteCount
import io.github.yashkasera.alohomora.common.formatDuration
import io.github.yashkasera.alohomora.common.requestBodyState
import io.github.yashkasera.alohomora.common.responseBodyState
import io.github.yashkasera.alohomora.common.statusLabel
import io.github.yashkasera.alohomora.common.DateUtils
import io.github.yashkasera.alohomora.common.TrafficEntry
import io.github.yashkasera.alohomora.presentation.ui.components.CopyIconButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraChip
import io.github.yashkasera.alohomora.ui.components.AlohomoraCodeBlock
import io.github.yashkasera.alohomora.ui.components.AlohomoraHeaderList
import io.github.yashkasera.alohomora.ui.components.AlohomoraIconButton
import io.github.yashkasera.alohomora.ui.components.CapturedBodyView
import io.github.yashkasera.alohomora.ui.components.CollapsingHeaderLayout
import io.github.yashkasera.alohomora.ui.components.toHeaderText
import io.github.yashkasera.alohomora.ui.components.AlohomoraHorizontalDivider
import io.github.yashkasera.alohomora.ui.components.AlohomoraOutlinedButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraPrimaryTabRow
import io.github.yashkasera.alohomora.ui.components.AlohomoraTab
import io.github.yashkasera.alohomora.ui.icons.ChevronDown
import io.github.yashkasera.alohomora.ui.icons.Clock
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.icons.Link
import io.github.yashkasera.alohomora.ui.icons.AlertTriangle
import io.github.yashkasera.alohomora.ui.icons.Search
import io.github.yashkasera.alohomora.ui.icons.Server
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import io.github.yashkasera.alohomora.ui.theme.alohomoraColors
import io.github.yashkasera.alohomora.ui.theme.dimens
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.launch
import io.github.yashkasera.alohomora.ui.components.LocalBottomInset

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TrafficDetailsContent(
    modifier: Modifier = Modifier,
    trace: TrafficEntry,
    onCopy: (String) -> Unit = {},
) {
    val tabs = listOf("OVERVIEW", "REQUEST", "RESPONSE")
    val pagerState = rememberPagerState(pageCount = { tabs.size })
    val coroutineScope = rememberCoroutineScope()

    val overviewScrollState = rememberScrollState()
    val requestListState = rememberLazyListState()
    val responseListState = rememberLazyListState()

    val currentPage by remember { derivedStateOf { pagerState.currentPage } }

    Column(
        modifier = modifier.fillMaxSize(),
    ) {
        AlohomoraPrimaryTabRow(
            selectedTabIndex = currentPage,
            modifier = Modifier.fillMaxWidth(),
        ) {
            tabs.forEachIndexed { index, title ->
                AlohomoraTab(
                    selected = currentPage == index,
                    onClick = {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(index)
                        }
                    },
                    text = title,
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
            beyondViewportPageCount = 1,
        ) { page ->
            when (page) {
                0 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(overviewScrollState)
                            .padding(horizontal = MaterialTheme.dimens.margin.md)
                            .padding(top = MaterialTheme.dimens.margin.md)
                            .padding(bottom = LocalBottomInset.current),
                    ) {
                        OverviewTab(entry = trace)
                    }
                }

                1 -> {
                    RequestTab(
                        trace = trace,
                        listState = requestListState,
                        onCopy = onCopy,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                2 -> {
                    ResponseTab(
                        trace = trace,
                        listState = responseListState,
                        onCopy = onCopy,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

    }
}

@Composable
private fun OverviewTab(entry: TrafficEntry) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AlohomoraChip(
                label = entry.method?.uppercase().orEmpty(),
            )
            if (entry.mockedBy != null) {
                AlohomoraChip(
                    label = "Mocked",
                    uppercase = false,
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary,
                )
            }
        }
        Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.md))
        Text(
            modifier = Modifier.fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(MaterialTheme.dimens.margin.sm),
            text = entry.pathWithQuery(),
            style = MaterialTheme.typography.labelLarge,
        )
    }

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xxl))

    HeroStatsSection(
        statusCode = entry.status,
        statusText = entry.statusText(),
        latency = formatDuration(entry.duration),
        responseSize = formatByteCount(entry.responseSize),
        requestSize = entry.requestSize?.takeIf { it > 0 }?.let(::formatByteCount),
        format = entry.responseContentType ?: "*",
    )

    AlohomoraHorizontalDivider(modifier = Modifier.padding(vertical = MaterialTheme.dimens.margin.xxxl))

    InfoRowsSection(trace = entry)

    Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xxl))
}

@Composable
private fun RequestTab(
    trace: TrafficEntry,
    listState: LazyListState,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // A binary body has no text to show, so what it is is shown instead. requestBody holds only the
    // placeholder beside it, which the body view would render as the body.
    val binaryBody = trace.requestBodyBase64
    // Only rendered when there is a body. A GET has none, and showing an empty block plus a badge
    // reading "*" (the subtype of a wildcard content type) made a normal request look like a capture failure.
    val bodyState = trace.requestBodyState().takeIf { binaryBody == null }
    val requestBody = trace.requestBody

    CollapsingHeaderLayout(
        modifier = modifier.padding(horizontal = MaterialTheme.dimens.margin.md),
        header = {
            Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AlohomoraChip(
                    label = trace.method?.uppercase().orEmpty(),
                )
                if (trace.mockedBy != null) {
                    AlohomoraChip(
                        label = "Mocked",
                        uppercase = false,
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary,
                    )
                }
            }
            Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.md))
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(start = MaterialTheme.dimens.margin.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    modifier = Modifier.weight(1f).padding(vertical = MaterialTheme.dimens.margin.sm),
                    text = trace.url.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                )
                trace.url?.let { url -> CopyIconButton(description = "Copy URL") { onCopy(url) } }
            }

            Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.lg))

            trace.requestHeaders?.ifEmpty { null }?.let { headers ->
                var expanded by remember(trace.id) { mutableStateOf(true) }
                HeadersSectionHeader(
                    title = "REQUEST HEADERS",
                    headers = headers,
                    expanded = expanded,
                    onToggle = { expanded = !expanded },
                    onCopy = onCopy,
                )
                AnimatedVisibility(
                    visible = expanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    AlohomoraHeaderList(headers = headers, onCopyHeader = onCopy)
                }
                Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xl))
            } ?: run {
                NoHeaders(title = "REQUEST HEADERS")
                Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xl))
            }

            if (binaryBody != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionHeader(title = "REQUEST BODY")
                    Spacer(modifier = Modifier.width(MaterialTheme.dimens.margin.sm))
                    AlohomoraChip(
                        label = "BINARY",
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    )
                }
                Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.md))
                AlohomoraCodeBlock(
                    content = BinaryBodyPreview.describe(binaryBody, trace.requestContentType),
                    isScrollable = false,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xl))
            }

            // Above the body, not under it: the body fills the page, so a button below it would only
            // come into view once the body was scrolled to its end.
            AlohomoraOutlinedButton(
                text = "Copy cURL",
                onClick = { onCopy(trace.curlCommand()) },
                modifier = Modifier.fillMaxWidth(),
            )

            if (bodyState != null && requestBody != null) {
                Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xl))
                val subtype = detectFormatFromContentType(trace.requestContentType).contentSubtype.uppercase()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = MaterialTheme.dimens.margin.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionHeader(title = "REQUEST BODY", modifier = Modifier.weight(1f))
                    // Omitted for a wildcard content type; "*" told the user nothing.
                    if (subtype != "*") {
                        AlohomoraChip(
                            label = subtype,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                    CopyIconButton(description = "Copy request body") { onCopy(requestBody) }
                }
            } else {
                Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xxl + LocalBottomInset.current))
            }
        },
    ) { expandBody ->
        if (bodyState != null && requestBody != null) {
            CapturedBodyView(
                state = bodyState,
                listState = listState,
                onSearchFocused = expandBody,
                modifier = Modifier.padding(bottom = MaterialTheme.dimens.margin.md + LocalBottomInset.current),
            )
        }
    }
}

@Composable
private fun ResponseTab(
    trace: TrafficEntry,
    listState: LazyListState,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val responseFormat = detectFormatFromContentType(trace.responseContentType)
    val bodyState = trace.responseBodyState()

    val copyableBody = when (bodyState) {
        is CapturedBodyState.Json -> bodyState.text
        is CapturedBodyState.Text -> bodyState.text
        else -> null
    }
    CollapsingHeaderLayout(
        modifier = modifier.padding(horizontal = MaterialTheme.dimens.margin.md),
        header = {
            ResponseMetadata(
                statusCode = trace.status,
                statusText = trace.statusText(),
                format = responseFormat,
                size = formatByteCount(trace.responseSize),
            )
            trace.responseHeaders?.ifEmpty { null }?.let { headers ->
                var expanded by remember(trace.id) { mutableStateOf(false) }
                HeadersSectionHeader(
                    title = "RESPONSE HEADERS",
                    headers = headers,
                    expanded = expanded,
                    onToggle = { expanded = !expanded },
                    onCopy = onCopy,
                )
                AnimatedVisibility(
                    visible = expanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column {
                        AlohomoraHeaderList(headers = headers, onCopyHeader = onCopy)
                        Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.md))
                    }
                }
            } ?: NoHeaders(title = "RESPONSE HEADERS")
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionHeader(title = "RESPONSE BODY", modifier = Modifier.weight(1f))
                if (copyableBody != null) {
                    CopyIconButton(description = "Copy response body") { onCopy(copyableBody) }
                }
            }
        },
    ) { expandBody ->
        CapturedBodyView(
            state = bodyState,
            listState = listState,
            onSearchFocused = expandBody,
            modifier = Modifier.padding(bottom = MaterialTheme.dimens.margin.md + LocalBottomInset.current),
        )
    }
}

// Said out loud so an absent section is not mistaken for a capture that dropped them.
@Composable
private fun NoHeaders(title: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = MaterialTheme.dimens.margin.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionHeader(modifier = Modifier.weight(1f), title = title)
        Text(
            text = "None",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HeadersSectionHeader(
    title: String,
    headers: Map<String, List<String>>,
    expanded: Boolean,
    onToggle: () -> Unit,
    onCopy: (String) -> Unit,
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onToggle)
            .padding(vertical = MaterialTheme.dimens.margin.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionHeader(modifier = Modifier.weight(1f), title = title)
        AlohomoraChip(label = headers.values.sumOf { it.size }.toString())
        CopyIconButton(description = "Copy all headers") { onCopy(headers.toHeaderText()) }
        Icon(
            imageVector = Icons.ChevronDown,
            contentDescription = if (expanded) "Collapse" else "Expand",
            modifier = Modifier
                .size(MaterialTheme.dimens.icon.lg)
                .rotate(chevronRotation),
        )
    }
}

/** Code plus reason phrase for a real status, or the label for the two rows that have none. */
private fun TrafficEntry.statusText(): String {
    val code = status ?: return statusLabel()
    if (code !in 100..599) return statusLabel()
    return HttpStatusCode.fromValue(code).toString()
}

@Composable
private fun HeroStatsSection(
    statusCode: Int?,
    statusText: String,
    latency: String,
    responseSize: String,
    requestSize: String?,
    format: String,
) {
    Column {
        Text(
            text = "STATUS",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xs))
        Box(
            modifier = Modifier
                .clip(MaterialTheme.shapes.medium)
                .background(statusContainerColor(statusCode))
                .padding(
                    horizontal = MaterialTheme.dimens.margin.md,
                    vertical = MaterialTheme.dimens.margin.xs,
                ),
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.displaySmall,
                color = statusColor(statusCode),
            )
        }

        Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.lg))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            StatColumn(label = "LATENCY", value = latency, modifier = Modifier.weight(1f))
            StatColumn(
                label = "SIZE",
                value = responseSize,
                caption = requestSize?.let { "$it up" },
                modifier = Modifier.weight(1f),
                alignment = Alignment.CenterHorizontally,
            )
            StatColumn(
                label = "FORMAT",
                value = detectFormatFromContentType(format).contentSubtype.uppercase(),
                modifier = Modifier.weight(1f),
                alignment = Alignment.End,
            )
        }
    }
}

@Composable
private fun StatColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    alignment: Alignment.Horizontal = Alignment.Start,
) {
    Column(modifier = modifier, horizontalAlignment = alignment) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xs))
        Text(text = value, style = MaterialTheme.typography.titleLarge)
        if (caption != null) {
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun InfoRowsSection(trace: TrafficEntry) {
    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.xxl)) {
        InfoRow(
            icon = Icons.Clock,
            label = "TIMESTAMP",
            value = DateUtils.format(trace.time ?: 0, DateUtils.Format.ISO_DATE_TIME),
        )

        InfoRow(
            icon = Icons.Server,
            label = "HOST",
            value = trace.host,
        )

        if (trace.status == TrafficEntry.STATUS_NO_RESPONSE) {
            InfoRow(
                icon = Icons.AlertTriangle,
                label = "FAILURE",
                value = trace.message?.takeIf { it.isNotBlank() } ?: "No response",
            )
        }

        InfoRow(
            icon = Icons.Link,
            label = "SCHEME",
            value = trace.scheme?.uppercase() ?: "HTTPS",
        )

        trace.query?.let { query ->
            if (query.isNotEmpty()) {
                InfoRow(
                    icon = Icons.Search,
                    label = "QUERY PARAMS",
                    value = query,
                )
            }
        }
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    label: String,
    value: String?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
        )
        Spacer(modifier = Modifier.width(MaterialTheme.dimens.margin.lg))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(MaterialTheme.dimens.margin.xs))
            Text(
                text = value ?: "--not-set--",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun SectionHeader(
    modifier: Modifier = Modifier,
    title: String,
) {
    Text(
        modifier = modifier,
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.tertiary,
    )
}

@Composable
private fun ResponseMetadata(
    statusCode: Int?,
    statusText: String,
    format: ContentType,
    size: String,
) {
    Row(
        modifier = Modifier
            .padding(vertical = MaterialTheme.dimens.margin.md)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(statusContainerColor(statusCode))
                    .padding(
                        horizontal = MaterialTheme.dimens.margin.md,
                        vertical = MaterialTheme.dimens.margin.xs,
                    ),
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor(statusCode),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (format != ContentType.Any) {
                Text(
                    text = format.contentSubtype.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Text(
            text = size,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Status-class colour: the status is the one number every open of this screen is looking for. */
@Composable
private fun statusColor(statusCode: Int?): Color = when (statusCode) {
    null -> MaterialTheme.colorScheme.onSurfaceVariant
    in 200..299 -> MaterialTheme.alohomoraColors.success
    in 300..399 -> MaterialTheme.alohomoraColors.info
    // Matches the list, which marks every isFailed() row (4xx included) in the error colour.
    else -> MaterialTheme.colorScheme.error
}

/** The 12% tint recipe `successContainer`/`warningContainer` use, applied per status class. */
@Composable
private fun statusContainerColor(statusCode: Int?): Color =
    statusColor(statusCode).copy(alpha = 0.12f)

/**
 * Detects content format from Content-Type header
 */
private fun detectFormatFromContentType(contentType: String?): ContentType =
    runCatching {
        ContentType.parse(contentType ?: throw Exception())
    }.getOrDefault(ContentType.Any)

private val PreviewTrafficEntry = TrafficEntry(
    id = "preview-detail-1",
    status = 200,
    url = "https://api.example.com/v1/users/me/profile?include=avatar",
    method = "GET",
    scheme = "https",
    host = "api.example.com",
    path = "/v1/users/me/profile",
    query = "include=avatar",
    time = 1724234567000L,
    duration = 142,
    requestSize = 256,
    responseSize = 4096,
    requestContentType = "application/json",
    responseContentType = "application/json",
    requestHeaders = mapOf(
        "Authorization" to listOf("Bearer ***"),
        "Accept" to listOf("application/json"),
    ),
    responseHeaders = mapOf(
        "Content-Type" to listOf("application/json"),
        "Cache-Control" to listOf("no-cache"),
    ),
    requestBody = """{"name": "Yash"}""",
    responseBody = """{"id": 1, "name": "Yash", "email": "yash@example.com"}""",
)

@Preview
@Composable
private fun HeroStatsSectionPreview() {
    AppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.padding(MaterialTheme.dimens.margin.lg)) {
                HeroStatsSection(
                    statusCode = 200,
                    statusText = "200 OK",
                    latency = "142 ms",
                    responseSize = "4 KB",
                    requestSize = "256 B",
                    format = "application/json",
                )
                HeroStatsSection(
                    statusCode = -1,
                    statusText = "No response",
                    latency = "30 s",
                    responseSize = "—",
                    requestSize = "256 B",
                    format = "*",
                )
            }
        }
    }
}

@Preview
@Composable
private fun InfoRowPreview() {
    AppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(MaterialTheme.dimens.margin.lg),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.xxl),
            ) {
                InfoRow(
                    icon = Icons.Clock,
                    label = "TIMESTAMP",
                    value = "2024-08-21T10:22:47.000Z",
                )
                InfoRow(
                    icon = Icons.Server,
                    label = "HOST",
                    value = "api.example.com",
                )
            }
        }
    }
}

@Preview
@Composable
private fun OverviewTabPreview() {
    AppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(MaterialTheme.dimens.margin.md),
            ) {
                OverviewTab(entry = PreviewTrafficEntry)
            }
        }
    }
}
