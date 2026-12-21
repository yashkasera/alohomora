// swift-tools-version: 5.9
// Flutter Swift Package Manager plugin for Alohomora.
//
// Requires SPM support enabled in the consuming app
// (`flutter config --enable-swift-package-manager`, Flutter >= 3.24) and iOS 15+,
// which is AlohomoraKit's floor. The AlohomoraKit XCFramework is declared as a
// self-contained binaryTarget rather than a cross-package product so the plugin
// resolves with no assumptions about the upstream package's SPM identity.
//
// If your Flutter version's generated plugin template differs, reconcile this
// manifest with the one `flutter create` produces for your toolchain.
import Foundation
import PackageDescription

// A locally built AlohomoraKit.xcframework placed next to this manifest (gitignored)
// wins over the release download — how to build against an unreleased library
// without editing this file. See README "Building before release".
let localKitPath = URL(fileURLWithPath: #filePath)
    .deletingLastPathComponent()
    .appendingPathComponent("AlohomoraKit.xcframework")
    .path

// url + checksum are stamped by `./gradlew syncVersions` (the GitHub release
// workflow passes the freshly built XCFramework's checksum). The plugin needs
// the release carrying the
// Flutter-support core additions (openConsole, isInitialized,
// isDevToolsServerRunning): v1.5.0 or later. Until that release exists the
// checksum is a placeholder and remote resolution fails by design.
let alohomoraKit: Target = FileManager.default.fileExists(atPath: localKitPath)
    ? .binaryTarget(name: "AlohomoraKit", path: "AlohomoraKit.xcframework")
    : .binaryTarget(
        name: "AlohomoraKit",
        url: "https://github.com/yashkasera/Alohomora/releases/download/v1.6.0/AlohomoraKit.xcframework.zip",
        checksum: "4a679e55be815394132a4b03491bcf06ab2b33a3b22e3bf37997857de4a84297"
    )

let package = Package(
    name: "alohomora_flutter",
    platforms: [
        .iOS(.v15)
    ],
    products: [
        .library(name: "alohomora-flutter", targets: ["alohomora_flutter"])
    ],
    targets: [
        .target(
            name: "alohomora_flutter",
            // No per-configuration gate here on purpose: Xcode builds package targets
            // with *debug* settings under custom configuration names (Release-prod,
            // Profile-dev, …), so `.when(configuration: .debug)` cannot tell a flavored
            // app's release build apart. Removing AlohomoraKit from release is done by
            // the host app, keyed on its own configurations — README "Removing
            // AlohomoraKit from release".
            dependencies: ["AlohomoraKit"]
        ),
        alohomoraKit,
    ]
)
