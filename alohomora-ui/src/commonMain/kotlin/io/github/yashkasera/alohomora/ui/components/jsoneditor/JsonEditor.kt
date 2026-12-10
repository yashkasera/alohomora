package io.github.yashkasera.alohomora.ui.components.jsoneditor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yashkasera.alohomora.ui.components.AlohomoraTextButton
import io.github.yashkasera.alohomora.ui.components.CodeKeyboardOptions
import io.github.yashkasera.alohomora.ui.icons.Check
import io.github.yashkasera.alohomora.ui.icons.CircleAlert
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.theme.LocalAlohomoraColors
import io.github.yashkasera.alohomora.ui.theme.dimens

@Composable
fun JsonEditor(
    state: JsonEditorState,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false,
    minLines: Int = 6,
    label: String? = null,
) {
    val alohomoraColors = LocalAlohomoraColors.current
    val colors = remember(alohomoraColors) {
        JsonEditorColors.forTheme(alohomoraColors)
    }

    val codeStyle = MaterialTheme.typography.bodySmall.copy(
        lineHeight = 18.sp,
    )
    val minHeightDp = (codeStyle.lineHeight.value * minLines).dp

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.xs),
    ) {
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        val scrollState = rememberScrollState()
        val borderColor = if (state.text.isNotBlank() && !state.isValidJson) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.outlineVariant
        }

        val dividerColor = MaterialTheme.colorScheme.outlineVariant
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.text.isNotBlank()) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.isValidJson) {
                        Icon(
                            Icons.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(14.dp),
                        )
                        Text(
                            modifier = Modifier.weight(1f),
                            text = "Valid JSON",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(
                            Icons.CircleAlert,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.width(14.dp),
                        )
                        Text(
                            modifier = Modifier.weight(1f),
                            text = state.validationError ?: "Invalid JSON",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 3,
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            if (!readOnly) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.xs),
                ) {
                    AlohomoraTextButton(
                        text = "Format",
                        onClick = { state.format() },
                        enabled = state.isValidJson,
                    )
                    AlohomoraTextButton(
                        text = "Minify",
                        onClick = { state.minify() },
                        enabled = state.isValidJson,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .defaultMinSize(minHeight = minHeightDp)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(1.dp, borderColor, MaterialTheme.shapes.small)
                // On the box, not the gutter: the gutter is only as tall as its lines, so a divider
                // drawn there stopped short of an editor stretched by weight.
                .drawBehind {
                    val x = GutterWidth.toPx() - 0.5f
                    drawLine(dividerColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = minHeightDp)
                    .verticalScroll(scrollState),
            ) {
                val lineCount = state.lineCount
                Box(
                    modifier = Modifier
                        .width(GutterWidth)
                        .defaultMinSize(minHeight = minHeightDp)
                        .padding(vertical = MaterialTheme.dimens.margin.sm),
                    contentAlignment = Alignment.TopEnd,
                ) {
                    Column(
                        modifier = Modifier.padding(end = MaterialTheme.dimens.margin.sm),
                    ) {
                        for (line in 1..lineCount) {
                            Text(
                                text = line.toString(),
                                style = codeStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            )
                        }
                    }
                }

                val tokens = remember(state.text) { tokenize(state.text) }
                val annotated = remember(state.text, colors) {
                    highlight(state.text, tokens, colors)
                }
                val bracketMatch = remember(state.text, state.textFieldValue.selection) {
                    findMatchingBracket(state.text, state.textFieldValue.selection.start)
                }
                val displayText = remember(annotated, bracketMatch) {
                    if (bracketMatch != null) {
                        buildAnnotatedString {
                            append(annotated)
                            val matchStyle = SpanStyle(
                                background = colors.bracket.copy(alpha = 0.25f),
                            )
                            addStyle(matchStyle, bracketMatch.first, bracketMatch.first + 1)
                            addStyle(matchStyle, bracketMatch.second, bracketMatch.second + 1)
                        }
                    } else {
                        annotated
                    }
                }

                BasicTextField(
                    value = TextFieldValue(
                        annotatedString = displayText,
                        selection = state.textFieldValue.selection,
                        composition = state.textFieldValue.composition,
                    ),
                    onValueChange = { newValue ->
                        state.onValueChange(
                            TextFieldValue(
                                text = newValue.text,
                                selection = newValue.selection,
                                composition = newValue.composition,
                            ),
                        )
                    },
                    readOnly = readOnly,
                    textStyle = codeStyle.merge(
                        TextStyle(color = MaterialTheme.colorScheme.onSurface),
                    ),
                    keyboardOptions = CodeKeyboardOptions,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = minHeightDp)
                        .padding(MaterialTheme.dimens.margin.sm)
                        .onPreviewKeyEvent { event ->
                            if (!readOnly && event.type == KeyEventType.KeyDown) {
                                when (event.key) {
                                    Key.Tab -> {
                                        state.insertTab(); true
                                    }

                                    Key.Enter -> {
                                        state.insertNewline(); true
                                    }

                                    else -> false
                                }
                            } else {
                                false
                            }
                        },
                )
            }
        }
    }
}

private val GutterWidth = 36.dp
