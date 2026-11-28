package com.signalscope.app.viewmodel

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.signalscope.app.data.SignalDatabase
import com.signalscope.app.data.SignalReading
import com.signalscope.app.data.SignalRepository
import com.signalscope.app.data.SimSlotReading
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

enum class GraphWindow(val seconds: Long, val label: String) {
    THIRTY_SEC(30, "30s"),
    ONE_MIN(60, "1m"),
    FIVE_MIN(300, "5m")
}

class SignalViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = SignalRepository(app)
    private val dao = SignalDatabase.get(app).signalDao()

    private val _latest = MutableStateFlow<SignalReading?>(null)
    val latest: StateFlow<SignalReading?> = _latest.asStateFlow()

    private val _simSlots = MutableStateFlow<List<SimSlotReading>>(emptyList())
    val simSlots: StateFlow<List<SimSlotReading>> = _simSlots.asStateFlow()

    private val _cellInfoPermissionGranted = MutableStateFlow(false)
    val cellInfoPermissionGranted: StateFlow<Boolean> = _cellInfoPermissionGranted.asStateFlow()

    private val _history = MutableStateFlow<List<SignalReading>>(emptyList())
    val history: StateFlow<List<SignalReading>> = _history.asStateFlow()

    private val _monitoringError = MutableStateFlow<String?>(null)
    val monitoringError: StateFlow<String?> = _monitoringError.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _historyError = MutableStateFlow<String?>(null)
    val historyError: StateFlow<String?> = _historyError.asStateFlow()

    private val _graphWindow = MutableStateFlow(GraphWindow.THIRTY_SEC)
    val graphWindow: StateFlow<GraphWindow> = _graphWindow.asStateFlow()

    // In-memory rolling buffer for the live graph (last 5 min max @ up to 4/sec = 1200 pts)
    private val rollingBuffer = ArrayDeque<SignalReading>()
    private val _graphPoints = MutableStateFlow<List<SignalReading>>(emptyList())
    val graphPoints: StateFlow<List<SignalReading>> = _graphPoints.asStateFlow()

    private var monitoringJob: Job? = null
    private var lastPersistedAtElapsedMs = 0L
    private var lastPrunedAtElapsedMs = 0L

    init {
        viewModelScope.launch {
            try {
                dao.pruneOlderThan(System.currentTimeMillis() - HISTORY_RETENTION_MS)
                dao.removeSensitiveIdentifiers()
                lastPrunedAtElapsedMs = SystemClock.elapsedRealtime()
                dao.recent(100)
                    .catch { _historyError.value = "Could not load signal history." }
                    .collect { _history.value = it }
            } catch (_: Exception) {
                _historyError.value = "Could not prepare signal history."
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            try {
                dao.deleteAll()
                _historyError.value = null
            } catch (_: Exception) {
                _historyError.value = "Could not clear signal history."
            }
        }
    }

    fun onPhonePermissionDenied() {
        stop()
        _monitoringError.value = "Phone permission is needed to read cellular signal."
    }

    fun setCellInfoPermissionGranted(granted: Boolean) {
        _cellInfoPermissionGranted.value = granted
    }

    fun onTelephonyUnavailable() {
        stop()
        _monitoringError.value = "Cellular telephony is unavailable; Wi-Fi monitoring remains available."
    }

    fun start() {
        if (monitoringJob?.isActive == true) return
        _monitoringError.value = null
        monitoringJob = viewModelScope.launch {
            repository.observeSimSlots()
                .catch { error ->
                    _monitoringError.value = when (error) {
                        is SecurityException -> "Phone permission is needed to read cellular signal."
                        is UnsupportedOperationException ->
                            "Cellular telephony is unavailable; Wi-Fi monitoring remains available."
                        else -> "Signal monitoring stopped. Check your phone permissions and try again."
                    }
                }
                .collect { slots ->
                    _simSlots.value = slots
                    selectedReading(slots)?.let { acceptReading(it) }
                }
        }
    }

    fun stop() {
        monitoringJob?.cancel()
        monitoringJob = null
    }

    fun refresh() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                val slots = repository.readCurrentSimSlots()
                _simSlots.value = slots
                selectedReading(slots)?.let { acceptReading(it) }
                _monitoringError.value = null
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                _monitoringError.value = if (error is SecurityException) {
                    "Phone permission is needed to refresh cellular signal."
                } else {
                    "Could not refresh the latest Android-reported signal."
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    private fun selectedReading(slots: List<SimSlotReading>): SignalReading? =
        slots.firstOrNull { it.isDefaultDataSubscription }?.reading
            ?: slots.firstOrNull { it.isActive && it.reading != null }?.reading

    private suspend fun acceptReading(reading: SignalReading) {
        _latest.value = reading

        rollingBuffer.addLast(reading)
        val cutoff = System.currentTimeMillis() - GraphWindow.FIVE_MIN.seconds * 1000
        while (rollingBuffer.isNotEmpty() && rollingBuffer.first().timestampMs < cutoff) {
            rollingBuffer.removeFirst()
        }
        recomputeGraphWindow()

        val elapsedMs = SystemClock.elapsedRealtime()
        try {
            if (elapsedMs - lastPrunedAtElapsedMs >= HISTORY_PRUNE_INTERVAL_MS) {
                lastPrunedAtElapsedMs = elapsedMs
                dao.pruneOlderThan(System.currentTimeMillis() - HISTORY_RETENTION_MS)
            }
            if (elapsedMs - lastPersistedAtElapsedMs >= 2_000) {
                lastPersistedAtElapsedMs = elapsedMs
                dao.insert(
                    reading.copy(
                        pci = null,
                        tac = null,
                        cellId = null,
                        mcc = null,
                        mnc = null,
                        latitude = null,
                        longitude = null,
                        accuracyMeters = null
                    )
                )
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            _historyError.value = "Could not save signal history."
        }
    }

    fun setGraphWindow(window: GraphWindow) {
        _graphWindow.value = window
        recomputeGraphWindow()
    }

    private fun recomputeGraphWindow() {
        val cutoff = System.currentTimeMillis() - _graphWindow.value.seconds * 1000
        _graphPoints.value = rollingBuffer.filter { it.timestampMs >= cutoff }
    }

    private companion object {
        const val HISTORY_RETENTION_MS = 30L * 24 * 60 * 60 * 1000
        const val HISTORY_PRUNE_INTERVAL_MS = 24L * 60 * 60 * 1000
    }
}
