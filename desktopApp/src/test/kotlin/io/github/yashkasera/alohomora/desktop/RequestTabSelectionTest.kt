package io.github.yashkasera.alohomora.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.github.yashkasera.alohomora.common.TrafficEntry
import io.github.yashkasera.alohomora.desktop.presentation.ui.panels.DesktopTrafficDetailsContent
import io.github.yashkasera.alohomora.ui.components.AlohomoraCodeBlock
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class RequestTabSelectionTest {

    private val shortcut = if (System.getProperty("os.name").contains("Mac")) Key.MetaLeft else Key.CtrlLeft

    @Suppress("DEPRECATION")
    private class RecordingClipboardManager : ClipboardManager {
        var text = ""
        override fun setText(annotatedString: AnnotatedString) {
            text = annotatedString.text
        }
        override fun getText(): AnnotatedString? = null
    }

    @Test
    fun `select all in a code block copies its whole content`() = runComposeUiTest {
        val manager = RecordingClipboardManager()
        setContent {
            @Suppress("DEPRECATION")
            CompositionLocalProvider(LocalClipboardManager provides manager) {
                AppTheme { AlohomoraCodeBlock(content = "Accept: */*\nX-Device: pixel", isScrollable = false) }
            }
        }

        onNodeWithText("Accept", substring = true).performClick()
        onRoot().performKeyInput { withKeyDown(shortcut) { pressKey(Key.A) } }
        onRoot().performKeyInput { withKeyDown(shortcut) { pressKey(Key.C) } }
        waitForIdle()

        assertEquals("Accept: */*\nX-Device: pixel", manager.text)
    }

    @Test
    fun `request tab shows headers and the body in the json viewer`() = runComposeUiTest {
        val traffic = TrafficEntry(
            id = "1",
            method = "POST",
            url = "https://api.example.com/onboarding/api/v1/workflow/execute",
            requestHeaders = mapOf("X-Device" to listOf("pixel")),
            requestBody = """{"journey_id":"0a68","inputs":{"bank":"hdfc"}}""",
        )
        setContent {
            AppTheme {
                Box(Modifier.size(600.dp, 800.dp)) { DesktopTrafficDetailsContent(traffic = traffic) }
            }
        }

        onNodeWithText("Request").performClick()
        waitForIdle()

        onNodeWithText("X-Device").assertIsDisplayed()
        onNodeWithText("pixel").assertIsDisplayed()
        onNodeWithText("\"bank\": \"hdfc\"", substring = true).assertIsDisplayed()
    }

    @Test
    fun `swiping does not change the detail tab`() = runComposeUiTest {
        val traffic = TrafficEntry(id = "1", method = "GET", url = "https://api.example.com/x", status = 200)
        setContent {
            AppTheme { Box(Modifier.size(600.dp, 800.dp)) { DesktopTrafficDetailsContent(traffic = traffic) } }
        }

        onNodeWithText("Host").assertIsDisplayed()
        onRoot().performTouchInput { swipeLeft() }
        waitForIdle()

        onNodeWithText("Host").assertIsDisplayed()
    }
}

