package io.github.yashkasera.alohomora.desktop

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.yashkasera.alohomora.common.TrafficEntry
import io.github.yashkasera.alohomora.desktop.presentation.ui.panels.DesktopTrafficDetailsContent
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import kotlin.test.Test

// The request tab used to cap headers at 40% of the pane in their own scroll box, leaving the
// JSON body a strip of a few lines that the wheel could never grow.
@OptIn(ExperimentalTestApi::class)
class TrafficDetailsScrollTest {

    private val url = "https://api.example.com/v1/items"
    private val json = (0 until 60).joinToString(",", "{\"items\":[", "]}") { """{"id":$it,"name":"item $it"}""" }
    private val entry = TrafficEntry(
        id = "1",
        status = 200,
        url = url,
        method = "POST",
        requestBody = json,
        requestContentType = "application/json",
        requestHeaders = (1..18).associate { "x-header-$it" to listOf("value-$it") },
    )

    private fun ComposeUiTest.openRequestTab() {
        setContent { AppTheme { DesktopTrafficDetailsContent(entry, Modifier.size(560.dp, 720.dp)) } }
        onNodeWithText("Request").performClick()
        waitForIdle()
    }

    // The overview page shows the URL too; the pager lays it out left of the request tab.
    private fun ComposeUiTest.requestUrl(): SemanticsNodeInteraction {
        val nodes = onAllNodesWithText(url).fetchSemanticsNodes()
        return onAllNodesWithText(url)[nodes.indices.maxBy { nodes[it].boundsInRoot.left }]
    }

    @Test
    fun `the wheel over the body scrolls the headers away before the body`() = runComposeUiTest {
        openRequestTab()
        requestUrl().assertIsDisplayed()

        onRoot().performMouseInput {
            moveTo(Offset(center.x, height * 0.9f))
            scroll(300f)
        }
        waitForIdle()

        requestUrl().assertIsNotDisplayed()
        onNodeWithText("\"items\"", substring = true).assertIsDisplayed()
    }

    @Test
    fun `clicking a body row leaves the header where it is`() = runComposeUiTest {
        openRequestTab()
        onAllNodesWithContentDescription("Collapse Headers")[0].performClick()
        waitForIdle()

        onNodeWithText("\"items\"", substring = true).performClick()
        waitForIdle()

        requestUrl().assertIsDisplayed()
    }

    @Test
    fun `focusing search gives the body the whole pane`() = runComposeUiTest {
        openRequestTab()
        onAllNodesWithContentDescription("Collapse Headers")[0].performClick()
        waitForIdle()

        // The pager composes the response tab too, off to the side; take the search field on screen.
        val width = onRoot().fetchSemanticsNode().size.width
        val fields = onAllNodes(hasSetTextAction()).fetchSemanticsNodes()
        val onScreen = fields.indexOfFirst { it.boundsInRoot.left >= 0f && it.boundsInRoot.right <= width }
        onAllNodes(hasSetTextAction())[onScreen].performClick()
        waitForIdle()

        requestUrl().assertIsNotDisplayed()
    }
}
