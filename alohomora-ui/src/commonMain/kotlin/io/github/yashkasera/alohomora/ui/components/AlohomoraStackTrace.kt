package io.github.yashkasera.alohomora.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import io.github.yashkasera.alohomora.common.StackLineKind
import io.github.yashkasera.alohomora.common.stackLines
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import io.github.yashkasera.alohomora.ui.theme.dimens
import androidx.compose.ui.tooling.preview.Preview

/**
 * One line per frame, unwrapped and scrolled sideways together: wrapping split identifiers
 * mid-word. App frames are full contrast, framework frames are dimmed.
 */
@Composable
fun AlohomoraStackTrace(stackTrace: String?, modifier: Modifier = Modifier) {
    val lines = remember(stackTrace) { stackTrace?.stackLines().orEmpty() }
    val headerColor = MaterialTheme.colorScheme.error
    val appColor = MaterialTheme.colorScheme.onSurface
    val frameworkColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
    val otherColor = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .horizontalScroll(rememberScrollState())
            .padding(MaterialTheme.dimens.margin.md),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.xs),
    ) {
        if (lines.isEmpty()) {
            Text(
                text = "No stack trace available",
                style = MaterialTheme.typography.bodySmall,
                color = otherColor,
            )
        }
        lines.forEach { line ->
            Text(
                text = if (line.kind == StackLineKind.APP_FRAME || line.kind == StackLineKind.FRAMEWORK_FRAME) {
                    "  " + line.text
                } else {
                    line.text
                },
                style = MaterialTheme.typography.bodySmall,
                color = when (line.kind) {
                    StackLineKind.HEADER -> headerColor
                    StackLineKind.APP_FRAME -> appColor
                    StackLineKind.FRAMEWORK_FRAME -> frameworkColor
                    StackLineKind.OTHER -> otherColor
                },
                softWrap = false,
                maxLines = 1,
            )
        }
    }
}

@Preview
@Composable
private fun AlohomoraStackTracePreview() {
    AppTheme {
        Surface {
            AlohomoraStackTrace(
                stackTrace = """java.lang.IllegalStateException: boom
	at com.example.Checkout.submit(Checkout.kt:31)
	at androidx.compose.foundation.ClickableNode.onClick(Clickable.kt:958)
Caused by: java.io.IOException: offline
	... 4 more""",
            )
        }
    }
}
