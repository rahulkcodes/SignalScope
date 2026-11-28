package com.signalscope.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.signalscope.app.data.SignalDatabase
import com.signalscope.app.data.SpeedTestRecord
import com.signalscope.app.data.SpeedTestRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.currentCoroutineContext
import java.net.SocketTimeoutException

class SpeedTestViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = SpeedTestRepository(app)
    private val dao = SignalDatabase.get(app).speedTestDao()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _progress = MutableStateFlow<String?>(null)
    val progress: StateFlow<String?> = _progress.asStateFlow()

    private val _result = MutableStateFlow<SpeedTestRecord?>(null)
    val result: StateFlow<SpeedTestRecord?> = _result.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    val recentResults: StateFlow<List<SpeedTestRecord>> = dao.recent(
        sinceMs = System.currentTimeMillis() - HISTORY_RETENTION_MS,
        limit = 10
    ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private var testJob: Job? = null

    init {
        viewModelScope.launch {
            try {
                dao.pruneOlderThan(System.currentTimeMillis() - HISTORY_RETENTION_MS)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                _error.value = "Could not clean up expired speed-test history."
            }
        }
    }

    fun currentConnectionType(): String = repository.currentConnectionType()

    fun startTest() {
        if (testJob?.isActive == true) return
        _error.value = null
        _result.value = null
        _isRunning.value = true
        _progress.value = "Preparing test..."
        testJob = viewModelScope.launch {
            try {
                val testResult = repository.runTest { _progress.value = it }
                dao.insert(testResult)
                dao.pruneOlderThan(
                    testResult.completedAtMs - HISTORY_RETENTION_MS
                )
                _result.value = testResult
                _progress.value = "Test complete"
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                if (!currentCoroutineContext().isActive) {
                    throw CancellationException("Speed test canceled.").also {
                        it.initCause(error)
                    }
                }
                _error.value = if (error is SocketTimeoutException) {
                    "Speed test timed out. Check your connection and try again."
                } else {
                    "Speed test failed. Check your connection and try again."
                }
                _progress.value = null
            } finally {
                _isRunning.value = false
                testJob = null
            }
        }
    }

    fun cancelTest() {
        if (testJob?.isActive != true) return
        repository.cancelCurrentRequest()
        testJob?.cancel(CancellationException("Speed test canceled."))
        _progress.value = "Test canceled"
    }

    fun clearHistory() {
        cancelTest()
        viewModelScope.launch {
            try {
                dao.deleteAll()
                _result.value = null
                _error.value = null
                _progress.value = null
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                _error.value = "Could not clear speed-test history."
            }
        }
    }

    private companion object {
        const val HISTORY_RETENTION_MS = 30L * 24 * 60 * 60 * 1000
    }
}
