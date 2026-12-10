package io.github.yashkasera.alohomora

import io.github.yashkasera.alohomora.Alohomora.isReplaySupported
import io.github.yashkasera.alohomora.common.ActionParameter
import io.github.yashkasera.alohomora.common.FeatureFlag
import io.github.yashkasera.alohomora.common.Span
import io.github.yashkasera.alohomora.common.SpanEvent
import io.github.yashkasera.alohomora.devtools.DevToolsActionHandler
import io.github.yashkasera.alohomora.devtools.DevToolsDefaults
import io.github.yashkasera.alohomora.plugin.CustomScreenPlugin
import io.github.yashkasera.alohomora.replay.TrafficReplayHandler

/**
 * Public entry point for the Alohomora debugging library.
 *
 * Every method delegates to [AlohomoraImpl], which is `internal` — consumers depend on
 * this object's API, not on the implementation behind it.
 */
@Suppress("unused")
object Alohomora {

    /**
     * Initialize the library.
     *
     * **On Android this is not needed** — `AlohomoraInitializer` (AndroidX Startup) runs it
     * automatically at process start. Call this only on platforms without an auto-initializer,
     * such as iOS.
     */
    fun init() = AlohomoraImpl.init()

    fun recordTraffic(
        id: String = "",
        status: Int? = null,
        url: String? = null,
        message: String? = null,
        method: String? = null,
        scheme: String? = null,
        host: String? = null,
        path: String? = null,
        query: String? = null,
        requestBody: String? = null,
        responseBody: String? = null,
        time: Long? = null,
        duration: Long? = null,
        requestHeaders: Map<String, List<String>>? = null,
        requestContentType: String? = null,
        responseContentType: String? = null,
        responseHeaders: Map<String, List<String>>? = null,
        requestSize: Long? = null,
        responseSize: Long? = null,
        mockedBy: String? = null,
    ) = AlohomoraImpl.recordTraffic(
        id, status, url, message, method, scheme, host, path, query,
        requestBody, responseBody, time, duration, requestHeaders,
        requestContentType, responseContentType, responseHeaders,
        requestSize, responseSize, mockedBy,
    )

    fun recordEvent(name: String, properties: Map<String, String>? = null) =
        AlohomoraImpl.recordEvent(name, properties)

    /**
     * Records a caught, non-fatal [throwable] in the Errors console.
     *
     * Uncaught exceptions are captured automatically — see `installCrashHandler`. Use this for
     * ones you handled but still want to see.
     */
    fun recordError(throwable: Throwable, place: String? = null) =
        AlohomoraImpl.recordError(throwable, place)

    /**
     * Records an error from values you already have, for callers with no Kotlin [Throwable].
     *
     * This exists for Swift. A Swift `Error` or `NSError` is not a `KotlinThrowable`, so the
     * overload above is unreachable from iOS host code.
     */
    fun recordError(reason: String, stackTrace: String? = null, place: String? = null) =
        AlohomoraImpl.recordError(reason, stackTrace, place)

    /**
     * Records a completed span so its trace shows up in the Traces console.
     *
     * **Timestamps are epoch nanoseconds.** Pass the ids your tracer produced — sharing a
     * [traceId] stitches spans into one trace. Both ids are lowercased on write, and an all-zero
     * [parentSpanId] is treated as absent.
     */
    fun recordSpan(
        traceId: String,
        spanId: String,
        name: String,
        startEpochNanos: Long,
        endEpochNanos: Long,
        parentSpanId: String? = null,
        kind: String = Span.KIND_INTERNAL,
        statusCode: String = Span.STATUS_UNSET,
        statusDescription: String? = null,
        attributes: Map<String, String>? = null,
        events: List<SpanEvent> = emptyList(),
        scopeName: String? = null,
    ) = AlohomoraImpl.recordSpan(
        traceId, spanId, name, startEpochNanos, endEpochNanos,
        parentSpanId, kind, statusCode, statusDescription, attributes, events, scopeName,
    )

    /**
     * Records a standalone span with generated ids, for timing one block with no surrounding trace.
     *
     * Renders as a single-span trace. Use the full overload whenever the work *is* part of a trace.
     */
    fun recordSpan(name: String, durationNanos: Long, attributes: Map<String, String>? = null) =
        AlohomoraImpl.recordSpan(name, durationNanos, attributes)

    fun setShakeToOpenEnabled(enabled: Boolean) = AlohomoraImpl.setShakeToOpenEnabled(enabled)

    /**
     * Turns the main-thread stall watchdog on or off and sets how long a stall must last to be
     * recorded. On by default at 250 ms, Android only for now; stalls appear in Events as `App.Stall`.
     */
    fun setStallWatchdog(enabled: Boolean, thresholdMillis: Long = 250L) =
        AlohomoraImpl.setStallWatchdog(enabled, thresholdMillis)

    /**
     * Starts the DevTools server so the desktop console can connect.
     *
     * Gated by DevTools activation like every other entry point: a debuggable host app (Android
     * `FLAG_DEBUGGABLE`, iOS development signing) or an explicit build decision. A Flutter debug
     * build satisfies that on both platforms, so there is deliberately no override parameter.
     * Returns `true` if a listener is coming up (or already running); a bind that loses the port
     * surfaces later via [isDevToolsServerRunning].
     */
    fun startDevToolsServer(port: Int = DevToolsDefaults.DEFAULT_PORT): Boolean =
        AlohomoraImpl.startDevToolsServer(port)

    fun stopDevToolsServer() = AlohomoraImpl.stopDevToolsServer()

    /** Whether the library has been initialized (Android auto-inits; iOS/Flutter call [init]). */
    val isInitialized: Boolean get() = AlohomoraImpl.isInitialized

    /**
     * Whether the DevTools server is currently bound. Cheap to poll (no database open). Lets a host
     * that embeds Alohomora twice — e.g. add-to-app Flutter over a native integration — defer to the
     * server already running instead of racing to bind a second one on the same loopback port.
     */
    val isDevToolsServerRunning: Boolean get() = AlohomoraImpl.isDevToolsServerRunning

    /**
     * Opens the in-app console programmatically. The equivalent of a shake, for hosts where shaking
     * is impractical (emulators, CI) or unavailable (Flutter has no shake wiring of its own).
     */
    fun openConsole() = AlohomoraImpl.openConsole()

    fun registerAppDatabase(name: String, path: String? = null) =
        AlohomoraImpl.registerAppDatabase(name, path)

    fun excludeAppDatabase(name: String) = AlohomoraImpl.excludeAppDatabase(name)
    fun clearAppDatabaseOverrides() = AlohomoraImpl.clearAppDatabaseOverrides()

    fun registerSharedPreferences(name: String, reader: () -> Map<String, Any?>) =
        AlohomoraImpl.registerSharedPreferences(name, reader)

    fun unregisterSharedPreferences(name: String) = AlohomoraImpl.unregisterSharedPreferences(name)
    fun clearSharedPreferencesOverrides() = AlohomoraImpl.clearSharedPreferencesOverrides()

    /**
     * Registers the client Alohomora should use to re-send a captured request.
     *
     * Until a handler is registered, [isReplaySupported] is false and both consoles hide
     * the replay action.
     */
    fun registerReplayHandler(handler: TrafficReplayHandler) =
        AlohomoraImpl.registerReplayHandler(handler)

    fun clearReplayHandler() = AlohomoraImpl.clearReplayHandler()

    val isReplaySupported: Boolean get() = AlohomoraImpl.isReplaySupported

    /**
     * Names extra request headers to drop before a replay reaches the registered handler, so the
     * app's own interceptors regenerate them. Matching is case-insensitive, and each call replaces
     * the previous list; call with no arguments to clear it.
     *
     * For per-request values that are not secret, so are not redacted at capture time — a payload
     * signature, a nonce, a timestamp. Forwarded verbatim they are stale, and an interceptor that
     * appends rather than sets leaves the server two values to choose between. Hop-by-hop and
     * client-negotiated headers (`Content-Length`, `Host`, `Accept-Encoding`, …) are always dropped
     * and need not be listed. Applies to replays from both consoles.
     */
    fun setReplayStrippedHeaders(vararg headerNames: String) =
        AlohomoraImpl.setReplayStrippedHeaders(*headerNames)

    /**
     * Names extra HTTP headers whose values are replaced with `[REDACTED]` at capture time, on top
     * of the defaults. Matching is case-insensitive, and each call replaces the previous list.
     *
     * `Authorization`, `Proxy-Authorization`, `Cookie`, `Set-Cookie` and `X-Api-Key` are redacted
     * by default and need not be listed; name app-specific secrets (a session or signing header)
     * here. To see the default headers' raw values, call [setDefaultHeaderRedactionEnabled].
     */
    fun redactHeaders(vararg headerNames: String) = AlohomoraImpl.redactHeaders(*headerNames)

    /** Clears the names set by [redactHeaders]. The default headers stay redacted. */
    fun clearRedactedHeaders() = AlohomoraImpl.clearRedactedHeaders()

    /**
     * Turns redaction of the default headers (`Authorization`, `Proxy-Authorization`, `Cookie`,
     * `Set-Cookie`, `X-Api-Key`) on or off. On by default. Names passed to [redactHeaders] are
     * redacted either way.
     *
     * Turning it off stores those credentials verbatim, and from there they reach the desktop,
     * Slack shares, `curl` exports and MCP clients. Only affects traffic captured afterwards.
     */
    fun setDefaultHeaderRedactionEnabled(enabled: Boolean) =
        AlohomoraImpl.setDefaultHeaderRedactionEnabled(enabled)

    fun recordFeatureFlag(
        key: String,
        value: String,
        source: String? = null,
        type: String? = null,
        metadata: Map<String, String>? = null,
    ) = AlohomoraImpl.recordFeatureFlag(key, value, source, type, metadata)

    fun setFeatureFlags(flags: List<FeatureFlag>, source: String? = null) =
        AlohomoraImpl.setFeatureFlags(flags, source)

    fun clearFeatureFlags() = AlohomoraImpl.clearFeatureFlags()

    fun registerPlugin(plugin: CustomScreenPlugin) = AlohomoraImpl.registerPlugin(plugin)
    fun unregisterPlugin(pluginId: String): Boolean = AlohomoraImpl.unregisterPlugin(pluginId)
    fun getPlugins(): List<CustomScreenPlugin> = AlohomoraImpl.getPlugins()

    fun registerAction(
        id: String,
        label: String,
        description: String? = null,
        parameters: List<ActionParameter> = emptyList(),
        handler: DevToolsActionHandler,
    ) = AlohomoraImpl.registerAction(id, label, description, parameters, handler)

    fun unregisterAction(id: String): Boolean = AlohomoraImpl.unregisterAction(id)
    fun publishPluginData(pluginId: String) = AlohomoraImpl.publishPluginData(pluginId)

    fun setDebugConfig(key: String, value: String) = AlohomoraImpl.setDebugConfig(key, value)
    fun getDebugConfig(key: String): String? = AlohomoraImpl.getDebugConfig(key)
    fun removeDebugConfig(key: String) = AlohomoraImpl.removeDebugConfig(key)
}
