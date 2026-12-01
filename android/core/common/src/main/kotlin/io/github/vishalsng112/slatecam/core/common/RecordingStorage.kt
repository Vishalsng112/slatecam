package io.github.vishalsng112.slatecam.core.common

object RecordingStorage {
    const val MIN_FREE_RESERVE_BYTES = 256L * 1024L * 1024L
    const val STOP_RESERVE_BYTES = 128L * 1024L * 1024L
    const val MIN_TAKE_SECONDS = 60L

    fun requiredFreeBytes(
        bitrateBps: Long,
        seconds: Long = MIN_TAKE_SECONDS,
    ): Long {
        val payload = bitrateBps.coerceAtLeast(0L) / 8L * seconds.coerceAtLeast(1L)
        return payload + MIN_FREE_RESERVE_BYTES
    }

    fun hasRoom(freeBytes: Long, bitrateBps: Long): Boolean =
        freeBytes >= requiredFreeBytes(bitrateBps)
}
