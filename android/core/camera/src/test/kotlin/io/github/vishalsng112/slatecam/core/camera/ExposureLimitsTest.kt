package io.github.vishalsng112.slatecam.core.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExposureLimitsTest {

    @Test
    fun `fifty hertz floor is one fiftieth`() {
        assertEquals(
            1_000_000_000L / 50,
            ExposureLimits.maxExposureNs("50hz", region = "IN"),
        )
        assertEquals(
            1_000_000_000L / 50,
            ExposureLimits.clampExposure(
                1_000_000_000L / 30,
                "50hz",
                frameRate = 30,
                region = "IN",
            ),
        )
    }

    @Test
    fun `sixty hertz floor is one sixtieth`() {
        assertEquals(
            1_000_000_000L / 60,
            ExposureLimits.maxExposureNs("60hz", region = "US"),
        )
        assertEquals(
            1_000_000_000L / 60,
            ExposureLimits.maxExposureNs("auto", region = "US"),
        )
    }

    @Test
    fun `the frame period can tighten but never loosen the floor`() {
        assertEquals(
            1_000_000_000L / 60,
            ExposureLimits.clampExposure(
                1_000_000_000L / 30,
                "50hz",
                frameRate = 60,
                region = "IN",
            ),
        )
        assertEquals(
            1_000_000_000L / 50,
            ExposureLimits.clampExposure(
                1_000_000_000L / 30,
                "50hz",
                frameRate = 24,
                region = "IN",
            ),
        )
    }

    @Test
    fun `anti-banding off keeps the generic fifty hertz floor`() {
        assertTrue(
            ExposureLimits.maxExposureNs("off", region = "US") ==
                1_000_000_000L / 50,
        )
    }
}
