// Pigeon schema for the Alohomora host bridge. Source of truth for the generated
// Dart / Kotlin / Swift channel code.
//
// Regenerate after editing:
//   dart run pigeon --input pigeons/alohomora_api.dart
//
// The generated files (lib/src/messages.g.dart, android/.../Messages.g.kt,
// ios/.../Messages.g.swift, test/test_api.g.dart) are committed.
import 'package:pigeon/pigeon.dart';

@ConfigurePigeon(
  PigeonOptions(
    dartOut: 'lib/src/messages.g.dart',
    dartTestOut: 'test/test_api.g.dart',
    kotlinOut:
        'android/src/main/kotlin/io/github/yashkasera/alohomora_flutter/Messages.g.kt',
    kotlinOptions: KotlinOptions(package: 'io.github.yashkasera.alohomora_flutter'),
    swiftOut: 'ios/alohomora_flutter/Sources/alohomora_flutter/Messages.g.swift',
    dartPackageName: 'alohomora_flutter',
  ),
)

/// A captured HTTP request/response. Bundled into one class rather than ~20
/// method args. `time`/`duration` are epoch **milliseconds**.
class TrafficData {
  TrafficData({required this.id});

  String id;
  int? status;
  String? url;
  String? message;
  String? method;
  String? scheme;
  String? host;
  String? path;
  String? query;
  String? requestBody;
  String? responseBody;
  int? time;
  int? duration;
  Map<String, List<String>>? requestHeaders;
  String? requestContentType;
  String? responseContentType;
  Map<String, List<String>>? responseHeaders;
  int? requestSize;
  int? responseSize;
  String? mockedBy;
}

/// A completed span. Timestamps are epoch **nanoseconds**.
class SpanData {
  SpanData({
    required this.traceId,
    required this.spanId,
    required this.name,
    required this.startEpochNanos,
    required this.endEpochNanos,
    required this.kind,
    required this.statusCode,
  });

  String traceId;
  String spanId;
  String name;
  int startEpochNanos;
  int endEpochNanos;
  String? parentSpanId;
  String kind;
  String statusCode;
  String? statusDescription;
  Map<String, String>? attributes;
  String? scopeName;
}

@HostApi(dartHostTestHandler: 'TestAlohomoraHostApi')
abstract class AlohomoraHostApi {
  void initialize();

  bool isInitialized();

  bool isDevToolsServerRunning();

  bool startDevToolsServer(int port);

  void stopDevToolsServer();

  void openConsole();

  void recordTraffic(TrafficData data);

  void recordEvent(String name, Map<String, String>? properties);

  void recordError(String reason, String? stackTrace, String? place);

  void recordSpan(SpanData data);

  void recordSpanDuration(String name, int durationNanos, Map<String, String>? attributes);

  void recordFeatureFlag(
    String key,
    String value,
    String? source,
    String? type,
    Map<String, String>? metadata,
  );

  void redactHeaders(List<String> headerNames);

  void setDefaultHeaderRedactionEnabled(bool enabled);
}
