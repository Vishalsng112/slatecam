package io.github.vishalsng112.slatecam.core.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingStorageTest {

    @Test
    fun `required space includes the reserve`() {
        assertTrue(
            RecordingStorage.requiredFreeBytes(12_000_000L) >=
                RecordingStorage.MIN_FREE_RESERVE_BYTES,
        )
    }

    @Test
    fun `a high bitrate needs more than a low bitrate`() {
        val low = RecordingStorage.requiredFreeBytes(12_000_000L)
        val high = RecordingStorage.requiredFreeBytes(100_000_000L)
        assertTrue(high > low)
    }

    @Test
    fun `room is refused below the computed requirement`() {
        val required = RecordingStorage.requiredFreeBytes(50_000_000L)
        assertFalse(RecordingStorage.hasRoom(required - 1, 50_000_000L))
        assertTrue(RecordingStorage.hasRoom(required, 50_000_000L))
    }
}
