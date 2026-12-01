import 'package:dio/dio.dart';

import 'alohomora_flutter_base.dart';
import 'capture_util.dart';

/// A `dio` interceptor that forwards each request/response to Alohomora.
///
/// Attach it to your `Dio` and captured traffic appears in the console:
/// ```dart
/// final dio = Dio()..interceptors.add(AlohomoraDioInterceptor());
/// ```
///
/// Capture is fire-and-forget and fully guarded: it never alters, delays, or
/// fails a request. Add it last so it observes the final, fully-built request
/// (after auth/signing interceptors have run).
class AlohomoraDioInterceptor extends Interceptor {
  AlohomoraDioInterceptor({this.maxBodyChars = kMaxBodyChars});

  final int maxBodyChars;

  static const String _startKey = 'alohomora_start_millis';

  @override
  void onRequest(RequestOptions options, RequestInterceptorHandler handler) {
    options.extra[_startKey] = DateTime.now().millisecondsSinceEpoch;
    handler.next(options);
  }

  @override
  void onResponse(Response response, ResponseInterceptorHandler handler) {
    _capture(response.requestOptions, response, null);
    handler.next(response);
  }

  @override
  void onError(DioException err, ErrorInterceptorHandler handler) {
    _capture(err.requestOptions, err.response, err);
    handler.next(err);
  }

  void _capture(RequestOptions req, Response? res, DioException? err) {
    if (!AlohomoraFlutter.isActive) return;
    try {
      final start = req.extra[_startKey] as int?;
      final now = DateTime.now().millisecondsSinceEpoch;
      final uri = req.uri;
      AlohomoraFlutter.recordTraffic(
        method: req.method,
        url: uri.toString(),
        scheme: uri.scheme,
        host: uri.host,
        path: uri.path,
        query: uri.query.isEmpty ? null : uri.query,
        status: res?.statusCode,
        message: err?.message ?? res?.statusMessage,
        requestHeaders: normalizeHeaders(req.headers),
        responseHeaders:
            res == null ? null : normalizeHeaders(res.headers.map),
        requestBody: stringifyBody(req.data, maxChars: maxBodyChars),
        responseBody: stringifyBody(res?.data, maxChars: maxBodyChars),
        requestContentType: _contentType(req.headers),
        responseContentType: res?.headers.value('content-type'),
        time: start ?? now,
        duration: start == null ? null : now - start,
      );
    } catch (_) {
      // A capture failure must never surface to the caller.
    }
  }

  String? _contentType(Map<String, dynamic> headers) {
    final value = headers['content-type'] ?? headers['Content-Type'];
    if (value is List) return value.isEmpty ? null : value.first.toString();
    return value?.toString();
  }
}
