package com.signalscope.app.data

data class SimSlotReading(
    val slotNumber: Int,
    val isActive: Boolean,
    val carrierName: String?,
    val isDefaultDataSubscription: Boolean,
    val reading: SignalReading?,
    val statusMessage: String
)
