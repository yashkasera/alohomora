package io.github.yashkasera.alohomora.ui.components.jsonviewer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.dp
import io.github.yashkasera.alohomora.ui.components.AlohomoraCodeBlock
import io.github.yashkasera.alohomora.ui.components.AlohomoraIconButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraIconButtonStyle
import io.github.yashkasera.alohomora.ui.components.AlohomoraSearchTextField
import io.github.yashkasera.alohomora.ui.components.rememberSelectAllState
import io.github.yashkasera.alohomora.ui.components.selectAllShortcut
import io.github.yashkasera.alohomora.ui.icons.ChevronDown
import io.github.yashkasera.alohomora.ui.icons.ChevronsDownUp
import io.github.yashkasera.alohomora.ui.icons.ChevronsUpDown
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.theme.dimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

@Composable
fun JsonTreeView(
    json: String,
    listState: LazyListState = rememberLazyListState(),
    parentContent: (LazyListScope.() -> Unit)? = null,
    selectAcrossScroll: Boolean = false,
    onSearchFocused: () -> Unit = {},
) {
    // Keyed on `json`, and that key is load-bearing. Bare `remember` survives a change of argument in
    // the same composition slot, so reusing this viewer for a second payload — switching traffic
    // entries inside an open detail sheet, or selecting another span's attributes — kept showing the
    // *previous* JSON. Silent, and indistinguishable from the device having sent the wrong body.
    // The expansion state is keyed too: it indexes into `tree`, so keeping it across a new document
    // would expand unrelated nodes.
    // Bodies run to 1 MB, and parsing plus tree building one in composition froze the frame. Small
    // ones stay inline so the first frame already shows them; a background result is only used for
    // the `json` it was parsed from.
    val parseInline = json.length <= INLINE_PARSE_CHARS
    val inlineParsed = remember(json) { if (parseInline) ParsedJson.of(json) else null }
    val backgroundParsed by produceState<ParsedJson?>(null, json) {
        if (!parseInline) value = withContext(Dispatchers.Default) { ParsedJson.of(json) }
    }
    val parsed = inlineParsed ?: backgroundParsed?.takeIf { it.source == json }
    val element: JsonElement? = parsed?.element
    val tree = parsed?.tree
    val visibleState = remember(tree) { tree?.let { VisibleTreeState(it, expandAll = true) } }

    var query by remember(json) { mutableStateOf("") }
    var results by remember(json) { mutableStateOf<List<Path>>(emptyList()) }

    val scope = rememberCoroutineScope()
    var index by remember(json) { mutableStateOf(0) }

    val selectAll = rememberSelectAllState(json)
    // Only Ctrl+A reads this, so it is built then rather than for every body opened.
    val fullText = { element?.let(prettyJson::encodeToString) ?: json }

    // A lazy list disposes rows as they scroll away, which drops them from a drag selection and
    // stops Compose auto-scrolling the drag. Composing every row costs memory, so it is opt-in and capped.
    val composeAllRows = selectAcrossScroll && parentContent == null &&
        (visibleState?.rows?.size ?: Int.MAX_VALUE) <= COMPOSE_ALL_ROWS_LIMIT
    val columnScroll = remember(json) { ScrollState(0) }
    val rowTops = remember(json) { mutableMapOf<String, Int>() }

    fun navigateTo(path: Path) {
        visibleState?.expandParents(path) ?: return
        visibleState.currentMatch = path
        visibleState.expand(path)
        val row = visibleState.findRowIndex(path)
        if (row < 0) return
        val rowKey = visibleState.rows[row].let { it.path + it.kind }
        scope.launch {
            if (composeAllRows) {
                withFrameNanos { }
                rowTops[rowKey]?.let { columnScroll.animateScrollTo(it) }
            } else {
                listState.animateScrollToItem(row)
            }
        }
    }

    CompositionLocalProvider(
        LocalTextStyle provides MaterialTheme.typography.bodyMedium,
        LocalContentColor provides MaterialTheme.colorScheme.onBackground,
        LocalTextSelectionColors provides TextSelectionColors(
            handleColor = MaterialTheme.colorScheme.primary,
            backgroundColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
        ),
    ) {
        // While the match arrows are up, the last rows can scroll out from under them.
        val listBottom = if (query.isNotBlank()) MaterialTheme.dimens.margin.fab else MaterialTheme.dimens.margin.md
        Box {
            Column(
                modifier = Modifier.fillMaxSize()
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        MaterialTheme.shapes.small,
                    ),
            ) {
                guardLetCompose(element, tree, visibleState) { _, tree, visibleState ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AlohomoraSearchTextField(
                            modifier = Modifier.weight(1f)
                                .padding(MaterialTheme.dimens.margin.sm)
                                .onFocusChanged { if (it.hasFocus) onSearchFocused() },
                            query = query,
                            onQueryChange = {
                                query = it
                                visibleState.searchQuery = it
                                results = tree.searchIndex.search(it.lowercase())
                                index = 0
                                visibleState.currentMatch = null
                                if (results.isNotEmpty()) navigateTo(results.first())
                            },
                        )
                        AnimatedVisibility(query.isNotEmpty()) {
                            Row(
                                modifier = Modifier.padding(end = MaterialTheme.dimens.margin.sm),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val count = results.size
                                if (count > 0) {
                                    Text(
                                        text = "${(index % count) + 1}/$count",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = MaterialTheme.dimens.margin.sm),
                                    )
                                } else {
                                    Text(
                                        text = "No matches",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(horizontal = MaterialTheme.dimens.margin.sm),
                                    )
                                }
                            }
                        }
                        if (visibleState.hasNestedContainers) {
                            val fullyExpanded = visibleState.isFullyExpanded
                            AlohomoraIconButton(
                                onClick = {
                                    if (fullyExpanded) visibleState.collapseAll() else visibleState.expandAll()
                                },
                                modifier = Modifier.padding(end = MaterialTheme.dimens.margin.sm),
                            ) {
                                Icon(
                                    imageVector = if (fullyExpanded) Icons.ChevronsDownUp else Icons.ChevronsUpDown,
                                    contentDescription = if (fullyExpanded) "Collapse all" else "Expand all",
                                    modifier = Modifier.size(MaterialTheme.dimens.icon.md),
                                )
                            }
                        }
                    }
                }
                SelectionContainer(
                    modifier = Modifier
                        .weight(1f)
                        .selectAllShortcut(selectAll, fullText),
                ) {
                    if (composeAllRows && visibleState != null && tree != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(columnScroll)
                                .padding(top = MaterialTheme.dimens.margin.md, bottom = listBottom),
                        ) {
                            visibleState.rows.forEachIndexed { index, row ->
                                val rowKey = row.path + row.kind
                                key(rowKey) {
                                    JsonRow(
                                        node = tree.nodes[row.path]!!,
                                        row = row,
                                        index = index,
                                        visibleState = visibleState,
                                        selected = selectAll.isSelected,
                                        modifier = Modifier.onPlaced {
                                            rowTops[rowKey] = it.positionInParent().y.toInt()
                                        },
                                    )
                                }
                            }
                        }
                    } else LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = listState,
                        contentPadding = PaddingValues(top = MaterialTheme.dimens.margin.md, bottom = listBottom),
                    ) {
                        parentContent?.invoke(this)
                        guardLet(element, tree, visibleState) { _, tree, visibleState ->
                            itemsIndexed(
                                visibleState.rows,
                                key = { _, row -> row.path + row.kind },
                            ) { index, row ->

                                val node = tree.nodes[row.path]!!
                                JsonRow(
                                    node = node,
                                    row = row,
                                    index = index,
                                    visibleState = visibleState,
                                    selected = selectAll.isSelected,
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        } ?: run {
                            item {
                                if (parsed == null) {
                                    Text(
                                        text = "Formatting…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    AlohomoraCodeBlock(
                                        content = json,
                                        isScrollable = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = query.isNotBlank(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(MaterialTheme.dimens.margin.xl),
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.sm),
                ) {
                    AlohomoraIconButton(
                        style = AlohomoraIconButtonStyle.FILLED,
                        onClick = {
                            if (results.isEmpty()) return@AlohomoraIconButton
                            index = if (index <= 0) results.size - 1 else index - 1
                            navigateTo(results[index % results.size])
                        },
                        modifier = Modifier.size(MaterialTheme.dimens.icon.standard),
                    ) {
                        Icon(
                            imageVector = Icons.ChevronDown,
                            contentDescription = "Previous match",
                            modifier = Modifier
                                .rotate(180f)
                                .size(MaterialTheme.dimens.icon.md),
                        )
                    }

                    AlohomoraIconButton(
                        style = AlohomoraIconButtonStyle.FILLED,
                        onClick = {
                            if (results.isEmpty()) return@AlohomoraIconButton
                            index = (index + 1) % results.size
                            navigateTo(results[index])
                        },
                        modifier = Modifier.size(MaterialTheme.dimens.icon.standard),
                    ) {
                        Icon(
                            imageVector = Icons.ChevronDown,
                            contentDescription = "Next match",
                            modifier = Modifier.size(MaterialTheme.dimens.icon.md),
                        )
                    }
                }
            }
        }
    }
}

internal fun <A, B, C> guardLet(a: A?, b: B?, c: C?, action: (A, B, C) -> Unit): Unit? {
    if (a != null && b != null && c != null) {
        action(a, b, c)
        return Unit
    }
    return null
}

@Composable
internal fun <A, B, C, T> T.guardLetCompose(
    a: A?,
    b: B?,
    c: C?,
    action: @Composable T.(A, B, C) -> Unit,
) {
    if (a != null && b != null && c != null) {
        action(a, b, c)
    }
    return
}

// A 27 KB body parsed inline held the first frame for over a second on a phone; past this it parses off-thread.
private const val INLINE_PARSE_CHARS = 8_000

private class ParsedJson(val source: String, val element: JsonElement?, val tree: JsonTree?) {
    companion object {
        fun of(json: String): ParsedJson {
            val element = try {
                Json.parseToJsonElement(json)
            } catch (e: Exception) {
                null
            }
            return ParsedJson(json, element, element?.let(JsonTreeBuilder::build))
        }
    }
}

private val prettyJson = Json {
    prettyPrint = true
    prettyPrintIndent = "  "
}

private const val COMPOSE_ALL_ROWS_LIMIT = 5_000
