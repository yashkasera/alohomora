package io.github.yashkasera.alohomora.common.deeplink

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

// One row per URL: opening it again moves it to the top rather than adding a duplicate.
// `origin` is a String, not an enum, so a value from a newer peer still decodes.
@Entity
@Serializable
data class DeepLinkVisit(
    @PrimaryKey
    val url: String,
    val openedAtMillis: Long,
    val origin: String = DeepLinkOrigin.PHONE,
    val error: String? = null,
)

object DeepLinkOrigin {
    const val PHONE = "phone"
    const val DESKTOP = "desktop"
    const val AGENT = "agent"
}

fun deepLinkOriginLabel(origin: String): String = when (origin) {
    DeepLinkOrigin.PHONE -> "from phone"
    DeepLinkOrigin.DESKTOP -> "from desktop"
    DeepLinkOrigin.AGENT -> "from agent"
    else -> "from $origin"
}

fun deepLinkProblem(url: String): String? = when {
    url.isBlank() -> "Enter a deep link"
    ':' !in url -> "Include a scheme, e.g. app://path"
    url.any { it.isWhitespace() } -> "A link cannot contain spaces"
    else -> null
}
