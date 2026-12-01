# Changelog

## 1.5.0

Initial release. Requires Alohomora 1.5.0 (the release carrying the
Flutter-support core additions). Versioned in lockstep with the library.

- Bridge Dart to the native Alohomora singleton: `start`/`stop`, `openConsole`,
  `recordTraffic`, `recordEvent`, `recordError`, `recordSpan`,
  `recordSpanDuration`, `recordFeatureFlag`, `redactHeaders`,
  `setDefaultHeaderRedactionEnabled`.
- `start()` is deferential — if a native host already runs the DevTools server
  (add-to-app), it reports `alreadyRunning` instead of binding a second one.
- `AlohomoraDioInterceptor` and `AlohomoraHttpClient` capture Dart HTTP traffic.
- Inert in release/profile builds (gated on `kDebugMode`).
- Android via `debugImplementation`/`releaseImplementation` (full / no-op).
- iOS via Flutter Swift Package Manager against the `AlohomoraKit` XCFramework.
- Type-safe host bridge generated with Pigeon (`pigeons/alohomora_api.dart`).
