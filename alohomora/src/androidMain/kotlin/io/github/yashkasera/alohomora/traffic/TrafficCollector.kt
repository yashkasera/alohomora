package io.github.yashkasera.alohomora.traffic

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import io.github.yashkasera.alohomora.AlohomoraImpl
import io.github.yashkasera.alohomora.common.TrafficEntry
import io.github.yashkasera.alohomora.data.datasource.local.TrafficDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The collector responsible for collecting data from a [TrafficInterceptor] and
 * storing it/displaying push notification.
 */
class TrafficCollector internal constructor(
    private val showNotification: Boolean,
    private val sink: TrafficWriteSink?,
) {
    constructor(showNotification: Boolean = true) : this(showNotification, null)

    // Resolved lazily from Alohomora's isolated Koin container rather than through
    // KoinComponent/GlobalContext, which the library no longer populates. Lazy also means
    // `TrafficInterceptor()` can be constructed before Alohomora.init() without throwing.
    private val dao: TrafficDao? get() = AlohomoraImpl.koinApplication?.koin?.get()
    private val context: Context? get() = AlohomoraImpl.koinApplication?.koin?.get()

    private val writer: TrafficWriteSink?
        get() = sink ?: dao?.let(::DaoWriteSink)

    // Not MainScope(): nothing here touches the UI, and posting DB work through the main
    // thread put a Room call on it for every single response.
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    /**
     * Check if notification permission is granted.
     * On Android 13+ (API 33+), this requires explicit user permission.
     */
    fun hasNotificationPermission(): Boolean {
        val ctx = context ?: return false
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                ctx,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true // Permission not required on older Android versions
        }
    }

    // Both writes take a copy: the interceptor keeps mutating its entry after handing it over, and
    // the two launches are unordered. insertIfAbsent + upsert make the final row right either way.
    internal fun onRequestSent(transaction: TrafficEntry) {
        val snapshot = transaction.copy()
        scope.launch {
            runCatching { writer?.insertIfAbsent(snapshot) }
                .onFailure { println("[Alohomora] Failed to record request: ${it.message}") }
        }
    }

    internal fun onResponseReceived(transaction: TrafficEntry) {
        val snapshot = transaction.copy()
        scope.launch {
            runCatching {
                writer?.upsert(snapshot) ?: return@runCatching
                if (showNotification) {
                    AlohomoraImpl.koinApplication?.koin?.getOrNull<TrafficNotificationCallback>()
                        ?.onTrafficChanged()
                }
            }.onFailure { println("[Alohomora] Failed to record response: ${it.message}") }
        }
    }
}

internal interface TrafficWriteSink {
    suspend fun insertIfAbsent(entry: TrafficEntry)
    suspend fun upsert(entry: TrafficEntry)
}

private class DaoWriteSink(private val dao: TrafficDao) : TrafficWriteSink {
    override suspend fun insertIfAbsent(entry: TrafficEntry) {
        dao.insertIfAbsent(entry.fittedToRowBudget())
    }

    override suspend fun upsert(entry: TrafficEntry) {
        dao.insert(entry.fittedToRowBudget())
    }
}
