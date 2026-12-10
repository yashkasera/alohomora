package io.github.yashkasera.alohomora.desktop.data.adb

import java.util.concurrent.atomic.AtomicBoolean
import io.github.yashkasera.alohomora.desktop.data.ios.IosDeviceDataSource
import io.github.yashkasera.alohomora.desktop.domain.model.CommandResult
import io.github.yashkasera.alohomora.desktop.domain.model.Device
import io.github.yashkasera.alohomora.desktop.domain.model.WirelessDiscovery
import io.github.yashkasera.alohomora.desktop.domain.model.WirelessEndpoint
import io.github.yashkasera.alohomora.desktop.domain.repository.AdbRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AdbRepositoryImpl(
    private val dataSource: AdbDataSource = AdbServiceImpl(),
    /**
     * iOS discovery, alongside Android.
     *
     * Deliberately merged into one device list rather than split into a separate repository:
     * the DevTools protocol is identical across platforms, so only *discovery* and *transport*
     * differ. Keeping one list means the launcher, session model and every panel stay
     * platform-agnostic, with [io.github.yashkasera.alohomora.desktop.domain.model.Device.platform]
     * driving capability gating.
     */
    private val iosDataSource: IosDeviceDataSource? = IosDeviceDataSource(),
) : AdbRepository {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val deviceMutex = Mutex()

    private val _devices = MutableStateFlow<List<Device>>(emptyList())
    override val devices: StateFlow<List<Device>> = _devices.asStateFlow()

    private val _selectedDeviceId = MutableStateFlow<String?>(null)
    override val selectedDeviceId: StateFlow<String?> = _selectedDeviceId.asStateFlow()

    private val _lastCommandResult = MutableStateFlow<CommandResult?>(null)
    override val lastCommandResult: StateFlow<CommandResult?> = _lastCommandResult.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    override val error: StateFlow<String?> = _error.asStateFlow()

    /**
     * Live port forwards, keyed by device id.
     *
     * Multi-device support was broken without this. `activateDevice` used to tear down the
     * *previous* device's forward on the same host port, and `deactivateDevice` resolved the
     * device from the single global [_selectedDeviceId] — so with two windows open, connecting
     * device B killed device A's tunnel, and closing window A removed device B's forward.
     * Guarded by [deviceMutex] along with every other mutation here.
     *
     * Keying by device only helps if two devices never share a host port, and nothing used to
     * enforce that: the launcher defaulted every device to 53999, and a plain `adb forward`
     * moves an existing forward to the new device without a word. Device B took over device A's
     * tunnel, A's next reconnect talked to B, and `adb forward --remove` from either window
     * (which adb resolves by port, not serial) tore down the one forward both relied on. The
     * launcher now picks a free port per session ([HostPortAllocator]); [activateDevice] refuses
     * a port owned by another device here, and `--no-rebind` refuses one owned by anything else.
     */
    private val forwards = mutableMapOf<String, Int>()

    // Every window polls every 3 s; against a wedged adb server (30 s timeout) unguarded calls piled
    // up and landed out of order, so the device list flickered.
    private val refreshing = AtomicBoolean(false)

    override fun refreshDevices() {
        if (!refreshing.compareAndSet(false, true)) return
        scope.launch {
            try {
                collectDevices()
            } finally {
                refreshing.set(false)
            }
        }
    }

    private suspend fun collectDevices() {
        // Android and iOS are collected independently so one failing toolchain does not
        // hide the other's devices — a Mac without the Android SDK should still list
        // iPhones, and a machine with no Xcode should still list Android devices.
        val android = runCatching { dataSource.listDevices().map { it.toDomain() } }
        val ios = runCatching { iosDataSource?.listDevices().orEmpty() }

        _devices.value = android.getOrDefault(emptyList()) + ios.getOrDefault(emptyList())

        _error.value = when {
            android.isFailure && ios.isFailure ->
                android.exceptionOrNull()?.message ?: "Failed to list devices"
            // Only surface a partial failure when the other side found nothing, otherwise
            // a missing SDK would nag on every 3-second poll.
            android.isFailure && _devices.value.isEmpty() -> android.exceptionOrNull()?.message
            else -> null
        }
    }

    override suspend fun activateDevice(deviceId: String, hostPort: Int, devicePort: Int): String? {
        return deviceMutex.withLock {
            val device = _devices.value.firstOrNull { it.id == deviceId }
            if (device == null) return@withLock "Device not found"
            if (device.state != io.github.yashkasera.alohomora.desktop.domain.model.DeviceState.DEVICE) {
                return@withLock "Device ${device.id} is ${device.state.name.lowercase()}"
            }

            forwards.entries.firstOrNull { it.key != deviceId && it.value == hostPort }?.let { owner ->
                return@withLock "Host port $hostPort is already forwarded to ${owner.key}. " +
                    "Leave Host Port blank to pick a free one, or choose another."
            }

            return@withLock try {
                // Only this device's own stale forward is replaced. Other devices' forwards
                // are on their own host ports and must be left alone.
                forwards[deviceId]?.takeIf { it != hostPort }?.let { stalePort ->
                    runCatching { dataSource.removeForward(deviceId, stalePort) }
                }
                // Rebinding is allowed only over this device's own forward: a device window
                // re-forwards when its device comes back online, and adb may or may not have
                // dropped the old listener with the transport.
                val rebind = forwards[deviceId] == hostPort
                dataSource.forwardDevToolsPort(deviceId, hostPort, devicePort, rebind)
                forwards[deviceId] = hostPort
                _selectedDeviceId.value = deviceId
                _error.value = null
                null
            } catch (e: Exception) {
                _error.value = e.message
                e.message ?: "Failed to activate device"
            }
        }
    }

    override suspend fun deactivateDevice(deviceId: String?, hostPort: Int): String? {
        return deviceMutex.withLock {
            // Resolve by the caller's own device id, falling back to whichever device actually
            // owns this host port. Never the global selection — that is what made closing one
            // window tear down a different window's tunnel.
            val target = deviceId?.takeIf { it.isNotBlank() }
                ?: forwards.entries.firstOrNull { it.value == hostPort }?.key
                ?: return@withLock null
            return@withLock try {
                dataSource.removeForward(target, hostPort)
                if (_selectedDeviceId.value == target) _selectedDeviceId.value = null
                null
            } catch (e: Exception) {
                _error.value = e.message
                e.message ?: "Failed to remove forward"
            } finally {
                // Forgotten even when adb refuses. The usual cause is an unplugged device, whose
                // forwards adb drops with its transport; kept, the entry would refuse this port to
                // every other device until restart. A listener that does survive is still caught
                // by `--no-rebind` and the launcher's bind probe.
                forwards.remove(target)
            }
        }
    }

    override suspend fun enableTcpAndConnect(
        deviceId: String,
        host: String,
        tcpPort: Int,
    ): String? {
        return deviceMutex.withLock {
            return@withLock try {
                dataSource.enableTcpMode(deviceId, tcpPort)
                val result = dataSource.connect(host, tcpPort)
                if (result.exitCode != 0) {
                    val message =
                        result.stderr.ifBlank { result.stdout.ifBlank { "adb connect failed" } }
                    _error.value = message
                    return@withLock message
                }
                _error.value = null
                null
            } catch (e: Exception) {
                _error.value = e.message
                e.message ?: "Failed to enable tcp and connect"
            }
        }
    }

    override suspend fun disconnectHost(host: String, port: Int): String? {
        return try {
            val result = dataSource.disconnect(host, port)
            if (result.exitCode != 0) {
                val message =
                    result.stderr.ifBlank { result.stdout.ifBlank { "adb disconnect failed" } }
                _error.value = message
                message
            } else {
                _error.value = null
                null
            }
        } catch (e: Exception) {
            _error.value = e.message
            e.message ?: "Failed to disconnect host"
        }
    }

    override suspend fun pairDevice(host: String, port: Int, code: String): String? {
        return try {
            val message = failureMessage(dataSource.pair(host, port, code), "adb pair")
            _error.value = message
            message
        } catch (e: Exception) {
            _error.value = e.message
            e.message ?: "Failed to pair"
        }
    }

    override suspend fun connectWireless(host: String, port: Int): String? {
        return try {
            val message = failureMessage(dataSource.connect(host, port), "adb connect")
            _error.value = message
            message
        } catch (e: Exception) {
            _error.value = e.message
            e.message ?: "Failed to connect"
        }
    }

    override suspend fun discoverWirelessEndpoints(): WirelessDiscovery {
        return try {
            val services = AdbParser.parseMdnsServices(dataSource.listMdnsServices().stdout)
            WirelessDiscovery(
                pairing = services.firstOrNull { it.isPairing }
                    ?.let { WirelessEndpoint(it.host, it.port) },
                connect = services.firstOrNull { it.isConnect }
                    ?.let { WirelessEndpoint(it.host, it.port) },
            )
        } catch (e: Exception) {
            WirelessDiscovery()
        }
    }

    override suspend fun findPairingEndpoint(serviceName: String): WirelessEndpoint? {
        return try {
            AdbParser.parseMdnsServices(dataSource.listMdnsServices().stdout)
                .firstOrNull { it.isPairing && it.name == serviceName }
                ?.let { WirelessEndpoint(it.host, it.port) }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Non-null error message when [result] indicates failure. `adb connect`/`adb pair` sometimes
     * exit 0 while printing a failure line, so the output is inspected as well as the exit code.
     */
    private fun failureMessage(result: AdbCommandResult, action: String): String? {
        val combined = "${result.stdout}\n${result.stderr}"
        val failed = result.exitCode != 0 ||
            Regex("failed|cannot|unable", RegexOption.IGNORE_CASE).containsMatchIn(combined)
        if (!failed) return null
        return result.stderr.ifBlank { result.stdout.ifBlank { "$action failed" } }.trim()
    }

    override suspend fun restartServer(): String? {
        return try {
            val result = dataSource.restartServer()
            if (result.exitCode != 0) {
                val message =
                    result.stderr.ifBlank { result.stdout.ifBlank { "adb restart failed" } }
                _error.value = message
                message
            } else {
                _error.value = null
                null
            }
        } catch (e: Exception) {
            _error.value = e.message
            e.message ?: "Failed to restart adb"
        }
    }

    override suspend fun runCommandBlocking(deviceId: String?, args: List<String>): CommandResult {
        val result = dataSource.runCommand(deviceId, args).toDomain()
        _lastCommandResult.value = result
        return result
    }

    override suspend fun runCommandBlocking(
        deviceId: String?,
        args: List<String>,
        timeoutSeconds: Long,
    ): CommandResult {
        val result = dataSource.runCommand(deviceId, args, timeoutSeconds).toDomain()
        _lastCommandResult.value = result
        return result
    }

    override fun runCommand(deviceId: String?, rawCommand: String) {
        scope.launch {
            val args = rawCommand.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            if (args.isEmpty()) return@launch
            val result = dataSource.runCommand(deviceId, args)
            _lastCommandResult.value = result.toDomain()
        }
    }

    override suspend fun runDetached(deviceId: String?, args: List<String>): String? {
        val error = dataSource.runDetached(deviceId, args)
        if (error != null) _error.value = error
        return error
    }

    override fun installApk(deviceId: String?, apkPath: String) {
        if (apkPath.isBlank()) return
        scope.launch {
            val result = dataSource.runCommand(deviceId, listOf("install", "-r", apkPath), LONG_ADB_TIMEOUT_SECONDS)
            _lastCommandResult.value = result.toDomain()
            if (result.exitCode != 0) {
                _error.value = result.stderr.ifBlank { "Install failed" }
            } else {
                _error.value = null
            }
        }
    }

    override fun uninstallPackage(deviceId: String?, packageName: String) {
        if (packageName.isBlank()) return
        scope.launch {
            val result = dataSource.runCommand(deviceId, listOf("uninstall", packageName))
            _lastCommandResult.value = result.toDomain()
            if (result.exitCode != 0) {
                _error.value = result.stderr.ifBlank { "Uninstall failed" }
            } else {
                _error.value = null
            }
        }
    }
}

// A bugreport takes one to three minutes and a large APK over Wi-Fi adb can too; the default 30 s
// killed both partway and the caller still reported success.
internal const val LONG_ADB_TIMEOUT_SECONDS = 300L
