package com.signalscope.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private data class HelpTopic(
    val category: String,
    val question: String,
    val answer: String
)

private val helpTopics = listOf(
    HelpTopic(
        "Getting started",
        "How do I use SignalScope?",
        "Allow phone access when prompted, then keep the Dashboard open to see Android-reported cellular information. History shows recent readings saved on this device."
    ),
    HelpTopic(
        "Getting started",
        "What does the signal percentage mean?",
        "It is a derived signal quality index calculated from measurements Android exposes. It is not a percentage supplied by your carrier and does not guarantee call or data performance."
    ),
    HelpTopic(
        "Getting started",
        "What is dBm?",
        "dBm is a logarithmic measure of received radio power. Values closer to zero are generally stronger, but compare readings using the same radio metric and device."
    ),
    HelpTopic(
        "Getting started",
        "What do cellular details mean?",
        "RSRP, RSRQ, RSSI and SINR describe different aspects of radio conditions. PCI, TAC and cell identifiers may be hidden by Android or your carrier. SignalScope only displays values actually exposed by the device."
    ),
    HelpTopic(
        "SIM troubleshooting",
        "My SIM is not detected or there is no signal.",
        "Check that the SIM is enabled and seated correctly, confirm airplane mode is off, and try the device's system network settings. Coverage and carrier restrictions can affect the result."
    ),
    HelpTopic(
        "SIM troubleshooting",
        "Why are 4G or 5G not shown?",
        "The carrier, device, plan, coverage and Android APIs determine what is reported. SignalScope distinguishes 5G NSA when Android exposes the display override; some devices or carriers may not provide enough information."
    ),
    HelpTopic(
        "SIM troubleshooting",
        "Does this build provide dual-SIM readings?",
        "SignalScope detects active SIM subscriptions and shows separate SIM cards where Android exposes them. Independent signal callbacks are not guaranteed for every SIM or device."
    ),
    HelpTopic(
        "SIM troubleshooting",
        "What can I try for weak cellular signal?",
        "Move to an open area or near a window, check for outages with your carrier, and compare readings over time. SignalScope does not identify exact tower locations."
    ),
    HelpTopic(
        "Wi-Fi troubleshooting",
        "Where are Wi-Fi readings?",
        "The Dashboard's Wi-Fi card reports the connected network's RSSI, derived quality index, frequency, link speeds and standard when Android exposes them. SignalScope does not read or store the SSID or BSSID."
    ),
    HelpTopic(
        "Wi-Fi troubleshooting",
        "How is the Wi-Fi quality index calculated?",
        "The default mapping linearly scales actual RSSI from -100 dBm (0) to -50 dBm (100), clamping values outside that range. It is a configurable display index, not an official Wi-Fi measurement."
    ),
    HelpTopic(
        "Wi-Fi troubleshooting",
        "Why can Wi-Fi be connected but have no internet?",
        "A Wi-Fi connection only confirms a link to the access point. SignalScope shows Android's internet-validation status when available. Check router connectivity, captive-portal sign-in, and your internet service."
    ),
    HelpTopic(
        "Wi-Fi troubleshooting",
        "Does connection speed equal signal strength?",
        "No. Throughput also depends on congestion, router/backhaul capacity, interference and the remote service. The Speed Test tab measures throughput to Cloudflare's network edge; it is not a Wi-Fi-only radio measurement."
    ),
    HelpTopic(
        "Wi-Fi troubleshooting",
        "What can I try for weak Wi-Fi?",
        "Move closer to the router, reduce obstructions, and check the router's channel and placement. Compare RSSI and the quality index over time; internet speed depends on more than signal strength."
    ),
    HelpTopic(
        "Wi-Fi troubleshooting",
        "What is the difference between 2.4 GHz and 5 GHz Wi-Fi?",
        "2.4 GHz often reaches farther and passes through obstacles better; 5 GHz can offer more capacity at shorter range. The best choice depends on your router, device and surroundings."
    ),
    HelpTopic(
        "Permissions",
        "Why does SignalScope request phone access?",
        "Android's phone-state permission is used to read cellular signal and network information. Without it, live cellular monitoring is unavailable."
    ),
    HelpTopic(
        "Permissions",
        "Why may location permission be needed?",
        "Android restricts access to some cell identity information unless location permission is granted. SignalScope does not collect or save your device location in history. If permission is denied, some cellular details may be unavailable."
    ),
    HelpTopic(
        "Permissions",
        "Why might Wi-Fi details be unavailable?",
        "SignalScope uses Android's Wi-Fi and network state access to read radio metrics without reading SSID or BSSID. Some Android versions or device manufacturers may still restrict individual fields."
    ),
    HelpTopic(
        "Permissions",
        "What happens if I deny a permission?",
        "The app should continue to explain the missing access and offer a retry or app-settings link. Some readings may remain unavailable because Android enforces these restrictions."
    ),
    HelpTopic(
        "Frequently asked questions",
        "Is the signal percentage exact?",
        "No. It is a display index derived from available radio measurements. It is not an official carrier measurement or a prediction of internet speed."
    ),
    HelpTopic(
        "Frequently asked questions",
        "Can SignalScope identify nearby towers?",
        "No exact tower location is provided. Cell identifiers can be unavailable or restricted, and this build does not map towers."
    ),
    HelpTopic(
        "Frequently asked questions",
        "Does SignalScope work without internet?",
        "Cellular and Wi-Fi radio readings and locally stored history work offline. Internet speed tests require internet access and send test traffic to Cloudflare only after you confirm."
    ),
    HelpTopic(
        "Frequently asked questions",
        "Does SignalScope work on every Android phone?",
        "No. Available metrics vary by Android version, modem, carrier, device permissions and manufacturer implementation."
    ),
    HelpTopic(
        "Frequently asked questions",
        "Does SignalScope collect personal information?",
        "SignalScope does not upload cellular or Wi-Fi diagnostics and does not use cloud sync. When you confirm a speed test, Cloudflare receives the test requests and can see your public IP address. Cellular and speed-test history is stored locally for up to 30 days; Wi-Fi SSID and BSSID are not read or stored."
    ),
    HelpTopic(
        "Frequently asked questions",
        "How does the speed test work?",
        "The optional test sends up to 5 MiB of download data and 1 MiB of upload data to speed.cloudflare.com after you confirm. It measures throughput, latency, jitter and failed HTTP probes. Failed HTTP probes are not the same as IP packet loss. Results are saved locally for 30 days."
    ),
    HelpTopic(
        "Frequently asked questions",
        "Does SignalScope support dark mode?",
        "SignalScope follows your Android device's light or dark appearance setting and updates when the system theme changes."
    ),
    HelpTopic(
        "Frequently asked questions",
        "What information is stored?",
        "Recent signal readings are stored locally for up to 30 days. History excludes cell and location identifiers. This build does not implement cloud synchronization."
    )
)

@Composable
fun HelpScreen(
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val appVersion = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "Not available"
    }
    val filteredTopics = remember(query) {
        if (query.isBlank()) helpTopics
        else helpTopics.filter {
            it.category.contains(query, ignoreCase = true) ||
                it.question.contains(query, ignoreCase = true) ||
                it.answer.contains(query, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Settings & Help", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Choose your appearance, then search common questions and support guidance.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Appearance", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Choose a theme or follow your device setting.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = themeMode == mode,
                                    onClick = { onThemeModeChange(mode) },
                                    label = {
                                        Text(
                                            when (mode) {
                                                AppThemeMode.DEVICE -> "Device"
                                                AppThemeMode.LIGHT -> "Light"
                                                AppThemeMode.DARK -> "Dark"
                                            }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Search help") },
                    singleLine = true
                )
            }
        }

        if (filteredTopics.isEmpty()) {
            item { Text("No matching help articles.") }
        } else {
            filteredTopics.groupBy { it.category }.forEach { (category, topics) ->
                item(key = "heading-$category") {
                    Text(category, style = MaterialTheme.typography.titleMedium)
                }
                items(topics, key = { it.question }) { topic ->
                    HelpTopicCard(topic)
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Support contacts", style = MaterialTheme.typography.titleMedium)
                    Text("Contact support: rahul.rahul.kumar704@gmail.com")
                    Text("Report a bug or suggest a feature: support link not configured.")
                    Text("Privacy policy: official URL not configured.")
                    Text("Terms and conditions: official URL not configured.")
                    Text("App version: $appVersion")
                }
            }
        }
    }
}

@Composable
private fun HelpTopicCard(topic: HelpTopic) {
    var expanded by rememberSaveable(topic.question) { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(topic.question, style = MaterialTheme.typography.titleSmall)
            if (expanded) {
                Text(topic.answer, style = MaterialTheme.typography.bodyMedium)
            } else {
                Text("Tap to read", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
