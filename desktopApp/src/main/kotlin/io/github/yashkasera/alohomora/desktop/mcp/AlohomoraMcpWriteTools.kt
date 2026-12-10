package io.github.yashkasera.alohomora.desktop.mcp

import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import io.modelcontextprotocol.kotlin.sdk.server.ClientConnection
import io.github.yashkasera.alohomora.common.MockRule
import io.github.yashkasera.alohomora.common.ThrottleProfile
import io.github.yashkasera.alohomora.common.ThrottleProfiles
import io.github.yashkasera.alohomora.desktop.data.adb.AdbCommandRunner
import io.github.yashkasera.alohomora.desktop.data.adb.DefaultAdbCommandRunner
import io.github.yashkasera.alohomora.desktop.data.local.toMockRule
import io.github.yashkasera.alohomora.desktop.domain.repository.DevToolsRepository
import io.github.yashkasera.alohomora.desktop.presentation.viewmodel.NetworkRulesViewModel
import io.github.yashkasera.alohomora.replay.ReplayHeaderText
import io.github.yashkasera.alohomora.replay.replayBlockedReason
import io.github.yashkasera.alohomora.replay.toReplayRequest
import io.modelcontextprotocol.kotlin.sdk.server.Server
import io.modelcontextprotocol.kotlin.sdk.types.CallToolRequest
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * The MCP write/command tools — registered only when the developer has flipped "Allow write tools" on.
 *
 * Every tool routes through the *same* code path the desktop UI uses, so an agent's change shows up in
 * the console: replay and clear go through [DevToolsRepository]; mocks and throttle go through
 * [NetworkRulesViewModel] (its `_mockRules`/`_throttleProfile` are the UI's source of truth — talking to
 * the repo directly would desync them). Each write gates on the device capability at call time.
 *
 * `clear_captured` is irreversible, so it is confirmed through [McpConfirmationBroker] before it
 * runs, as are `run_adb_command`'s `pm` and `cmd` (they can clear app data or uninstall). The rest are
 * reversible (a mock/throttle can be cleared, a replay is just the app re-sending a request through
 * its own client).
 */

/** Long enough for the device to run a replay and answer, short enough to fail rather than hang. */
private const val REPLAY_AWAIT_TIMEOUT_MILLIS = 10_000L

internal sealed interface WriteResult {
    data class Ok(val json: JsonElement) : WriteResult
    data class Error(val message: String) : WriteResult
}

// Re-read on every call: the toggle was only consulted when a client connected, so an agent that
// was already connected kept its write tools after the developer turned them off.
internal fun Server.addWriteTool(
    enabled: () -> Boolean,
    name: String,
    description: String,
    inputSchema: ToolSchema,
    handler: suspend ClientConnection.(CallToolRequest) -> CallToolResult,
) = addTool(name, description, inputSchema) { request ->
    if (enabled()) handler(request) else errorResult("Write tools are turned off in Alohomora's settings.")
}

fun registerAlohomoraWriteTools(
    server: Server,
    registry: DeviceSessionRegistry,
    confirmation: McpConfirmationBroker,
    enabled: () -> Boolean = { true },
) {
    server.addWriteTool(
        enabled,
        "replay_traffic",
        "Re-send a captured request through the app's own HTTP client (so its interceptors re-sign an " +
            "edited payload). Pass the traffic id from list_traffic; optionally override method/url/headers/" +
            "body/contentType. The replayed request is captured like any other, tagged replayOf.",
        buildSchema {
            put("deviceId", stringProp("Target device; optional when only one is connected."))
            put("id", stringProp("The traffic entry id to replay, from list_traffic."))
            put("method", stringProp("Override HTTP method (optional)."))
            put("url", stringProp("Override full URL (optional)."))
            put(
                "headers",
                buildJsonObject {
                    put("type", "object")
                    put(
                        "description",
                        "Override request headers (optional). Object of name -> string or array of strings.",
                    )
                },
            )
            put("body", stringProp("Override request body (optional). Not allowed for a binary body, which is sent as captured."))
            put("contentType", stringProp("Override content type (optional)."))
        },
    ) { request ->
        withSession(registry, request) { handle ->
            val id =
                request.str("id") ?: return@withSession errorResult("Missing required argument: id")
            AlohomoraMcpWriteData.replay(
                confirmation = confirmation,
                repo = handle.devToolsRepository,
                id = id,
                method = request.str("method"),
                url = request.str("url"),
                headers = parseHeaders(request.arguments?.get("headers")),
                body = request.str("body"),
                contentType = request.str("contentType"),
            ).toCallResult()
        }
    }

    server.addWriteTool(
        enabled,
        "list_mock_rules",
        "List the mock rules currently active for this device (the same set the Mock Rules sheet shows). " +
            "Read this before set_mock_rules, which replaces the whole set.",
        deviceOnlySchema(),
    ) { request ->
        withSession(registry, request) { handle ->
            AlohomoraMcpWriteData.listMockRules(handle.networkRulesViewModel).toCallResult()
        }
    }

    server.addWriteTool(
        enabled,
        "set_mock_rules",
        "Replace ALL mock rules for this device. Each rule needs at least urlPattern; statusCode defaults " +
            "200, contentType application/json. Read list_mock_rules first and send the full desired set.",
        buildSchema {
            put("deviceId", stringProp("Target device; optional when only one is connected."))
            put(
                "rules",
                buildJsonObject {
                    put("type", "array")
                    put(
                        "description",
                        "The full desired rule set. Objects: {urlPattern, name?, enabled?, isRegex?, method?, statusCode?, responseBody?, contentType?}.",
                    )
                },
            )
        },
    ) { request ->
        withSession(registry, request) { handle ->
            val rules = runCatching { parseMockRules(request.arguments?.get("rules")) }
                .getOrElse { return@withSession errorResult(it.message ?: "Invalid rules") }
            AlohomoraMcpWriteData.setMockRules(handle.networkRulesViewModel, rules).toCallResult()
        }
    }

    server.addWriteTool(
        enabled,
        "clear_mock_rules",
        "Remove all mock rules for this device.",
        deviceOnlySchema(),
    ) { request ->
        withSession(registry, request) { handle ->
            AlohomoraMcpWriteData.clearMockRules(handle.networkRulesViewModel).toCallResult()
        }
    }

    server.addWriteTool(
        enabled,
        "get_throttle",
        "The device's current network throttle profile (latency + download cap).",
        deviceOnlySchema(),
    ) { request ->
        withSession(registry, request) { handle ->
            AlohomoraMcpWriteData.getThrottle(handle.networkRulesViewModel).toCallResult()
        }
    }

    server.addWriteTool(
        enabled,
        "set_throttle",
        "Set the device's network throttle. Pass a preset (none, edge, 3g, fast_3g, slow_wifi) or a custom " +
            "{latencyMs, downloadBytesPerSec}. Use preset 'none' to turn throttling off.",
        buildSchema {
            put("deviceId", stringProp("Target device; optional when only one is connected."))
            put(
                "preset",
                stringProp("One of: none, edge, 3g, fast_3g, slow_wifi. Omit for a custom profile."),
            )
            put("latencyMs", intProp("Custom added latency in ms (used when preset is omitted)."))
            put(
                "downloadBytesPerSec",
                intProp("Custom download cap in bytes/sec (used when preset is omitted)."),
            )
        },
    ) { request ->
        withSession(registry, request) { handle ->
            val profile = runCatching { parseThrottle(request) }
                .getOrElse {
                    return@withSession errorResult(
                        it.message ?: "Invalid throttle profile",
                    )
                }
            AlohomoraMcpWriteData.setThrottle(handle.networkRulesViewModel, profile).toCallResult()
        }
    }

    server.addWriteTool(
        enabled,
        "clear_captured",
        "Delete captured data on the device AND locally. Irreversible — requires the developer to confirm " +
            "in the desktop app. Select any of traffic/events/errors/spans (traffic = network requests, " +
            "spans = distributed-trace spans).",
        buildSchema {
            put("deviceId", stringProp("Target device; optional when only one is connected."))
            put("traffic", boolProp("Clear captured network requests."))
            put("events", boolProp("Clear captured events."))
            put("errors", boolProp("Clear captured errors."))
            put("spans", boolProp("Clear captured distributed-trace spans."))
        },
    ) { request ->
        withSession(registry, request) { handle ->
            AlohomoraMcpWriteData.clearCaptured(
                repo = handle.devToolsRepository,
                confirmation = confirmation,
                deviceId = handle.deviceId,
                traffic = request.bool("traffic") ?: false,
                events = request.bool("events") ?: false,
                errors = request.bool("errors") ?: false,
                spans = request.bool("spans") ?: false,
            ).toCallResult()
        }
    }

    server.addWriteTool(
        enabled,
        "create_mock_from_traffic",
        "Create a mock rule from a captured traffic entry's response. Matches the request's path and " +
            "method, returns its status code and body. The rule is added to the current set and sent " +
            "to the device immediately.",
        buildSchema {
            put("deviceId", stringProp("Target device; optional when only one is connected."))
            put("id", stringProp("The traffic entry id, from list_traffic or search_traffic."))
            put("name", stringProp("Optional human-readable name for the rule."))
        },
    ) { request ->
        withSession(registry, request) { handle ->
            val id =
                request.str("id") ?: return@withSession errorResult("Missing required argument: id")
            AlohomoraMcpWriteData.createMockFromTraffic(
                repo = handle.devToolsRepository,
                vm = handle.networkRulesViewModel,
                id = id,
                name = request.str("name"),
            ).toCallResult()
        }
    }

    server.addWriteTool(
        enabled,
        "run_adb_command",
        "Run an ADB shell command on the connected device. Run without asking: shell dumpsys/getprop/" +
            "screencap, shell am force-stop, shell settings get|list, shell wm size|density, shell svc " +
            "wifi|data, logcat. Every other am/settings/wm call and shell pm/cmd/input/monkey require the " +
            "developer to confirm in the desktop app. Not allowed: install, uninstall, push, pull, " +
            "reboot, root, shell rm/su, and shell metacharacters (; & | ` $ ( ) < > \\ quotes) — one " +
            "command per call. Pass the command without the 'adb' or '-s <serial>' prefix.",
        buildSchema {
            put("deviceId", stringProp("Target device; optional when only one is connected."))
            put(
                "command",
                stringProp("The ADB command without 'adb' prefix. Example: 'shell am force-stop com.example.app'."),
            )
        },
    ) { request ->
        withSession(registry, request) { handle ->
            val command = request.str("command")
                ?: return@withSession errorResult("Missing required argument: command")
            AlohomoraMcpWriteData.runAdbCommand(
                deviceId = handle.deviceId,
                command = command,
                confirmation = confirmation,
            ).toCallResult()
        }
    }
}

/**
 * Pure write actions over a repository / view model, so they are unit-testable with a fake repo and a
 * real (or fake) view model. Errors are values, not thrown, so the adapter can render them.
 */
internal object AlohomoraMcpWriteData {

    suspend fun replay(
        repo: DevToolsRepository,
        id: String,
        method: String?,
        url: String?,
        headers: Map<String, List<String>>?,
        body: String?,
        contentType: String?,
        confirmation: McpConfirmationBroker? = null,
    ): WriteResult {
        if (!repo.replayState.value.supported) {
            return WriteResult.Error("Replay is not available: the app has not registered a replay handler.")
        }
        val entry = repo.traffic.value.firstOrNull { it.id == id }
            ?: return WriteResult.Error("No traffic entry with id $id")
        val binarySupported = repo.replayState.value.binarySupported
        entry.replayBlockedReason(binarySupported)?.let {
            return WriteResult.Error("This request cannot be replayed: ${it.name}")
        }
        val base = entry.toReplayRequest(binarySupported)
            ?: return WriteResult.Error("This request cannot be replayed.")
        // A binary body goes back exactly as captured. A text override would be ignored on the
        // device in favour of the bytes, so it is refused here rather than silently dropped.
        if (base.bodyBase64 != null && body != null) {
            return WriteResult.Error(
                "This request has a binary body, which is replayed as captured and cannot be " +
                    "overridden. Omit body.",
            )
        }
        val overrideUrl = url?.trim()
        // A host change sends the app's own client, and whatever its interceptors attach, to a server
        // the capture never talked to; an injected prompt could aim it anywhere.
        if (overrideUrl != null && origin(overrideUrl) != origin(base.url)) {
            val approved = confirmation?.confirm(
                title = "Replay to a different host?",
                message = "The agent wants to replay a request captured for ${origin(base.url) ?: base.url} " +
                    "to:\n\n$overrideUrl",
            ) ?: false
            if (!approved) return WriteResult.Error("Replaying to a different host was denied.")
        }
        val request = base.copy(
            method = method?.trim()?.uppercase() ?: base.method,
            url = overrideUrl ?: base.url,
            headers = headers ?: base.headers,
            body = body ?: base.body,
            contentType = contentType ?: base.contentType,
        )

        repo.replayTraffic(request)

        // replayTraffic marks the source in-flight synchronously; wait for the device's result.
        val settled = withTimeoutOrNull(REPLAY_AWAIT_TIMEOUT_MILLIS.milliseconds) {
            repo.replayState.first { !it.isInFlight(id) }
        }
            ?: return WriteResult.Error("Replay sent, but the device did not report a result in time.")

        settled.errorFor(id)?.let { return WriteResult.Error("Replay failed: $it") }

        val replayed = repo.traffic.value.filter { it.replayOf == id }.maxByOrNull { it.time ?: 0L }
        return WriteResult.Ok(
            buildJsonObject {
                put("replayed", true)
                put("sourceId", id)
                if (replayed != null) {
                    put("resultId", replayed.id)
                    put("status", replayed.status)
                    put("summary", replayed.summary())
                } else {
                    put("note", "Sent; the replayed entry has not appeared in traffic yet.")
                }
            },
        )
    }

    fun listMockRules(vm: NetworkRulesViewModel): WriteResult {
        if (!vm.networkRulesSupported.value) return unsupportedMocks()
        return WriteResult.Ok(
            json.encodeToJsonElement(
                ListSerializer(MockRule.serializer()),
                vm.mockRules.value,
            ),
        )
    }

    fun setMockRules(vm: NetworkRulesViewModel, rules: List<MockRule>): WriteResult {
        if (!vm.networkRulesSupported.value) return unsupportedMocks()
        vm.replaceRules(rules)
        return WriteResult.Ok(
            buildJsonObject {
                put("applied", true)
                put("count", vm.mockRules.value.size)
            },
        )
    }

    fun clearMockRules(vm: NetworkRulesViewModel): WriteResult {
        if (!vm.networkRulesSupported.value) return unsupportedMocks()
        vm.replaceRules(emptyList())
        return WriteResult.Ok(buildJsonObject { put("cleared", true) })
    }

    fun getThrottle(vm: NetworkRulesViewModel): WriteResult =
        WriteResult.Ok(
            json.encodeToJsonElement(
                ThrottleProfile.serializer(),
                vm.throttleProfile.value,
            ),
        )

    fun setThrottle(vm: NetworkRulesViewModel, profile: ThrottleProfile): WriteResult {
        if (!vm.networkRulesSupported.value) {
            return WriteResult.Error("Network throttling is not available for this device.")
        }
        vm.selectProfile(profile)
        return WriteResult.Ok(json.encodeToJsonElement(ThrottleProfile.serializer(), profile))
    }

    suspend fun clearCaptured(
        repo: DevToolsRepository,
        confirmation: McpConfirmationBroker,
        deviceId: String,
        traffic: Boolean,
        events: Boolean,
        errors: Boolean,
        spans: Boolean,
    ): WriteResult {
        val selected = buildList {
            if (traffic) add("traffic")
            if (events) add("events")
            if (errors) add("errors")
            if (spans) add("spans")
        }
        if (selected.isEmpty()) {
            return WriteResult.Error("Select at least one of traffic/events/errors/spans to clear.")
        }
        val approved = confirmation.confirm(
            title = "Clear captured data?",
            message = "The agent wants to permanently delete ${selected.joinToString(", ")} on $deviceId.",
        )
        if (!approved) return WriteResult.Error("Denied by the developer.")

        // NOTE the wire naming trap: clearCaptured(traces = …) clears TRAFFIC; spans clears trace spans.
        repo.clearCaptured(traces = traffic, events = events, errors = errors, spans = spans)
        return WriteResult.Ok(
            buildJsonObject {
                put("cleared", true)
                put("streams", buildJsonArray { selected.forEach { add(it) } })
            },
        )
    }

    @OptIn(ExperimentalUuidApi::class)
    fun createMockFromTraffic(
        repo: DevToolsRepository,
        vm: NetworkRulesViewModel,
        id: String,
        name: String?,
    ): WriteResult {
        if (!vm.networkRulesSupported.value) return unsupportedMocks()
        val entry = repo.traffic.value.firstOrNull { it.id == id }
            ?: return WriteResult.Error("No traffic entry with id $id")
        val rule = entry.toMockRule()
            .copy(id = Uuid.random().toString())
            .let { if (name != null) it.copy(name = name) else it }
        vm.addRule(rule)
        return WriteResult.Ok(json.encodeToJsonElement(MockRule.serializer(), rule))
    }

    suspend fun runAdbCommand(
        deviceId: String,
        command: String,
        confirmation: McpConfirmationBroker,
        runner: AdbCommandRunner = adbRunner,
    ): WriteResult {
        val args = command.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (args.isEmpty()) return WriteResult.Error("Empty command.")
        when (val check = checkAdbCommand(args)) {
            is AdbCommandCheck.Rejected -> return WriteResult.Error(check.reason)
            AdbCommandCheck.NeedsConfirmation -> {
                val approved = confirmation.confirm(
                    title = "Run adb command?",
                    message = "The agent wants to run on $deviceId:\n\nadb ${args.joinToString(" ")}",
                )
                if (!approved) return WriteResult.Error("Denied by the developer.")
            }
            AdbCommandCheck.Allowed -> Unit
        }
        val result = withContext(Dispatchers.IO) {
            runner.run(listOf("-s", deviceId) + args)
        }
        return WriteResult.Ok(
            buildJsonObject {
                put("exitCode", result.exitCode)
                put("stdout", result.stdout.take(MAX_ADB_OUTPUT_CHARS))
                put("stderr", result.stderr.take(MAX_ADB_OUTPUT_CHARS))
                if (result.stdout.length > MAX_ADB_OUTPUT_CHARS) put("stdoutTruncated", true)
                if (result.stderr.length > MAX_ADB_OUTPUT_CHARS) put("stderrTruncated", true)
            },
        )
    }

    private fun origin(url: String): String? = runCatching {
        val uri = java.net.URI(url)
        val scheme = uri.scheme?.lowercase() ?: return@runCatching null
        val host = uri.host?.lowercase() ?: return@runCatching null
        "$scheme://$host:${if (uri.port == -1) (if (scheme == "https") 443 else 80) else uri.port}"
    }.getOrNull()

    private fun unsupportedMocks() =
        WriteResult.Error("Mock rules are not available for this device.")
}

// --- adb allowlist -----------------------------------------------------------------------------

private val adbRunner = DefaultAdbCommandRunner()
private const val MAX_ADB_OUTPUT_CHARS = 50_000

/** `adb shell <program>` programs an agent may run without asking: they only read. */
private val SHELL_PROGRAMS = setOf("dumpsys", "getprop", "screencap")

/**
 * Programs whose read-only subcommands run unasked; anything else they do needs the developer.
 * `am start -a CALL`, `settings put global adb_enabled 0` and an unbounded `monkey` all passed before.
 */
private val READ_ONLY_SUBCOMMANDS = mapOf(
    "am" to setOf("force-stop"),
    "settings" to setOf("get", "list"),
    "wm" to setOf("size", "density"),
)

/** Programs that act on the device or clear app data (`input tap`, `pm clear`, `cmd package uninstall`). */
private val CONFIRMED_SHELL_PROGRAMS = setOf("pm", "cmd", "input", "monkey")

/** `svc` toggles more than radios (`svc power`, `svc usb`), so only these subcommands pass. */
private val SVC_SUBCOMMANDS = setOf("wifi", "data")

/**
 * Characters the device shell treats as syntax: separators, pipes, substitution, redirection,
 * quoting and escapes. Globs (`*`, `?`) are left alone — they expand filenames but cannot start a
 * command, and `?` turns up in every deep link.
 */
private val SHELL_METACHARACTERS = Regex("""[;&|`$()<>\\"'\n\r]""")

internal sealed interface AdbCommandCheck {
    data object Allowed : AdbCommandCheck
    data object NeedsConfirmation : AdbCommandCheck
    data class Rejected(val reason: String) : AdbCommandCheck
}

/**
 * Validates per argument, never as a joined string. A `startsWith("shell am")` check passed
 * `shell am; <anything>` and `shell amfoo`, and since adb hands `shell` arguments to the device's `sh`
 * as one string, that was arbitrary command execution — reachable by prompt injection through any
 * captured response body an agent reads.
 *
 * `logcat` is exempt from the metacharacter rule: adb escapes each `logcat` argument itself, and a
 * filterspec like `*:E` is the normal way to call it.
 */
internal fun checkAdbCommand(args: List<String>): AdbCommandCheck {
    val notAllowed = AdbCommandCheck.Rejected(
        "Command not allowed. Permitted: shell ${(SHELL_PROGRAMS + READ_ONLY_SUBCOMMANDS.keys + CONFIRMED_SHELL_PROGRAMS).sorted()
            .joinToString("/")}, shell svc wifi|data, logcat.",
    )
    return when (args.firstOrNull()) {
        "logcat" -> AdbCommandCheck.Allowed
        "shell" -> {
            val program = args.getOrNull(1) ?: return notAllowed
            if (args.any { SHELL_METACHARACTERS.containsMatchIn(it) }) {
                return AdbCommandCheck.Rejected(
                    "Shell metacharacters are not allowed (; & | ` \$ ( ) < > \\ quotes). Run one " +
                        "command per call.",
                )
            }
            val readOnly = READ_ONLY_SUBCOMMANDS[program]
            when {
                program in SHELL_PROGRAMS -> AdbCommandCheck.Allowed
                // `wm size 100x100` writes; only the bare query form reads.
                readOnly != null -> if (args.getOrNull(2) in readOnly && (program != "wm" || args.size == 3)) {
                    AdbCommandCheck.Allowed
                } else {
                    AdbCommandCheck.NeedsConfirmation
                }
                program in CONFIRMED_SHELL_PROGRAMS -> AdbCommandCheck.NeedsConfirmation
                program == "svc" && args.getOrNull(2) in SVC_SUBCOMMANDS -> AdbCommandCheck.Allowed
                else -> notAllowed
            }
        }

        else -> notAllowed
    }
}

// --- adapters + parsing ------------------------------------------------------------------------

private inline fun withSession(
    registry: DeviceSessionRegistry,
    request: CallToolRequest,
    block: (DeviceSessionHandle) -> CallToolResult,
): CallToolResult {
    val handle =
        registry.resolve(request.str("deviceId")) ?: return errorResult(noDeviceMessage(registry))
    return block(handle)
}

private fun WriteResult.toCallResult(): CallToolResult = when (this) {
    is WriteResult.Ok -> result(json)
    is WriteResult.Error -> errorResult(message)
}

private fun parseHeaders(element: JsonElement?): Map<String, List<String>>? = when (element) {
    null -> null
    is JsonObject -> element.mapValues { (_, value) ->
        when (value) {
            is JsonArray -> value.map { it.jsonPrimitive.content }
            is JsonPrimitive -> listOf(value.content)
            else -> emptyList()
        }
    }.filterValues { it.isNotEmpty() }

    is JsonPrimitive -> if (element.isString) ReplayHeaderText.parse(element.content) else null
    else -> null
}

private fun parseMockRules(element: JsonElement?): List<MockRule> {
    val array = element as? JsonArray
        ?: throw IllegalArgumentException("'rules' must be an array of rule objects.")
    return array.map { parseMockRule(it.jsonObject) }
}

private fun parseMockRule(obj: JsonObject): MockRule {
    val urlPattern = obj["urlPattern"]?.jsonPrimitive?.content
        ?: throw IllegalArgumentException("Each rule needs a urlPattern.")
    return MockRule(
        id = obj["id"]?.jsonPrimitive?.content ?: "",
        name = obj["name"]?.jsonPrimitive?.content,
        enabled = obj["enabled"]?.jsonPrimitive?.booleanOrNull ?: true,
        urlPattern = urlPattern,
        isRegex = obj["isRegex"]?.jsonPrimitive?.booleanOrNull ?: false,
        method = obj["method"]?.jsonPrimitive?.content,
        statusCode = obj["statusCode"]?.jsonPrimitive?.intOrNull ?: 200,
        responseBody = obj["responseBody"]?.jsonPrimitive?.content ?: "",
        contentType = obj["contentType"]?.jsonPrimitive?.content ?: "application/json",
    )
}

private fun parseThrottle(request: CallToolRequest): ThrottleProfile {
    val preset = request.str("preset")
    if (preset != null) {
        val key = preset.trim().lowercase()
        return ThrottleProfiles.PRESETS.firstOrNull { it.name == key }
            ?: when (key) {
                "slow_3g", "3g_slow" -> ThrottleProfiles.SLOW_3G
                "off", "none" -> ThrottleProfiles.NONE
                else -> throw IllegalArgumentException(
                    "Unknown preset '$preset'. Valid: ${ThrottleProfiles.PRESETS.joinToString(", ") { it.name }}.",
                )
            }
    }
    val latency = request.int("latencyMs")?.toLong() ?: 0L
    val download = request.int("downloadBytesPerSec")?.toLong() ?: 0L
    return ThrottleProfile(name = "custom", latencyMs = latency, downloadBytesPerSec = download)
}
