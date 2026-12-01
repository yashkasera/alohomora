import 'package:alohomora_flutter/alohomora_flutter.dart';
import 'package:alohomora_flutter/src/messages.g.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter_test/flutter_test.dart';

import 'test_api.g.dart';

/// A fake host that records every call and returns configurable values, wired in
/// through the Pigeon-generated [TestAlohomoraHostApi] harness so the real
/// [AlohomoraHostApi] the facade uses is routed here.
class _FakeHost extends TestAlohomoraHostApi {
  final List<String> calls = [];
  bool serverRunning = false;
  bool startResult = true;
  TrafficData? lastTraffic;
  List<String>? lastRedacted;
  int? lastStartPort;

  @override
  void initialize() => calls.add('initialize');

  @override
  bool isInitialized() {
    calls.add('isInitialized');
    return true;
  }

  @override
  bool isDevToolsServerRunning() {
    calls.add('isDevToolsServerRunning');
    return serverRunning;
  }

  @override
  bool startDevToolsServer(int port) {
    calls.add('startDevToolsServer');
    lastStartPort = port;
    return startResult;
  }

  @override
  void stopDevToolsServer() => calls.add('stopDevToolsServer');

  @override
  void openConsole() => calls.add('openConsole');

  @override
  void recordTraffic(TrafficData data) {
    calls.add('recordTraffic');
    lastTraffic = data;
  }

  @override
  void recordEvent(String name, Map<String, String>? properties) =>
      calls.add('recordEvent');

  @override
  void recordError(String reason, String? stackTrace, String? place) =>
      calls.add('recordError');

  @override
  void recordSpan(SpanData data) => calls.add('recordSpan');

  @override
  void recordSpanDuration(
          String name, int durationNanos, Map<String, String>? attributes) =>
      calls.add('recordSpanDuration');

  @override
  void recordFeatureFlag(String key, String value, String? source, String? type,
          Map<String, String>? metadata) =>
      calls.add('recordFeatureFlag');

  @override
  void redactHeaders(List<String> headerNames) {
    calls.add('redactHeaders');
    lastRedacted = headerNames;
  }

  bool? lastDefaultRedaction;

  @override
  void setDefaultHeaderRedactionEnabled(bool enabled) {
    calls.add('setDefaultHeaderRedactionEnabled');
    lastDefaultRedaction = enabled;
  }
}

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  late _FakeHost host;

  setUp(() {
    host = _FakeHost();
    TestAlohomoraHostApi.setUp(host);
  });

  tearDown(() {
    TestAlohomoraHostApi.setUp(null);
  });

  test('bridge is active in debug', () {
    expect(AlohomoraFlutter.isActive, kDebugMode);
  });

  test('start defers to an already-running server', () async {
    host.serverRunning = true;
    final result = await AlohomoraFlutter.start();
    expect(result, AlohomoraStartResult.alreadyRunning);
    expect(host.calls, containsAll(['initialize', 'isDevToolsServerRunning']));
    // Deferral means no start attempt is made.
    expect(host.calls.contains('startDevToolsServer'), isFalse);
  });

  test('start binds when no server is running', () async {
    host.serverRunning = false;
    host.startResult = true;
    final result = await AlohomoraFlutter.start(port: 12345);
    expect(result, AlohomoraStartResult.started);
    expect(host.lastStartPort, 12345);
  });

  test('start reports failure when the native side cannot bind', () async {
    host.serverRunning = false;
    host.startResult = false;
    expect(await AlohomoraFlutter.start(), AlohomoraStartResult.failed);
  });

  test('recordTraffic forwards a typed payload', () async {
    await AlohomoraFlutter.recordTraffic(
      method: 'GET',
      url: 'https://example.com/x?y=1',
      status: 200,
      requestHeaders: {
        'accept': ['application/json'],
      },
      time: 1000,
      duration: 42,
    );
    expect(host.lastTraffic, isNotNull);
    expect(host.lastTraffic!.method, 'GET');
    expect(host.lastTraffic!.status, 200);
    // Only assert the map's structure: reading a nested List<String> value here would trigger
    // Pigeon's lazy element cast, which throws on Dart-side *decode* (a test-only path — in
    // production Kotlin/Swift decode these, where the cast is unchecked/bridged and succeeds).
    expect(host.lastTraffic!.requestHeaders, isNotNull);
    expect(host.lastTraffic!.requestHeaders!.keys, contains('accept'));
  });

  test('redactHeaders forwards the list', () async {
    await AlohomoraFlutter.redactHeaders(['authorization', 'cookie']);
    expect(host.lastRedacted, ['authorization', 'cookie']);
  });

  test('setDefaultHeaderRedactionEnabled forwards the flag', () async {
    await AlohomoraFlutter.setDefaultHeaderRedactionEnabled(false);
    expect(host.lastDefaultRedaction, false);
  });
}
