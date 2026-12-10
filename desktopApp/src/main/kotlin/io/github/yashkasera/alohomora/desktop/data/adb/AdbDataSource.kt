package io.github.yashkasera.alohomora.desktop.data.adb

interface AdbDataSource {
    suspend fun listDevices(): List<AdbDevice>

    /**
     * `adb forward tcp:[hostPort] tcp:[devicePort]`. With [rebind] false the forward carries
     * `--no-rebind`, so adb refuses a host port that is already forwarded — for any device, by
     * any process — instead of silently moving it to [deviceId].
     */
    suspend fun forwardDevToolsPort(deviceId: String, hostPort: Int, devicePort: Int, rebind: Boolean)
    suspend fun removeForward(deviceId: String, hostPort: Int)
    suspend fun enableTcpMode(deviceId: String, tcpPort: Int)
    suspend fun connect(host: String, port: Int): AdbCommandResult
    suspend fun disconnect(host: String, port: Int): AdbCommandResult

    suspend fun pair(host: String, port: Int, code: String): AdbCommandResult
    suspend fun listMdnsServices(): AdbCommandResult
    suspend fun restartServer(): AdbCommandResult
    suspend fun runCommand(deviceId: String?, args: List<String>): AdbCommandResult
    suspend fun runCommand(deviceId: String?, args: List<String>, timeoutSeconds: Long): AdbCommandResult =
        runCommand(deviceId, args)

    /** Starts a long-running command (e.g. screenrecord) without awaiting it. */
    suspend fun runDetached(deviceId: String?, args: List<String>): String?
}
