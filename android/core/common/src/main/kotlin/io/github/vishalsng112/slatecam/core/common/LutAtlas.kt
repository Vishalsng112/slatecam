package io.github.vishalsng112.slatecam.core.common

import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Packs a 3D LUT into a 2D atlas that fits common texture limits.
 *
 * The naive layout is `n*n` pixels wide and `n` tall. At n=65 that is 4225 px,
 * above the 4096 limit on many GPUs. Tiling the blue slices into a near-square
 * grid keeps 65³ inside a 585×520 texture and still samples with plain
 * GLES2 `texture2D`; no 3D-texture context is needed.
 */
object LutAtlas {
    data class Layout(
        val size: Int,
        val cols: Int,
        val rows: Int,
        val width: Int,
        val height: Int,
    )

    fun layout(size: Int): Layout {
        require(size > 1) { "LUT size must be > 1" }
        val cols = ceil(sqrt(size.toDouble())).toInt()
        val rows = (size + cols - 1) / cols
        return Layout(
            size = size,
            cols = cols,
            rows = rows,
            width = size * cols,
            height = size * rows,
        )
    }

    /** ARGB pixels in the same row-major order as the shader's tile lookup. */
    fun pack(size: Int, data: FloatArray): IntArray {
        require(data.size == size * size * size * 3) { "LUT data size mismatch" }
        val layout = layout(size)
        val pixels = IntArray(layout.width * layout.height)
        for (b in 0 until size) {
            val tileX = b % layout.cols
            val tileY = b / layout.cols
            for (g in 0 until size) {
                for (r in 0 until size) {
                    val source = ((b * size + g) * size + r) * 3
                    val red = (data[source] * 255f).roundToInt().coerceIn(0, 255)
                    val green = (data[source + 1] * 255f).roundToInt().coerceIn(0, 255)
                    val blue = (data[source + 2] * 255f).roundToInt().coerceIn(0, 255)
                    val x = tileX * size + r
                    val y = tileY * size + g
                    pixels[y * layout.width + x] =
                        (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
                }
            }
        }
        return pixels
    }
}
