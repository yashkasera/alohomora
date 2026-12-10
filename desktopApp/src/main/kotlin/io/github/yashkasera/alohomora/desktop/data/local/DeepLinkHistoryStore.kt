package io.github.yashkasera.alohomora.desktop.data.local

import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class DeepLinkEntry(
    val url: String,
    val timestamp: Long,
    val label: String? = null,
    val error: String? = null,
)

class DeepLinkHistoryStore {

    private val json = Json {
        prettyPrint = true
        prettyPrintIndent = "  "
        ignoreUnknownKeys = true
    }

    private val file: File by lazy {
        val home = System.getProperty("user.home")
        File(home, ".alohomora/deeplink-history.json")
    }

    suspend fun load(): List<DeepLinkEntry> = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext emptyList()
        runCatching {
            json.decodeFromString<List<DeepLinkEntry>>(file.readText())
        }.getOrDefault(emptyList())
    }

    suspend fun add(url: String, label: String? = null): Unit = withContext(Dispatchers.IO) { lock.withLock {
        val entries = load().toMutableList()
        entries.removeAll { it.url == url }
        entries.add(0, DeepLinkEntry(url, System.currentTimeMillis(), label))
        val trimmed = entries.take(MAX_ENTRIES)
        write(trimmed)
    } }

    suspend fun remove(url: String): Unit = withContext(Dispatchers.IO) {
        lock.withLock { write(load().filter { it.url != url }) }
    }

    suspend fun clear(): Unit = withContext(Dispatchers.IO) {
        lock.withLock { if (file.exists()) file.delete() }
    }

    private fun write(entries: List<DeepLinkEntry>) {
        file.parentFile?.mkdirs()
        file.writeTextAtomically(json.encodeToString(entries))
    }

    companion object {
        // Read-modify-write: two windows adding at once each wrote back a list missing the other's entry.
        private val lock = Mutex()
        private const val MAX_ENTRIES = 50
    }
}
