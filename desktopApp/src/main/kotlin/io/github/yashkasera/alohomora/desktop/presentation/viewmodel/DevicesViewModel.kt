package io.github.yashkasera.alohomora.desktop.presentation.viewmodel

import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import io.github.yashkasera.alohomora.desktop.data.adb.LONG_ADB_TIMEOUT_SECONDS
import androidx.compose.material3.SnackbarHostState
import io.github.yashkasera.alohomora.desktop.data.adb.DeviceShell
import io.github.yashkasera.alohomora.desktop.data.local.DeepLinkEntry
import io.github.yashkasera.alohomora.desktop.data.local.DeepLinkHistoryStore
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
import io.github.yashkasera.alohomora.desktop.presentation.model.AdbCommandLogEntry
import io.github.yashkasera.alohomora.desktop.presentation.model.CustomCommandResult
import io.github.yashkasera.alohomora.desktop.presentation.model.DarkModeOption
import io.github.yashkasera.alohomora.desktop.presentation.model.DashboardUiState
import io.github.yashkasera.alohomora.desktop.presentation.model.DeveloperOptionsState
import io.github.yashkasera.alohomora.desktop.presentation.model.DeviceUi
import java.io.File
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DevicesViewModel(
    private val repository: AdbRepository,
    private val refreshDevicesUseCase: RefreshDevicesUseCase,
    private val selectDeviceUseCase: SelectDeviceUseCase,
    private val deactivateDeviceUseCase: DeactivateDeviceUseCase,
    private val runAdbCommandUseCase: RunAdbCommandUseCase,
    private val installApkUseCase: InstallApkUseCase,
    private val uninstallPackageUseCase: UninstallPackageUseCase,
    private val deepLinkHistoryStore: DeepLinkHistoryStore = DeepLinkHistoryStore(),
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    val snackbarHostState = SnackbarHostState()

    private val _deepLinkHistory = MutableStateFlow<List<DeepLinkEntry>>(emptyList())
    val deepLinkHistory: StateFlow<List<DeepLinkEntry>> = _deepLinkHistory.asStateFlow()

    init {
        scope.launch { _deepLinkHistory.value = deepLinkHistoryStore.load() }
    }

    val devices: StateFlow<List<DeviceUi>> = repository.devices
        .map { devices -> devices.map { it.toUi() } }
        .stateIn(scope, kotlinx.coroutines.flow.SharingStarted.Eagerly, emptyList())

    val selectedDeviceId: StateFlow<String?> = repository.selectedDeviceId
    val error: StateFlow<String?> = repository.error

    private val _adbCommandHistory = MutableStateFlow<List<AdbCommandLogEntry>>(emptyList())
    val adbCommandHistory: StateFlow<List<AdbCommandLogEntry>> = _adbCommandHistory.asStateFlow()

    private val _wifiEnabled = MutableStateFlow<Boolean?>(null)
    val wifiEnabled: StateFlow<Boolean?> = _wifiEnabled.asStateFlow()

    private val _dataEnabled = MutableStateFlow<Boolean?>(null)
    val dataEnabled: StateFlow<Boolean?> = _dataEnabled.asStateFlow()

    // Keyed by device and owned by the caller, so a device switch never shows the old device's stats
    // and a poll ends with the window that started it instead of running for the life of the process.
    private val dashboardStates = MutableStateFlow<Map<String, DashboardUiState>>(emptyMap())
    private val dashboardPollers = mutableMapOf<Any, Job>()

    fun dashboardState(deviceId: String?): Flow<DashboardUiState> =
        dashboardStates.map { it[deviceId] ?: DashboardUiState() }.distinctUntilChanged()

    private fun updateDashboard(deviceId: String, transform: (DashboardUiState) -> DashboardUiState) {
        dashboardStates.update { it + (deviceId to transform(it[deviceId] ?: DashboardUiState())) }
    }

    fun stopDashboardPolling(owner: Any) {
        synchronized(dashboardPollers) { dashboardPollers.remove(owner) }?.cancel()
    }

    private val _developerOptionsState = MutableStateFlow(DeveloperOptionsState())
    val developerOptionsState: StateFlow<DeveloperOptionsState> =
        _developerOptionsState.asStateFlow()

    private val _customCommandOutput = MutableStateFlow<CustomCommandResult?>(null)
    val customCommandOutput: StateFlow<CustomCommandResult?> = _customCommandOutput.asStateFlow()


    fun refreshDevices() = refreshDevicesUseCase()

    fun selectDevice(
        deviceId: String,
        hostPort: Int,
        devicePort: Int,
        onError: (String?) -> Unit = {},
    ) {
        scope.launch {
            val error = selectDeviceUseCase(deviceId, hostPort, devicePort)
            onError(error)
        }
    }

    fun deactivateDevice(deviceId: String?, hostPort: Int, onError: (String?) -> Unit = {}) {
        scope.launch {
            val error = deactivateDeviceUseCase(deviceId, hostPort)
            onError(error)
        }
    }

    fun connectOverTcp(deviceId: String, host: String, port: Int, onError: (String?) -> Unit = {}) {
        scope.launch {
            val error = repository.enableTcpAndConnect(deviceId, host, port)
            onError(error)
        }
    }

    fun disconnectHost(host: String, port: Int, onError: (String?) -> Unit = {}) {
        scope.launch {
            val error = repository.disconnectHost(host, port)
            onError(error)
        }
    }

    fun pairDevice(host: String, port: Int, code: String, onResult: (String?) -> Unit = {}) {
        scope.launch {
            // Code masked in the log — it is a one-time secret shown on the device.
            logAdbCommand(null, "adb pair $host:$port ******")
            onResult(repository.pairDevice(host, port, code))
        }
    }

    fun connectWireless(host: String, port: Int, onError: (String?) -> Unit = {}) {
        scope.launch {
            logAdbCommand(null, "adb connect $host:$port")
            onError(repository.connectWireless(host, port))
        }
    }

    fun discoverWirelessEndpoints(onResult: (WirelessDiscovery) -> Unit = {}) {
        scope.launch {
            logAdbCommand(null, "adb mdns services")
            onResult(repository.discoverWirelessEndpoints())
        }
    }

    fun findPairingEndpoint(serviceName: String, onResult: (WirelessEndpoint?) -> Unit = {}) {
        scope.launch { onResult(repository.findPairingEndpoint(serviceName)) }
    }

    fun restartAdb(onError: (String?) -> Unit = {}) {
        scope.launch {
            logAdbCommand(null, "adb kill-server")
            logAdbCommand(null, "adb start-server")
            val error = repository.restartServer()
            onError(error)
        }
    }

    fun startDashboardPolling(owner: Any, deviceId: String?, packageName: String?) {
        stopDashboardPolling(owner)
        if (deviceId.isNullOrBlank()) return
        val job = scope.launch {
            while (true) {
                updateDashboard(deviceId) { it.copy(loadingMetrics = true) }
                val release = repository.runCommandBlocking(
                    deviceId,
                    listOf("shell", "getprop", "ro.build.version.release"),
                ).stdout.trim()
                val api = repository.runCommandBlocking(
                    deviceId,
                    listOf("shell", "getprop", "ro.build.version.sdk"),
                ).stdout.trim()
                val batteryDump = repository.runCommandBlocking(
                    deviceId,
                    listOf("shell", "dumpsys", "battery"),
                ).stdout
                val memDump = repository.runCommandBlocking(
                    deviceId,
                    listOf("shell", "cat", "/proc/meminfo"),
                ).stdout
                val cpuDump = repository.runCommandBlocking(
                    deviceId,
                    listOf("shell", "dumpsys", "cpuinfo"),
                ).stdout
                val gfxDump = if (!packageName.isNullOrBlank()) {
                    repository.runCommandBlocking(
                        deviceId,
                        listOf("shell", "dumpsys", "gfxinfo", packageName),
                    ).stdout
                } else {
                    ""
                }

                val batteryLevel =
                    Regex("level:\\s*(\\d+)").find(batteryDump)?.groupValues?.get(1) ?: "-"
                val batteryStatusCode =
                    Regex("status:\\s*(\\d+)").find(batteryDump)?.groupValues?.get(1)
                val batteryStatus = when (batteryStatusCode) {
                    "2" -> "Charging"
                    "3" -> "Discharging"
                    "5" -> "Full"
                    else -> "Unknown"
                }

                val memTotalKb = Regex("MemTotal:\\s*(\\d+)").find(memDump)?.groupValues?.get(1)
                    ?.toDoubleOrNull() ?: 0.0
                val memAvailKb = Regex("MemAvailable:\\s*(\\d+)").find(memDump)?.groupValues?.get(1)
                    ?.toDoubleOrNull() ?: 0.0
                val usedGb = ((memTotalKb - memAvailKb) / 1024.0 / 1024.0).coerceAtLeast(0.0)
                val totalGb = (memTotalKb / 1024.0 / 1024.0).coerceAtLeast(0.0)

                val totalLine = cpuDump.lines().firstOrNull { it.trimStart().startsWith("TOTAL") }
                val cpuUsage = Regex("(\\d+)%").find(totalLine ?: "")?.groupValues?.get(1)
                    ?: Regex("(\\d+)%").find(cpuDump)?.groupValues?.get(1)
                    ?: "-"

                val jankyFrames =
                    Regex("Janky frames:\\s*(\\d+)").find(gfxDump)?.groupValues?.get(1) ?: "-"
                val frameTime =
                    Regex("50th percentile:\\s*([0-9.]+)ms").find(gfxDump)?.groupValues?.get(1)
                val frameRate = frameTime?.toDoubleOrNull()?.let { ms ->
                    if (ms > 0) (1000.0 / ms).roundToInt().toString() else "-"
                } ?: "-"

                val latency = estimateLatencyMs(deviceId)
                updateDashboard(deviceId) { it.copy(
                    androidVersion = release.ifBlank { "-" },
                    apiLevel = api.ifBlank { "-" },
                    batteryPercent = if (batteryLevel == "-") "-" else "$batteryLevel%",
                    batteryStatus = batteryStatus,
                    memoryUsageGb = if (usedGb > 0) "%.1f".format(usedGb) else "-",
                    memoryTotalGb = if (totalGb > 0) "%.1f".format(totalGb) else "-",
                    cpuUsagePercent = if (cpuUsage == "-") "-" else "$cpuUsage%",
                    networkMbPerSec = "0.0",
                    latencyMs = latency,
                    frameRateFps = frameRate,
                    frameTimeMs = frameTime ?: "-",
                    jankFrames = jankyFrames,
                    loadingMetrics = false,
                ) }
                delay(3000.milliseconds)
            }
        }
        synchronized(dashboardPollers) { dashboardPollers[owner] = job }
    }

    fun setActionMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun setActionError(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    private suspend fun estimateLatencyMs(deviceId: String): String {
        val output = repository.runCommandBlocking(
            deviceId,
            listOf("shell", "ping", "-c", "1", "8.8.8.8"),
        ).stdout
        val ms = Regex("time=([0-9.]+)").find(output)?.groupValues?.get(1)?.toDoubleOrNull()
        return if (ms != null) "${ms.roundToInt()}" else "-"
    }

    fun runCommand(deviceId: String?, rawCommand: String) {
        if (rawCommand.isBlank()) return
        logAdbCommand(deviceId, formatCommand(deviceId, rawCommand))
        runAdbCommandUseCase(deviceId, rawCommand)
    }

    fun installApk(deviceId: String?, apkPath: String) {
        if (apkPath.isBlank()) {
            setActionError("Select an APK first")
            return
        }
        logAdbCommand(deviceId, formatCommand(deviceId, "install -r $apkPath"))
        installApkUseCase(deviceId, apkPath)
    }

    fun uninstallPackage(deviceId: String?, packageName: String) {
        if (packageName.isBlank()) {
            setActionError("Enter a package name")
            return
        }
        logAdbCommand(deviceId, formatCommand(deviceId, "uninstall $packageName"))
        uninstallPackageUseCase(deviceId, packageName)
    }

    fun toggleWifi(deviceId: String?) {
        if (deviceId.isNullOrBlank()) {
            setActionError("Select a device first")
            return
        }
        scope.launch {
            val stateResult = runLoggedBlocking(deviceId, listOf("shell", "dumpsys", "wifi"))
            val stateLine = stateResult.stdout.lines().firstOrNull { it.contains("Wi-Fi is") }
            if (stateLine == null) {
                setActionError("Unable to determine Wi-Fi state")
                return@launch
            }
            when {
                stateLine.contains("enabled", ignoreCase = true) -> {
                    _wifiEnabled.value = false
                    runLoggedBlocking(deviceId, listOf("shell", "svc", "wifi", "disable"))
                    setActionMessage("Wi-Fi disabled")
                }

                stateLine.contains("disabled", ignoreCase = true) -> {
                    _wifiEnabled.value = true
                    runLoggedBlocking(deviceId, listOf("shell", "svc", "wifi", "enable"))
                    setActionMessage("Wi-Fi enabled")
                }

                else -> setActionError("Unable to determine Wi-Fi state")
            }
            delay(500.milliseconds)
            refreshConnectivityState(deviceId)
        }
    }

    fun toggleMobileData(deviceId: String?) {
        if (deviceId.isNullOrBlank()) {
            setActionError("Select a device first")
            return
        }
        scope.launch {
            val stateResult =
                runLoggedBlocking(deviceId, listOf("shell", "dumpsys", "telephony.registry"))
            val stateLine =
                stateResult.stdout.lines().firstOrNull { it.contains("mDataConnectionState") }
            if (stateLine == null) {
                setActionError("Unable to determine mobile data state")
                return@launch
            }
            val connected = stateLine.contains("CONNECTED", ignoreCase = true) ||
                Regex("mDataConnectionState=(\\d+)").find(stateLine)?.groupValues?.get(1) == "2"
            if (connected) {
                _dataEnabled.value = false
                runLoggedBlocking(deviceId, listOf("shell", "svc", "data", "disable"))
                setActionMessage("Mobile data disabled")
            } else {
                _dataEnabled.value = true
                runLoggedBlocking(deviceId, listOf("shell", "svc", "data", "enable"))
                setActionMessage("Mobile data enabled")
            }
            delay(500.milliseconds)
            refreshConnectivityState(deviceId)
        }
    }

    fun refreshConnectivityState(deviceId: String?) {
        if (deviceId.isNullOrBlank()) {
            _wifiEnabled.value = null
            _dataEnabled.value = null
            return
        }
        scope.launch {
            val wifiResult = runLoggedBlocking(deviceId, listOf("shell", "dumpsys", "wifi"))
            val wifiLine = wifiResult.stdout.lines().firstOrNull { it.contains("Wi-Fi is") }
            _wifiEnabled.value = when {
                wifiLine?.contains("enabled", ignoreCase = true) == true -> true
                wifiLine?.contains("disabled", ignoreCase = true) == true -> false
                else -> null
            }

            val dataResult =
                runLoggedBlocking(deviceId, listOf("shell", "dumpsys", "telephony.registry"))
            val dataLine =
                dataResult.stdout.lines().firstOrNull { it.contains("mDataConnectionState") }
            _dataEnabled.value = when {
                dataLine == null -> null
                dataLine.contains("CONNECTED", ignoreCase = true) -> true
                Regex("mDataConnectionState=(\\d+)").find(dataLine)?.groupValues?.get(1) == "2" -> true
                else -> false
            }
        }
    }

    fun startScreenRecord(deviceId: String?, devicePath: String) {
        if (deviceId.isNullOrBlank()) {
            setActionError("Select a device first")
            return
        }
        if (devicePath.isBlank()) {
            setActionError("Invalid recording path")
            return
        }
        logAdbCommand(deviceId, formatCommand(deviceId, "shell screenrecord $devicePath"))
        scope.launch {
            // runDetached, not runCommand: screenrecord runs until stopScreenRecord signals it,
            // so it must not be awaited — and must not be subject to the command timeout, which
            // would cut the recording short.
            val error =
                repository.runDetached(deviceId, listOf("shell", "screenrecord", DeviceShell.quote(devicePath)))
            if (error != null) setActionError(error) else setActionMessage("Screen recording started")
        }
    }

    fun stopScreenRecord(deviceId: String?, devicePath: String?, localPath: String?) {
        if (deviceId.isNullOrBlank()) {
            setActionError("Select a device first")
            return
        }
        if (devicePath.isNullOrBlank() || localPath.isNullOrBlank()) {
            setActionError("Recording paths missing")
            return
        }
        scope.launch {
            val pidResult = runLoggedBlocking(deviceId, listOf("shell", "pidof", "screenrecord"))
            val pid = pidResult.stdout.trim().split(Regex("\\s+")).firstOrNull { it.isNotBlank() }
            if (pid.isNullOrBlank()) {
                setActionError("Unable to stop screen recording (pid not found)")
                return@launch
            }
            runLoggedBlocking(deviceId, listOf("shell", "kill", "-2", pid))
            waitForScreenrecordExit(deviceId)
            delay(500.milliseconds)
            val pull = runLoggedBlocking(deviceId, listOf("pull", devicePath, localPath), LONG_ADB_TIMEOUT_SECONDS)
            runLoggedBlocking(deviceId, listOf("shell", "rm", DeviceShell.quote(devicePath)))
            reportOutcome(pull, success = "Screen recording saved", failure = "Couldn't save the recording")
        }
    }

    fun takeScreenshot(deviceId: String?, localPath: String, showToast: Boolean = true) {
        if (deviceId.isNullOrBlank()) {
            setActionError("Select a device first")
            return
        }
        if (localPath.isBlank()) {
            setActionError("Screenshot paths missing")
            return
        }
        val devicePath = "/sdcard/${File(localPath).name}"
        scope.launch {
            val capture = runLoggedBlocking(deviceId, listOf("shell", "screencap", "-p", DeviceShell.quote(devicePath)))
            if (capture.exitCode != 0) {
                reportOutcome(capture, success = "", failure = "Couldn't take the screenshot")
                return@launch
            }
            val pull = runLoggedBlocking(deviceId, listOf("pull", devicePath, localPath))
            runLoggedBlocking(deviceId, listOf("shell", "rm", DeviceShell.quote(devicePath)))
            if (pull.exitCode != 0 || showToast) {
                reportOutcome(pull, success = "Screenshot saved", failure = "Couldn't save the screenshot")
            }
        }
    }

    // `adb bugreport <path>` writes the zip to the host path itself; the old /sdcard path made it
    // write nowhere and then pull a file that never existed.
    fun takeBugreport(deviceId: String?, localPath: String) {
        if (deviceId.isNullOrBlank()) {
            setActionError("Select a device first")
            return
        }
        if (localPath.isBlank()) {
            setActionError("Bugreport path missing")
            return
        }
        setActionMessage("Taking bugreport, this can take a few minutes")
        scope.launch {
            val result = runLoggedBlocking(deviceId, listOf("bugreport", localPath), LONG_ADB_TIMEOUT_SECONDS)
            val written = withContext(Dispatchers.IO) { File(localPath).length() > 0 }
            reportOutcome(
                if (written) result else result.copy(exitCode = result.exitCode.takeIf { it != 0 } ?: -1),
                success = "Bugreport saved",
                failure = "Bugreport failed",
            )
        }
    }

    private fun reportOutcome(result: CommandResult, success: String, failure: String) {
        if (result.exitCode == 0) {
            setActionMessage(success)
        } else {
            val reason = result.stderr.ifBlank { result.stdout }.trim().lineSequence().lastOrNull { it.isNotBlank() }
            setActionError(if (reason.isNullOrBlank()) failure else "$failure: $reason")
        }
    }

    /** Fires [url] over adb; [onFired] gets the error, or null once the activity started. */
    fun openDeepLink(
        deviceId: String?,
        url: String,
        keepLocalHistory: Boolean = true,
        onFired: (error: String?) -> Unit = {},
    ) {
        if (deviceId.isNullOrBlank()) {
            setActionError("Select a device first")
            return
        }
        if (url.isBlank()) {
            setActionError("Enter a deep link URL")
            return
        }
        scope.launch {
            val error = DeviceShell.viewIntentError(runLoggedBlocking(deviceId, DeviceShell.viewIntentArgs(url)))
            if (keepLocalHistory) {
                deepLinkHistoryStore.add(url)
                _deepLinkHistory.value = deepLinkHistoryStore.load()
            }
            if (error == null) setActionMessage("Deep link opened") else setActionError(error)
            onFired(error)
        }
    }

    fun removeDeepLinkEntry(url: String) {
        scope.launch {
            deepLinkHistoryStore.remove(url)
            _deepLinkHistory.value = deepLinkHistoryStore.load()
        }
    }

    fun clearDeepLinkHistory() {
        scope.launch {
            deepLinkHistoryStore.clear()
            _deepLinkHistory.value = emptyList()
        }
    }

    private fun Device.toUi(): DeviceUi = DeviceUi(
        id = id,
        state = state,
        model = model,
        platform = platform,
        capabilities = capabilities,
        usbmuxDeviceId = usbmuxDeviceId,
    )

    private fun logAdbCommand(
        deviceId: String?,
        command: String,
        output: String? = null,
        isError: Boolean = false,
    ) {
        val entry = AdbCommandLogEntry(
            timestamp = System.currentTimeMillis(),
            deviceId = deviceId,
            command = command,
            // History keeps 100 entries; a full dumpsys in each held tens of MB for the session.
            output = output?.let { if (it.length > HISTORY_OUTPUT_CHARS) it.take(HISTORY_OUTPUT_CHARS) + "\n… truncated" else it },
            isError = isError,
        )
        _adbCommandHistory.value = (_adbCommandHistory.value + entry).takeLast(100)
    }

    private fun formatCommand(deviceId: String?, rawCommand: String): String {
        val trimmed = rawCommand.trim()
        if (trimmed.startsWith("adb ")) {
            return trimmed
        }
        return buildString {
            append("adb ")
            if (!deviceId.isNullOrBlank()) {
                append("-s ")
                append(deviceId)
                append(" ")
            }
            append(trimmed)
        }
    }

    private suspend fun runLoggedBlocking(
        deviceId: String?,
        args: List<String>,
        timeoutSeconds: Long? = null,
    ): CommandResult {
        val commandText = formatCommand(deviceId, args.joinToString(" "))
        val result = if (timeoutSeconds == null) {
            repository.runCommandBlocking(deviceId, args)
        } else {
            repository.runCommandBlocking(deviceId, args, timeoutSeconds)
        }
        val output = result.stdout.ifBlank { result.stderr }.takeIf { it.isNotBlank() }
        logAdbCommand(
            deviceId = deviceId,
            command = commandText,
            output = output,
            isError = result.exitCode != 0,
        )
        return result
    }

    fun refreshDeveloperOptions(deviceId: String?) {
        if (deviceId.isNullOrBlank()) {
            _developerOptionsState.value = DeveloperOptionsState()
            return
        }
        scope.launch {
            _developerOptionsState.value = _developerOptionsState.value.copy(isLoading = true)

            val showTaps = repository.runCommandBlocking(
                deviceId, listOf("shell", "settings", "get", "system", "show_touches"),
            ).stdout.trim() == "1"

            val layoutBounds = repository.runCommandBlocking(
                deviceId, listOf("shell", "getprop", "debug.layout"),
            ).stdout.trim() == "true"

            val windowScale = repository.runCommandBlocking(
                deviceId, listOf("shell", "settings", "get", "global", "window_animation_scale"),
            ).stdout.trim().toFloatOrNull() ?: 1.0f
            val transitionScale = repository.runCommandBlocking(
                deviceId,
                listOf("shell", "settings", "get", "global", "transition_animation_scale"),
            ).stdout.trim().toFloatOrNull() ?: 1.0f
            val animatorScale = repository.runCommandBlocking(
                deviceId, listOf("shell", "settings", "get", "global", "animator_duration_scale"),
            ).stdout.trim().toFloatOrNull() ?: 1.0f
            val animationsDisabled =
                windowScale == 0f && transitionScale == 0f && animatorScale == 0f

            val darkModeOutput = repository.runCommandBlocking(
                deviceId, listOf("shell", "cmd", "uimode", "night"),
            ).stdout.trim().lowercase()
            val darkMode = when {
                darkModeOutput.contains("yes") -> DarkModeOption.YES
                darkModeOutput.contains("no") -> DarkModeOption.NO
                else -> DarkModeOption.AUTO
            }

            val dontKeep = repository.runCommandBlocking(
                deviceId, listOf("shell", "settings", "get", "global", "always_finish_activities"),
            ).stdout.trim() == "1"

            // A plugged-in-type bitmask (1 AC | 2 USB | 4 wireless | 8 dock), not a boolean —
            // any non-zero value means the screen stays awake on some charger.
            val stayAwake = (
                repository.runCommandBlocking(
                    deviceId, listOf("shell", "settings", "get", "global", "stay_on_while_plugged_in"),
                ).stdout.trim().toIntOrNull() ?: 0
                ) != 0

            val fontScale = repository.runCommandBlocking(
                deviceId, listOf("shell", "settings", "get", "system", "font_scale"),
            ).stdout.trim().toFloatOrNull() ?: 1.0f

            _developerOptionsState.value = DeveloperOptionsState(
                showTaps = showTaps,
                showLayoutBounds = layoutBounds,
                animationsDisabled = animationsDisabled,
                darkMode = darkMode,
                dontKeepActivities = dontKeep,
                stayAwake = stayAwake,
                fontScale = fontScale,
                isLoading = false,
            )
        }
    }

    fun toggleShowTaps(deviceId: String?) {
        if (deviceId.isNullOrBlank()) return
        scope.launch {
            val current = _developerOptionsState.value.showTaps == true
            _developerOptionsState.value = _developerOptionsState.value.copy(showTaps = !current)
            val newVal = if (current) "0" else "1"
            runLoggedBlocking(
                deviceId,
                listOf("shell", "settings", "put", "system", "show_touches", newVal),
            )
        }
    }

    fun toggleLayoutBounds(deviceId: String?) {
        if (deviceId.isNullOrBlank()) return
        scope.launch {
            val current = _developerOptionsState.value.showLayoutBounds == true
            _developerOptionsState.value =
                _developerOptionsState.value.copy(showLayoutBounds = !current)
            val newVal = if (current) "false" else "true"
            runLoggedBlocking(deviceId, listOf("shell", "setprop", "debug.layout", newVal))
            runLoggedBlocking(
                deviceId,
                listOf("shell", "service", "call", "activity", "1599295570"),
            )
        }
    }

    fun toggleAnimations(deviceId: String?) {
        if (deviceId.isNullOrBlank()) return
        scope.launch {
            val current = _developerOptionsState.value.animationsDisabled == true
            _developerOptionsState.value =
                _developerOptionsState.value.copy(animationsDisabled = !current)
            val scale = if (current) "1.0" else "0.0"
            runLoggedBlocking(
                deviceId,
                listOf("shell", "settings", "put", "global", "window_animation_scale", scale),
            )
            runLoggedBlocking(
                deviceId,
                listOf("shell", "settings", "put", "global", "transition_animation_scale", scale),
            )
            runLoggedBlocking(
                deviceId,
                listOf("shell", "settings", "put", "global", "animator_duration_scale", scale),
            )
        }
    }

    fun setDarkMode(deviceId: String?, mode: DarkModeOption) {
        if (deviceId.isNullOrBlank()) return
        scope.launch {
            _developerOptionsState.value = _developerOptionsState.value.copy(darkMode = mode)
            val arg = when (mode) {
                DarkModeOption.YES -> "yes"
                DarkModeOption.NO -> "no"
                DarkModeOption.AUTO -> "auto"
            }
            runLoggedBlocking(deviceId, listOf("shell", "cmd", "uimode", "night", arg))
        }
    }

    fun toggleDontKeepActivities(deviceId: String?) {
        if (deviceId.isNullOrBlank()) return
        scope.launch {
            val current = _developerOptionsState.value.dontKeepActivities == true
            _developerOptionsState.value =
                _developerOptionsState.value.copy(dontKeepActivities = !current)
            val newVal = if (current) "0" else "1"
            runLoggedBlocking(
                deviceId,
                listOf("shell", "settings", "put", "global", "always_finish_activities", newVal),
            )
        }
    }

    fun toggleStayAwake(deviceId: String?) {
        if (deviceId.isNullOrBlank()) return
        scope.launch {
            val current = _developerOptionsState.value.stayAwake == true
            _developerOptionsState.value =
                _developerOptionsState.value.copy(stayAwake = !current)
            // 7 = AC | USB | wireless — what the device's own Developer Options checkbox sets.
            val newVal = if (current) "0" else "7"
            runLoggedBlocking(
                deviceId,
                listOf("shell", "settings", "put", "global", "stay_on_while_plugged_in", newVal),
            )
        }
    }

    fun setFontScale(deviceId: String?, scale: Float) {
        if (deviceId.isNullOrBlank()) return
        scope.launch {
            _developerOptionsState.value = _developerOptionsState.value.copy(fontScale = scale)
            runLoggedBlocking(
                deviceId,
                listOf("shell", "settings", "put", "system", "font_scale", scale.toString()),
            )
        }
    }

    fun runCustomCommand(deviceId: String?, command: String) {
        if (deviceId.isNullOrBlank() || command.isBlank()) return
        scope.launch {
            _customCommandOutput.value =
                CustomCommandResult(command = command, output = "", isError = false)
            val args = listOf("shell") + command.trim().split(Regex("\\s+"))
            val result = runLoggedBlocking(deviceId, args)
            val output = result.stdout.ifBlank { result.stderr }
            _customCommandOutput.value = CustomCommandResult(
                command = command,
                output = output.ifBlank { "(no output)" },
                isError = result.exitCode != 0 || (result.stderr.isNotBlank() && result.stdout.isBlank()),
            )
        }
    }

    fun clearCustomCommandOutput() {
        _customCommandOutput.value = null
    }

    private suspend fun waitForScreenrecordExit(deviceId: String?) {
        if (deviceId.isNullOrBlank()) return
        repeat(10) {
            val pidResult = runLoggedBlocking(deviceId, listOf("shell", "pidof", "screenrecord"))
            if (pidResult.stdout.isBlank()) return
            delay(200.milliseconds)
        }
    }

    /**
     * Cancels this view model's scope.
     *
     * Required for per-window teardown: DesktopAppComposition.close() used to cancel
     * only DevToolsViewModel, so every other scope (and its collectors) leaked for the
     * life of the process each time a device window was closed.
     */
    fun close() {
        scope.cancel()
    }
}

private const val HISTORY_OUTPUT_CHARS = 64 * 1024
