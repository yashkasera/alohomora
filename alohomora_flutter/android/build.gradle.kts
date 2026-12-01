import com.android.build.api.dsl.LibraryExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

// A Flutter plugin's Android module must be self-contained: when consumed, the host app declares
// `com.android.application` + `kotlin.android` but NOT `com.android.library`, and a subproject may
// not redeclare a plugin version. So AGP + Kotlin come from this buildscript classpath and are
// applied imperatively — the reason a `plugins {}` block can't be used here.
group = "io.github.yashkasera.alohomora_flutter"

// The plugin is versioned in lockstep with the native library, and pubspec.yaml is the one file every
// release must stamp anyway (pub.dev reads it). Reading it here means no release job has to rewrite
// this script. `../pubspec.yaml` resolves both in the repo and in a consumer's pub cache or git
// checkout, where Flutter includes this directory as the plugin's Android project. A `+build` suffix
// is dropped: it is pub metadata, not part of the Maven coordinate.
val alohomoraVersion: String = file("../pubspec.yaml").readLines()
    .first { it.startsWith("version:") }
    .substringAfter(":").trim().substringBefore("+")
version = alohomoraVersion

buildscript {
    val kotlinVersion = "2.0.21"
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        classpath("com.android.tools.build:gradle:8.5.0")
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:$kotlinVersion")
    }
}

rootProject.allprojects {
    repositories {
        google()
        mavenCentral()
    }
}

apply(plugin = "com.android.library")
apply(plugin = "org.jetbrains.kotlin.android")

// configure<>, not an `android { }` accessor: imperative `apply(...)` above generates no type-safe
// DSL accessors, so the extension is reached by type.
configure<LibraryExtension> {
    namespace = "io.github.yashkasera.alohomora_flutter"
    // Matches :alohomora. A library's compileSdk is a floor for its consumers (AAR metadata check),
    // so a lower value here fails the host build against the library's own dependencies.
    compileSdk = 36

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        // :alohomora's floor; declaring less would only defer the failure to the app's manifest merge.
        minSdk = 24
    }

    // Flutter gives the host app a `profile` build type (a copy of debug, falling back to this
    // module's debug, then release, variant). Without a `profile` type of our own, a profile build
    // would take the debug variant and ship the full library: AndroidX Startup init, the crash
    // handler and shake-to-open in a debuggable, release-performance build. Declaring it lets
    // `profileImplementation` below pin the no-op. maybeCreate, in case a Flutter version starts
    // adding the type to plugin modules itself.
    buildTypes.maybeCreate("profile").initWith(buildTypes.getByName("release"))
}

// jvmTarget via the task's compilerOptions rather than the android `kotlinOptions` accessor, which
// isn't reachable without a `plugins {}` block and is a hard error on newer Kotlin anyway.
tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    // The debug/release split is what keeps Alohomora out of production: the host app's build type
    // propagates to this library module, so a debug build pulls the full library and a release build
    // pulls the zero-overhead no-op mirror (R8 strips it). Uses add(...) because the imperative
    // apply above gives no typed `debugImplementation`/`releaseImplementation` accessors.
    //
    // Requires the release carrying the Flutter-support core additions (isInitialized,
    // isDevToolsServerRunning, openConsole) — the first such release is 1.5.0. Before it is
    // published, publish the library to Maven Local (see README "Building before release").
    add("debugImplementation", "io.github.yashkasera:alohomora:$alohomoraVersion")
    add("releaseImplementation", "io.github.yashkasera:alohomora-noop:$alohomoraVersion")
    add("profileImplementation", "io.github.yashkasera:alohomora-noop:$alohomoraVersion")
}
