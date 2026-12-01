package io.github.vishalsng112.slatecam.core.profile


data class InputProfile(
    val version: Int = 1,
    val deviceKey: String? = null,
    val cameraId: String? = null,
    val matrix: List<Float> = IDENTITY_MATRIX,
    val exposureTrim: Float = 1f,
    val saturationTrim: Float = 1f,
    val wbROffset: Float = 1f,
    val wbBOffset: Float = 1f,
    val shadowLift: Float = 0f,
) {
    init {
        require(matrix.size == 9) { "colour matrix must be 3x3" }
    }

    fun isIdentity(): Boolean =
        matrix == IDENTITY_MATRIX &&
            exposureTrim == 1f &&
            saturationTrim == 1f &&
            wbROffset == 1f &&
            wbBOffset == 1f &&
            shadowLift == 0f

    fun transform(r: Float, g: Float, b: Float): FloatArray {
        val wr = r * wbROffset
        val wg = g
        val wb = b * wbBOffset
        val mr = matrix[0] * wr + matrix[1] * wg + matrix[2] * wb
        val mg = matrix[3] * wr + matrix[4] * wg + matrix[5] * wb
        val mb = matrix[6] * wr + matrix[7] * wg + matrix[8] * wb

        var outR = mr * exposureTrim
        var outG = mg * exposureTrim
        var outB = mb * exposureTrim

        if (saturationTrim != 1f) {
            val luma = 0.2627f * outR + 0.6780f * outG + 0.0593f * outB
            outR = luma + (outR - luma) * saturationTrim
            outG = luma + (outG - luma) * saturationTrim
            outB = luma + (outB - luma) * saturationTrim
        }

        return floatArrayOf(
            outR + shadowLift,
            outG + shadowLift,
            outB + shadowLift,
        )
    }

    fun matrixArray(): FloatArray = matrix.toFloatArray()


    fun withLensTrim(
        exposureGain: Float,
        wbRedGain: Float,
        wbBlueGain: Float,
    ): InputProfile = copy(
        exposureTrim = exposureTrim * exposureGain,
        wbROffset = wbROffset * wbRedGain,
        wbBOffset = wbBOffset * wbBlueGain,
    )

    companion object {
        val IDENTITY_MATRIX = listOf(
            1f, 0f, 0f,
            0f, 1f, 0f,
            0f, 0f, 1f,
        )
        val IDENTITY = InputProfile()
    }
}
