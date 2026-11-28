package com.signalscope.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SignalDao {

    @Insert
    suspend fun insert(reading: SignalReading)

    @Query("SELECT * FROM signal_readings ORDER BY timestampMs DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<SignalReading>>

    @Query("SELECT * FROM signal_readings WHERE timestampMs >= :sinceMs ORDER BY timestampMs ASC")
    fun since(sinceMs: Long): Flow<List<SignalReading>>

    @Query("SELECT * FROM signal_readings WHERE signalPercent < :threshold ORDER BY timestampMs DESC")
    fun deadZones(threshold: Int = 20): Flow<List<SignalReading>>

    @Query("DELETE FROM signal_readings WHERE timestampMs < :beforeMs")
    suspend fun pruneOlderThan(beforeMs: Long)

    @Query(
        "UPDATE signal_readings SET pci = NULL, tac = NULL, cellId = NULL, " +
            "mcc = NULL, mnc = NULL, latitude = NULL, longitude = NULL, accuracyMeters = NULL"
    )
    suspend fun removeSensitiveIdentifiers()

    @Query("DELETE FROM signal_readings")
    suspend fun deleteAll()
}
