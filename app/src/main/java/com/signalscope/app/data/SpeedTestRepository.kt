package com.signalscope.app.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

class SpeedTestRepository(context: Context) {

    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    @Volatile
    private var activeConnection: HttpURLConnection? = null

    fun currentConnectionType(): String {
        val manager = connectivityManager ?: return "Unknown"
        val network = manager.activeNetwork ?: return "No active network"
        val capabilities = manager.getNetworkCapabilities(network) ?: return "Unknown"
        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Other network"
        }
    }

    fun cancelCurrentRequest() {
        activeConnection?.disconnect()
    }

    suspend fun runTest(onProgress: (String) -> Unit): SpeedTestRecord = try {
        withTimeout(TEST_TIMEOUT_MS) {
            withContext(Dispatchers.IO) {
                val startedAtNs = System.nanoTime()
                val connectionType = currentConnectionType()
                val latencySamples = mutableListOf<Long>()
                var failedProbes = 0

                onProgress("Measuring latency...")
                repeat(LATENCY_PROBE_COUNT) {
                    currentCoroutineContext().ensureActive()
                    try {
                        latencySamples += measureLatency()
                    } catch (error: Exception) {
                        if (error is CancellationException) throw error
                        currentCoroutineContext().ensureActive()
                        if (error is InterruptedException) throw error
                        failedProbes++
                    }
                }

                onProgress("Measuring download...")
                val downloadMbps = transferMbps(downloadBytes = DOWNLOAD_BYTES)

                onProgress("Measuring upload...")
                val uploadMbps = transferMbps(uploadBytes = UPLOAD_BYTES)
                currentCoroutineContext().ensureActive()

                val completedAtMs = System.currentTimeMillis()
                SpeedTestRecord(
                    completedAtMs = completedAtMs,
                    downloadMbps = downloadMbps,
                    uploadMbps = uploadMbps,
                    pingMs = SpeedTestMetrics.averageLatency(latencySamples),
                    jitterMs = SpeedTestMetrics.averageJitter(latencySamples),
                    failedHttpProbes = failedProbes,
                    latencyProbeCount = LATENCY_PROBE_COUNT,
                    connectionType = connectionType,
                    durationMs = ((System.nanoTime() - startedAtNs) / 1_000_000L).coerceAtLeast(0)
                )
            }
        }
    } catch (error: TimeoutCancellationException) {
        if (!currentCoroutineContext().isActive) throw error
        cancelCurrentRequest()
        throw SocketTimeoutException("Speed test exceeded its 60-second time limit.").also {
            it.initCause(error)
        }
    }

    private suspend fun measureLatency(): Long {
        currentCoroutineContext().ensureActive()
        val connection = openConnection(
            "$SPEED_TEST_BASE_URL/__down?bytes=0&cacheBust=${System.nanoTime()}"
        )
        return try {
            val startedAtNs = System.nanoTime()
            val statusCode = connection.responseCode
            if (statusCode !in 200..299) throw IOException("Latency probe returned HTTP $statusCode.")
            connection.inputStream.use { input ->
                val buffer = ByteArray(256)
                while (input.read(buffer) != -1) currentCoroutineContext().ensureActive()
            }
            ((System.nanoTime() - startedAtNs) / 1_000_000L).coerceAtLeast(1)
        } finally {
            closeConnection(connection)
        }
    }

    private suspend fun transferMbps(downloadBytes: Long? = null, uploadBytes: Long? = null): Double {
        currentCoroutineContext().ensureActive()
        val isDownload = downloadBytes != null
        val url = if (isDownload) {
            "$SPEED_TEST_BASE_URL/__down?bytes=$downloadBytes&cacheBust=${System.nanoTime()}"
        } else {
            "$SPEED_TEST_BASE_URL/__up"
        }
        val connection = openConnection(url)
        try {
            if (isDownload) {
                connection.requestMethod = "GET"
            } else {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setFixedLengthStreamingMode(uploadBytes!!)
            }

            val startedAtNs = System.nanoTime()
            if (isDownload) {
                val statusCode = connection.responseCode
                if (statusCode !in 200..299) throw IOException("Download test returned HTTP $statusCode.")
                var totalBytes = 0L
                connection.inputStream.use { input ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        totalBytes += read
                    }
                }
                if (totalBytes <= 0) throw IOException("Download test returned no data.")
                return SpeedTestMetrics.megabitsPerSecond(totalBytes, System.nanoTime() - startedAtNs)
            }

            val bytesToSend = uploadBytes!!
            connection.outputStream.use { output ->
                val buffer = ByteArray(16 * 1024)
                var remaining = bytesToSend
                while (remaining > 0) {
                    currentCoroutineContext().ensureActive()
                    val chunk = minOf(buffer.size.toLong(), remaining).toInt()
                    output.write(buffer, 0, chunk)
                    remaining -= chunk
                }
                output.flush()
            }
            val statusCode = connection.responseCode
            if (statusCode !in 200..299) throw IOException("Upload test returned HTTP $statusCode.")
            connection.errorStream?.close()
            return SpeedTestMetrics.megabitsPerSecond(bytesToSend, System.nanoTime() - startedAtNs)
        } finally {
            closeConnection(connection)
        }
    }

    private fun openConnection(address: String): HttpURLConnection {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECTION_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            useCaches = false
            setRequestProperty("Cache-Control", "no-cache")
        }
        activeConnection = connection
        return connection
    }

    private fun closeConnection(connection: HttpURLConnection) {
        connection.disconnect()
        if (activeConnection === connection) activeConnection = null
    }

    companion object {
        const val SPEED_TEST_BASE_URL = "https://speed.cloudflare.com"
        const val DOWNLOAD_BYTES = 5L * 1024 * 1024
        const val UPLOAD_BYTES = 1L * 1024 * 1024
        const val LATENCY_PROBE_COUNT = 5
        private const val CONNECTION_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 20_000
        private const val TEST_TIMEOUT_MS = 60_000L
    }
}

object SpeedTestMetrics {
    fun megabitsPerSecond(bytes: Long, elapsedNs: Long): Double {
        require(bytes > 0) { "Transferred bytes must be positive." }
        require(elapsedNs > 0) { "Elapsed time must be positive." }
        return bytes * 8.0 / (elapsedNs / 1_000_000_000.0) / 1_000_000.0
    }

    fun averageLatency(samplesMs: List<Long>): Double? =
        samplesMs.takeIf { it.isNotEmpty() }?.average()

    fun averageJitter(samplesMs: List<Long>): Double? =
        samplesMs.takeIf { it.size >= 2 }
            ?.zipWithNext { first, second -> kotlin.math.abs(second - first).toDouble() }
            ?.average()
}
