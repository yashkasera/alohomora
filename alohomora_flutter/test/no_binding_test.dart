import 'package:alohomora_flutter/alohomora_flutter.dart';
import 'package:flutter_test/flutter_test.dart';

/// Deliberately never initializes a binding: this is a host app's plain unit
/// test, or a background isolate. Reaching the platform channel then throws a
/// FlutterError rather than a PlatformException, and the bridge must still
/// swallow it — the dio interceptor fires these calls unawaited, so an escape
/// fails the host's test (or crashes its isolate), not ours.
void main() {
  test('record calls complete without a binding', () async {
    await expectLater(
      AlohomoraFlutter.recordTraffic(method: 'GET', url: 'https://x.test/'),
      completes,
    );
    await expectLater(AlohomoraFlutter.recordEvent('e'), completes);
  });

  test('start reports failure without a binding instead of throwing', () async {
    expect(await AlohomoraFlutter.start(), AlohomoraStartResult.failed);
  });

  test('queries fall back without a binding', () async {
    expect(await AlohomoraFlutter.isServerRunning(), isFalse);
  });
}
