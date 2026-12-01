package io.github.vishalsng112.slatecam.core.common

import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt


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
