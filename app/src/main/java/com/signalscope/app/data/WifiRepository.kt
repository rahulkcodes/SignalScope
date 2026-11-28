package com.signalscope.app.data

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.net.wifi.SupplicantState
import android.os.Build
import androidx.core.content.ContextCompat
import com.signalscope.app.util.SignalConverter
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class WifiRepository(context: Context) {

    private val appContext = context.applicationContext
    private val wifiManager =
        appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    fun observeWifi(): Flow<WifiReading> = callbackFlow {
        val connectivity = connectivityManager
        if (connectivity == null) {
            trySend(unavailableReading("Connectivity information is unavailable on this device."))
            return@callbackFlow
        }

        fun emitCurrentReading() {
            trySend(readCurrentReading())
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                emitCurrentReading()
            }
        }
        val filter = IntentFilter().apply {
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
            addAction(WifiManager.RSSI_CHANGED_ACTION)
        }
        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = emitCurrentReading()
            override fun onLost(network: Network) = emitCurrentReading()
            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) = emitCurrentReading()
            override fun onLinkPropertiesChanged(
                network: Network,
                linkProperties: android.net.LinkProperties
            ) = emitCurrentReading()
        }

        var receiverRegistered = false
        var callbackRegistered = false
        try {
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
            connectivity.registerDefaultNetworkCallback(networkCallback)
            callbackRegistered = true
            emitCurrentReading()
            awaitClose {}
        } finally {
            if (callbackRegistered) {
                runCatching { connectivity.unregisterNetworkCallback(networkCallback) }
            }
            if (receiverRegistered) {
                runCatching { appContext.unregisterReceiver(receiver) }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun readCurrentReading(): WifiReading {
        var permissionRestricted = false
        val wifiEnabled = try {
            wifiManager?.isWifiEnabled
        } catch (_: SecurityException) {
            permissionRestricted = true
            null
        }

        val connectivity = connectivityManager
        val activeNetwork = try {
            connectivity?.activeNetwork
        } catch (_: SecurityException) {
            permissionRestricted = true
            null
        }
        val activeCapabilities = try {
            activeNetwork?.let { connectivity?.getNetworkCapabilities(it) }
        } catch (_: SecurityException) {
            permissionRestricted = true
            null
        }

        val wifiNetwork = try {
            connectivity?.allNetworks
                ?.firstOrNull { network ->
                    connectivity.getNetworkCapabilities(network)
                        ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
                }
        } catch (_: SecurityException) {
            permissionRestricted = true
            null
        }
        val wifiCapabilities = try {
            wifiNetwork?.let { connectivity?.getNetworkCapabilities(it) }
        } catch (_: SecurityException) {
            permissionRestricted = true
            null
        } ?: activeCapabilities?.takeIf {
            it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        }

        val wifiInfo = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                wifiCapabilities?.transportInfo as? WifiInfo
            } else {
                null
            }
        } catch (_: SecurityException) {
            permissionRestricted = true
            null
        } ?: try {
            @Suppress("DEPRECATION")
            wifiManager?.connectionInfo
        } catch (_: SecurityException) {
            permissionRestricted = true
            null
        }

        val wifiInfoConnected = wifiInfo?.supplicantState == SupplicantState.COMPLETED
        val networkAvailable = wifiCapabilities != null
        val connected = networkAvailable || wifiInfoConnected
        val activeWifi = activeCapabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val internetValidated = if (connected) {
            wifiCapabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } else {
            null
        }
        val connectedInfo = wifiInfo.takeIf { connected }
        val rssi = connectedInfo?.rssi?.takeIf {
            it != INVALID_RSSI && it != Int.MIN_VALUE
        }
        val frequency = connectedInfo?.frequency?.takeIf { it > 0 }
        val qualityIndex = rssi?.let(SignalConverter::wifiRssiToPercent)

        val receiveSpeed = connectedInfo?.let { info ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                info.rxLinkSpeedMbps.takeIf { it >= 0 }
            } else {
                @Suppress("DEPRECATION")
                info.linkSpeed.takeIf { it >= 0 }
            }
        }
        val transmitSpeed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            connectedInfo?.txLinkSpeedMbps?.takeIf { it >= 0 }
        } else {
            null
        }

        val status = when {
            wifiEnabled == false -> "Wi-Fi is disabled."
            wifiEnabled == null && permissionRestricted -> "Android restricted access to Wi-Fi state."
            wifiEnabled == null -> "Wi-Fi state is unavailable on this device."
            !connected -> "Wi-Fi is enabled but not connected."
            rssi == null && frequency == null ->
                "Connected; Android has not exposed Wi-Fi radio details."
            internetValidated == true -> "Wi-Fi connected; internet validated."
            internetValidated == false -> "Wi-Fi connected; internet not validated."
            else -> "Wi-Fi connected; internet validation is unavailable."
        }

        return WifiReading(
            wifiEnabled = wifiEnabled,
            networkAvailable = networkAvailable,
            connected = connected,
            isDefaultNetwork = activeWifi,
            internetValidated = internetValidated,
            rssiDbm = rssi,
            qualityIndexPercent = qualityIndex,
            frequencyMhz = frequency,
            frequencyBand = frequency?.let(::frequencyBand),
            receiveLinkSpeedMbps = receiveSpeed,
            transmitLinkSpeedMbps = transmitSpeed,
            wifiStandard = connectedInfo?.let(::wifiStandard),
            statusMessage = status,
            checkedAtMs = System.currentTimeMillis()
        )
    }

    private fun frequencyBand(frequencyMhz: Int): String? = when (frequencyMhz) {
        in 2400..2500 -> "2.4 GHz"
        in 4900..5924 -> "5 GHz"
        in 5925..7125 -> "6 GHz"
        else -> null
    }

    private fun wifiStandard(info: WifiInfo): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return when (info.wifiStandard) {
            ScanResult.WIFI_STANDARD_LEGACY -> "Legacy"
            ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 4 (802.11n)"
            ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 5 (802.11ac)"
            ScanResult.WIFI_STANDARD_11AX -> "Wi-Fi 6/6E (802.11ax)"
            ScanResult.WIFI_STANDARD_11AD -> "WiGig (802.11ad)"
            else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                info.wifiStandard == ScanResult.WIFI_STANDARD_11BE
            ) {
                "Wi-Fi 7 (802.11be)"
            } else {
                null
            }
        }
    }

    private fun unavailableReading(message: String) = WifiReading(
        wifiEnabled = null,
        networkAvailable = false,
        connected = false,
        isDefaultNetwork = false,
        internetValidated = null,
        rssiDbm = null,
        qualityIndexPercent = null,
        frequencyMhz = null,
        frequencyBand = null,
        receiveLinkSpeedMbps = null,
        transmitLinkSpeedMbps = null,
        wifiStandard = null,
        statusMessage = message,
        checkedAtMs = System.currentTimeMillis()
    )

    private companion object {
        const val INVALID_RSSI = -127
    }
}
