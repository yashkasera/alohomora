package io.github.yashkasera.alohomora.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.yashkasera.alohomora.common.HeaderRedaction
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import io.github.yashkasera.alohomora.ui.theme.dimens

/**
 * Captured headers as name-over-value rows, so a long value wraps under its own name instead of
 * running into the next header. Tapping a row hands `Name: value` to [onCopyHeader].
 */
@Composable
fun AlohomoraHeaderList(
    headers: Map<String, List<String>>,
    modifier: Modifier = Modifier,
    onCopyHeader: ((String) -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
            .padding(vertical = MaterialTheme.dimens.margin.sm),
    ) {
        headers.forEach { (name, values) ->
            values.forEach { value ->
                val redacted = value == HeaderRedaction.REDACTED
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = onCopyHeader != null) { onCopyHeader?.invoke("$name: $value") }
                        .padding(
                            horizontal = MaterialTheme.dimens.margin.lg,
                            vertical = MaterialTheme.dimens.margin.xs,
                        ),
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (redacted) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
            }
        }
    }
}

/** Headers as `Name: value` lines, for copying a whole block at once. */
fun Map<String, List<String>>.toHeaderText(): String =
    entries.joinToString("\n") { (name, values) -> values.joinToString("\n") { "$name: $it" } }

@Preview
@Composable
private fun AlohomoraHeaderListPreview() {
    AppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            AlohomoraHeaderList(
                headers = mapOf(
                    "Authorization" to listOf(HeaderRedaction.REDACTED),
                    "content-type" to listOf("application/json; charset=utf-8"),
                    "set-cookie" to listOf("session=abc123; Path=/; HttpOnly; Secure; SameSite=Lax"),
                ),
                modifier = Modifier.padding(MaterialTheme.dimens.margin.lg),
            )
        }
    }
}
