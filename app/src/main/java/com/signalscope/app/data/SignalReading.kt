package com.signalscope.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A single point-in-time snapshot of network/signal state.
 * This is both what we show live on the dashboard and what we persist
 * to Room for the on-device History screen.
 */
@Entity(tableName = "signal_readings")
data class SignalReading(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,

    val carrierName: String,
    val networkType: String,     // e.g. "4G LTE", "5G NSA"

    val dbm: Int?,               // raw signal power, null if unavailable
    val signalPercent: Int,      // converted 0-100

    // Detailed radio metrics -- populated where the device/OS exposes them.
    // LTE/NR expose different subsets; nulls mean "not reported for this cell".
    val rssi: Int? = null,
    val rsrp: Int? = null,
    val rsrq: Int? = null,
    val sinr: Int? = null,
    val cqi: Int? = null,
    val pci: Int? = null,
    val earfcn: Int? = null,
    val tac: Int? = null,
    val cellId: Long? = null,
    val bandNumber: Int? = null,
    val mcc: String? = null,
    val mnc: String? = null,

    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,

    val roaming: Boolean = false
)
