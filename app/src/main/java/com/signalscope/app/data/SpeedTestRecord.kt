package com.signalscope.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "speed_test_results")
data class SpeedTestRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val completedAtMs: Long,
    val downloadMbps: Double,
    val uploadMbps: Double,
    val pingMs: Double?,
    val jitterMs: Double?,
    val failedHttpProbes: Int,
    val latencyProbeCount: Int,
    val connectionType: String,
    val durationMs: Long
)
