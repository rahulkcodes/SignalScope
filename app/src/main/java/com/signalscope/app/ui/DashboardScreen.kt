package com.signalscope.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.signalscope.app.data.SignalReading
import com.signalscope.app.data.SimSlotReading
import com.signalscope.app.data.WifiReading
import com.signalscope.app.ui.components.CircularGauge
import com.signalscope.app.ui.components.SignalGraph
import com.signalscope.app.util.SignalConverter
import com.signalscope.app.viewmodel.GraphWindow
import com.signalscope.app.viewmodel.SignalViewModel
import com.signalscope.app.viewmodel.WifiViewModel
import java.text.DateFormat
import java.util.Date

@Composable
fun DashboardScreen(
    viewModel: SignalViewModel,
    wifiViewModel: WifiViewModel,
    canRequestPhonePermission: Boolean,
    onRequestPermissions: () -> Unit,
    onRequestCellInfoPermission: () -> Unit,
    onOpenAppSettings: () -> Unit
) {
    val latest by viewModel.latest.collectAsStateWithLifecycle()
    val simSlots by viewModel.simSlots.collectAsStateWithLifecycle()
    val wifiReading by wifiViewModel.reading.collectAsStateWithLifecycle()
    val graphPoints by viewModel.graphPoints.collectAsStateWithLifecycle()
    val graphWindow by viewModel.graphWindow.collectAsStateWithLifecycle()
    val monitoringError by viewModel.monitoringError.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val cellInfoPermissionGranted by viewModel.cellInfoPermissionGranted.collectAsStateWithLifecycle()
    var showCellInfoPermissionRationale by remember { mutableStateOf(false) }
    var showPhonePermissionRationale by remember { mutableStateOf(false) }

    if (showPhonePermissionRationale) {
        AlertDialog(
            onDismissRequest = { showPhonePermissionRationale = false },
            title = { Text("Allow cellular signal access?") },
            text = {
                Text(
                    "Android requires phone-state access for live cellular signal, carrier, and SIM information. " +
                        "SignalScope does not collect device identifiers. Wi-Fi monitoring remains available without it."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showPhonePermissionRationale = false
                    onRequestPermissions()
                }) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPhonePermissionRationale = false }) {
                    Text("Not now")
                }
            }
        )
    }

    if (showCellInfoPermissionRationale) {
        AlertDialog(
            onDismissRequest = { showCellInfoPermissionRationale = false },
            title = { Text("Allow detailed cell information?") },
            text = {
                Text(
                    "Android requires location permission to expose some cell identifiers. " +
                        "SignalScope does not collect or save your device location."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showCellInfoPermissionRationale = false
                    onRequestCellInfoPermission()
                }) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCellInfoPermissionRationale = false }) {
                    Text("Not now")
                }
            }
        )
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "SignalScope",
                            color = MaterialTheme.colorScheme.onBackground,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        if (latest != null) {
                            OutlinedButton(
                                onClick = viewModel::refresh,
                                enabled = !isRefreshing
                            ) {
                                Text(if (isRefreshing) "Refreshing..." else "Refresh now")
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    if (latest == null) {
                        Text(
                            monitoringError ?: "Waiting for Android to report cellular signal data.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                        if (monitoringError != null && canRequestPhonePermission) {
                            Button(onClick = { showPhonePermissionRationale = true }) {
                                Text("Enable cellular monitoring")
                            }
                            OutlinedButton(onClick = onOpenAppSettings) {
                                Text("Open app settings")
                            }
                        }
                    } else {
                        DashboardContent(
                            reading = latest!!,
                            graphPoints = graphPoints,
                            window = graphWindow,
                            onWindowChange = viewModel::setGraphWindow,
                            refreshError = monitoringError,
                            cellInfoPermissionGranted = cellInfoPermissionGranted,
                            onRequestCellInfoPermission = { showCellInfoPermissionRationale = true }
                        )
                    }
                    if (simSlots.isNotEmpty()) {
                        SimSlotCards(simSlots)
                    }
                    Spacer(Modifier.height(20.dp))
                    WifiCard(wifiReading)
                }
            }
        }
    }
}

@Composable
private fun WifiCard(reading: WifiReading) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text("Wi-Fi", style = MaterialTheme.typography.titleLarge)
            Text(reading.statusMessage, style = MaterialTheme.typography.bodyMedium)
            WifiDetailRow(
                "Connection",
                if (reading.connected) "Connected" else "Disconnected"
            )
            WifiDetailRow(
                "Wi-Fi enabled",
                when (reading.wifiEnabled) {
                    true -> "Yes"
                    false -> "No"
                    null -> "Not available"
                }
            )
            WifiDetailRow(
                "Wi-Fi network available",
                if (reading.networkAvailable) "Yes" else "No"
            )
            WifiDetailRow(
                "Default network",
                if (reading.isDefaultNetwork) "Wi-Fi" else "Not Wi-Fi"
            )
            WifiDetailRow(
                "Internet validation",
                when (reading.internetValidated) {
                    true -> "Validated"
                    false -> "Not validated"
                    null -> "Not available"
                }
            )
            WifiDetailRow("RSSI", reading.rssiDbm?.let { "$it dBm" } ?: "Not available")
            WifiDetailRow(
                "Signal quality index",
                reading.qualityIndexPercent?.let {
                    "$it% - ${SignalConverter.qualityLabel(it)} (derived)"
                } ?: "Not available"
            )
            WifiDetailRow("Frequency band", reading.frequencyBand ?: "Not available")
            WifiDetailRow(
                "Frequency",
                reading.frequencyMhz?.let { "$it MHz" } ?: "Not available"
            )
            WifiDetailRow(
                "Receive link speed",
                reading.receiveLinkSpeedMbps?.let { "$it Mbps" } ?: "Not available"
            )
            WifiDetailRow(
                "Transmit link speed",
                reading.transmitLinkSpeedMbps?.let { "$it Mbps" } ?: "Not available"
            )
            WifiDetailRow("Wi-Fi standard", reading.wifiStandard ?: "Not available")
            Text(
                "Quality index is calculated from RSSI (-100 to -50 dBm by default); it is not an official Wi-Fi measurement.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun WifiDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SimSlotCards(simSlots: List<SimSlotReading>) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "SIM cards",
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.titleLarge
        )
        simSlots.forEach { sim ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("SIM ${sim.slotNumber}", style = MaterialTheme.typography.titleMedium)
                        if (sim.isDefaultDataSubscription) {
                            Text("Default mobile data", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Text(
                        sim.carrierName ?: if (sim.isActive) "Carrier not available" else "No active SIM",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Network: ${sim.reading?.networkType ?: "Not available"}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    val reading = sim.reading
                    val hasMeasurement = reading != null &&
                        (reading.dbm != null || reading.rsrp != null ||
                            reading.rssi != null || reading.signalPercent > 0)
                    Text(
                        "Signal quality: ${
                            if (hasMeasurement) {
                                "${reading!!.signalPercent}% - ${qualityLabel(reading.signalPercent)}"
                            } else {
                                "Not available"
                            }
                        }",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Signal power: ${reading?.dbm?.let { "$it dBm" } ?: "Not available"}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (sim.statusMessage != "Active") {
                        Text(
                            sim.statusMessage,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardContent(
    reading: SignalReading,
    graphPoints: List<SignalReading>,
    window: GraphWindow,
    onWindowChange: (GraphWindow) -> Unit,
    refreshError: String?,
    cellInfoPermissionGranted: Boolean,
    onRequestCellInfoPermission: () -> Unit
) {
    val hasSignalMeasurement = reading.dbm != null ||
        reading.rsrp != null ||
        reading.rssi != null ||
        reading.signalPercent > 0

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            reading.carrierName,
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            reading.networkType,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )

        Spacer(Modifier.height(16.dp))
        CircularGauge(percent = reading.signalPercent.takeIf { hasSignalMeasurement })
        Spacer(Modifier.height(8.dp))
        Text(
            "Signal quality index",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleSmall
        )
        Text(
            reading.dbm?.let { "$it dBm" } ?: "dBm not available",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "Last checked by app: ${DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(reading.timestampMs))}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            "Refresh reads the latest snapshot exposed by Android; it cannot force a modem update.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
        if (refreshError != null) {
            Text(refreshError, color = MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.height(24.dp))
        Text(
            "Live signal history",
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.titleMedium
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GraphWindow.entries.forEach { graphWindow ->
                FilterChip(
                    selected = graphWindow == window,
                    onClick = { onWindowChange(graphWindow) },
                    label = { Text(graphWindow.label) }
                )
            }
        }
        if (graphPoints.none {
                it.dbm != null || it.rsrp != null || it.rssi != null || it.signalPercent > 0
            }
        ) {
            Text(
                "No signal measurements available yet.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
        SignalGraph(points = graphPoints, modifier = Modifier.padding(horizontal = 8.dp))

        Spacer(Modifier.height(24.dp))
        DetailCard(reading, cellInfoPermissionGranted, onRequestCellInfoPermission)
    }
}

private fun qualityLabel(percent: Int): String = when {
    percent >= 75 -> "Excellent"
    percent >= 50 -> "Good"
    percent >= 25 -> "Fair"
    else -> "Poor"
}

@Composable
private fun DetailCard(
    reading: SignalReading,
    cellInfoPermissionGranted: Boolean,
    onRequestCellInfoPermission: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Available cellular details", style = MaterialTheme.typography.titleMedium)
            if (!cellInfoPermissionGranted) {
                Text(
                    "Some cell identifiers require optional location permission from Android.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(onClick = onRequestCellInfoPermission) {
                    Text("Enable cell details")
                }
            }
            Spacer(Modifier.height(8.dp))
            DetailRow(
                "Signal quality index",
                if (reading.dbm != null || reading.rsrp != null || reading.rssi != null || reading.signalPercent > 0) {
                    "${reading.signalPercent}% (derived)"
                } else {
                    "Not available"
                }
            )
            DetailRow("Signal power", reading.dbm?.let { "$it dBm" } ?: "Not available")
            DetailRow("RSSI", reading.rssi?.let { "$it dBm" } ?: "Not available")
            DetailRow("RSRP", reading.rsrp?.let { "$it dBm" } ?: "Not available")
            DetailRow("RSRQ", reading.rsrq?.let { "$it dB" } ?: "Not available")
            DetailRow("SINR", reading.sinr?.let { "$it dB" } ?: "Not available")
            DetailRow("CQI", reading.cqi?.toString() ?: "Not available")
            DetailRow("PCI", reading.pci?.toString() ?: "Not available")
            DetailRow("EARFCN", reading.earfcn?.toString() ?: "Not available")
            DetailRow("TAC", reading.tac?.toString() ?: "Not available")
            DetailRow("Cell ID", reading.cellId?.toString() ?: "Not available")
            DetailRow("LTE band", reading.bandNumber?.let { "Band $it" } ?: "Not available")
            DetailRow("MCC/MNC", listOfNotNull(reading.mcc, reading.mnc).joinToString("/").ifBlank { "Not available" })
            DetailRow("Roaming", if (reading.roaming) "Yes" else "No")
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}
