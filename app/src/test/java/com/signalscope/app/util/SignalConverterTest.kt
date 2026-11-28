package com.signalscope.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.Assert.assertThrows

class SignalConverterTest {

    @Test
    fun rsrpQualityIndexUsesExpectedAnchorsAndClamps() {
        assertEquals(100, SignalConverter.rsrpToPercent(-80))
        assertEquals(50, SignalConverter.rsrpToPercent(-90))
        assertEquals(25, SignalConverter.rsrpToPercent(-100))
        assertEquals(0, SignalConverter.rsrpToPercent(-120))
        assertEquals(0, SignalConverter.rsrpToPercent(-130))
    }

    @Test
    fun lteBandLookupReturnsNullOutsideCoveredRanges() {
        assertEquals(1, SignalConverter.lteBandForEarfcn(0))
        assertEquals(3, SignalConverter.lteBandForEarfcn(1200))
        assertEquals(41, SignalConverter.lteBandForEarfcn(39650))
        assertNull(SignalConverter.lteBandForEarfcn(-1))
        assertNull(SignalConverter.lteBandForEarfcn(600))
    }

    @Test
    fun wifiQualityIndexUsesConfigurableRssiRangeAndClamps() {
        assertEquals(0, SignalConverter.wifiRssiToPercent(-100))
        assertEquals(50, SignalConverter.wifiRssiToPercent(-75))
        assertEquals(100, SignalConverter.wifiRssiToPercent(-50))
        assertEquals(50, SignalConverter.wifiRssiToPercent(-60, minimumDbm = -90, maximumDbm = -30))
        assertEquals(0, SignalConverter.wifiRssiToPercent(-110))
        assertEquals(100, SignalConverter.wifiRssiToPercent(-40))
    }

    @Test
    fun wifiQualityIndexRejectsInvalidBounds() {
        assertThrows(IllegalArgumentException::class.java) {
            SignalConverter.wifiRssiToPercent(-60, minimumDbm = -50, maximumDbm = -100)
        }
    }
}
