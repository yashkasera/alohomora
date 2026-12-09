package io.github.yashkasera.alohomora.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.yashkasera.alohomora.ui.theme.dimens

@Deprecated("Kept for binary compatibility", level = DeprecationLevel.HIDDEN)
@Composable
fun AlohomoraTable(
    columns: List<TableColumn>,
    rows: List<Map<String, String?>>,
    modifier: Modifier = Modifier,
    onCellEdit: ((rowIndex: Int, columnName: String, newValue: String?) -> Unit)? = null,
) = AlohomoraTable(columns, rows, modifier, onCellEdit, onRowClick = null)

@Composable
fun AlohomoraTable(
    columns: List<TableColumn>,
    rows: List<Map<String, String?>>,
    modifier: Modifier = Modifier,
    onCellEdit: ((rowIndex: Int, columnName: String, newValue: String?) -> Unit)? = null,
    onRowClick: ((rowIndex: Int) -> Unit)? = null,
) {
    if (columns.isEmpty()) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "No columns",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
        return
    }

    val horizontalScrollState = rememberScrollState()
    val verticalScrollState = rememberScrollState()

    // Every console font is monospace, so one measured advance sizes a column exactly; a guessed
    // 7dp per character fell short and clipped a 13-digit epoch.
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val bodyStyle = MaterialTheme.typography.bodySmall
    val labelStyle = MaterialTheme.typography.labelSmall
    val charWidths = remember(measurer, density, bodyStyle, labelStyle) {
        fun advance(style: TextStyle) =
            with(density) { (measurer.measure(SAMPLE, style).size.width / SAMPLE.length).toDp().value }
        CharWidths(body = advance(bodyStyle), label = advance(labelStyle))
    }
    val baseWidths = remember(columns, rows, charWidths) {
        calculateColumnWidths(columns, rows, charWidths)
    }

    var editingCell by remember { mutableStateOf<EditingCell?>(null) }

    BoxWithConstraints(
        modifier = modifier
            .border(
                width = MaterialTheme.dimens.stroke.small,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.small,
            )
            .clip(MaterialTheme.shapes.small),
    ) {
        val totalBaseDp = baseWidths.sum()
        val availableDp = maxWidth.value
        val fitsViewport = baseWidths.isNotEmpty() && totalBaseDp <= availableDp
        val columnWidthsDp = if (fitsViewport) {
            val scale = availableDp / totalBaseDp
            baseWidths.map { (it * scale).dp }
        } else {
            baseWidths.map { it.dp }
        }

        // The header and the rows share one horizontal ScrollState, so the header stays put while
        // the rows scroll under it and still moves sideways with them.
        val scrollModifier = if (!fitsViewport) {
            Modifier.horizontalScroll(horizontalScrollState)
        } else {
            Modifier.fillMaxWidth()
        }

        // Without it a column that ends exactly at the edge read as the last one. Header and rows
        // fade into their own backgrounds; one colour for both left a dark band on the header.
        val showFade = !fitsViewport && horizontalScrollState.canScrollForward
        val fadeWidth = MaterialTheme.dimens.margin.xxl
        Column {
            Box(
                Modifier
                    .edgeFade(showFade, MaterialTheme.colorScheme.surfaceVariant, fadeWidth)
                    .then(scrollModifier),
            ) {
                TableRow(
                    cells = columns.map { column ->
                        CellContent.Header(name = column.name, type = column.type)
                    },
                    columnWidths = columnWidthsDp,
                    isHeader = true,
                    fillWidth = fitsViewport,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .edgeFade(showFade, MaterialTheme.colorScheme.surface, fadeWidth)
                    .verticalScroll(verticalScrollState)
                    .then(scrollModifier),
            ) {
                Column {
                    rows.forEachIndexed { rowIndex, rowData ->
                        TableRow(
                            cells = columns.map { column ->
                                CellContent.Data(value = rowData[column.name] ?: "")
                            },
                            columnWidths = columnWidthsDp,
                            isHeader = false,
                            rowIndex = rowIndex,
                            columns = columns,
                            editingCell = editingCell,
                            onCellClick = onRowClick?.let { { it(rowIndex) } },
                            onCellDoubleClick = if (onCellEdit != null) { colIndex ->
                                val col = columns[colIndex]
                                if (col.editable) {
                                    editingCell = EditingCell(
                                        rowIndex = rowIndex,
                                        colIndex = colIndex,
                                        originalValue = rowData[col.name] ?: "",
                                    )
                                }
                            } else null,
                            onEditCommit = { colIndex, newValue ->
                                val current = editingCell
                                if (current != null && current.rowIndex == rowIndex && current.colIndex == colIndex) {
                                    editingCell = null
                                }
                                val col = columns[colIndex]
                                val oldValue = rowData[col.name] ?: ""
                                if (newValue != oldValue) {
                                    onCellEdit?.invoke(
                                        rowIndex,
                                        col.name,
                                        newValue.ifEmpty { null },
                                    )
                                }
                            },
                            onEditCancel = {
                                val current = editingCell
                                if (current != null && current.rowIndex == rowIndex) {
                                    editingCell = null
                                }
                            },
                            fillWidth = fitsViewport,
                        )
                    }
                }
            }
        }

    }
}

private const val SAMPLE = "0000000000"

private data class CharWidths(val body: Float, val label: Float)

private data class EditingCell(
    val rowIndex: Int,
    val colIndex: Int,
    val originalValue: String,
)

private sealed class CellContent {
    data class Header(val name: String, val type: String) : CellContent()
    data class Data(val value: String) : CellContent()
}

@Composable
private fun TableRow(
    cells: List<CellContent>,
    columnWidths: List<Dp>,
    isHeader: Boolean,
    rowIndex: Int = 0,
    columns: List<TableColumn> = emptyList(),
    editingCell: EditingCell? = null,
    onCellClick: (() -> Unit)? = null,
    onCellDoubleClick: ((colIndex: Int) -> Unit)? = null,
    onEditCommit: ((colIndex: Int, newValue: String) -> Unit)? = null,
    onEditCancel: (() -> Unit)? = null,
    fillWidth: Boolean = false,
) {
    Row(
        modifier = Modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .background(
                if (isHeader) {
                    MaterialTheme.colorScheme.surfaceVariant
                } else if (rowIndex % 2 == 0) {
                    Color.Transparent
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                },
            ),
    ) {
        cells.forEachIndexed { index, cell ->
            val width = columnWidths.getOrElse(index) { 80.dp }
            val isEditing = !isHeader && editingCell != null
                && editingCell.rowIndex == rowIndex
                && editingCell.colIndex == index

            val widthModifier = if (fillWidth && index == cells.lastIndex) {
                Modifier.weight(1f)
            } else {
                Modifier.width(width)
            }

            if (isEditing && cell is CellContent.Data) {
                EditableCell(
                    initialValue = editingCell.originalValue,
                    onCommit = { onEditCommit?.invoke(index, it) },
                    onCancel = { onEditCancel?.invoke() },
                    modifier = widthModifier,
                )
            } else {
                TableCell(
                    content = cell,
                    modifier = widthModifier,
                    editable = !isHeader && columns.getOrNull(index)?.editable == true
                        && onCellDoubleClick != null,
                    onClick = onCellClick,
                    // Only when editing is wired: a double-tap detector holds every single tap
                    // back until it times out, and swallowed the row tap on mobile.
                    onDoubleClick = if (!isHeader && onCellDoubleClick != null) {
                        { onCellDoubleClick(index) }
                    } else null,
                )
            }
        }
    }
}

@Composable
private fun TableCell(
    content: CellContent,
    modifier: Modifier,
    editable: Boolean = false,
    onClick: (() -> Unit)? = null,
    onDoubleClick: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .border(
                width = MaterialTheme.dimens.stroke.thin,
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            .then(
                if (onClick != null || onDoubleClick != null) {
                    Modifier.pointerInput(onClick, onDoubleClick) {
                        detectTapGestures(
                            onTap = onClick?.let { { _ -> it() } },
                            onDoubleTap = onDoubleClick?.let { { _ -> it() } },
                        )
                    }
                } else Modifier,
            )
            .padding(horizontal = MaterialTheme.dimens.margin.sm, vertical = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        when (content) {
            is CellContent.Header -> {
                Column {
                    Text(
                        text = content.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = content.type,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            is CellContent.Data -> {
                Text(
                    text = content.value,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun EditableCell(
    initialValue: String,
    onCommit: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier,
) {
    var text by remember(initialValue) { mutableStateOf(initialValue) }
    val focusRequester = remember { FocusRequester() }
    var committed by remember(initialValue) { mutableStateOf(false) }
    var hasFocused by remember(initialValue) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .border(
                width = 2.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(horizontal = MaterialTheme.dimens.margin.sm, vertical = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = text,
            onValueChange = { text = it },
            singleLine = true,
            textStyle = TextStyle(
                fontSize = MaterialTheme.typography.bodySmall.fontSize,
                color = MaterialTheme.colorScheme.onSurface,
            ),
            keyboardOptions = CodeKeyboardOptions,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .onFocusChanged { state ->
                    if (hasFocused && !state.isFocused && !committed) {
                        committed = true
                        onCommit(text)
                    }
                    if (state.isFocused) hasFocused = true
                }
                .onPreviewKeyEvent { event ->
                    when (event.key) {
                        Key.Enter -> {
                            if (!committed) {
                                committed = true
                                onCommit(text)
                            }
                            true
                        }

                        Key.Escape -> {
                            if (!committed) {
                                committed = true
                                onCancel()
                            }
                            true
                        }

                        else -> false
                    }
                },
        )
    }

    LaunchedEffect(initialValue) {
        focusRequester.requestFocus()
    }
}

private fun calculateColumnWidths(
    columns: List<TableColumn>,
    rows: List<Map<String, String?>>,
    charWidths: CharWidths,
): List<Float> {
    // Cell padding is sm (8) on each side, plus a little slack for the border.
    val chrome = 20f
    return columns.map { column ->
        val header = maxOf(column.name.length, column.type.length) * charWidths.label + chrome
        val longest = rows.maxOfOrNull { (it[column.name] ?: "").length } ?: 0
        val data = minOf(longest * charWidths.body, MAX_DATA_WIDTH) + chrome
        maxOf(header, data).coerceIn(MIN_COLUMN_WIDTH, MAX_COLUMN_WIDTH)
    }
}

private const val MIN_COLUMN_WIDTH = 56f
private const val MAX_DATA_WIDTH = 296f
private const val MAX_COLUMN_WIDTH = 320f

private fun Modifier.edgeFade(show: Boolean, color: Color, width: Dp): Modifier =
    drawWithContent {
        drawContent()
        if (show) {
            val start = size.width - width.toPx()
            drawRect(
                brush = Brush.horizontalGradient(listOf(Color.Transparent, color), startX = start, endX = size.width),
                topLeft = Offset(start, 0f),
            )
        }
    }

data class TableColumn(
    val name: String,
    val type: String,
    val editable: Boolean = true,
)
