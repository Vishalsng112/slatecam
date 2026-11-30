package io.github.vishalsng112.slatecam.bridge

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LensSwitchReadinessTest {

    private fun ready(
        activeCameraId: String? = "4",
        targetId: String? = "4",
        isOpen: Boolean = true,
        pendingZoom: Boolean = false,
        zoomRatio: Float = 0.621f,
        targetZoom: Float? = 0.621f,
        receivedFrames: Long = 12L,
        startReceivedFrames: Long = 10L,
    ) = LensSwitchReadiness.isReady(
        activeCameraId = activeCameraId,
        targetId = targetId,
        isOpen = isOpen,
        pendingZoom = pendingZoom,
        zoomRatio = zoomRatio,
        targetZoom = targetZoom,
        receivedFrames = receivedFrames,
        startReceivedFrames = startReceivedFrames,
    )

    @Test
    fun `ready only after target session zoom and frames settle`() {
        assertFalse(ready(activeCameraId = "0"))
        assertFalse(ready(isOpen = false))
        assertFalse(ready(pendingZoom = true))
        assertFalse(ready(zoomRatio = 1.0f))
        assertFalse(ready(receivedFrames = 11L))
        assertTrue(ready())
    }

    @Test
    fun `direct switch does not require a zoom match`() {
        assertTrue(ready(zoomRatio = 3.0f, targetZoom = null))
    }

    @Test
    fun `missing target can never become ready`() {
        assertFalse(ready(targetId = null))
    }
}
