package com.signalscope.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SpeedTestDao {
    @Insert
    suspend fun insert(result: SpeedTestRecord)

    @Query(
        "SELECT * FROM speed_test_results WHERE completedAtMs >= :sinceMs " +
            "ORDER BY completedAtMs DESC LIMIT :limit"
    )
    fun recent(sinceMs: Long, limit: Int): Flow<List<SpeedTestRecord>>

    @Query("DELETE FROM speed_test_results WHERE completedAtMs < :beforeMs")
    suspend fun pruneOlderThan(beforeMs: Long)

    @Query("DELETE FROM speed_test_results")
    suspend fun deleteAll()
}
