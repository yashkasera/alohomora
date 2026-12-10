package io.github.yashkasera.alohomora.data.datasource.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.yashkasera.alohomora.common.deeplink.DeepLinkVisit
import kotlinx.coroutines.flow.Flow

@Dao
internal interface DeepLinkDao {
    @Query("SELECT * FROM DeepLinkVisit ORDER BY openedAtMillis DESC LIMIT :limit")
    fun observeLatest(limit: Int): Flow<List<DeepLinkVisit>>

    @Query("SELECT * FROM DeepLinkVisit ORDER BY openedAtMillis DESC LIMIT :limit")
    suspend fun getLatest(limit: Int): List<DeepLinkVisit>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(visit: DeepLinkVisit)

    @Query("DELETE FROM DeepLinkVisit WHERE url = :url")
    suspend fun delete(url: String)

    @Query("DELETE FROM DeepLinkVisit")
    suspend fun clear()

    @Query(
        "DELETE FROM DeepLinkVisit WHERE url NOT IN " +
            "(SELECT url FROM DeepLinkVisit ORDER BY openedAtMillis DESC LIMIT :keep)",
    )
    suspend fun trimTo(keep: Int)
}
