package io.github.yashkasera.alohomora.desktop.presentation.ui.components

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import io.github.yashkasera.alohomora.desktop.mcp.PendingConfirmation
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred

@OptIn(ExperimentalTestApi::class)
class McpConfirmationContentTest {

    @Test
    fun `a long command keeps Allow and Deny on screen and stays readable to the end`() =
        runDesktopComposeUiTest(width = 480, height = 300) {
            val answer = CompletableDeferred<Boolean>()
            val command = "adb shell pm uninstall --user 0 com.example.shop " +
                "settings put global development_settings_enabled 0 ".repeat(8) + "END_OF_COMMAND"
            setContent {
                AppTheme {
                    McpConfirmationContent(
                        PendingConfirmation("Run adb command?", "The agent wants to run:\n\n$command", answer),
                    )
                }
            }

            onNodeWithText("Deny").assertIsDisplayed()
            onNodeWithText("Allow").assertIsDisplayed()
            onNodeWithText("END_OF_COMMAND", substring = true).performScrollTo()
            onNodeWithText("Allow").performClick()
            waitForIdle()

            assertTrue(answer.isCompleted && answer.getCompleted())
        }
}
