package io.github.yashkasera.alohomora.device

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import io.github.yashkasera.alohomora.common.deeplink.DeepLinkDef
import io.github.yashkasera.alohomora.common.deeplink.DeepLinkOrigin
import io.github.yashkasera.alohomora.deeplink.DeepLinkStore
import io.github.yashkasera.alohomora.presentation.navigation.Routes
import io.github.yashkasera.alohomora.ui.testing.AlohomoraTestTags.Chrome
import io.github.yashkasera.alohomora.ui.testing.AlohomoraTestTags.DeepLinks
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class DeepLinksScreenTest {

    @get:Rule(order = 0)
    val console = ConsoleTestRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val store: DeepLinkStore get() = console.koin.get()

    @Test
    fun anUnhandledLinkIsRecordedWithItsError() {
        // No app on any device registers this scheme, so the open fails the same way every run.
        val url = "alohomora-test-nohandler://feed"
        compose.launchConsole(Routes.DeepLinks)

        compose.onTextFieldIn(DeepLinks.INPUT).performTextInput(url)
        compose.onNodeWithTag(DeepLinks.OPEN).performClick()

        compose.awaitTag(DeepLinks.visit(url))
        // Once under the field, once on the history row.
        compose.onAllNodesWithText("No app handles this link").assertCountEquals(2)
        compose.onNodeWithTag(Chrome.TOP_BAR_SUBTITLE).assertTextContains("1 LINK")
    }

    @Test
    fun aLinkThatFailsValidationIsNotRecorded() {
        compose.launchConsole(Routes.DeepLinks)

        compose.onTextFieldIn(DeepLinks.INPUT).performTextInput("home/feed")
        compose.onNodeWithTag(DeepLinks.OPEN).performClick()

        compose.waitUntil {
            compose.onAllNodesWithText("Include a scheme, e.g. app://path").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(DeepLinks.visit("home/feed")).assertDoesNotExist()
    }

    @Test
    fun aLinkRecordedFromTheDesktopIsListedWithItsOrigin() {
        runBlocking { store.record("app://from-desktop", DeepLinkOrigin.DESKTOP) }

        compose.launchConsole(Routes.DeepLinks)

        compose.awaitTag(DeepLinks.visit("app://from-desktop"))
        compose.onNodeWithText("from desktop", substring = true).assertIsDisplayed()
    }

    @Test
    fun aSavedLinkFillsTheFieldWithItsExample() {
        store.setCatalog(
            listOf(
                DeepLinkDef(
                    id = "kyc",
                    name = "KYC verify",
                    module = "onboarding",
                    uriTemplate = "app://kyc/{step}",
                    examples = listOf("app://kyc/pan"),
                ),
            ),
        )

        compose.launchConsole(Routes.DeepLinks)
        compose.awaitTag(DeepLinks.saved("kyc"))
        compose.onNodeWithTag(DeepLinks.saved("kyc")).performClick()

        compose.onTextFieldIn(DeepLinks.INPUT).assertTextContains("app://kyc/pan")
    }

    @Test
    fun clearingTheHistoryEmptiesIt() {
        runBlocking { store.record("app://one", DeepLinkOrigin.PHONE) }

        compose.launchConsole(Routes.DeepLinks)
        compose.awaitTag(DeepLinks.visit("app://one"))
        compose.onNodeWithTag(DeepLinks.CLEAR).performClick()
        compose.onNodeWithTag(Chrome.CONFIRM_ACCEPT).performClick()

        compose.awaitText("Links opened here or from the desktop appear here.")
        compose.onNodeWithTag(DeepLinks.visit("app://one")).assertDoesNotExist()
    }
}
