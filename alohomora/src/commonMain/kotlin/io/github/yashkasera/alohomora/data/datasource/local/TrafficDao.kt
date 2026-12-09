package io.github.yashkasera.alohomora.data.datasource.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import io.github.yashkasera.alohomora.common.TrafficEntry
import kotlinx.coroutines.flow.Flow

// SQL form of TrafficEntry.isFailed; keep the two in step.
private const val FAILED_SQL = "(status < 100 OR status >= 400)"

@Dao
internal interface TrafficDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: TrafficEntry): Long

    // The request-time write. IGNORE so it can never overwrite a completed row whose response
    // write happened to land first.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(item: TrafficEntry): Long

    @Query("SELECT * FROM TrafficEntry WHERE id = :id")
    fun getById(id: String): Flow<TrafficEntry?>

    @Query("DELETE FROM TrafficEntry")
    suspend fun clearAll()

    @Delete
    suspend fun delete(entity: TrafficEntry)

    @Update(onConflict = OnConflictStrategy.REPLACE)
    suspend fun update(item: TrafficEntry): Int

    @Query("SELECT id, status, host, path, `query`, method, duration, time, isViewed, replayOf, requestBodyTruncated, responseBodyTruncated, mockedBy, responseSize FROM TrafficEntry WHERE path LIKE '%' || :query || '%' AND method LIKE '%' || :method || '%' AND (:failedOnly = 0 OR $FAILED_SQL) ORDER BY time DESC LIMIT :pageSize OFFSET :page * :pageSize")
    fun list(query: String?, method: String?, failedOnly: Boolean, page: Int, pageSize: Int): Flow<List<TrafficEntry>>

    /**
     * A Flow rather than a one-shot read: capture writes the trace from its own coroutine, so it
     * is routinely not in the database at the moment the replay handler returns.
     */
    @Query("SELECT * FROM TrafficEntry WHERE replayOf = :sourceId ORDER BY time DESC LIMIT 1")
    fun observeReplayOf(sourceId: String): Flow<TrafficEntry?>

    @Query("SELECT * FROM TrafficEntry ORDER BY time DESC LIMIT :limit")
    suspend fun getLatest(limit: Int): List<TrafficEntry>

    @Query(
        "SELECT id, status, url, method, host, path, `query`, duration, time, isViewed," +
            " replayOf, requestBodyTruncated, responseBodyTruncated, mockedBy, responseSize" +
            " FROM TrafficEntry ORDER BY time DESC LIMIT :limit",
    )
    suspend fun getLatestSummaries(limit: Int): List<TrafficEntry>

    @Query("SELECT * FROM TrafficEntry ORDER BY time DESC LIMIT :limit")
    fun observeLatest(limit: Int): Flow<List<TrafficEntry>>

    @Query("SELECT COUNT(*) FROM TrafficEntry")
    fun count(): Flow<Long>

    /** The same predicate as [list], so a filtered list and its count cannot disagree. */
    @Query("SELECT COUNT(*) FROM TrafficEntry WHERE path LIKE '%' || :query || '%' AND method LIKE '%' || :method || '%' AND (:failedOnly = 0 OR $FAILED_SQL)")
    fun countMatching(query: String, method: String, failedOnly: Boolean): Flow<Long>

    @Query("Update TrafficEntry SET isViewed = 1 WHERE id = :id")
    suspend fun markAsViewed(id: String)

    @Query(
        "SELECT id, status, url, method, host, path, `query`, duration, time, isViewed," +
            " replayOf, requestBodyTruncated, responseBodyTruncated, mockedBy, responseSize" +
            " FROM TrafficEntry" +
            " WHERE isViewed = 0 AND $FAILED_SQL" +
            " ORDER BY time DESC LIMIT :limit",
    )
    fun observeUnviewedFailed(limit: Int = 50): Flow<List<TrafficEntry>>

    @Query("SELECT COUNT(*) FROM TrafficEntry WHERE isViewed = 0 AND $FAILED_SQL")
    fun countUnviewedFailed(): Flow<Long>

    @Query("UPDATE TrafficEntry SET isViewed = 1 WHERE isViewed = 0 AND $FAILED_SQL")
    suspend fun markAllFailedAsViewed()
}
