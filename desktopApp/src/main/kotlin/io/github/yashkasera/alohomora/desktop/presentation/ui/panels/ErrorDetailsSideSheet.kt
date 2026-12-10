package io.github.yashkasera.alohomora.desktop.presentation.ui.panels

import io.github.yashkasera.alohomora.ui.components.AlohomoraStackTrace
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import io.github.yashkasera.alohomora.common.DateUtils
import io.github.yashkasera.alohomora.common.Error
import io.github.yashkasera.alohomora.common.exceptionTypeName
import io.github.yashkasera.alohomora.desktop.presentation.ui.components.AlohomoraSideSheet
import io.github.yashkasera.alohomora.desktop.presentation.ui.components.AlohomoraSideSheetHeader
import io.github.yashkasera.alohomora.desktop.presentation.ui.components.KeyValueRow
import io.github.yashkasera.alohomora.desktop.presentation.ui.components.LocalCopyFeedback
import io.github.yashkasera.alohomora.desktop.presentation.ui.components.SectionLabel
import io.github.yashkasera.alohomora.desktop.presentation.ui.components.SlackShareDialog
import io.github.yashkasera.alohomora.desktop.presentation.viewmodel.DevToolsViewModel
import io.github.yashkasera.alohomora.ui.components.AlohomoraChip
import io.github.yashkasera.alohomora.ui.components.AlohomoraCodeBlock
import io.github.yashkasera.alohomora.ui.components.AlohomoraIconButton
import io.github.yashkasera.alohomora.ui.icons.Copy
import io.github.yashkasera.alohomora.ui.icons.Icons
import io.github.yashkasera.alohomora.ui.icons.Slack
import io.github.yashkasera.alohomora.ui.theme.dimens

private const val ERROR_SHEET_WIDTH_FRACTION = 0.45f

@Composable
fun ErrorDetailsSideSheet(
    error: Error?,
    devToolsViewModel: DevToolsViewModel,
    onDismiss: () -> Unit,
) {
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val copyFeedback = LocalCopyFeedback.current
    val slackShareError by devToolsViewModel.slackShareError.collectAsState()
    val buildInfo by devToolsViewModel.buildInfo.collectAsState()
    val isSlackConfigured = buildInfo?.slackWebhookUrl.isNullOrBlank().not()

    var showSlackShareDialog by remember(error?.id) { mutableStateOf(false) }

    val shareText = error?.let {
        buildString {
            appendLine("Error: ${it.exceptionTypeName()}")
            it.reason?.takeIf(String::isNotBlank)?.let { r -> appendLine("Reason: $r") }
            appendLine("Time: ${DateUtils.format(it.time, DateUtils.Format.ISO_DATE_TIME_SECONDS)}")
            it.place?.takeIf(String::isNotBlank)?.let { p -> appendLine("Place: $p") }
            it.stackTrace?.takeIf(String::isNotBlank)?.let { st ->
                appendLine()
                appendLine("Stack trace:")
                appendLine(st)
            }
        }
    }.orEmpty()

    AlohomoraSideSheet(
        visible = error != null,
        onDismiss = onDismiss,
        widthFraction = ERROR_SHEET_WIDTH_FRACTION,
        header = {
            error?.let { selected ->
                AlohomoraSideSheetHeader(
                    title = selected.exceptionTypeName(),
                    subtitle = DateUtils.format(selected.time, DateUtils.Format.ISO_DATE_TIME),
                    onClose = onDismiss,
                    actions = {
                        AlohomoraChip(
                            label = if (selected.isFatal) "FATAL" else "HANDLED",
                            containerColor = if (selected.isFatal) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            contentColor = if (selected.isFatal) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        AlohomoraIconButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(shareText))
                                copyFeedback("Copied to clipboard")
                            },
                        ) {
                            Icon(imageVector = Icons.Copy, contentDescription = "Copy error")
                        }
                        AlohomoraIconButton(
                            onClick = { showSlackShareDialog = true },
                        ) {
                            Icon(imageVector = Icons.Slack, contentDescription = "Share to Slack")
                        }
                    },
                )
            }
        },
    ) {
        error?.let { selected ->
            ErrorDetailsContent(error = selected)
        }
    }

    error?.let { selected ->
        if (showSlackShareDialog) {
            SlackShareDialog(
                isConfigured = isSlackConfigured,
                currentWebhookUrl = buildInfo?.slackWebhookUrl,
                shareError = slackShareError,
                onDismiss = {
                    showSlackShareDialog = false
                    devToolsViewModel.clearSlackShareError()
                },
                onShareText = { email ->
                    devToolsViewModel.shareErrorToSlack(selected, email) {
                        showSlackShareDialog = false
                    }
                },
                shareTextLabel = "Share error to Slack",
                onClearError = devToolsViewModel::clearSlackShareError,
            )
        }
    }
}

@Composable
private fun ColumnScope.ErrorDetailsContent(error: Error) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .padding(MaterialTheme.dimens.margin.xl),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
    ) {
        // Type and time are in the sheet header. The reason wraps: it is usually the one line that
        // explains the error, and a single ellipsised line hid exactly that.
        error.reason?.takeIf(String::isNotBlank)?.let { reason ->
            SectionLabel("Reason")
            SelectionContainer {
                Text(
                    text = reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        error.place?.takeIf(String::isNotBlank)?.let { place ->
            KeyValueRow(label = "Place", value = place)
        }

        SectionLabel("Stack trace")
        AlohomoraStackTrace(stackTrace = error.stackTrace?.takeIf(String::isNotBlank))
    }
}
