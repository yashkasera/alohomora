package io.github.yashkasera.alohomora.desktop.domain.model

// Android uses adb even with a session: Android 10+ blocks a backgrounded app from starting an
// activity, so asking the device to open it would fail silently.
enum class DeepLinkRoute {
    /** adb only, history in the desktop's own file: no Alohomora session that keeps one. */
    ADB,

    /** adb fires, then the device records it in the app's history. */
    ADB_THEN_RECORD,

    /** The device opens it itself and reports back: iOS, where there is no adb. */
    DEVICE,

    /** iOS without an Alohomora session: nothing on the desktop can reach the device. */
    UNAVAILABLE,
    ;

    companion object {
        fun of(platform: DevicePlatform?, deviceKeepsHistory: Boolean): DeepLinkRoute = when {
            platform == null || platform == DevicePlatform.ANDROID ->
                if (deviceKeepsHistory) ADB_THEN_RECORD else ADB
            deviceKeepsHistory -> DEVICE
            else -> UNAVAILABLE
        }
    }
}
