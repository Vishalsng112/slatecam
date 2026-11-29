package io.github.vishalsng112.slatecam.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LensMatchTest {

    private fun sample(
        exposureNs: Long = 16_666_666L,
        iso: Int = 400,
        wbR: Float = 1f,
        wbG: Float = 1f,
        wbB: Float = 1f,
    ) = LensSample(exposureNs, iso, wbR, wbG, wbB)

    @Test
    fun `same 3a reading is identity`() {
        val trim = LensMatch.trim(sample(), sample())
        assertTrue(trim.isIdentity)
    }

    @Test
    fun `brighter target lens is reduced by the exposure ratio`() {
        // Target needs twice the exposure value, so it is one stop brighter.
        val trim = LensMatch.trim(
            active = sample(exposureNs = 16_666_666L, iso = 400),
            target = sample(exposureNs = 33_333_333L, iso = 400),
        )
        assertEquals(0.5f, trim.exposureGain, 1e-4f)
    }

    @Test
    fun `darker target lens is raised within the stop limit`() {
        val trim = LensMatch.trim(
            active = sample(exposureNs = 33_333_333L, iso = 800),
            target = sample(exposureNs = 16_666_666L, iso = 200),
        )
        // Four stops of difference must clamp to one stop.
        assertEquals(2f, trim.exposureGain, 1e-4f)
    }

    @Test
    fun `lens matching never returns a white-balance trim`() {
        val trim = LensMatch.trim(
            active = sample(wbR = 4f, wbG = 1f, wbB = 4f),
            target = sample(wbR = 1f, wbG = 1f, wbB = 1f),
        )
        assertTrue(trim.isIdentity)
    }

    @Test
    fun `invalid samples do not produce a correction`() {
        val invalid = sample(exposureNs = 0L)
        assertTrue(LensMatch.trim(invalid, sample()).isIdentity)
        assertTrue(LensMatch.trim(sample(), invalid).isIdentity)
        assertTrue(LensMatch.trim(null, sample()).isIdentity)
    }

    @Test
    fun `scene refinement is a small residual and clamps`() {
        val outgoing = SceneColor(red = 0.50f, green = 0.50f, blue = 0.50f)
        val incoming = SceneColor(red = 0.55f, green = 0.50f, blue = 0.45f)
        val trim = LensMatch.refine(outgoing, incoming)
        assertTrue(trim.exposureGain < 1f)
    }

    @Test
    fun `scene refinement rejects a changed scene`() {
        val outgoing = SceneColor(0.50f, 0.50f, 0.50f)
        val veryDark = SceneColor(0.10f, 0.10f, 0.10f)
        assertTrue(LensMatch.refine(outgoing, veryDark).isIdentity)
    }

    @Test
    fun `scene refinement ignores dark or clipped frames`() {
        val normal = SceneColor(0.5f, 0.5f, 0.5f)
        val dark = SceneColor(0.001f, 0.001f, 0.001f)
        val clipped = SceneColor(1f, 1f, 1f)
        assertTrue(LensMatch.refine(normal, dark).isIdentity)
        assertTrue(LensMatch.refine(clipped, normal).isIdentity)
        assertTrue(LensMatch.refine(null, normal).isIdentity)
    }

    @Test
    fun `exposure trims combine and interpolate`() {
        val a = LensTrim(exposureGain = 1.2f)
        val b = LensTrim(exposureGain = 0.8f)
        assertEquals(0.96f, a.combinedWith(b).exposureGain, 1e-4f)
        assertEquals(1f, LensTrim.lerp(a, b, 0.5f).exposureGain, 1e-4f)
    }
}
