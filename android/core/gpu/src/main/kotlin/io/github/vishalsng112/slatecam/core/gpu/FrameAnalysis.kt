package io.github.vishalsng112.slatecam.core.gpu


data class FrameAnalysis(
    val histogram: IntArray,
    val waveform: IntArray,
    val lumaGrid: FloatArray,
    val gridWidth: Int,
    val gridHeight: Int,
    val meanRed: Float = 0f,
    val meanGreen: Float = 0f,
    val meanBlue: Float = 0f,
)
