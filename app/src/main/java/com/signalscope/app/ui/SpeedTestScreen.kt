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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.signalscope.app.data.SpeedTestRecord
import com.signalscope.app.data.SpeedTestRepository
import com.signalscope.app.viewmodel.SpeedTestViewModel
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SpeedTestScreen(viewModel: SpeedTestViewModel) {
    val isRunning by viewModel.isRunning.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val recentResults by viewModel.recentResults.collectAsStateWithLifecycle()
    val connectionType = viewModel.currentConnectionType()
    var showConfirmation by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    DisposableEffect(viewModel) {
        onDispose { viewModel.cancelTest() }
    }

    if (showConfirmation) {
        AlertDialog(
            onDismissRequest = { showConfirmation = false },
            title = { Text("Run internet speed test?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "This test sends requests to Cloudflare's public speed test service " +
                            "(speed.cloudflare.com). Cloudflare may receive your public IP address " +
                            "and request metadata, and may infer your general network location from the IP address."
                    )
                    Text(
                        "It transfers up to 5 MiB for download and 1 MiB for upload, plus small latency probes."
                    )
                    if (connectionType == "Mobile data") {
                        Text(
                            "You are currently on mobile data. Carrier charges or data limits may apply.",
                            color = MaterialTheme.colorScheme.error
                        )
                    } else if (connectionType == "VPN") {
                        Text(
                            "Your VPN may route over mobile data. Check its underlying connection and carrier charges before continuing.",
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        Text(
                            "Current connection: $connectionType. Check your device's active route before continuing."
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showConfirmation = false
                    viewModel.startTest()
                }) {
                    Text("Run test")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmation = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Internet speed test", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Measures throughput and latency to Cloudflare's network edge; results may differ from other services.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Before you test", style = MaterialTheme.typography.titleMedium)
                        Text("Test server: ${SpeedTestRepository.SPEED_TEST_BASE_URL}")
                        Text("Maximum payload: 5 MiB download + 1 MiB upload.")
                        Text(
                            "Cloudflare may receive your IP address, request metadata, and infer your general network location from the IP address."
                        )
                        TextButton(onClick = {
                            uriHandler.openUri(CLOUDFLARE_PRIVACY_URL)
                        }) {
                            Text("Cloudflare privacy policy")
                        }
                        Text(
                            "Tests run only after confirmation. Results are saved locally for 30 days. " +
                                "Latency is measured with HTTP round trips, not ICMP. Jitter is the average " +
                                "change between samples; failed HTTP probes are not packet loss.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    "Current connection: $connectionType",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (isRunning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(progress ?: "Running test...")
                    OutlinedButton(onClick = viewModel::cancelTest) {
                        Text("Cancel test")
                    }
                } else {
                    Button(
                        onClick = { showConfirmation = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Start speed test")
                    }
                    progress?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                result?.let { SpeedTestResultCard(it, title = "Latest result") }
                Text("Recent tests", style = MaterialTheme.typography.titleLarge)
            }
        }

        if (recentResults.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No speed tests yet. Results will be stored on this device.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(recentResults, key = { it.id }) { recent ->
                SpeedTestResultCard(recent, title = testTimestamp(recent.completedAtMs))
            }
        }
    }
}

@Composable
private fun SpeedTestResultCard(result: SpeedTestRecord, title: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            TestMetricRow("Download", formatSpeed(result.downloadMbps))
            TestMetricRow("Upload", formatSpeed(result.uploadMbps))
            TestMetricRow("HTTP latency (avg)", formatMillis(result.pingMs))
            TestMetricRow("Jitter", formatMillis(result.jitterMs))
            TestMetricRow(
                "Failed HTTP probes",
                "${result.failedHttpProbes}/${result.latencyProbeCount} (not packet loss)"
            )
            TestMetricRow("Connection", result.connectionType)
            TestMetricRow("Test duration", "%.1f s".format(Locale.getDefault(), result.durationMs / 1000.0))
        }
    }
}

@Composable
private fun TestMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}

private fun formatSpeed(value: Double): String =
    "%.2f Mbps".format(Locale.getDefault(), value)

private fun formatMillis(value: Double?): String =
    value?.let { "%.1f ms".format(Locale.getDefault(), it) } ?: "Not available"

private fun testTimestamp(timestampMs: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        .format(Date(timestampMs))

private const val CLOUDFLARE_PRIVACY_URL = "https://www.cloudflare.com/privacypolicy/"
