package io.github.yashkasera.alohomora.presentation.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.github.yashkasera.alohomora.ui.components.AlohomoraBottomSheetModal
import io.github.yashkasera.alohomora.ui.components.AlohomoraHorizontalDivider
import io.github.yashkasera.alohomora.ui.components.AlohomoraIconButton
import io.github.yashkasera.alohomora.ui.icons.Copy
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.testing.AlohomoraTestTags
import io.github.yashkasera.alohomora.ui.theme.dimens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KeyValueDetailsSheet(
    title: String,
    entries: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    subtitle: String? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboardCopy = rememberClipboardCopy()

    AlohomoraBottomSheetModal(onDismissRequest = onDismiss, sheetState = sheetState) {
        Box(Modifier.testTag(AlohomoraTestTags.Chrome.DETAILS_SHEET)) {
            Column(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(text = title, style = MaterialTheme.typography.titleLarge)
                        subtitle?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    AlohomoraIconButton(
                        onClick = {
                            clipboardCopy.copy(entries.joinToString("\n") { (k, v) -> "$k: $v" })
                        },
                    ) {
                        Icon(Icons.Copy, contentDescription = "Copy all")
                    }
                }
                Spacer(Modifier.height(MaterialTheme.dimens.margin.lg))
                AlohomoraHorizontalDivider()
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    entries.forEach { (key, value) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = MaterialTheme.dimens.margin.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = key,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                SelectionContainer {
                                    Text(text = value, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            AlohomoraIconButton(onClick = { clipboardCopy.copy(value) }) {
                                Icon(
                                    imageVector = Icons.Copy,
                                    contentDescription = "Copy $key",
                                    modifier = Modifier.size(MaterialTheme.dimens.icon.md),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(MaterialTheme.dimens.margin.lg))
                }
            }
            SnackbarHost(clipboardCopy.snackbarHostState, Modifier.align(Alignment.BottomCenter))
        }
    }
}
