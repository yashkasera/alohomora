package io.github.yashkasera.alohomora.desktop.presentation.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import io.github.yashkasera.alohomora.desktop.domain.model.DeviceState
import io.github.yashkasera.alohomora.desktop.presentation.model.DeviceUi
import io.github.yashkasera.alohomora.ui.theme.AppTheme
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class LauncherDeviceSelectTest {

    @Test
    fun `the connect error can be scrolled into view at the minimum window height`() =
        runDesktopComposeUiTest(width = 900, height = 532) {
            val device = DeviceUi(id = "emulator-5554", state = DeviceState.DEVICE, model = "Pixel 8 Pro")
            setContent {
                AppTheme {
                    DeviceSelectContent(
                        onlineDevices = listOf(device),
                        selectedDeviceId = device.id,
                        selectedDevice = device,
                        host = "127.0.0.1",
                        hostPort = "",
                        devicePort = "53999",
                        actionError = "The DevTools server on the device stopped. Turn it back on and connect again.",
                        onDeviceSelect = {},
                        onHostChange = {},
                        onHostPortChange = {},
                        onDevicePortChange = {},
                        onRefresh = {},
                        onConnect = {},
                        onPairWifi = {},
                    )
                }
            }

            onNodeWithText("connect again", substring = true).performScrollTo().assertIsDisplayed()
        }
}
