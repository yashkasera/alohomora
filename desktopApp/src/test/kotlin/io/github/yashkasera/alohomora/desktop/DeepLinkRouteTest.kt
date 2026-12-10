package io.github.yashkasera.alohomora.desktop

import io.github.yashkasera.alohomora.desktop.data.adb.DeviceShell
import io.github.yashkasera.alohomora.desktop.domain.model.CommandResult
import io.github.yashkasera.alohomora.desktop.domain.model.DeepLinkRoute
import io.github.yashkasera.alohomora.desktop.domain.model.DevicePlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeepLinkRouteTest {

    @Test
    fun `android always fires over adb`() {
        assertEquals(DeepLinkRoute.ADB, DeepLinkRoute.of(DevicePlatform.ANDROID, deviceKeepsHistory = false))
        assertEquals(DeepLinkRoute.ADB_THEN_RECORD, DeepLinkRoute.of(DevicePlatform.ANDROID, deviceKeepsHistory = true))
    }

    @Test
    fun `an unknown platform is treated as android`() {
        assertEquals(DeepLinkRoute.ADB, DeepLinkRoute.of(null, deviceKeepsHistory = false))
    }

    @Test
    fun `ios opens on the device or not at all`() {
        assertEquals(DeepLinkRoute.DEVICE, DeepLinkRoute.of(DevicePlatform.IOS, deviceKeepsHistory = true))
        assertEquals(DeepLinkRoute.DEVICE, DeepLinkRoute.of(DevicePlatform.IOS_SIMULATOR, deviceKeepsHistory = true))
        assertEquals(DeepLinkRoute.UNAVAILABLE, DeepLinkRoute.of(DevicePlatform.IOS, deviceKeepsHistory = false))
    }

    @Test
    fun `an unresolved intent reads as no handler`() {
        // Verbatim from `am start` on Android 16, which exits 1.
        val result = CommandResult(
            exitCode = 1,
            stdout = "Starting: Intent { act=android.intent.action.VIEW dat=nohandler://x/... }",
            stderr = "Error: Activity not started, unable to resolve Intent { act=android.intent.action.VIEW }",
        )
        assertEquals("No app handles this link", DeviceShell.viewIntentError(result))
    }

    @Test
    fun `an error printed with exit code 0 still counts`() {
        val result = CommandResult(0, "Error: Activity class does not exist.", "")
        assertEquals("Error: Activity class does not exist.", DeviceShell.viewIntentError(result))
    }

    @Test
    fun `a started activity is not an error`() {
        val result = CommandResult(0, "Starting: Intent { act=android.intent.action.VIEW dat=app://home }", "")
        assertNull(DeviceShell.viewIntentError(result))
    }
}
