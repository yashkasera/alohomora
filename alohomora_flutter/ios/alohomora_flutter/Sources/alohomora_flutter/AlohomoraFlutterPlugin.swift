import AlohomoraKit
import Flutter

/// Implements the Pigeon-generated `AlohomoraHostApi`, delegating to the native `Alohomora`
/// singleton. Pigeon owns the channel, codec, and typed argument marshalling; this class only
/// adapts onto `Alohomora.shared.*` and boxes primitives into the KMP framework's Kotlin* number
/// types where the Kotlin API expects nullable `Int`/`Long`.
///
/// There is no auto-init and no no-op artifact on iOS. Two gates keep a release build closed: the
/// Dart layer calls nothing outside `kDebugMode`, and the native DevTools activation only opens the
/// socket for a development-signed build (simulator, or a provisioning profile with
/// `get-task-allow`), which `flutter run` produces and an App Store build is not.
public class AlohomoraFlutterPlugin: NSObject, FlutterPlugin, AlohomoraHostApi {

  public static func register(with registrar: FlutterPluginRegistrar) {
    AlohomoraHostApiSetup.setUp(binaryMessenger: registrar.messenger(), api: AlohomoraFlutterPlugin())
  }

  func initialize() throws {
    Alohomora.shared.doInit()
  }

  func isInitialized() throws -> Bool {
    Alohomora.shared.isInitialized
  }

  func isDevToolsServerRunning() throws -> Bool {
    Alohomora.shared.isDevToolsServerRunning
  }

  func startDevToolsServer(port: Int64) throws -> Bool {
    Alohomora.shared.startDevToolsServer(port: Int32(port))
  }

  func stopDevToolsServer() throws {
    Alohomora.shared.stopDevToolsServer()
  }

  func openConsole() throws {
    Alohomora.shared.openConsole()
  }

  func recordTraffic(data: TrafficData) throws {
    Alohomora.shared.recordTraffic(
      id: data.id,
      status: data.status.map { KotlinInt(int: Int32($0)) },
      url: data.url,
      message: data.message,
      method: data.method,
      scheme: data.scheme,
      host: data.host,
      path: data.path,
      query: data.query,
      requestBody: data.requestBody,
      responseBody: data.responseBody,
      time: data.time.map { KotlinLong(longLong: $0) },
      duration: data.duration.map { KotlinLong(longLong: $0) },
      requestHeaders: data.requestHeaders,
      requestContentType: data.requestContentType,
      responseContentType: data.responseContentType,
      responseHeaders: data.responseHeaders,
      requestSize: data.requestSize.map { KotlinLong(longLong: $0) },
      responseSize: data.responseSize.map { KotlinLong(longLong: $0) },
      mockedBy: data.mockedBy
    )
  }

  func recordEvent(name: String, properties: [String: String]?) throws {
    Alohomora.shared.recordEvent(name: name, properties: properties)
  }

  func recordError(reason: String, stackTrace: String?, place: String?) throws {
    Alohomora.shared.recordError(reason: reason, stackTrace: stackTrace, place: place)
  }

  func recordSpan(data: SpanData) throws {
    Alohomora.shared.recordSpan(
      traceId: data.traceId,
      spanId: data.spanId,
      name: data.name,
      startEpochNanos: data.startEpochNanos,
      endEpochNanos: data.endEpochNanos,
      parentSpanId: data.parentSpanId,
      kind: data.kind,
      statusCode: data.statusCode,
      statusDescription: data.statusDescription,
      attributes: data.attributes,
      events: [],
      scopeName: data.scopeName
    )
  }

  func recordSpanDuration(name: String, durationNanos: Int64, attributes: [String: String]?) throws {
    Alohomora.shared.recordSpan(name: name, durationNanos: durationNanos, attributes: attributes)
  }

  func recordFeatureFlag(
    key: String, value: String, source: String?, type: String?, metadata: [String: String]?
  ) throws {
    Alohomora.shared.recordFeatureFlag(
      key: key, value: value, source: source, type: type, metadata: metadata)
  }

  func redactHeaders(headerNames: [String]) throws {
    // Kotlin `vararg` exports as KotlinArray; build it from the list. This is the native↔KMP
    // boundary Pigeon does not cover.
    let array = KotlinArray<NSString>(size: Int32(headerNames.count)) { index in
      headerNames[index.intValue] as NSString
    }
    Alohomora.shared.redactHeaders(headerNames: array)
  }

  func setDefaultHeaderRedactionEnabled(enabled: Bool) throws {
    Alohomora.shared.setDefaultHeaderRedactionEnabled(enabled: enabled)
  }
}
