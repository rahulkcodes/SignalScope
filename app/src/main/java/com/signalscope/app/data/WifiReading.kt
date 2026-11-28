package com.signalscope.app.data

data class WifiReading(
    val wifiEnabled: Boolean?,
    val networkAvailable: Boolean,
    val connected: Boolean,
    val isDefaultNetwork: Boolean,
    val internetValidated: Boolean?,
    val rssiDbm: Int?,
    val qualityIndexPercent: Int?,
    val frequencyMhz: Int?,
    val frequencyBand: String?,
    val receiveLinkSpeedMbps: Int?,
    val transmitLinkSpeedMbps: Int?,
    val wifiStandard: String?,
    val statusMessage: String,
    val checkedAtMs: Long
)
