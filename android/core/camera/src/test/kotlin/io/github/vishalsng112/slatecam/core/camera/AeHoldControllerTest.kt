package io.github.vishalsng112.slatecam.core.camera

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AeHoldControllerTest {

    @Test
    fun `locks after sustained convergence`() {
        val hold = AeHoldController(lockAfterFrames = 3)
        hold.onLuma(0.45f)
        repeat(2) { hold.onFrame(converged = true, locked = false) }
        assertFalse(hold.lockRequested)
        hold.onFrame(converged = true, locked = false)
        assertTrue(hold.lockRequested)
    }

    @Test
    fun `small luma changes keep the lock`() {
        val hold = locked(lockAfterFrames = 2, unlockEv = 0.25f, unlockFrames = 3)
        repeat(10) {
            hold.onLuma(0.45f * 1.05f)
            hold.onFrame(converged = false, locked = true)
        }
        assertTrue(hold.lockRequested)
    }

    @Test
    fun `sustained scene change unlocks`() {
        val hold = locked(lockAfterFrames = 2, unlockEv = 0.25f, unlockFrames = 3)
        repeat(2) {
            hold.onLuma(0.80f)
            hold.onFrame(converged = false, locked = true)
        }
        assertTrue(hold.lockRequested)
        hold.onLuma(0.80f)
        assertFalse(hold.lockRequested)
    }

    @Test
    fun `single spike does not unlock`() {
        val hold = locked(lockAfterFrames = 2, unlockEv = 0.25f, unlockFrames = 3)
        hold.onLuma(0.80f)
        hold.onLuma(0.45f)
        hold.onLuma(0.45f)
        assertTrue(hold.lockRequested)
    }

    @Test
    fun `reset clears the lock`() {
        val hold = locked(lockAfterFrames = 1, unlockEv = 0.25f, unlockFrames = 2)
        hold.reset()
        assertFalse(hold.lockRequested)
    }

    @Test
    fun `operator lock survives a scene change and releases on demand`() {
        val hold = AeHoldController(lockAfterFrames = 2, unlockEv = 0.25f, unlockFrames = 2)
        hold.onLuma(0.45f)
        hold.setOperatorLock(true)
        assertTrue(hold.operatorLocked)
        assertTrue(hold.lockRequested)

        repeat(4) {
            hold.onLuma(0.90f)
            hold.onFrame(converged = false, locked = true)
        }
        assertTrue(hold.lockRequested)

        hold.setOperatorLock(false)
        assertFalse(hold.lockRequested)
        repeat(2) { hold.onFrame(converged = true, locked = false) }
        assertTrue(hold.lockRequested)
    }

    @Test
    fun `reset clears an operator lock`() {
        val hold = AeHoldController()
        hold.setOperatorLock(true)
        hold.reset()
        assertFalse(hold.operatorLocked)
        assertFalse(hold.lockRequested)
    }

    private fun locked(
        lockAfterFrames: Int,
        unlockEv: Float,
        unlockFrames: Int,
    ): AeHoldController {
        val hold = AeHoldController(lockAfterFrames, unlockEv, unlockFrames)
        hold.onLuma(0.45f)
        repeat(lockAfterFrames) {
            hold.onFrame(converged = true, locked = false)
        }
        check(hold.lockRequested)
        return hold
    }
}
