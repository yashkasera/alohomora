/// Outcome of [AlohomoraFlutter.start].
enum AlohomoraStartResult {
  /// This call brought the DevTools server up.
  started,

  /// A server was already running — typically a native host in an add-to-app
  /// build that integrated Alohomora before the Flutter engine attached. The
  /// plugin deferred to it rather than racing to bind a second listener.
  alreadyRunning,

  /// The plugin is inert (release/profile build). Nothing was started and no
  /// data is forwarded. See [AlohomoraFlutter.isActive].
  disabled,

  /// A start was attempted but the native side reported failure — for example
  /// the port was taken by a non-Alohomora process, or the build is not
  /// debuggable. Inspect device logs (`[Alohomora]` lines) for the reason.
  failed,
}
