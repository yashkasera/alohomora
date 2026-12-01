import 'dart:convert';
import 'dart:typed_data';

/// Matches the native interceptors' 1M-char body cap. A capture must never keep
/// an unbounded body in memory or push one over the wire.
const int kMaxBodyChars = 1000000;

/// Best-effort stringification of a request/response body for capture. Returns
/// null for an absent body and a short placeholder for binary payloads, which
/// the console renders rather than dumping raw bytes.
String? stringifyBody(Object? body, {int maxChars = kMaxBodyChars}) {
  if (body == null) return null;
  String text;
  if (body is String) {
    text = body;
  } else if (body is List<int> || body is Uint8List) {
    return '[binary ${(body as List<int>).length} bytes]';
  } else if (body is Map || body is List) {
    try {
      text = jsonEncode(body);
    } catch (_) {
      text = body.toString();
    }
  } else {
    text = body.toString();
  }
  if (text.length > maxChars) {
    return '${text.substring(0, maxChars)}… [truncated ${text.length - maxChars} chars]';
  }
  return text;
}

/// Normalizes a header map to the `Map<String, List<String>>` shape the native
/// `recordTraffic` expects. Accepts single-value or multi-value entries.
Map<String, List<String>> normalizeHeaders(Map<String, dynamic> headers) {
  final result = <String, List<String>>{};
  headers.forEach((key, value) {
    if (value is List) {
      result[key] = value.map((v) => v.toString()).toList();
    } else if (value != null) {
      result[key] = [value.toString()];
    }
  });
  return result;
}
