package io.github.yashkasera.alohomora.desktop.presentation.viewmodel

import io.github.yashkasera.alohomora.desktop.data.adb.LONG_ADB_TIMEOUT_SECONDS
import io.github.yashkasera.alohomora.desktop.domain.model.CommandResult
import io.github.yashkasera.alohomora.desktop.domain.model.Device
import io.github.yashkasera.alohomora.desktop.domain.model.WirelessDiscovery
import io.github.yashkasera.alohomora.desktop.domain.model.WirelessEndpoint
import io.github.yashkasera.alohomora.desktop.domain.repository.AdbRepository
import io.github.yashkasera.alohomora.desktop.domain.usecase.DeactivateDeviceUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.InstallApkUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.RefreshDevicesUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.RunAdbCommandUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.SelectDeviceUseCase
import io.github.yashkasera.alohomora.desktop.domain.usecase.UninstallPackageUseCase
import java.io.File
import java.util.Collections
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DevicesViewModelAdbTest {

    private data class Call(val deviceId: String?, val args: List<String>, val timeoutSeconds: Long?)

    private class RecordingAdb(
        val respond: (deviceId: String?, args: List<String>) -> CommandResult = { _, _ -> CommandResult(0, "", "") },
    ) : AdbRepository {
        val calls: MutableList<Call> = Collections.synchronizedList(mutableListOf())
        override val devices = MutableStateFlow<List<Device>>(emptyList())
        override val selectedDeviceId = MutableStateFlow<String?>(null)
        override val lastCommandResult = MutableStateFlow<CommandResult?>(null)
        override val error = MutableStateFlow<String?>(null)
        override fun refreshDevices() = Unit
        override suspend fun activateDevice(deviceId: String, hostPort: Int, devicePort: Int): String? = null
        override suspend fun deactivateDevice(deviceId: String?, hostPort: Int): String? = null
        override suspend fun enableTcpAndConnect(deviceId: String, host: String, tcpPort: Int): String? = null
        override suspend fun disconnectHost(host: String, port: Int): String? = null
        override suspend fun pairDevice(host: String, port: Int, code: String): String? = null
        override suspend fun connectWireless(host: String, port: Int): String? = null
        override suspend fun discoverWirelessEndpoints() = WirelessDiscovery()
        override suspend fun findPairingEndpoint(serviceName: String): WirelessEndpoint? = null
        override suspend fun restartServer(): String? = null
        override suspend fun runCommandBlocking(deviceId: String?, args: List<String>): CommandResult {
            calls += Call(deviceId, args, null)
            return respond(deviceId, args)
        }
        override suspend fun runCommandBlocking(deviceId: String?, args: List<String>, timeoutSeconds: Long): CommandResult {
            calls += Call(deviceId, args, timeoutSeconds)
            return respond(deviceId, args)
        }
        override fun runCommand(deviceId: String?, rawCommand: String) = Unit
        override suspend fun runDetached(deviceId: String?, args: List<String>): String? = null
        override fun installApk(deviceId: String?, apkPath: String) = Unit
        override fun uninstallPackage(deviceId: String?, packageName: String) = Unit
    }

    private val tempDir = createTempDirectory("devices-vm").toFile()
    private val opened = mutableListOf<DevicesViewModel>()

    @AfterTest
    fun tearDown() {
        opened.forEach { it.close() }
        tempDir.deleteRecursively()
    }

    private fun viewModel(adb: AdbRepository) = DevicesViewModel(
        repository = adb,
        refreshDevicesUseCase = RefreshDevicesUseCase(adb),
        selectDeviceUseCase = SelectDeviceUseCase(adb),
        deactivateDeviceUseCase = DeactivateDeviceUseCase(adb),
        runAdbCommandUseCase = RunAdbCommandUseCase(adb),
        installApkUseCase = InstallApkUseCase(adb),
        uninstallPackageUseCase = UninstallPackageUseCase(adb),
    ).also { opened += it }

    private suspend fun DevicesViewModel.awaitSnackbar(predicate: (String) -> Boolean): String =
        withTimeout(5_000) {
            var found: String? = null
            while (found == null) {
                val message = snackbarHostState.currentSnackbarData?.visuals?.message
                if (message != null && predicate(message)) found = message
                else snackbarHostState.currentSnackbarData?.dismiss()
                delay(10)
            }
            found
        }

    @Test
    fun `bugreport writes straight to the chosen host file under the long timeout`() = runBlocking {
        val local = File(tempDir, "report.zip")
        val adb = RecordingAdb { _, args ->
            if (args.first() == "bugreport") local.writeText("zip")
            CommandResult(0, "", "")
        }
        val vm = viewModel(adb)
        vm.takeBugreport("emulator-5554", local.path)
        vm.awaitSnackbar { it == "Bugreport saved" }
        val call = adb.calls.single()
        assertEquals(listOf("bugreport", local.path), call.args)
        assertEquals(LONG_ADB_TIMEOUT_SECONDS, call.timeoutSeconds)
    }

    @Test
    fun `a failed bugreport says so instead of reporting it saved`() = runBlocking {
        val adb = RecordingAdb { _, _ -> CommandResult(1, "", "adb: device offline") }
        val vm = viewModel(adb)
        vm.takeBugreport("emulator-5554", File(tempDir, "report.zip").path)
        assertEquals("Bugreport failed: adb: device offline", vm.awaitSnackbar { it.startsWith("Bugreport") })
    }

    @Test
    fun `a screenshot name with a space is quoted for the device shell`() = runBlocking {
        val adb = RecordingAdb()
        val vm = viewModel(adb)
        vm.takeScreenshot("emulator-5554", File(tempDir, "my shot.png").path)
        vm.awaitSnackbar { it.startsWith("Screenshot") }
        val capture = adb.calls.first { "screencap" in it.args }
        assertEquals("'/sdcard/my shot.png'", capture.args.last())
    }

    @Test
    fun `two windows poll their own devices without cancelling each other`() = runBlocking {
        val adb = RecordingAdb { deviceId, args ->
            val level = if (deviceId == "a") 41 else 87
            CommandResult(0, if ("battery" in args) "level: $level\nstatus: 2" else "", "")
        }
        val vm = viewModel(adb)
        val windowA = Any()
        val windowB = Any()
        vm.startDashboardPolling(windowA, "a", null)
        vm.startDashboardPolling(windowB, "b", null)
        withTimeout(5_000) {
            vm.dashboardState("a").first { it.batteryPercent == "41%" }
            vm.dashboardState("b").first { it.batteryPercent == "87%" }
        }
        vm.stopDashboardPolling(windowA)
        vm.stopDashboardPolling(windowB)
        val settled = adb.calls.size
        delay(200)
        assertTrue(adb.calls.size == settled, "polling kept running after both windows stopped it")
    }
}
