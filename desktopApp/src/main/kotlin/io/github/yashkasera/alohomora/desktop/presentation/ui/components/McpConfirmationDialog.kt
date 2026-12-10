package io.github.yashkasera.alohomora.desktop.presentation.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import io.github.yashkasera.alohomora.desktop.app.MacTitleBarHeight
import io.github.yashkasera.alohomora.desktop.app.applyMacTitleBar
import io.github.yashkasera.alohomora.desktop.app.isMacOs
import io.github.yashkasera.alohomora.desktop.mcp.PendingConfirmation
import io.github.yashkasera.alohomora.ui.components.AlohomoraButtonSize
import io.github.yashkasera.alohomora.ui.components.AlohomoraFilledButton
import io.github.yashkasera.alohomora.ui.components.AlohomoraOutlinedButton
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import io.github.yashkasera.alohomora.ui.theme.dimens

@Composable
fun McpConfirmationDialog(
    pending: PendingConfirmation,
    isDarkState: MutableState<Boolean>,
    themeId: String,
) {
    DialogWindow(
        title = "Alohomora",
        onCloseRequest = { pending.resolve(false) },
        state = rememberDialogState(width = 480.dp, height = 300.dp),
        resizable = false,
    ) {
        LaunchedEffect(Unit) {
            window.isAlwaysOnTop = true
            window.toFront()
            window.requestFocus()
        }
        AppTheme(isDarkState = isDarkState, themeId = themeId) {
            applyMacTitleBar(window)
            McpConfirmationContent(pending, topInset = if (isMacOs) MacTitleBarHeight else 0.dp)
        }
    }
}

@Composable
internal fun McpConfirmationContent(pending: PendingConfirmation, topInset: Dp = 0.dp) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topInset)
                .padding(MaterialTheme.dimens.margin.xxl),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.dimens.margin.md),
        ) {
            Text(pending.title, style = MaterialTheme.typography.titleMedium)
            // Scrolls inside a fixed window: a long adb command or replay URL used to push Allow and
            // Deny out of the non-resizable dialog, and cut off the part being approved.
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val scroll = rememberScrollState()
                SelectionContainer(
                    Modifier.fillMaxSize().verticalScroll(scroll).padding(end = MaterialTheme.dimens.margin.md),
                ) {
                    Text(pending.message, style = MaterialTheme.typography.bodyMedium)
                }
                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(scroll),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(
                    MaterialTheme.dimens.margin.sm,
                    Alignment.End,
                ),
            ) {
                AlohomoraOutlinedButton(
                    text = "Deny",
                    size = AlohomoraButtonSize.SMALL,
                    onClick = { pending.resolve(false) },
                    uppercase = false,
                )
                AlohomoraFilledButton(
                    text = "Allow",
                    size = AlohomoraButtonSize.SMALL,
                    onClick = { pending.resolve(true) },
                    uppercase = false,
                )
            }
        }
    }
}
