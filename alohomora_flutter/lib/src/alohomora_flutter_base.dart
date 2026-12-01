import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';

import 'messages.g.dart';
import 'models.dart';

/// Entry point for the Alohomora Flutter bridge.
///
/// Every method is a thin, failure-tolerant forward to the native `Alohomora`
/// singleton over the Pigeon-generated [AlohomoraHostApi]. Calls never throw and
/// never block the app: a channel error is swallowed and logged, mirroring the
/// native interceptors' contract that a debugging library must never break its
/// host.
class AlohomoraFlutter {
  AlohomoraFlutter._();

  static final AlohomoraHostApi _api = AlohomoraHostApi();

  /// Default DevTools port. Matches the native library's default; the desktop
  /// app reaches it through `adb forward`.
  static const int defaultPort = 53999;

  /// Whether the bridge forwards anything to the native library.
  ///
  /// Inert outside debug. In a release/profile build the Android side links the
  /// no-op artifact anyway and the iOS server is gated off, so short-circuiting
  /// in Dart avoids needless channel traffic and body-capture cost. Interceptors
  /// and every `record*` call honour this, so leaving the plugin wired in
  /// production is safe and free.
  static bool get isActive => kDebugMode;

  /// Initializes Alohomora (if needed) and starts the DevTools server, unless a
  /// server is already running — in which case this defers to it.
  ///
  /// Safe to call once at app start. The deferral is what makes an add-to-app
  /// host safe: if native code already stood the server up, the plugin records
  /// into the same singleton instead of trying to bind a second one.
  ///
  /// [port] is the loopback port the desktop connects to. Returns how the call
  /// resolved; see [AlohomoraStartResult].
  static Future<AlohomoraStartResult> start({int port = defaultPort}) async {
    if (!isActive) return AlohomoraStartResult.disabled;
    try {
      // No-op on Android (AndroidX Startup already ran); required on iOS.
      await _api.initialize();
      if (await _api.isDevToolsServerRunning()) {
        return AlohomoraStartResult.alreadyRunning;
      }
      // The native side applies its own DevTools activation gate (debuggable
      // app on Android, development-signed build on iOS), which a Flutter debug
      // build passes on both platforms.
      final started = await _api.startDevToolsServer(port);
      return started
          ? AlohomoraStartResult.started
          : AlohomoraStartResult.failed;
    } on PlatformException catch (e) {
      debugPrint('[Alohomora] start failed: ${e.message}');
      return AlohomoraStartResult.failed;
    } catch (e) {
      _reportUnexpected(e);
      return AlohomoraStartResult.failed;
    }
  }

  /// Stops the DevTools server. The captured data is retained.
  static Future<void> stop() => _guard(() => _api.stopDevToolsServer());

  /// Whether the native library has been initialized.
  static Future<bool> isInitialized() async {
    if (!isActive) return false;
    return _guardValue(() => _api.isInitialized(), false);
  }

  /// Whether the DevTools server currently holds a bound listener.
  static Future<bool> isServerRunning() async {
    if (!isActive) return false;
    return _guardValue(() => _api.isDevToolsServerRunning(), false);
  }

  /// Opens the in-app console, the equivalent of a device shake. Useful on
  /// emulators and CI devices where shaking is impractical.
  static Future<void> openConsole() => _guard(() => _api.openConsole());

  /// Records one HTTP request/response. Prefer [AlohomoraDioInterceptor] or
  /// [AlohomoraHttpClient]; call this directly only for a client neither covers.
  ///
  /// [time] is epoch milliseconds and [duration] is milliseconds.
  static Future<void> recordTraffic({
    String? id,
    int? status,
    String? url,
    String? message,
    String? method,
    String? scheme,
    String? host,
    String? path,
    String? query,
    String? requestBody,
    String? responseBody,
    int? time,
    int? duration,
    Map<String, List<String>>? requestHeaders,
    String? requestContentType,
    String? responseContentType,
    Map<String, List<String>>? responseHeaders,
    int? requestSize,
    int? responseSize,
    String? mockedBy,
  }) {
    return _guard(
      () => _api.recordTraffic(
        TrafficData(
          id: id ?? '',
          status: status,
          url: url,
          message: message,
          method: method,
          scheme: scheme,
          host: host,
          path: path,
          query: query,
          requestBody: requestBody,
          responseBody: responseBody,
          time: time,
          duration: duration,
          requestHeaders: requestHeaders,
          requestContentType: requestContentType,
          responseContentType: responseContentType,
          responseHeaders: responseHeaders,
          requestSize: requestSize,
          responseSize: responseSize,
          mockedBy: mockedBy,
        ),
      ),
    );
  }

  /// Records a named event onto the Events timeline.
  static Future<void> recordEvent(String name,
          {Map<String, String>? properties}) =>
      _guard(() => _api.recordEvent(name, properties));

  /// Records a caught error. [stackTrace] and [place] are optional context.
  static Future<void> recordError(String reason,
          {String? stackTrace, String? place}) =>
      _guard(() => _api.recordError(reason, stackTrace, place));

  /// Records a Dart [Object] error with its stack trace.
  static Future<void> recordException(Object error, StackTrace? stack,
          {String? place}) =>
      recordError(error.toString(),
          stackTrace: stack?.toString(), place: place);

  /// Records a completed span into the Traces console. Timestamps are epoch
  /// **nanoseconds** (unlike traffic, which is milliseconds).
  static Future<void> recordSpan({
    required String traceId,
    required String spanId,
    required String name,
    required int startEpochNanos,
    required int endEpochNanos,
    String? parentSpanId,
    String kind = 'INTERNAL',
    String statusCode = 'UNSET',
    String? statusDescription,
    Map<String, String>? attributes,
    String? scopeName,
  }) {
    return _guard(
      () => _api.recordSpan(
        SpanData(
          traceId: traceId,
          spanId: spanId,
          name: name,
          startEpochNanos: startEpochNanos,
          endEpochNanos: endEpochNanos,
          parentSpanId: parentSpanId,
          kind: kind,
          statusCode: statusCode,
          statusDescription: statusDescription,
          attributes: attributes,
          scopeName: scopeName,
        ),
      ),
    );
  }

  /// Records a standalone span with generated ids — times one block of work
  /// with no surrounding trace. [durationNanos] is in nanoseconds.
  static Future<void> recordSpanDuration(String name, int durationNanos,
          {Map<String, String>? attributes}) =>
      _guard(() => _api.recordSpanDuration(name, durationNanos, attributes));

  /// Records a feature-flag value into the Config console.
  static Future<void> recordFeatureFlag(String key, String value,
          {String? source, String? type, Map<String, String>? metadata}) =>
      _guard(() => _api.recordFeatureFlag(key, value, source, type, metadata));

  /// Names extra headers whose values are replaced with `[REDACTED]` at capture
  /// time, on top of the defaults (`authorization`, `proxy-authorization`,
  /// `cookie`, `set-cookie`, `x-api-key`). Case-insensitive. Each call replaces
  /// the previous list; pass `[]` to clear it.
  static Future<void> redactHeaders(List<String> headerNames) =>
      _guard(() => _api.redactHeaders(headerNames));

  /// Turns redaction of the default headers on or off (on by default). Names
  /// passed to [redactHeaders] stay redacted either way, so to un-redact one
  /// default, turn the defaults off and list the others in [redactHeaders].
  ///
  /// Off, those credentials are stored verbatim and reach the desktop console,
  /// Slack shares, `curl` exports and MCP clients. Only affects traffic captured
  /// afterwards.
  static Future<void> setDefaultHeaderRedactionEnabled(bool enabled) =>
      _guard(() => _api.setDefaultHeaderRedactionEnabled(enabled));

  static Future<void> _guard(Future<void> Function() call) async {
    if (!isActive) return;
    try {
      await call();
    } on PlatformException catch (e) {
      debugPrint('[Alohomora] call failed: ${e.message}');
    } on MissingPluginException {
      // Platform without a native implementation (e.g. web/desktop): stay silent.
    } catch (e) {
      _reportUnexpected(e);
    }
  }

  static Future<T> _guardValue<T>(Future<T> Function() call, T fallback) async {
    try {
      return await call();
    } on PlatformException catch (e) {
      debugPrint('[Alohomora] call failed: ${e.message}');
      return fallback;
    } on MissingPluginException {
      return fallback;
    } catch (e) {
      _reportUnexpected(e);
      return fallback;
    }
  }

  static bool _reportedUnexpected = false;

  /// Anything other than a channel error, swallowed. The common case is a
  /// call with no Flutter binding (a host's plain unit test, a background
  /// isolate): the channel lookup throws a [FlutterError], which callers such
  /// as the dio interceptor never await, so letting it escape would surface as
  /// an uncaught error in the host. Logged once, not per call, so a test suite
  /// that drives hundreds of requests is not flooded.
  static void _reportUnexpected(Object error) {
    if (_reportedUnexpected) return;
    _reportedUnexpected = true;
    debugPrint('[Alohomora] capture disabled for this call: $error');
  }
}
