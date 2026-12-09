package io.github.yashkasera.alohomora.common

enum class StackLineKind { HEADER, APP_FRAME, FRAMEWORK_FRAME, OTHER }

data class StackLine(val text: String, val kind: StackLineKind)

private val FrameworkPrefixes = listOf(
    "java.", "javax.", "jdk.", "sun.", "kotlin.", "kotlinx.", "android.", "androidx.",
    "com.android.", "dalvik.", "libcore.", "com.google.android.", "okhttp3.", "okio.",
    "retrofit2.", "io.ktor.", "org.koin.", "org.jetbrains.", "platform.", "io.github.yashkasera.alohomora.",
)

/**
 * Splits a stack trace into lines and marks which frames belong to the app, so the consoles can
 * dim framework frames. The library's own frames count as framework: they are never the bug.
 */
fun String.stackLines(): List<StackLine> =
    lines().filter { it.isNotBlank() }.mapIndexed { index, raw ->
        val text = raw.trim()
        val kind = when {
            text.startsWith("at ") -> frameKind(text.removePrefix("at ").trimStart())
            text.startsWith("Caused by:") || text.startsWith("Suppressed:") -> StackLineKind.HEADER
            index == 0 -> StackLineKind.HEADER
            else -> StackLineKind.OTHER
        }
        StackLine(text, kind)
    }

// Kotlin/Native frames read "0 MyApp 0x1f kfun:com.example.Foo#bar(){}"; the symbol follows kfun:.
private fun frameKind(frame: String): StackLineKind {
    val symbol = frame.substringAfter("kfun:", missingDelimiterValue = frame)
    return if (FrameworkPrefixes.any { symbol.startsWith(it) }) {
        StackLineKind.FRAMEWORK_FRAME
    } else {
        StackLineKind.APP_FRAME
    }
}

/** "1 trace", "3 traces". Count subtitles go through this so none reads "1 TRACES". */
fun countLabel(count: Number, singular: String, plural: String = singular + "s"): String =
    "$count ${if (count.toLong() == 1L) singular else plural}"
