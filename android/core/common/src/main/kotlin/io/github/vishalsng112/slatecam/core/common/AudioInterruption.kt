package io.github.vishalsng112.slatecam.core.common

object AudioInterruption {
    fun shouldStop(focusChange: Int): Boolean = focusChange < 0
}
