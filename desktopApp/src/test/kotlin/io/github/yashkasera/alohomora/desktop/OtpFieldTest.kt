package io.github.yashkasera.alohomora.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import io.github.yashkasera.alohomora.desktop.presentation.ui.components.OtpField
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class OtpFieldTest {

    private fun runWith(typed: String): List<String> {
        val submitted = mutableListOf<String>()
        runComposeUiTest {
            var otp by mutableStateOf("")
            setContent {
                AppTheme { OtpField(value = otp, onValueChange = { otp = it }, onSubmit = { submitted += otp }) }
            }
            onNodeWithText("0000").performTextInput(typed)
            onNodeWithText(typed).performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
        }
        return submitted
    }

    @Test
    fun `enter submits a complete code`() {
        assertEquals(listOf("4821"), runWith("4821"))
    }

    @Test
    fun `enter does nothing until all four digits are in`() {
        assertEquals(emptyList(), runWith("482"))
    }
}
