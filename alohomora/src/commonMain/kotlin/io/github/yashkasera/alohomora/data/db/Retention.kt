package io.github.yashkasera.alohomora.data.db

import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

internal const val TRAFFIC_RETENTION = 2_000
internal const val EVENT_RETENTION = 5_000

// Triggers rather than Kotlin trimming, so every write path (interceptors, recordTraffic, Ktor,
// URLProtocol) is covered. They fire on every 50th insert to keep the per-write cost flat; the
// traffic one relies on the `time` index. Spans are not trimmed here: SpanStore's rule is whole
// traces only, which a row trigger cannot express.
internal val RETENTION_TRIGGERS = listOf(
    """
    CREATE TRIGGER IF NOT EXISTS alohomora_trim_traffic AFTER INSERT ON TrafficEntry
    WHEN NEW.rowid % 50 = 0
    BEGIN
        DELETE FROM TrafficEntry WHERE time < (
            SELECT time FROM TrafficEntry ORDER BY time DESC LIMIT 1 OFFSET $TRAFFIC_RETENTION
        );
    END
    """.trimIndent(),
    """
    CREATE TRIGGER IF NOT EXISTS alohomora_trim_events AFTER INSERT ON Event
    WHEN NEW.id % 50 = 0
    BEGIN
        DELETE FROM Event WHERE id <= NEW.id - $EVENT_RETENTION;
    END
    """.trimIndent(),
)

internal open class RetentionCallback : RoomDatabase.Callback() {
    override fun onOpen(connection: SQLiteConnection) {
        RETENTION_TRIGGERS.forEach { connection.execSQL(it) }
    }
}
