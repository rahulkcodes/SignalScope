package com.signalscope.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.signalscope.app.data.WifiReading
import com.signalscope.app.data.WifiRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class WifiViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = WifiRepository(app)
    private val _reading = MutableStateFlow(
        WifiReading(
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
            statusMessage = "Checking Wi-Fi status.",
            checkedAtMs = System.currentTimeMillis()
        )
    )
    val reading: StateFlow<WifiReading> = _reading.asStateFlow()

    private var monitorJob: Job? = null

    fun start() {
        if (monitorJob?.isActive == true) return
        monitorJob = viewModelScope.launch {
            repository.observeWifi()
                .catch {
                    _reading.value = _reading.value.copy(
                        statusMessage = "Could not read Wi-Fi status.",
                        checkedAtMs = System.currentTimeMillis()
                    )
                }
                .collect { _reading.value = it }
        }
    }

    fun stop() {
        monitorJob?.cancel()
        monitorJob = null
    }
}
