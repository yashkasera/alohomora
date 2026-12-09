package io.github.yashkasera.alohomora.traffic

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.yashkasera.alohomora.DevToolsActivity
import io.github.yashkasera.alohomora.R
import io.github.yashkasera.alohomora.common.TrafficEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal class TrafficNotificationHelper(
    private val context: Context,
    private val loadLatest: suspend (limit: Int) -> List<TrafficEntry>,
) {
    // Conflated, and drained at most once per interval: a startup burst of 30 requests becomes one
    // or two posts instead of 30 DB reads and binder calls, and stays under the system's
    // per-app notification rate limit, which silently drops updates above it.
    private val updates = Channel<Unit>(Channel.CONFLATED)
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ensureChannel()
        }
        scope.launch {
            for (ignored in updates) {
                runCatching { showLatest(loadLatest(MAX_LINES)) }
                    .onFailure { println("[Alohomora] Failed to post traffic notification: ${it.message}") }
                delay(MIN_UPDATE_INTERVAL_MILLIS)
            }
        }
    }

    fun requestUpdate() {
        updates.trySend(Unit)
    }

    private fun showLatest(items: List<TrafficEntry>) {
        if (items.isEmpty()) return
        if (ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) return

        val summaries = items
            .take(MAX_LINES)
            .map { request ->
                val method = request.method ?: "?"
                val path = request.path?.let { base ->
                    if (request.query.isNullOrEmpty()) base else "$base?${request.query}"
                } ?: (request.url ?: "")
                val status = request.status?.toString() ?: "-"
                "$status $method $path"
            }

        val style = NotificationCompat.InboxStyle().also { inbox ->
            summaries.forEach { inbox.addLine(it) }
            inbox.setSummaryText("${summaries.size} latest requests")
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_alohomora)
            .setContentTitle("Latest traffic")
            .setContentText(summaries.first())
            .setStyle(style)
            .setContentIntent(createContentIntent())
            .addAction(0, "Clear", createClearIntent())
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun ensureChannel() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Traffic",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Shows recent traffic"
        }
        manager.createNotificationChannel(channel)
    }

    private fun createClearIntent(): PendingIntent {
        val intent = Intent(ClearTrafficReceiver.ACTION)
            .setClass(context, ClearTrafficReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            CLEAR_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createContentIntent(): PendingIntent {
        val intent = Intent(context, DevToolsActivity::class.java)
            .putExtra(EXTRA_START_DESTINATION, DESTINATION_TRACE)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        return PendingIntent.getActivity(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        // Kept from when traffic was called traces: renaming it would orphan the old channel.
        const val CHANNEL_ID = "alohomora_traces"
        const val NOTIFICATION_ID = 41024
        private const val MAX_LINES = 5
        private const val MIN_UPDATE_INTERVAL_MILLIS = 1_000L
        private const val REQUEST_CODE = 41025
        private const val CLEAR_REQUEST_CODE = 41026

        const val EXTRA_START_DESTINATION = "alohomora_start_destination"
        const val DESTINATION_TRACE = "traffic"
    }
}
