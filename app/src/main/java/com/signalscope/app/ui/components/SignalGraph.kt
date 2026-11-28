package com.signalscope.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.signalscope.app.data.SignalReading

/**
 * Lightweight custom Canvas line chart -- no MPAndroidChart dependency needed
 * for a single live line, which keeps the build simpler. If you want zoom/pan/
 * multi-series later, swap this for MPAndroidChart or Vico.
 */
@Composable
fun SignalGraph(points: List<SignalReading>, modifier: Modifier = Modifier) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val lineColor = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier.fillMaxWidth().height(160.dp)) {
        if (points.size < 2) return@Canvas

        val minTime = points.first().timestampMs.toFloat()
        val maxTime = points.last().timestampMs.toFloat().coerceAtLeast(minTime + 1f)

        fun xFor(t: Long) = (t - minTime) / (maxTime - minTime) * size.width
        fun yFor(pct: Int) = size.height - (pct / 100f * size.height)

        // gridlines at 25/50/75%
        listOf(25, 50, 75).forEach { g ->
            drawLine(
                color = gridColor,
                start = Offset(0f, yFor(g)),
                end = Offset(size.width, yFor(g)),
                strokeWidth = 1f
            )
        }

        for (i in 0 until points.size - 1) {
            val p1 = points[i]
            val p2 = points[i + 1]
            val p1HasSignal = p1.dbm != null || p1.rsrp != null || p1.rssi != null || p1.signalPercent > 0
            val p2HasSignal = p2.dbm != null || p2.rsrp != null || p2.rssi != null || p2.signalPercent > 0
            if (!p1HasSignal || !p2HasSignal) continue

            drawLine(
                color = lineColor,
                start = Offset(xFor(p1.timestampMs), yFor(p1.signalPercent)),
                end = Offset(xFor(p2.timestampMs), yFor(p2.signalPercent)),
                strokeWidth = 4f
            )
        }
    }
}
