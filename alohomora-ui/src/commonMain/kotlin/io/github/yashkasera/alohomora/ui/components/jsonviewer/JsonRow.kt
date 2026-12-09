package io.github.yashkasera.alohomora.ui.components.jsonviewer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.yashkasera.alohomora.ui.icons.ChevronRight
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.theme.LocalAlohomoraColors

private val IndentStep = 20.dp
private val GutterWidth = 20.dp
private val RowStartPadding = 8.dp

@Composable
internal fun JsonRow(
    node: JsonNode,
    row: Row,
    index: Int,
    visibleState: VisibleTreeState,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val themeColors = LocalAlohomoraColors.current
    val keyColor = themeColors.accent
    val stringColor = themeColors.warning
    val numberColor = themeColors.success
    val literalColor = themeColors.info
    val punctuationColor = MaterialTheme.colorScheme.outline
    val previewColor = MaterialTheme.colorScheme.onSurfaceVariant
    val guideColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val highlightColor = themeColors.accent

    val comma = visibleState.hasSiblingAfter(index)
    val expanded = visibleState.isExpanded(node.path)
    val isArray = node is JsonArrayNode
    val isContainer = node is JsonObjectNode || isArray
    val isEmptyContainer = isContainer && visibleState.tree.children[node.path]?.isEmpty() == true
    val isExpandable = isContainer && !isEmptyContainer
    val query = visibleState.searchQuery
    val current = row.kind != RowKind.CLOSE && visibleState.currentMatch == node.path
    // Array items carry their index as `key`; real JSON prints them without one.
    val key = node.key.takeUnless { node.path.endsWith("]") || row.kind == RowKind.CLOSE }

    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded && isExpandable) 90f else 0f,
        label = "arrowRotation",
    )

    val text = buildAnnotatedString {
        if (key != null) {
            append(highlightText("\"$key\"", query, keyColor, highlightColor, current))
            withStyle(SpanStyle(color = punctuationColor)) { append(": ") }
        }
        val open = if (isArray) "[" else "{"
        val close = if (isArray) "]" else "}"
        when (row.kind) {
            RowKind.OPEN -> when {
                expanded -> withStyle(SpanStyle(color = punctuationColor)) { append(open) }

                isEmptyContainer -> withStyle(SpanStyle(color = punctuationColor)) {
                    append("$open$close")
                    if (comma) append(",")
                }

                else -> {
                    withStyle(SpanStyle(color = punctuationColor)) { append("$open ") }
                    withStyle(SpanStyle(color = previewColor)) {
                        append(preview(node, visibleState.tree))
                    }
                    withStyle(SpanStyle(color = punctuationColor)) {
                        append(" $close")
                        if (comma) append(",")
                    }
                }
            }

            RowKind.VALUE -> {
                val value = (node as JsonValueNode).value
                val (display, color) = when (value) {
                    is String -> "\"$value\"" to stringColor
                    is Number -> value.toString() to numberColor
                    else -> value.toString() to literalColor
                }
                append(highlightText(display, query, color, highlightColor, current))
                if (comma) withStyle(SpanStyle(color = punctuationColor)) { append(",") }
            }

            RowKind.CLOSE -> withStyle(SpanStyle(color = punctuationColor)) {
                append(close)
                if (comma) append(",")
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.background(LocalTextSelectionColors.current.backgroundColor) else Modifier)
            .drawBehind {
                // One guide per ancestor level, centred under that level's arrow.
                val step = IndentStep.toPx()
                val centre = RowStartPadding.toPx() + GutterWidth.toPx() / 2
                for (level in 0 until row.depth) {
                    val x = centre + level * step
                    drawLine(guideColor, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                }
            }
            .padding(start = RowStartPadding + IndentStep * row.depth, end = 8.dp)
            .padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.width(GutterWidth), contentAlignment = Alignment.Center) {
            if (row.kind == RowKind.OPEN && isExpandable) {
                DisableSelection {
                    Icon(
                        imageVector = Icons.ChevronRight,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.extraSmall)
                            .clickable { visibleState.toggle(node.path) }
                            .padding(2.dp)
                            .size(12.dp)
                            .rotate(arrowRotation),
                    )
                }
            } else {
                Spacer(Modifier.size(12.dp))
            }
        }

        Text(
            text = text,
            maxLines = if (row.kind == RowKind.OPEN && !expanded) 1 else Int.MAX_VALUE,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
