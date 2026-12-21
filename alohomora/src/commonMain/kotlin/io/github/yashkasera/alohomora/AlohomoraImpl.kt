package io.github.yashkasera.alohomora

import co.touchlab.kermit.Logger
import io.github.yashkasera.alohomora.AlohomoraImpl.initLock
import io.github.yashkasera.alohomora.AlohomoraImpl.persistError
import io.github.yashkasera.alohomora.cache.SharedPreferencesOverrides
import io.github.yashkasera.alohomora.capture.CaptureSink
import io.github.yashkasera.alohomora.common.ActionParameter
import io.github.yashkasera.alohomora.common.CRASH_EVENT_NAME
import io.github.yashkasera.alohomora.common.STALL_EVENT_NAME
import io.github.yashkasera.alohomora.common.Error
import io.github.yashkasera.alohomora.common.Event
import io.github.yashkasera.alohomora.common.FeatureFlag
import io.github.yashkasera.alohomora.common.HeaderRedaction
import io.github.yashkasera.alohomora.common.NANOS_PER_SECOND
import io.github.yashkasera.alohomora.common.Span
import io.github.yashkasera.alohomora.common.SpanEvent
import io.github.yashkasera.alohomora.common.TrafficEntry
import io.github.yashkasera.alohomora.common.normalizeSpanId
import io.github.yashkasera.alohomora.common.spanAttributesToJson
import io.github.yashkasera.alohomora.data.model.AlohomoraConfig
import io.github.yashkasera.alohomora.data.model.discoverHostDebuggable
import io.github.yashkasera.alohomora.data.model.discoverPlatformBuildConfig
import io.github.yashkasera.alohomora.devtools.DebugConfigStore
import io.github.yashkasera.alohomora.devtools.DevToolsActivation
import io.github.yashkasera.alohomora.devtools.DevToolsActionHandler
import io.github.yashkasera.alohomora.devtools.DevToolsActionRegistry
import io.github.yashkasera.alohomora.devtools.DevToolsDatabaseOverrides
import io.github.yashkasera.alohomora.devtools.DevToolsPluginDataRegistry
import io.github.yashkasera.alohomora.devtools.DevToolsRuntime
import io.github.yashkasera.alohomora.devtools.DevToolsServerStatus
import io.github.yashkasera.alohomora.devtools.FeatureFlagStore
import io.github.yashkasera.alohomora.di.initKoin
import io.github.yashkasera.alohomora.domain.repository.ErrorRepository
import io.github.yashkasera.alohomora.domain.repository.EventsRepository
import io.github.yashkasera.alohomora.domain.repository.SpanRepository
import io.github.yashkasera.alohomora.domain.repository.TrafficRepository
import io.github.yashkasera.alohomora.error.ErrorCapture
import io.github.yashkasera.alohomora.error.installCrashHandler
import io.github.yashkasera.alohomora.stall.StallReport
import io.github.yashkasera.alohomora.stall.StallWatchdogConfig
import io.github.yashkasera.alohomora.stall.syncStallWatchdog
import io.github.yashkasera.alohomora.stall.toError
import io.github.yashkasera.alohomora.stall.toEventProperties
import io.github.yashkasera.alohomora.data.db.AlohomoraDb
import io.github.yashkasera.alohomora.plugin.CustomScreenPlugin
import io.github.yashkasera.alohomora.plugin.PluginRegistry
import io.github.yashkasera.alohomora.replay.ReplayHeaders
import io.github.yashkasera.alohomora.replay.TrafficReplayHandler
import io.github.yashkasera.alohomora.replay.TrafficReplayRegistry
import io.github.yashkasera.alohomora.trace.SpanCaptureRegistry
import io.github.yashkasera.alohomora.traffic.TrafficNotificationCallback
import io.github.yashkasera.alohomora.traffic.fittedToRowBudget
import kotlin.concurrent.Volatile
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.atomicfu.locks.ReentrantLock
import kotlinx.atomicfu.locks.withLock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToJsonElement
import org.koin.core.KoinApplication
import org.koin.dsl.KoinAppDeclaration

internal object AlohomoraImpl {
    // IO, not Default: every launch here ends in a Room write, and the first one opens the database.
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val initLock = ReentrantLock()

    /**
     * Alohomora's isolated Koin container. Never registered in Koin's `GlobalContext`, so
     * a host app is free to run its own `startKoin`. See [initKoin].
     */
    @Volatile
    internal var koinApplication: KoinApplication? = null
        private set

    private val koin get() = koinApplication?.koin

    /**
     * `@Volatile`: written once under [initLock] on the initializing call but read lock-free
     * from the [config] getter, the [identifier] lazy, and `DevToolsRuntime.sendInitialState`
     * on the IO pool. The barrier keeps a reader on another thread from observing a stale
     * `null`, matching [koinApplication] above.
     *
     * The setter is not `private` for `androidDeviceTest` alone: the Gradle plugin is not applied
     * to the library, so no generated config opts DevTools in there, and `DevToolsServerTest`
     * installs one itself rather than rely on the test APK being debuggable. With a private setter the device-test sources stop compiling, and with
     * them the root `check`.
     */
    @Volatile
    internal var config: AlohomoraConfig? = null

    /**
     * Whether the host app itself is a debug build: `FLAG_DEBUGGABLE` on Android, a
     * development-signed (or simulator) build on iOS. Only consulted when the build made no explicit
     * DevTools decision; see [DevToolsActivation]. Written once on the initializing call, like
     * [config].
     */
    @Volatile
    private var hostDebuggable: Boolean = false

    /** The one answer to "is DevTools on in this build". Every entry point into it asks here. */
    internal fun isDevToolsEnabled(): Boolean = DevToolsActivation.isEnabled(config, hostDebuggable)

    internal val identifier by lazy {
        config?.let {
            "${it.appName}-${it.variantName}-${it.versionName}-${it.commitSha}"
        }
    }

    fun init() {
        try {
            initInternal(
                config = discoverPlatformBuildConfig(),
                hostDebuggable = discoverHostDebuggable(),
            )
        } catch (e: Throwable) {
            println("[Alohomora] init failed: ${e.message}")
        }
    }

    /**
     * Once-only initialization, guarded by [initLock].
     *
     * [config] is assigned only on the initializing call: a later `init()` with a null
     * config must not wipe the build metadata discovered by `AlohomoraInitializer`.
     */
    internal fun initInternal(
        config: AlohomoraConfig? = null,
        hostDebuggable: Boolean = false,
        appDeclaration: KoinAppDeclaration = {},
    ) {
        initLock.withLock {
            if (koinApplication != null) return
            this.config = config
            this.hostDebuggable = hostDebuggable
            koinApplication = initKoin(appDeclaration)
            CaptureSink.trafficSink = ::persistTrafficEntry
            // Both hooks follow DevTools activation, because on iOS nothing else stops them: there
            // is no noop artifact and SPM cannot drop a package per configuration, so an App Store
            // build that calls init() would otherwise open the whole console — traffic bodies, the
            // database editor, NSUserDefaults — to anyone who shakes the phone. The crash handler
            // chains and never swallows, but in a build where the console is unreachable its only
            // effect is a bounded synchronous SQLite write on the crashing thread, ahead of the host's
            // own reporter, in exactly the builds where that reporter matters most.
            if (isDevToolsEnabled()) {
                installCrashHandler()
                installShakeToOpen()
                syncStallWatchdog()
            }
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    fun recordTraffic(
        id: String,
        status: Int?,
        url: String?,
        message: String?,
        method: String?,
        scheme: String?,
        host: String?,
        path: String?,
        query: String?,
        requestBody: String?,
        responseBody: String?,
        time: Long?,
        duration: Long?,
        requestHeaders: Map<String, List<String>>?,
        requestContentType: String?,
        responseContentType: String?,
        responseHeaders: Map<String, List<String>>?,
        requestSize: Long?,
        responseSize: Long?,
        mockedBy: String?,
    ) {
        // Redacted here, like the OkHttp, Ktor and URLProtocol paths do, because this is the
        // entry point for every client Alohomora cannot hook — a Swift or Flutter app recording
        // manually would otherwise store Authorization and Cookie verbatim. Done before the
        // launch so the policy in force is the one at call time, matching the interceptors.
        val redactedRequestHeaders = HeaderRedaction.redact(requestHeaders)
        val redactedResponseHeaders = HeaderRedaction.redact(responseHeaders)
        // Resolution happens inside the coroutine on purpose: building TrafficRepository
        // transitively opens AlohomoraDb, which runs a synchronous SQLite open plus
        // `PRAGMA quick_check`. Doing that eagerly would charge it to whichever thread
        // recorded the first trace — typically an OkHttp dispatcher thread, or main.
        scope.launch {
            val repo = koin?.get<TrafficRepository>() ?: return@launch
            val trace = TrafficEntry(
                id = id.ifEmpty { Uuid.random().toString() },
                status = status,
                url = url,
                message = message,
                method = method,
                scheme = scheme,
                host = host,
                path = path,
                query = query,
                requestBody = requestBody,
                responseBody = responseBody,
                time = time,
                duration = duration,
                requestHeaders = redactedRequestHeaders,
                requestContentType = requestContentType,
                responseContentType = responseContentType,
                responseHeaders = redactedResponseHeaders,
                requestSize = requestSize,
                responseSize = responseSize,
                mockedBy = mockedBy,
            )
            try {
                repo.save(trace.fittedToRowBudget())
            } catch (e: Exception) {
                Logger.d {
                    "[Alohomora] Failed to log API request: ${e.message}"
                }
            }
        }
    }

    internal fun persistTrafficEntry(entry: TrafficEntry) {
        scope.launch {
            val repo = koin?.get<TrafficRepository>() ?: return@launch
            try {
                repo.save(entry.fittedToRowBudget())
                koin?.getOrNull<TrafficNotificationCallback>()?.onTrafficChanged()
            } catch (e: Exception) {
                Logger.d { "[Alohomora] Failed to log API request: ${e.message}" }
            }
        }
    }

    fun recordEvent(name: String, properties: Map<String, String>?) {
        scope.launch {
            val repo = koin?.get<EventsRepository>() ?: return@launch
            try {
                repo.save(
                    Event(
                        time = Clock.System.now().toEpochMilliseconds(),
                        name = name,
                        properties = Json.encodeToJsonElement(properties),
                    ),
                )
            } catch (e: Exception) {
                Logger.d { "[Alohomora] Failed to record telemetry: ${e.message}" }
            }
        }
    }

    fun recordError(throwable: Throwable, place: String?) {
        // Stringifying the stack trace is the expensive part, so only the timestamp is taken on the
        // caller's thread; hosts call this from log helpers, often on main.
        val time = Clock.System.now().toEpochMilliseconds()
        scope.launch {
            try {
                persistError(ErrorCapture.toError(throwable, place, time))
            } catch (e: Exception) {
                Logger.d { "[Alohomora] Failed to record error: ${e.message}" }
            }
        }
    }

    fun recordError(reason: String, stackTrace: String?, place: String?) {
        val error = Error(
            place = place,
            reason = reason,
            stackTrace = stackTrace,
            time = Clock.System.now().toEpochMilliseconds(),
        )
        scope.launch {
            try {
                persistError(error)
            } catch (e: Exception) {
                Logger.d { "[Alohomora] Failed to record error: ${e.message}" }
            }
        }
    }

    /**
     * Writes [error] to the Errors table and mirrors it into the Events timeline.
     *
     * `suspend` rather than fire-and-forget because the crash handlers must be able to await it on
     * a thread that is about to be torn down.
     */
    internal suspend fun persistError(error: Error) {
        koin?.get<ErrorRepository>()?.save(error)
        koin?.get<EventsRepository>()?.save(
            Event(
                time = error.time,
                name = CRASH_EVENT_NAME,
                properties = Json.encodeToJsonElement(
                    buildMap {
                        error.reason?.let { put("reason", it) }
                        error.place?.let { put("place", it) }
                    },
                ),
            ),
        )
    }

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
    ) {
        val normalizedTraceId = normalizeSpanId(traceId)
        val normalizedSpanId = normalizeSpanId(spanId)
        if (normalizedTraceId == null || normalizedSpanId == null) {
            // Dropped rather than stored: a span with no usable id cannot be grouped into a trace or
            // parented, so it would sit in the table as a row no console can render.
            Logger.d { "[Alohomora] Ignoring span '$name' with a blank trace or span id" }
            return
        }
        SpanCaptureRegistry.markActive()
        val span = Span(
            traceId = normalizedTraceId,
            spanId = normalizedSpanId,
            parentSpanId = normalizeSpanId(parentSpanId),
            name = name,
            kind = kind,
            startEpochNanos = startEpochNanos,
            endEpochNanos = endEpochNanos,
            statusCode = statusCode,
            statusDescription = statusDescription?.takeIf { it.isNotBlank() },
            attributes = spanAttributesToJson(attributes),
            events = events,
            scopeName = scopeName,
        )
        scope.launch {
            try {
                persistSpan(span)
            } catch (e: Exception) {
                Logger.d { "[Alohomora] Failed to record span: ${e.message}" }
            }
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    fun recordSpan(name: String, durationNanos: Long, attributes: Map<String, String>?) {
        val now = Clock.System.now()
        val endEpochNanos = now.epochSeconds * NANOS_PER_SECOND + now.nanosecondsOfSecond
        recordSpan(
            traceId = Uuid.random().toHexString(),
            spanId = Uuid.random().toHexString().take(Span.SPAN_ID_HEX_LENGTH),
            name = name,
            startEpochNanos = endEpochNanos - durationNanos,
            endEpochNanos = endEpochNanos,
            attributes = attributes,
        )
    }

    /** Writes [span] to the Span table. Split out to mirror [persistError]'s shape. */
    internal suspend fun persistSpan(span: Span) {
        koin?.get<SpanRepository>()?.save(span)
    }

    /**
     * Writes a whole batch in one transaction, for a tracer that exports in batches.
     */
    internal suspend fun persistSpans(spans: List<Span>) {
        koin?.get<SpanRepository>()?.saveAll(spans)
    }

    fun setShakeToOpenEnabled(enabled: Boolean) {
        ShakeToOpenState.enabled = enabled
    }

    fun setStallWatchdog(enabled: Boolean, thresholdMillis: Long) {
        StallWatchdogConfig.thresholdMillis = thresholdMillis.coerceAtLeast(StallWatchdogConfig.MIN_THRESHOLD_MILLIS)
        StallWatchdogConfig.enabled = enabled
        // Before init the stored config is picked up by initInternal.
        if (koinApplication != null && isDevToolsEnabled()) syncStallWatchdog()
    }

    // Runs on the watchdog thread, so the writes go to the IO scope like every other record call.
    internal fun recordStall(report: StallReport) {
        val start = Clock.System.now().toEpochMilliseconds() - report.durationMillis
        scope.launch {
            try {
                koin?.get<EventsRepository>()?.save(
                    Event(time = start, name = STALL_EVENT_NAME, properties = report.toEventProperties()),
                )
                // Straight to the repository: persistError would also mirror an App.Exception event.
                if (report.durationMillis >= StallWatchdogConfig.ANR_LEVEL_MILLIS) {
                    koin?.get<ErrorRepository>()?.save(report.toError(start))
                }
            } catch (e: Exception) {
                Logger.d { "[Alohomora] Failed to record stall: ${e.message}" }
            }
        }
    }

    fun startDevToolsServer(port: Int): Boolean {
        return try {
            val container = koin ?: return false
            val runtime = container.get<DevToolsRuntime>()
            // Warmed here so the first client does not wait on the open; off the caller's thread.
            scope.launch { runCatching { container.get<AlohomoraDb>() } }
            runtime.start(port)
        } catch (e: Throwable) {
            println("[Alohomora] startDevToolsServer failed: ${e.message}")
            false
        }
    }

    fun stopDevToolsServer() {
        val runtime = koin?.get<DevToolsRuntime>() ?: return
        runtime.stop()
    }

    /** True once [initInternal] has built the Koin container. See the deferral note on `openConsole`. */
    val isInitialized: Boolean get() = koinApplication != null

    /**
     * Whether the DevTools server currently holds a bound listener.
     *
     * Reads the process-global [DevToolsServerStatus] rather than resolving [DevToolsRuntime], so it
     * never opens the database as a side effect of a liveness check. Lets the Flutter plugin defer to
     * a server the native host already started instead of racing to bind a second one.
     */
    val isDevToolsServerRunning: Boolean get() = DevToolsServerStatus.isRunning

    /** Presents the in-app console. The programmatic equivalent of a shake, for hosts with no shake. */
    fun openConsole() = openConsoleInternal()

    fun registerAppDatabase(name: String, path: String?) {
        DevToolsDatabaseOverrides.include(name, path)
    }

    fun excludeAppDatabase(name: String) {
        DevToolsDatabaseOverrides.exclude(name)
    }

    fun clearAppDatabaseOverrides() {
        DevToolsDatabaseOverrides.clear()
    }

    fun registerSharedPreferences(name: String, reader: () -> Map<String, Any?>) {
        SharedPreferencesOverrides.register(name, reader)
    }

    fun unregisterSharedPreferences(name: String) {
        SharedPreferencesOverrides.unregister(name)
    }

    fun clearSharedPreferencesOverrides() {
        SharedPreferencesOverrides.clear()
    }

    fun registerReplayHandler(handler: TrafficReplayHandler) {
        TrafficReplayRegistry.register(handler)
    }

    fun clearReplayHandler() {
        TrafficReplayRegistry.clear()
    }

    val isReplaySupported: Boolean get() = TrafficReplayRegistry.isSupported

    fun setReplayStrippedHeaders(vararg headerNames: String) {
        ReplayHeaders.additionalStripList = headerNames.toSet()
    }

    fun redactHeaders(vararg headerNames: String) {
        HeaderRedaction.setHeaders(headerNames.toSet())
    }

    fun clearRedactedHeaders() {
        HeaderRedaction.clearHeaders()
    }

    fun setDefaultHeaderRedactionEnabled(enabled: Boolean) {
        HeaderRedaction.setDefaultsEnabled(enabled)
    }

    fun recordFeatureFlag(
        key: String,
        value: String,
        source: String?,
        type: String?,
        metadata: Map<String, String>?,
    ) {
        scope.launch {
            val store = koin?.get<FeatureFlagStore>() ?: return@launch
            try {
                store.put(FeatureFlag(key, value, source, type, metadata))
            } catch (e: Exception) {
                Logger.d { "[Alohomora] Failed to record feature flag: ${e.message}" }
            }
        }
    }

    fun setFeatureFlags(flags: List<FeatureFlag>, source: String?) {
        scope.launch {
            val store = koin?.get<FeatureFlagStore>() ?: return@launch
            try {
                store.putAll(flags, source)
            } catch (e: Exception) {
                Logger.d { "[Alohomora] Failed to set feature flags: ${e.message}" }
            }
        }
    }

    fun clearFeatureFlags() {
        scope.launch {
            val store = koin?.get<FeatureFlagStore>() ?: return@launch
            store.clear()
        }
    }

    fun registerPlugin(plugin: CustomScreenPlugin) {
        if (PluginRegistry.register(plugin)) {
            plugin.actions.forEach { action ->
                DevToolsActionRegistry.register(
                    action.id, action.label, action.description, action.parameters, action.handler,
                )
            }
            if (plugin.dataFields.isNotEmpty()) {
                DevToolsPluginDataRegistry.register(plugin.id, plugin.dataFields)
            }
        }
    }

    fun unregisterPlugin(pluginId: String): Boolean {
        val plugin = PluginRegistry.getPlugin(pluginId)
        val removed = PluginRegistry.unregister(pluginId)
        if (removed && plugin != null) {
            plugin.actions.forEach { DevToolsActionRegistry.unregister(it.id) }
            DevToolsPluginDataRegistry.unregister(pluginId)
        }
        return removed
    }

    fun getPlugins(): List<CustomScreenPlugin> {
        return PluginRegistry.getAllPlugins()
    }

    fun registerAction(
        id: String,
        label: String,
        description: String?,
        parameters: List<ActionParameter>,
        handler: DevToolsActionHandler,
    ) {
        DevToolsActionRegistry.register(id, label, description, parameters, handler)
    }

    fun unregisterAction(id: String): Boolean {
        return DevToolsActionRegistry.unregister(id)
    }

    fun publishPluginData(pluginId: String) {
        DevToolsPluginDataRegistry.notifyChanged(pluginId)
    }

    fun setDebugConfig(key: String, value: String) {
        koin?.get<DebugConfigStore>()?.set(key, value)
    }

    fun getDebugConfig(key: String): String? {
        return koin?.get<DebugConfigStore>()?.get(key)
    }

    fun removeDebugConfig(key: String) {
        koin?.get<DebugConfigStore>()?.remove(key)
    }
}
