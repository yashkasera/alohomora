package io.github.yashkasera.alohomora.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.NativeClipboard
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.github.yashkasera.alohomora.ui.components.jsonviewer.JsonTreeView
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class JsonTreeViewSelectionTest {

    private val json = """{"code":"ONB00-00","data":{"journey_id":"0a68","view":{"id":"tpap"}}}"""

    private class RecordingClipboard : Clipboard {
        val copied = mutableListOf<String>()
        override suspend fun getClipEntry(): ClipEntry? = null
        override suspend fun setClipEntry(clipEntry: ClipEntry?) {
            val transferable = clipEntry?.nativeClipEntry as? Transferable ?: return
            copied += transferable.getTransferData(DataFlavor.stringFlavor) as String
        }
        override val nativeClipboard: NativeClipboard get() = error("unused")
    }

    @Test
    fun `nested values are visible without expanding anything`() = runComposeUiTest {
        setContent { AppTheme { JsonTreeView(json = json) } }

        onNodeWithText("\"tpap\"", substring = true).assertIsDisplayed()
    }

    @Test
    fun `collapse all folds back to the top level and expand all reopens it`() = runComposeUiTest {
        setContent { AppTheme { JsonTreeView(json = json) } }

        onNodeWithContentDescription("Collapse all").performClick()
        waitForIdle()
        assertTrue(
            onAllNodes(hasText("\"tpap\"", substring = true))
                .fetchSemanticsNodes().isEmpty(),
            "children of data must be folded into its preview",
        )

        onNodeWithContentDescription("Expand all").performClick()
        waitForIdle()
        onNodeWithText("\"tpap\"", substring = true).assertIsDisplayed()
    }

    @Test
    fun `copying a selection across rows keeps one row per line`() = runComposeUiTest {
        val clipboard = RecordingClipboard()
        setContent {
            CompositionLocalProvider(LocalClipboard provides clipboard) {
                AppTheme { JsonTreeView(json = json) }
            }
        }

        val from = onNodeWithText("\"code\"", substring = true).fetchSemanticsNode().boundsInRoot
        val to = onNodeWithText("\"journey_id\"", substring = true).fetchSemanticsNode().boundsInRoot
        onRoot().performMouseInput {
            moveTo(Offset(from.left + 1f, from.center.y))
            press()
            moveTo(Offset(to.right - 1f, to.center.y))
            release()
        }
        val modifier = if (System.getProperty("os.name").contains("Mac")) Key.MetaLeft else Key.CtrlLeft
        onRoot().performKeyInput { withKeyDown(modifier) { pressKey(Key.C) } }
        waitForIdle()

        assertEquals(
            "\"code\": \"ONB00-00\",\n\"data\": {\n\"journey_id\": \"0a68\",",
            clipboard.copied.last(),
        )
    }

    @Test
    fun `right-clicking a selection offers Copy`() = runComposeUiTest {
        val clipboard = RecordingClipboard()
        setContent {
            CompositionLocalProvider(LocalClipboard provides clipboard) {
                AppTheme { JsonTreeView(json = json) }
            }
        }

        val value = onNodeWithText("\"journey_id\"", substring = true).fetchSemanticsNode().boundsInRoot
        onRoot().performMouseInput {
            moveTo(Offset(value.left + 1f, value.center.y))
            press()
            moveTo(Offset(value.right - 1f, value.center.y))
            release()
            moveTo(Offset(value.center.x, value.center.y))
            press(MouseButton.Secondary)
            release(MouseButton.Secondary)
        }
        waitForIdle()
        onNodeWithText("Copy").performClick()
        waitForIdle()

        assertEquals("\"journey_id\": \"0a68\",", clipboard.copied.last())
    }

    @Test
    fun `a closing bracket does not repeat its key`() = runComposeUiTest {
        setContent { AppTheme { JsonTreeView(json = json) } }

        assertEquals(1, onAllNodes(hasText("\"data\"", substring = true)).fetchSemanticsNodes().size)
    }

    @Test
    fun `select all copies the whole document, including rows off screen`() = runComposeUiTest {
        @Suppress("DEPRECATION")
        val manager = RecordingClipboardManager()
        val longJson = (0 until 200).joinToString(",", "{", "}") { "\"k$it\":$it" }
        setContent {
            @Suppress("DEPRECATION")
            CompositionLocalProvider(LocalClipboardManager provides manager) {
                AppTheme { Box(Modifier.size(400.dp, 300.dp)) { JsonTreeView(json = longJson) } }
            }
        }

        onNodeWithText("\"k0\"", substring = true).performClick()
        val modifier = if (System.getProperty("os.name").contains("Mac")) Key.MetaLeft else Key.CtrlLeft
        onRoot().performKeyInput { withKeyDown(modifier) { pressKey(Key.A) } }
        onRoot().performKeyInput { withKeyDown(modifier) { pressKey(Key.C) } }
        waitForIdle()

        val copied = manager.text
        assertTrue(copied.startsWith("{\n  \"k0\": 0,"), copied.take(40))
        assertTrue(copied.trimEnd().endsWith("\"k199\": 199\n}"), copied.takeLast(40))
    }

    @Suppress("DEPRECATION")
    private class RecordingClipboardManager : ClipboardManager {
        var text = ""
        override fun setText(annotatedString: AnnotatedString) {
            text = annotatedString.text
        }
        override fun getText(): AnnotatedString? = null
    }

    @Test
    fun `dragging past the bottom edge scrolls and keeps extending the selection`() = runComposeUiTest {
        val clipboard = RecordingClipboard()
        val longJson = (0 until 200).joinToString(",", "{", "}") { "\"k$it\":$it" }
        setContent {
            CompositionLocalProvider(LocalClipboard provides clipboard) {
                AppTheme {
                    Box(Modifier.size(400.dp, 300.dp)) {
                        JsonTreeView(json = longJson, selectAcrossScroll = true)
                    }
                }
            }
        }

        val first = onNodeWithText("\"k0\"", substring = true).fetchSemanticsNode().boundsInRoot
        onRoot().performMouseInput {
            moveTo(Offset(first.left + 1f, first.center.y))
            press()
            repeat(40) {
                moveTo(Offset(first.left + 50f, 320f + (it % 2)))
                advanceEventTime(50)
            }
            release()
        }
        val modifier = if (System.getProperty("os.name").contains("Mac")) Key.MetaLeft else Key.CtrlLeft
        onRoot().performKeyInput { withKeyDown(modifier) { pressKey(Key.C) } }
        waitForIdle()

        val copied = clipboard.copied.last()
        assertTrue(copied.startsWith("\"k0\": 0,"), copied.take(40))
        assertTrue("\"k30\": 30," in copied, copied.takeLast(60))
    }
}

