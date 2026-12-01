package io.github.vishalsng112.slatecam.core.codec

import org.junit.Assert.assertEquals
import org.junit.Test

class BitratePolicyTest {

    @Test
    fun `below the encoder floor is raised`() {
        assertEquals(1_000_000, BitratePolicy.clamp(500_000, 1_000_000..20_000_000))
    }

    @Test
    fun `above the encoder ceiling is lowered`() {
        assertEquals(20_000_000, BitratePolicy.clamp(40_000_000, 1_000_000..20_000_000))
    }

    @Test
    fun `inside the range is unchanged`() {
        assertEquals(12_000_000, BitratePolicy.clamp(12_000_000, 1_000_000..20_000_000))
    }

    @Test
    fun `missing range keeps a positive target`() {
        assertEquals(12_000_000, BitratePolicy.clamp(12_000_000, null))
        assertEquals(1, BitratePolicy.clamp(0, null))
    }

    @Test
    fun `presets stay inside the encoder`() {
        val presets = listOf(20_000_000, 40_000_000, 60_000_000, 80_000_000)
        assertEquals(
            listOf(20_000_000, 40_000_000),
            BitratePolicy.presetsWithin(presets, 1_000_000..50_000_000),
        )
    }

    @Test
    fun `narrow encoder falls back to its endpoints`() {
        val presets = listOf(20_000_000, 40_000_000)
        assertEquals(
            listOf(1_000_000, 10_000_000),
            BitratePolicy.presetsWithin(presets, 1_000_000..10_000_000),
        )
    }
}
