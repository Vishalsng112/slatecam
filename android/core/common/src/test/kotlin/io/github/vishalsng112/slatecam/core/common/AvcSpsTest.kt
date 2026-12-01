package io.github.vishalsng112.slatecam.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AvcSpsTest {

    @Test
    fun `reads an avcC configuration record`() {
        val sps = AvcSps.parse(byteArrayOf(1, 0x64, 0x00, 0x28))
        assertEquals(100, sps?.profileIdc)
        assertEquals(40, sps?.levelIdc)
        assertEquals("High", sps?.profileName)
        assertEquals("4.0", sps?.level)
    }

    @Test
    fun `reads an annex b sps`() {
        val sps = AvcSps.parse(
            byteArrayOf(
                0, 0, 0, 1,
                0x67, 0x4D, 0x00, 0x1F,
                0x00, 0x00, 0x00,
            ),
        )
        assertEquals(77, sps?.profileIdc)
        assertEquals(31, sps?.levelIdc)
        assertEquals("Main", sps?.profileName)
        assertEquals("3.1", sps?.level)
    }

    @Test
    fun `returns null without a plausible sps`() {
        assertNull(AvcSps.parse(byteArrayOf(0, 0, 0, 0, 0x41, 0, 0, 0)))
        assertNull(AvcSps.parse(byteArrayOf(1, 0x64, 0x00, 0x00)))
    }
}
