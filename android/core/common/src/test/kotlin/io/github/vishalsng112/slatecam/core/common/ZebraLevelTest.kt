package io.github.vishalsng112.slatecam.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class ZebraLevelTest {

    @Test
    fun `clamps below the floor`() {
        assertEquals(0.50f, ZebraLevel.clamp(0.2f))
    }

    @Test
    fun `clamps above white`() {
        assertEquals(1.0f, ZebraLevel.clamp(1.4f))
    }

    @Test
    fun `keeps a normal threshold`() {
        assertEquals(0.9f, ZebraLevel.clamp(0.9f))
        assertEquals(90, ZebraLevel.percent(0.9f))
        assertEquals(70, ZebraLevel.percent(0.7f))
    }

    @Test
    fun `percent rounds to the nearest IRE`() {
        assertEquals(95, ZebraLevel.percent(0.951f))
        assertEquals(50, ZebraLevel.percent(0.1f))
    }
}
