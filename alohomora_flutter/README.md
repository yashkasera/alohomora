# alohomora_flutter

Flutter bridge for [Alohomora](https://github.com/yashkasera/Alohomora) — a
developer observability and debugging toolkit. Stream network traffic,
distributed traces, events, and errors from a **debug** Flutter app to the
Alohomora desktop console in real time.

The plugin is a thin bridge to the native `Alohomora` library (the same one
native Android/iOS apps use). Because Flutter networking lives in Dart and never
passes through the OkHttp/Ktor/NSURLSession interceptors the native library
hooks, HTTP capture is bridged explicitly through the interceptors below.

## Requirements

- **Alohomora ≥ 1.5.0** — the release carrying the core additions this plugin
  calls (`openConsole`, `isInitialized`, `isDevToolsServerRunning`). 1.4.0 and
  earlier fail to compile the native bridge. See
  [Building before release](#building-before-release) if 1.5.0 is not published yet.
- **Android:** minSdk 24+ and compileSdk 36. The app's Kotlin Gradle plugin must
  read Kotlin 2.4 metadata, so **2.4.x or newer** (Alohomora is built with 2.4.10);
  bump `org.jetbrains.kotlin.android` in `android/settings.gradle.kts` if the
  Flutter default is older. On AGP 9 keep the Flutter template's
  `android.builtInKotlin=false`: the plugin applies `kotlin.android` itself.
- **iOS:** 15+, and **Swift Package Manager for Flutter must be enabled** on the
  app: `flutter config --enable-swift-package-manager` (Flutter ≥ 3.24). Note the
  plugin is SPM-only, so **even Android builds fail until SPM is enabled** while
  this plugin is a dependency.
- Reaching the device from the desktop console uses `adb forward` (Android) or
  the desktop app's device tunnel (iOS), exactly as for native apps.

## Install

```yaml
dependencies:
  alohomora_flutter: ^1.5.0
```

The plugin version is the Alohomora library version it targets: the Android
build pins `io.github.yashkasera:alohomora:<pubspec version>`, and
`ios/alohomora_flutter/Package.swift` pins the matching XCFramework.

## Quick start

```dart
import 'package:alohomora_flutter/alohomora_flutter.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();

  // Initializes Alohomora (iOS) and starts the DevTools server. Deferential and
  // idempotent — safe to call once at startup. Inert outside debug builds.
  final result = await AlohomoraFlutter.start();
  debugPrint('Alohomora: $result'); // started | alreadyRunning | disabled | failed

  runApp(const MyApp());
}
```

## Capturing HTTP traffic

Flutter's HTTP does not reach the native interceptors, so attach one of the
shipped Dart interceptors. Both are fire-and-forget and never alter, delay, or
fail a request.

**dio** — add the interceptor last, so it observes the final (signed) request:

```dart
final dio = Dio()..interceptors.add(AlohomoraDioInterceptor());
```

**package:http** — send through the wrapping client:

```dart
final client = AlohomoraHttpClient();
final res = await client.get(Uri.parse('https://example.com'));
```

For any other client, call `AlohomoraFlutter.recordTraffic(...)` directly.

## Recording traces, events, errors

```dart
// A standalone timed span.
await AlohomoraFlutter.recordSpanDuration('load_profile', durationNanos);

// A span that is part of a trace (W3C ids, epoch NANOSECONDS).
await AlohomoraFlutter.recordSpan(
  traceId: traceId, spanId: spanId, name: 'db.query',
  startEpochNanos: start, endEpochNanos: end,
);

await AlohomoraFlutter.recordEvent('checkout_started', properties: {'cart': '3'});
await AlohomoraFlutter.recordError('ParseError: bad json', place: 'Api.decode');

// Route uncaught Flutter errors into the Errors console:
FlutterError.onError = (d) {
  AlohomoraFlutter.recordException(d.exception, d.stack);
  FlutterError.presentError(d);
};

// Hide app-specific secret headers before capture (case-insensitive). Each call
// replaces the previous list; [] clears it.
await AlohomoraFlutter.redactHeaders(['x-session-token']);
```

### Header redaction

Values are replaced with `[REDACTED]` on the device at capture time, so they
never reach the database, the desktop console, Slack shares or MCP clients.
`authorization`, `proxy-authorization`, `cookie`, `set-cookie` and `x-api-key`
are redacted by default; `redactHeaders` adds to that set.

The defaults switch off only as a group. To see one of them raw (say
`authorization`), turn the defaults off and re-list the rest:

```dart
await AlohomoraFlutter.setDefaultHeaderRedactionEnabled(false);
await AlohomoraFlutter.redactHeaders(
    ['proxy-authorization', 'cookie', 'set-cookie', 'x-api-key']);
```

Both only affect traffic captured afterwards. A replay drops `[REDACTED]`
values and lets the app's own interceptors supply them again.

## Opening the console

Flutter has no shake wiring of its own, so open the in-app console explicitly
(handy on emulators/CI):

```dart
AlohomoraFlutter.openConsole();
```

## How it behaves in production

The plugin is **inert outside debug builds** (`AlohomoraFlutter.isActive` is
`kDebugMode`). Every `record*` call, both interceptors, and `start()` short-circuit
in release/profile — no server, no capture, no channel traffic.

The native library is kept out too, differently per platform:

- **Android:** the plugin links `alohomora` for `debug` and the no-op
  `alohomora-noop` for `release` *and* `profile`, which R8 strips.
- **iOS:** SwiftPM cannot swap a package per configuration, so the AlohomoraKit
  framework is linked and embedded in every build, unused outside debug. Two
  settings in your app remove it from release. See below.

## Removing AlohomoraKit from release (iOS)

Without this a release `.ipa` carries AlohomoraKit (Compose/skiko, tens of MB)
unused. It has to be done in the app, not the plugin: Xcode builds Swift package
targets with debug settings under custom configuration names (`Release-prod`,
`Profile-dev`, …), so the plugin cannot compile its bridge out of a flavored
app's release build.

1. **Weak-link it.** On the Runner target, for every non-Debug configuration
   (Release*, Profile*), add to *Other Linker Flags*:
   ```
   $(inherited) -weak_framework AlohomoraKit
   ```
   Only Runner: an app extension that does not link AlohomoraKit fails to link
   with this flag, so do not put it in a shared `Release.xcconfig`.
2. **Strip it.** Copy [`scripts/strip-alohomora-release.sh`](scripts/strip-alohomora-release.sh)
   into your app (e.g. `ios/scripts/`) and add it as the **last** Run Script phase
   of the Runner target, after Embed Frameworks:
   ```sh
   "${SRCROOT}/scripts/strip-alohomora-release.sh"
   ```

In every configuration not named `Debug*` the script deletes the embedded
framework; Xcode signs the result as usual. Weak linking is what keeps launch
safe: dyld binds the bridge's symbols to null instead of aborting with
"Library not loaded", and nothing calls them because the Dart layer sends
nothing outside `kDebugMode`. The script fails the build if any AlohomoraKit
import is strong (step 1 missing for that configuration), so a binary that
would crash cannot ship. Requires `ENABLE_USER_SCRIPT_SANDBOXING = NO` on the
target (the Flutter template's default), since the phase edits the built bundle.

## Add-to-app / hybrid safety

If a native host already integrated Alohomora and started the DevTools server,
`start()` detects it (`isDevToolsServerRunning`) and returns `alreadyRunning`
instead of racing to bind a second listener. Your `record*` calls flow into the
same shared singleton. `Alohomora` is one per process, so there is never more
than one server regardless of how many Flutter engines attach.

## Optional: Config and Git History consoles

These two consoles need build-time metadata the native library generates. It is
optional — everything else works without it.

- **Android:** apply the `alohomora-gradle-plugin` in `android/app/build.gradle`.
- **iOS:** add `scripts/alohomora-build-info.sh` (from the Alohomora repo) as a
  Runner "Run Script" phase.

Without either, `Config`/`Git History` are simply empty.

## Not in this version

`start()`/ingestion only. Traffic **replay** and **custom console screens** are
not bridged yet — a Dart-supplied replay client or a Compose screen cannot cross
the channel cleanly. Track these for a later release.

## Building before release

While Alohomora 1.5.0 is unpublished, build against a local copy of the library.

**Android** — publish the library to Maven Local, then point the plugin at it:

```bash
# From the Alohomora repo root. alohomora.version in gradle.properties already
# matches the plugin's pubspec version. Signing only applies when a GPG key is
# configured, so no key is needed for a local publish.
./gradlew \
  :alohomora-core:publishAndroidPublicationToMavenLocal \
  :alohomora-core:publishKotlinMultiplatformPublicationToMavenLocal \
  :alohomora:publishAndroidPublicationToMavenLocal \
  :alohomora:publishKotlinMultiplatformPublicationToMavenLocal \
  :alohomora-noop:publishAndroidPublicationToMavenLocal \
  :alohomora-noop:publishKotlinMultiplatformPublicationToMavenLocal \
  :alohomora-common:publishAndroidPublicationToMavenLocal \
  :alohomora-common:publishKotlinMultiplatformPublicationToMavenLocal \
  :alohomora-ui:publishAndroidPublicationToMavenLocal \
  :alohomora-ui:publishKotlinMultiplatformPublicationToMavenLocal
```

Then add `mavenLocal()` to the repositories in `android/build.gradle.kts` (the
pins follow `pubspec.yaml`, already `1.5.0`). Remove it again before publishing.

**iOS** — build the XCFramework and drop it next to the plugin's manifest; when
`ios/alohomora_flutter/AlohomoraKit.xcframework` exists (gitignored),
`Package.swift` uses it in place of the release download:

```bash
./gradlew :alohomora:assembleAlohomoraKitDebugXCFramework
ditto alohomora/build/XCFrameworks/debug/AlohomoraKit.xcframework \
  alohomora_flutter/ios/alohomora_flutter/AlohomoraKit.xcframework
```

Delete it to go back to the release artifact.

## Running the example

```bash
cd example
flutter create . --platforms=android,ios   # regenerate platform runners once
flutter run
```

The platform runner projects (`example/android`, `example/ios`) are not checked
in; `flutter create .` scaffolds them against the committed `pubspec.yaml` and
`lib/main.dart`.

## The bridge (maintainers)

The Dart↔native bridge is type-safe, generated by [Pigeon](https://pub.dev/packages/pigeon) from
`pigeons/alohomora_api.dart`. The generated files are **committed**
(`lib/src/messages.g.dart`, `android/.../Messages.g.kt`, `ios/.../Messages.g.swift`,
`test/test_api.g.dart`). After editing the schema, regenerate:

```bash
dart run pigeon --input pigeons/alohomora_api.dart
```

The native plugin classes implement the generated `AlohomoraHostApi`; the only hand-written
boundary left is boxing into the KMP framework's `Kotlin*` number types and the `redactHeaders`
vararg on iOS, which is the native↔AlohomoraKit call Pigeon does not cover.

## Publishing (maintainers)

Versioning is unified: `alohomora.version` in the repo's `gradle.properties` is the single source
of truth for the SDK, Gradle plugin, desktop app, and this plugin. `./gradlew syncVersions` writes it
into `pubspec.yaml` and `ios/.../Package.swift`; the Android build reads its Maven pins from
`pubspec.yaml`, so it needs no stamping. The release workflow runs `syncVersions` with the freshly
built XCFramework checksum and commits the result onto the release tag.

**One-time pub.dev setup** (cannot be automated):

1. Cut the library release first (the `Release` workflow) so `io.github.yashkasera:alohomora:<v>` and
   the `v<v>` XCFramework exist for consumers.
2. From a machine logged into pub.dev, claim the package name with a manual first publish:
   ```bash
   cd alohomora_flutter && flutter pub publish
   ```
3. On the package's pub.dev **Admin → Automated publishing** page, enable publishing from GitHub
   Actions: repository `yashkasera/Alohomora`, tag pattern `v{{version}}`.

After that, every release auto-publishes: `release.yml` pushes the `v<version>` tag, which triggers
[`publish-flutter.yml`](../.github/workflows/publish-flutter.yml). It authenticates via OIDC (no
stored token) and runs `flutter pub publish`. The first `v1.5.0` tag's auto-publish will no-op or
fail until step 3 is done — expected.

## License

Apache-2.0. See the [repository LICENSE](https://github.com/yashkasera/Alohomora/blob/main/LICENSE).
