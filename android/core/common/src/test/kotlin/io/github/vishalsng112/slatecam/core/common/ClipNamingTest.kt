package io.github.vishalsng112.slatecam.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClipNamingTest {

    @Test
    fun `adds the mp4 extension when missing`() {
        assertEquals("Take 01.mp4", ClipNaming.sanitize("Take 01"))
    }

    @Test
    fun `does not duplicate an existing extension`() {
        assertEquals("Take 01.mp4", ClipNaming.sanitize("Take 01.mp4"))
    }

    @Test
    fun `replaces path and control characters`() {
        assertEquals("a_b_c.mp4", ClipNaming.sanitize("a/b\\c"))
    }

    @Test
    fun `rejects empty and punctuation-only names`() {
        assertNull(ClipNaming.sanitize(""))
        assertNull(ClipNaming.sanitize("   "))
        assertNull(ClipNaming.sanitize("..."))
    }

    @Test
    fun `caps a very long base name`() {
        val name = ClipNaming.sanitize("x".repeat(150))!!
        assertEquals(104, name.length)
    }
}
