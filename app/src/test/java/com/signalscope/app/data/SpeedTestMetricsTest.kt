package com.signalscope.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeedTestMetricsTest {

    @Test
    fun calculatesMegabitsPerSecondFromBytesAndElapsedTime() {
        assertEquals(
            8.0,
            SpeedTestMetrics.megabitsPerSecond(bytes = 1_000_000, elapsedNs = 1_000_000_000),
            0.0001
        )
    }

    @Test
    fun calculatesMeanLatencyAndMeanAdjacentVariation() {
        assertEquals(40.0, SpeedTestMetrics.averageLatency(listOf(20, 40, 60))!!, 0.0001)
        assertEquals(20.0, SpeedTestMetrics.averageJitter(listOf(20, 40, 60))!!, 0.0001)
    }

    @Test
    fun doesNotInventLatencyOrJitterWithoutEnoughSamples() {
        assertNull(SpeedTestMetrics.averageLatency(emptyList()))
        assertNull(SpeedTestMetrics.averageJitter(emptyList()))
        assertNull(SpeedTestMetrics.averageJitter(listOf(25)))
    }
}
