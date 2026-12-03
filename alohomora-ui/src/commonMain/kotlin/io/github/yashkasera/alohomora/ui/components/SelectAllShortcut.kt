package io.github.yashkasera.alohomora.ui.components

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString

@Stable
internal class SelectAllState {
    var isSelected by mutableStateOf(false)
    val focus = FocusRequester()
}

@Composable
internal fun rememberSelectAllState(key: Any?): SelectAllState = remember(key) { SelectAllState() }

// SelectionContainer does not answer Cmd/Ctrl+A here, and inside a lazy list it could only reach the
// rows on screen. This owns select-all instead: a click focuses the area, the shortcut marks
// everything selected, and Cmd/Ctrl+C copies `fullText()`.
@Composable
internal fun Modifier.selectAllShortcut(state: SelectAllState, fullText: () -> String): Modifier {
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    return this
        .pointerInput(state) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                state.isSelected = false
                state.focus.requestFocus()
            }
        }
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val shortcut = event.isMetaPressed || event.isCtrlPressed
            when {
                shortcut && event.key == Key.A -> {
                    state.isSelected = true
                    true
                }

                shortcut && event.key == Key.C && state.isSelected -> {
                    clipboardManager.setText(AnnotatedString(fullText()))
                    true
                }

                event.key == Key.Escape && state.isSelected -> {
                    state.isSelected = false
                    true
                }

                else -> false
            }
        }
        .focusRequester(state.focus)
        .focusable()
}
