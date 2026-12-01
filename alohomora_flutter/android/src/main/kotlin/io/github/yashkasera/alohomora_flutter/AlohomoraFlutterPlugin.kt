package io.github.yashkasera.alohomora_flutter

import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.github.yashkasera.alohomora.Alohomora

/**
 * Implements the Pigeon-generated [AlohomoraHostApi], delegating straight to the native `Alohomora`
 * singleton. Pigeon owns the channel wiring, codec, and typed argument marshalling — this class is
 * only the thin adapter onto `Alohomora.*`.
 *
 * `Alohomora` is a per-process object, so init is idempotent and there is exactly one DevTools
 * server no matter how many Flutter engines attach. In a release build this module links
 * `alohomora-noop`, so the same code compiles and every call is a no-op.
 */
class AlohomoraFlutterPlugin : FlutterPlugin, AlohomoraHostApi {

    override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        AlohomoraHostApi.setUp(binding.binaryMessenger, this)
    }

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        AlohomoraHostApi.setUp(binding.binaryMessenger, null)
    }

    override fun initialize() = Alohomora.init()

    override fun isInitialized(): Boolean = Alohomora.isInitialized

    override fun isDevToolsServerRunning(): Boolean = Alohomora.isDevToolsServerRunning

    override fun startDevToolsServer(port: Long): Boolean =
        Alohomora.startDevToolsServer(port.toInt())

    override fun stopDevToolsServer() = Alohomora.stopDevToolsServer()

    override fun openConsole() = Alohomora.openConsole()

    override fun recordTraffic(data: TrafficData) {
        Alohomora.recordTraffic(
            id = data.id,
            status = data.status?.toInt(),
            url = data.url,
            message = data.message,
            method = data.method,
            scheme = data.scheme,
            host = data.host,
            path = data.path,
            query = data.query,
            requestBody = data.requestBody,
            responseBody = data.responseBody,
            time = data.time,
            duration = data.duration,
            requestHeaders = data.requestHeaders,
            requestContentType = data.requestContentType,
            responseContentType = data.responseContentType,
            responseHeaders = data.responseHeaders,
            requestSize = data.requestSize,
            responseSize = data.responseSize,
            mockedBy = data.mockedBy,
        )
    }

    override fun recordEvent(name: String, properties: Map<String, String>?) =
        Alohomora.recordEvent(name, properties)

    override fun recordError(reason: String, stackTrace: String?, place: String?) =
        Alohomora.recordError(reason, stackTrace, place)

    override fun recordSpan(data: SpanData) {
        Alohomora.recordSpan(
            traceId = data.traceId,
            spanId = data.spanId,
            name = data.name,
            startEpochNanos = data.startEpochNanos,
            endEpochNanos = data.endEpochNanos,
            parentSpanId = data.parentSpanId,
            kind = data.kind,
            statusCode = data.statusCode,
            statusDescription = data.statusDescription,
            attributes = data.attributes,
            scopeName = data.scopeName,
        )
    }

    override fun recordSpanDuration(
        name: String,
        durationNanos: Long,
        attributes: Map<String, String>?,
    ) = Alohomora.recordSpan(name, durationNanos, attributes)

    override fun recordFeatureFlag(
        key: String,
        value: String,
        source: String?,
        type: String?,
        metadata: Map<String, String>?,
    ) = Alohomora.recordFeatureFlag(key, value, source, type, metadata)

    override fun redactHeaders(headerNames: List<String>) =
        Alohomora.redactHeaders(*headerNames.toTypedArray())

    override fun setDefaultHeaderRedactionEnabled(enabled: Boolean) =
        Alohomora.setDefaultHeaderRedactionEnabled(enabled)
}
