import 'package:alohomora_flutter/alohomora_flutter.dart';
import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();

  // Start Alohomora and the DevTools server. Deferential: if a native host
  // already started it (add-to-app), this reports alreadyRunning and no second
  // server is bound. Inert in release/profile builds.
  final result = await AlohomoraFlutter.start();
  debugPrint('[example] Alohomora start: $result');

  // Route Dart errors into the Errors console.
  FlutterError.onError = (details) {
    AlohomoraFlutter.recordException(details.exception, details.stack,
        place: 'FlutterError.onError');
    FlutterError.presentError(details);
  };

  runApp(const ExampleApp());
}

class ExampleApp extends StatelessWidget {
  const ExampleApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Alohomora Flutter Example',
      theme: ThemeData(colorSchemeSeed: Colors.indigo, useMaterial3: true),
      home: const HomePage(),
    );
  }
}

class HomePage extends StatefulWidget {
  const HomePage({super.key});

  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  // dio with the capture interceptor attached last, so it sees the final request.
  final Dio _dio = Dio()..interceptors.add(AlohomoraDioInterceptor());

  // package:http requests captured by wrapping the client.
  final http.Client _http = AlohomoraHttpClient();

  String _status = 'Ready';

  void _set(String message) => setState(() => _status = message);

  Future<void> _dioGet() async {
    _set('dio GET …');
    try {
      final res =
          await _dio.get<dynamic>('https://jsonplaceholder.typicode.com/posts/1');
      _set('dio GET ${res.statusCode}');
    } catch (e) {
      _set('dio error: $e');
    }
  }

  Future<void> _httpGet() async {
    _set('http GET …');
    try {
      final res =
          await _http.get(Uri.parse('https://jsonplaceholder.typicode.com/todos/1'));
      _set('http GET ${res.statusCode}');
    } catch (e) {
      _set('http error: $e');
    }
  }

  Future<void> _recordSpan() async {
    final now = DateTime.now().microsecondsSinceEpoch * 1000; // → nanos
    await AlohomoraFlutter.recordSpanDuration('example.work', 2500000,
        attributes: {'kind': 'demo'});
    await AlohomoraFlutter.recordSpan(
      traceId: 'a1b2c3d4e5f6a7b8c9d0e1f2a3b4c5d6',
      spanId: '1122334455667788',
      name: 'example.trace.root',
      startEpochNanos: now - 5000000,
      endEpochNanos: now,
      attributes: {'demo': 'true'},
    );
    _set('Recorded spans');
  }

  Future<void> _recordEventAndError() async {
    await AlohomoraFlutter.recordEvent('button_tapped', properties: {'screen': 'home'});
    await AlohomoraFlutter.recordError('DemoError: something recoverable',
        place: 'HomePage._recordEventAndError');
    _set('Recorded event + error');
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Alohomora Flutter')),
      body: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Text('Status: $_status'),
            const SizedBox(height: 16),
            FilledButton(onPressed: _dioGet, child: const Text('dio GET')),
            FilledButton(onPressed: _httpGet, child: const Text('http GET')),
            FilledButton(onPressed: _recordSpan, child: const Text('Record spans')),
            FilledButton(
                onPressed: _recordEventAndError,
                child: const Text('Record event + error')),
            const Divider(height: 32),
            OutlinedButton(
              onPressed: AlohomoraFlutter.openConsole,
              child: const Text('Open in-app console'),
            ),
          ],
        ),
      ),
    );
  }

  @override
  void dispose() {
    _http.close();
    _dio.close();
    super.dispose();
  }
}
