package io.github.vishalsng112.slatecam.core.probe.eval

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VerificationCoverageTest {

    @Test
    fun `a lower rate is covered by a verified higher rate`() {
        assertTrue(VerificationCoverage.covers(60, 24))
        assertTrue(VerificationCoverage.covers(60, 30))
        assertTrue(VerificationCoverage.covers(60, 60))
        assertTrue(VerificationCoverage.covers(30, 24))
    }

    @Test
    fun `a higher rate is not covered by a verified lower rate`() {
        assertFalse(VerificationCoverage.covers(30, 60))
        assertFalse(VerificationCoverage.covers(24, 30))
    }

    @Test
    fun `an absent rate covers nothing`() {
        assertFalse(VerificationCoverage.covers(null, 24))
        assertFalse(VerificationCoverage.covers(null, 60))
    }
}
