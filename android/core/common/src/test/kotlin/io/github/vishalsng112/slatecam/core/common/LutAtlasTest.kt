package io.github.vishalsng112.slatecam.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LutAtlasTest {

    @Test
    fun `33 cube packs into a square`() {
        val layout = LutAtlas.layout(33)
        assertEquals(6, layout.cols)
        assertEquals(6, layout.rows)
        assertEquals(198, layout.width)
        assertEquals(198, layout.height)
    }

    @Test
    fun `65 cube fits common texture limits`() {
        val layout = LutAtlas.layout(65)
        assertEquals(9, layout.cols)
        assertEquals(8, layout.rows)
        assertEquals(585, layout.width)
        assertEquals(520, layout.height)
        assertTrue(layout.width <= 4096 && layout.height <= 4096)
    }

    @Test
    fun `packed atlas has one pixel per texel`() {
        val size = 17
        val data = FloatArray(size * size * size * 3) { 0.5f }
        val layout = LutAtlas.layout(size)
        val pixels = LutAtlas.pack(size, data)
        assertEquals(layout.width * layout.height, pixels.size)
        assertEquals(0xFF808080.toInt(), pixels[0])
    }

    @Test
    fun `65 cube packs without a texture-size overflow`() {
        val size = 65
        val data = FloatArray(size * size * size * 3) { 1f }
        val pixels = LutAtlas.pack(size, data)
        assertEquals(585 * 520, pixels.size)
        assertEquals(0xFFFFFFFF.toInt(), pixels[584])
    }
}
