package io.github.vishalsng112.slatecam.core.probe.eval

object VerificationCoverage {

    fun covers(verifiedFps: Int?, presetFps: Int): Boolean =
        verifiedFps != null && presetFps <= verifiedFps
}
