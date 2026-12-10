package io.github.yashkasera.alohomora.deeplink

import io.github.yashkasera.alohomora.common.deeplink.DeepLinkDef
import io.github.yashkasera.alohomora.common.deeplink.DeepLinkOrigin
import io.github.yashkasera.alohomora.common.deeplink.DeepLinkVisit
import io.github.yashkasera.alohomora.common.deeplink.deepLinkProblem
import io.github.yashkasera.alohomora.data.datasource.local.DeepLinkDao
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// The device owns the history (one per app); the desktop owns the catalog and pushes it here.
// Neither side merges the other's copy, so deletes stick and nothing echoes back and forth.
internal class DeepLinkStore(
    private val dao: DeepLinkDao,
    private val opener: DeepLinkOpener,
) {
    val history: Flow<List<DeepLinkVisit>> = dao.observeLatest(MAX_ENTRIES)

    private val _catalog = MutableStateFlow<List<DeepLinkDef>>(emptyList())
    val catalog: StateFlow<List<DeepLinkDef>> = _catalog.asStateFlow()

    suspend fun latest(): List<DeepLinkVisit> = dao.getLatest(MAX_ENTRIES)

    /** Opens [url] on this device and records it, failure included. Returns the error, if any. */
    suspend fun open(url: String, origin: String = DeepLinkOrigin.PHONE): String? {
        val trimmed = url.trim()
        // A link that is not one never reached the OS, so it is not history; an unhandled one is.
        deepLinkProblem(trimmed)?.let { return it }
        val error = opener.open(trimmed)
        record(trimmed, origin, error)
        return error
    }

    suspend fun record(url: String, origin: String, error: String? = null) {
        dao.upsert(
            DeepLinkVisit(
                url = url.trim(),
                openedAtMillis = Clock.System.now().toEpochMilliseconds(),
                origin = origin,
                error = error,
            ),
        )
        dao.trimTo(MAX_ENTRIES)
    }

    suspend fun remove(url: String?) {
        if (url == null) dao.clear() else dao.delete(url)
    }

    fun setCatalog(catalog: List<DeepLinkDef>) {
        _catalog.value = catalog
    }

    companion object {
        const val MAX_ENTRIES = 50
    }
}
