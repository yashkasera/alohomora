import 'dart:convert';

import 'package:http/http.dart' as http;

import 'alohomora_flutter_base.dart';
import 'capture_util.dart';

/// A `package:http` client wrapper that forwards each request/response to
/// Alohomora.
///
/// Drop it in place of `http.Client()`:
/// ```dart
/// final client = AlohomoraHttpClient();
/// final res = await client.get(Uri.parse('https://example.com'));
/// ```
///
/// To read the response body for capture the wrapper buffers the stream fully,
/// then re-emits it — so a caller sees identical bytes. Capture is guarded and
/// never fails the request.
class AlohomoraHttpClient extends http.BaseClient {
  AlohomoraHttpClient({http.Client? inner, this.maxBodyChars = kMaxBodyChars})
      : _inner = inner ?? http.Client();

  final http.Client _inner;
  final int maxBodyChars;

  @override
  Future<http.StreamedResponse> send(http.BaseRequest request) async {
    if (!AlohomoraFlutter.isActive) return _inner.send(request);

    final start = DateTime.now().millisecondsSinceEpoch;
    final response = await _inner.send(request);

    // Buffer so the body can be captured, then hand the caller an identical
    // stream. Debug-only cost; the native interceptors do the same truncation.
    final bytes = await response.stream.toBytes();
    final now = DateTime.now().millisecondsSinceEpoch;
    _capture(request, response, bytes, start, now);

    return http.StreamedResponse(
      Stream.value(bytes),
      response.statusCode,
      contentLength: response.contentLength,
      request: response.request,
      headers: response.headers,
      isRedirect: response.isRedirect,
      persistentConnection: response.persistentConnection,
      reasonPhrase: response.reasonPhrase,
    );
  }

  void _capture(
    http.BaseRequest request,
    http.StreamedResponse response,
    List<int> responseBytes,
    int startMillis,
    int endMillis,
  ) {
    try {
      final uri = request.url;
      AlohomoraFlutter.recordTraffic(
        method: request.method,
        url: uri.toString(),
        scheme: uri.scheme,
        host: uri.host,
        path: uri.path,
        query: uri.query.isEmpty ? null : uri.query,
        status: response.statusCode,
        message: response.reasonPhrase,
        requestHeaders: normalizeHeaders(request.headers),
        responseHeaders: normalizeHeaders(response.headers),
        requestBody: _requestBody(request),
        responseBody: stringifyBody(_decode(responseBytes), maxChars: maxBodyChars),
        requestContentType: request.headers['content-type'],
        responseContentType: response.headers['content-type'],
        requestSize: request.contentLength,
        responseSize: response.contentLength ?? responseBytes.length,
        time: startMillis,
        duration: endMillis - startMillis,
      );
    } catch (_) {
      // Never surface a capture failure to the caller.
    }
  }

  String? _requestBody(http.BaseRequest request) {
    if (request is http.Request) return request.body.isEmpty ? null : request.body;
    return null; // MultipartRequest / StreamedRequest bodies are not readable here.
  }

  String _decode(List<int> bytes) {
    try {
      return utf8.decode(bytes);
    } catch (_) {
      return '[binary ${bytes.length} bytes]';
    }
  }

  @override
  void close() {
    _inner.close();
    super.close();
  }
}
