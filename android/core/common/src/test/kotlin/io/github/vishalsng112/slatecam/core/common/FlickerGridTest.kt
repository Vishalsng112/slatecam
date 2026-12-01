package io.github.vishalsng112.slatecam.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FlickerGridTest {

    @Test
    fun fiftyHertzUsesTheHundredHertzPeriod() {
        assertEquals(10_000_000L, FlickerGrid.stepNs("50hz", "IN")!!)
    }

    @Test
    fun sixtyHertzUsesTheHundredTwentyHertzPeriod() {
        assertEquals(8_333_333L, FlickerGrid.stepNs("60hz", "US")!!)
    }

    @Test
    fun autoUsesTheRegionMainsFrequency() {
        assertEquals(10_000_000L, FlickerGrid.stepNs("auto", "IN")!!)
        assertEquals(10_000_000L, FlickerGrid.stepNs("auto", "")!!)
        assertEquals(10_000_000L, FlickerGrid.stepNs("auto", null)!!)
        assertEquals(8_333_333L, FlickerGrid.stepNs("auto", "US")!!)
        assertEquals(8_333_333L, FlickerGrid.stepNs("auto", "us")!!)
    }

    @Test
    fun offHasNoMainsPeriod() {
        assertNull(FlickerGrid.stepNs("off", "IN"))
    }
}
