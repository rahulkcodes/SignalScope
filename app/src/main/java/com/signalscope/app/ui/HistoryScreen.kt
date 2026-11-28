package com.signalscope.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.signalscope.app.data.SignalReading
import com.signalscope.app.data.SpeedTestRecord
import com.signalscope.app.viewmodel.SignalViewModel
import com.signalscope.app.viewmodel.SpeedTestViewModel
import java.text.DateFormat
import java.util.Date

@Composable
fun HistoryScreen(
    viewModel: SignalViewModel,
    speedTestViewModel: SpeedTestViewModel
) {
    val readings by viewModel.history.collectAsStateWithLifecycle()
    val historyError by viewModel.historyError.collectAsStateWithLifecycle()
    val speedResults by speedTestViewModel.recentResults.collectAsStateWithLifecycle()
    var showClearConfirmation by remember { mutableStateOf(false) }

    if (showClearConfirmation) {
        AlertDialog(
            onDismissRequest = { showClearConfirmation = false },
            title = { Text("Clear network history?") },
            text = {
                Text(
                    "This permanently deletes cellular readings and saved speed-test results from this device."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearHistory()
                    speedTestViewModel.clearHistory()
                    showClearConfirmation = false
                }) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmation = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            historyError?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Network history", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Cellular readings and speed-test results are stored on this device for up to 30 days.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (readings.isNotEmpty() || speedResults.isNotEmpty()) {
                    OutlinedButton(onClick = { showClearConfirmation = true }) {
                        Text("Clear all")
                    }
                }
            }
        }

        item { Text("Cellular signal", style = MaterialTheme.typography.titleLarge) }
        if (readings.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("No cellular readings yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Allow phone access and keep SignalScope open while it collects readings.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        } else {
            items(readings, key = { "signal-${it.id}" }) { reading ->
                HistoryReadingCard(reading)
            }
        }

        item { Text("Speed tests", style = MaterialTheme.typography.titleLarge) }
        if (speedResults.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No saved speed-test results.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(speedResults, key = { "speed-${it.id}" }) { result ->
                SpeedHistoryCard(result)
            }
        }
    }
}

@Composable
private fun SpeedHistoryCard(result: SpeedTestRecord) {
    val time = remember(result.completedAtMs) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(result.completedAtMs))
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(time, style = MaterialTheme.typography.titleMedium)
            Text("Connection: ${result.connectionType}", style = MaterialTheme.typography.bodySmall)
            Text("Download: %.2f Mbps".format(result.downloadMbps))
            Text("Upload: %.2f Mbps".format(result.uploadMbps))
            Text("HTTP latency: ${result.pingMs?.let { "%.1f ms".format(it) } ?: "Not available"}")
            Text("Jitter: ${result.jitterMs?.let { "%.1f ms".format(it) } ?: "Not available"}")
            Text(
                "Failed HTTP probes: ${result.failedHttpProbes}/${result.latencyProbeCount} (not packet loss)",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun HistoryReadingCard(reading: SignalReading) {
    val time = remember(reading.timestampMs) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(reading.timestampMs))
    }
    val hasSignalMeasurement = reading.dbm != null ||
        reading.rsrp != null ||
        reading.rssi != null ||
        reading.signalPercent > 0
    val quality = when {
        !hasSignalMeasurement -> "Not available"
        reading.signalPercent >= 75 -> "Excellent"
        reading.signalPercent >= 50 -> "Good"
        reading.signalPercent >= 25 -> "Fair"
        else -> "Poor"
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(reading.carrierName, style = MaterialTheme.typography.titleMedium)
                Text(time, style = MaterialTheme.typography.bodySmall)
            }
            Text(reading.networkType, style = MaterialTheme.typography.bodySmall)
            Text(
                "Signal quality: ${if (hasSignalMeasurement) "${reading.signalPercent}% - $quality" else quality}",
                style = MaterialTheme.typography.bodyMedium
            )
            reading.dbm?.let { Text("$it dBm", style = MaterialTheme.typography.bodySmall) }
            reading.rsrp?.let { Text("RSRP: $it dBm", style = MaterialTheme.typography.bodySmall) }
        }
    }
}
