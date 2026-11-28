package com.signalscope.app.util

/**
 * Converts raw signal power (dBm) into a 0-100% quality score.
 *
 * Real cellular dBm ranges are not linear in perceived quality, so we
 * interpolate piecewise between anchor points. These anchors follow the
 * commonly used RSRP/RSSI quality bands (3GPP-ish thresholds), matching
 * the example curve in the spec:
 *   -45 dBm -> 100%   -80 dBm -> 65%    -110 dBm -> 10%
 *   -60 dBm ->  92%   -90 dBm -> 45%    -120 dBm ->  0%
 *   -70 dBm ->  80%  -100 dBm -> 25%
 *
 * This is a heuristic, not a spec-certified formula -- carriers and chipsets
 * don't publish one universal curve. Treat the % as "signal quality index",
 * not an official measurement.
 */
object SignalConverter {

    // (dBm, percent) anchors, sorted from strongest to weakest.
    private val anchors = listOf(
        -45 to 100,
        -60 to 92,
        -70 to 80,
        -80 to 65,
        -90 to 45,
        -100 to 25,
        -110 to 10,
        -120 to 0
    )

    fun dbmToPercent(dbm: Int): Int {
        if (dbm == Int.MAX_VALUE || dbm == Int.MIN_VALUE) return 0
        if (dbm >= anchors.first().first) return 100
        if (dbm <= anchors.last().first) return 0

        for (i in 0 until anchors.size - 1) {
            val (dbmHigh, pctHigh) = anchors[i]
            val (dbmLow, pctLow) = anchors[i + 1]
            if (dbm in dbmLow..dbmHigh) {
                val range = dbmHigh - dbmLow
                val pos = dbm - dbmLow
                val pctRange = pctHigh - pctLow
                return pctLow + (pos.toDouble() / range * pctRange).toInt()
            }
        }
        return 0
    }

    /**
     * Maps LTE/NR reference-signal power to a derived quality index.
     * This is a display heuristic, not a carrier-provided measurement.
     */
    fun rsrpToPercent(rsrpDbm: Int): Int = when {
        rsrpDbm >= -80 -> 100
        rsrpDbm >= -90 -> interpolate(rsrpDbm, -90, 50, -80, 100)
        rsrpDbm >= -100 -> interpolate(rsrpDbm, -100, 25, -90, 50)
        rsrpDbm >= -110 -> interpolate(rsrpDbm, -110, 10, -100, 25)
        rsrpDbm >= -120 -> interpolate(rsrpDbm, -120, 0, -110, 10)
        else -> 0
    }

    /**
     * Maps Wi-Fi RSSI to a derived quality index using a configurable linear range.
     * The defaults map -100 dBm to 0 and -50 dBm to 100; values outside that
     * range are clamped. This is not a measurement supplied by Android or a carrier.
     */
    fun wifiRssiToPercent(
        rssiDbm: Int,
        minimumDbm: Int = DEFAULT_WIFI_MIN_RSSI_DBM,
        maximumDbm: Int = DEFAULT_WIFI_MAX_RSSI_DBM
    ): Int {
        require(minimumDbm < maximumDbm) { "minimumDbm must be less than maximumDbm" }
        val ratio = (rssiDbm.toDouble() - minimumDbm.toDouble()) /
            (maximumDbm.toDouble() - minimumDbm.toDouble())
        return (ratio * 100)
            .toInt()
            .coerceIn(0, 100)
    }

    private fun interpolate(value: Int, low: Int, lowPercent: Int, high: Int, highPercent: Int): Int =
        lowPercent + ((value - low).toDouble() / (high - low) * (highPercent - lowPercent)).toInt()

    /** Returns the LTE band for a downlink EARFCN, or null when not covered. */
    fun lteBandForEarfcn(earfcn: Int): Int? = when (earfcn) {
        in 0..599 -> 1
        in 1200..1949 -> 3
        in 1950..2399 -> 4
        in 2400..2649 -> 5
        in 2750..3449 -> 7
        in 3450..3799 -> 8
        in 5010..5179 -> 12
        in 6150..6449 -> 20
        in 9210..9659 -> 28
        in 38650..39649 -> 40
        in 39650..41589 -> 41
        else -> null
    }

    /** Color bucket for the gauge/graph, matching Green/Yellow/Orange/Red spec. */
    fun percentToColorBucket(percent: Int): SignalColorBucket = when {
        percent >= 75 -> SignalColorBucket.GREEN
        percent >= 50 -> SignalColorBucket.YELLOW
        percent >= 25 -> SignalColorBucket.ORANGE
        else -> SignalColorBucket.RED
    }

    fun qualityLabel(percent: Int): String = when {
        percent >= 75 -> "Excellent"
        percent >= 50 -> "Good"
        percent >= 25 -> "Fair"
        else -> "Poor"
    }

    private const val DEFAULT_WIFI_MIN_RSSI_DBM = -100
    private const val DEFAULT_WIFI_MAX_RSSI_DBM = -50
}

enum class SignalColorBucket { GREEN, YELLOW, ORANGE, RED }
