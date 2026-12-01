package io.github.vishalsng112.slatecam.core.common

object RecordingBattery {
    const val STOP_PERCENT = 5

    fun shouldStop(levelPercent: Int?, charging: Boolean): Boolean =
        !charging && levelPercent != null && levelPercent <= STOP_PERCENT
}
