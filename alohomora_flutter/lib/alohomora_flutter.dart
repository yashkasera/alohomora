/// Flutter bridge for the Alohomora debugging library.
///
/// Bridges Dart to the native `Alohomora` singleton so a Flutter app streams
/// traffic, traces, events, and errors to the Alohomora desktop console exactly
/// like a native Android/iOS app does.
///
/// Flutter's networking lives in Dart and never passes through the OkHttp/Ktor/
/// NSURLSession interceptors the native library hooks, so capture is bridged
/// explicitly: attach [AlohomoraDioInterceptor] to a `Dio`, or send requests
/// through [AlohomoraHttpClient], and each forwards to `recordTraffic` natively.
library;

export 'src/alohomora_flutter_base.dart';
export 'src/dio_interceptor.dart';
export 'src/http_client.dart';
export 'src/models.dart';
