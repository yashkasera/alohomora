package io.github.yashkasera.alohomora.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.icons.Search
import io.github.yashkasera.alohomora.ui.icons.X
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import io.github.yashkasera.alohomora.ui.theme.dimens

@Composable
fun AlohomoraTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    label: String? = null,
    supportingText: String? = null,
    isError: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    shape: Shape = MaterialTheme.shapes.small,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    focusedBorderColor: Color = MaterialTheme.colorScheme.outline,
    cursorColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val errorColor = MaterialTheme.colorScheme.error
    val currentBorderColor = when {
        isError -> errorColor
        isFocused -> focusedBorderColor
        !enabled -> borderColor.copy(alpha = 0.5f)
        else -> borderColor
    }

    // The caret is remembered here; the text is not.
    //
    // `BasicTextField(value: String)` carries no selection, so it has to guess where the caret went
    // whenever the value it is handed differs from what it last emitted. Every caller drives this field
    // from a `StateFlow`, so the new value arrives a frame or a dispatcher hop late — and the guess lands
    // on index 0. The symptom is a caret that jumps left on every keystroke, typing a word out backwards.
    //
    // Keeping only the selection local means [value] stays the single source of truth for the text, so
    // there is no second copy to diverge from it, while the caret survives the round trip.
    var selection by remember { mutableStateOf(TextRange(value.length)) }
    // Coerced because the remembered caret can briefly outrun a lagging value, and a selection past the
    // end of the text throws.
    val fieldValue =
        TextFieldValue(text = value, selection = selection.coerceAtMostLength(value.length))

    Column(modifier = modifier) {
        label?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) errorColor else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(bottom = MaterialTheme.dimens.margin.xs),
            )
        }
        BasicTextField(
            value = fieldValue,
            onValueChange = { updated ->
                selection = updated.selection
                // Only a text change is worth reporting; a bare caret move is nobody else's business.
                if (updated.text != value) onValueChange(updated.text)
            },
            enabled = enabled,
            readOnly = readOnly,
            singleLine = singleLine,
            textStyle = textStyle.copy(
                color =
                    if (enabled)
                        MaterialTheme.colorScheme.onSurface
                    else
                        MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            // Console fields hold URLs, SQL, JSON and keys: iOS autocorrect rewrote "nosuchscheme://x"
            // into "no such scheme://x". A caller that sets either option keeps its own.
            keyboardOptions = CodeKeyboardOptions.merge(keyboardOptions),
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            interactionSource = interactionSource,
            cursorBrush = SolidColor(cursorColor),
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                        .clip(shape)
                        .background(
                            if (enabled)
                                containerColor
                            else
                                MaterialTheme.colorScheme.surfaceContainer,
                        )
                        .border(MaterialTheme.dimens.stroke.small, currentBorderColor, shape)
                        .padding(
                            horizontal = MaterialTheme.dimens.margin.md,
                            vertical = MaterialTheme.dimens.margin.sm,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (leadingIcon != null) {
                        leadingIcon()
                        Spacer(modifier = Modifier.width(MaterialTheme.dimens.margin.sm))
                    }

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(
                                text = placeholder,
                                style = textStyle,
                                // onSurface at reduced alpha stays below typed text in every theme; outline
                                // fell to 1.4:1 in Nord dark and onSurfaceVariant equals onSurface there.
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            )
                        }
                        innerTextField()
                    }

                    if (trailingIcon != null) {
                        Spacer(modifier = Modifier.width(MaterialTheme.dimens.margin.sm))
                        trailingIcon()
                    }
                }
            },
        )
        supportingText?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) errorColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    start = MaterialTheme.dimens.margin.md,
                    top = MaterialTheme.dimens.margin.xs,
                ),
            )
        }
    }
}

@Composable
fun AlohomoraSearchTextField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    AlohomoraTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier,
        placeholder = "Search…",
        enabled = enabled,
        leadingIcon = {
            Icon(
                imageVector = Icons.Search,
                contentDescription = null,
                modifier = Modifier.size(MaterialTheme.dimens.icon.md),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingIcon = {
            AlohomoraIconButton(
                onClick = {
                    if (onClear != null) onClear() else onQueryChange("")
                },
                modifier = Modifier
                    .size(MaterialTheme.dimens.icon.lg)
                    .alpha(if (query.isNotEmpty()) 1f else 0f),
                enabled = query.isNotEmpty(),
            ) {
                Icon(
                    imageVector = Icons.X,
                    contentDescription = "Clear search",
                    modifier = Modifier.size(MaterialTheme.dimens.icon.sm),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        // Every search filters as you type, so the search key only has to put the keyboard away.
        keyboardActions = KeyboardActions(onSearch = {
            onSearch?.invoke()
            keyboard?.hide()
        }),
    )
}

/**
 * Clamps a remembered caret to [length].
 *
 * The caret is remembered independently of the text, so while a hoisted value is catching up the caret can
 * point past the end of what is currently rendered — and `TextFieldValue` throws on an out-of-range
 * selection rather than clamping.
 */
private fun TextRange.coerceAtMostLength(length: Int): TextRange =
    if (start <= length && end <= length) {
        this
    } else {
        TextRange(start.coerceAtMost(length), end.coerceAtMost(length))
    }

@Preview
@Composable
private fun AlohomoraTextFieldsPreview() {
    AppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AlohomoraTextField(
                    value = "https://api.example.com",
                    onValueChange = {},
                    label = "URL",
                )
                AlohomoraTextField(
                    value = "abc",
                    onValueChange = {},
                    label = "Port",
                    isError = true,
                    supportingText = "Must be a number",
                )
                AlohomoraSearchTextField(query = "traffic", onQueryChange = {})
            }
        }
    }
}

internal val CodeKeyboardOptions = KeyboardOptions(
    capitalization = KeyboardCapitalization.None,
    autoCorrectEnabled = false,
)
