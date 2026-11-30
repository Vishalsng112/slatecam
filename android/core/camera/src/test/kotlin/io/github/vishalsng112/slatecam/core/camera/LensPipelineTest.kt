package io.github.vishalsng112.slatecam.core.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LensPipelineTest {

    private fun physical(
        id: String,
        direct: Boolean = true,
        physicalId: String = id,
    ) = LensCandidate(
        id = id,
        physicalId = physicalId,
        logical = false,
        directReachable = direct,
        intrinsicZoomRatio = 1.0,
    )

    private fun logical(
        id: String,
        physicalId: String,
        stop: Double,
    ) = LensCandidate(
        id = id,
        physicalId = physicalId,
        logical = true,
        directReachable = false,
        stopRatio = stop,
    )

    @Test
    fun `exposed lens routes directly`() {
        val route = LensPipeline.route(
            LensTarget("0"),
            listOf(physical("0")),
        )
        assertEquals(LensRoute.Direct("0"), route)
    }

    @Test
    fun `hidden lens covered by a logical stop routes through it`() {
        val route = LensPipeline.route(
            LensTarget("2"),
            listOf(
                physical("0"),
                physical("2", direct = false),
                logical("4", physicalId = "2", stop = 0.621),
            ),
        )
        assertEquals(
            LensRoute.LogicalStop(
                cameraId = "4",
                stopRatio = 0.621,
                physicalCameraId = "2",
            ),
            route,
        )
    }

    @Test
    fun `explicit logical stop routes through the matching stop`() {
        val route = LensPipeline.route(
            LensTarget("4", stopRatio = 0.621),
            listOf(
                physical("0"),
                logical("4", physicalId = "2", stop = 0.621),
                logical("4b", physicalId = "0", stop = 1.0),
            ),
        )
        assertEquals(
            LensRoute.LogicalStop("4", 0.621, "2"),
            route,
        )
    }

    @Test
    fun `unknown lens is unavailable`() {
        val route = LensPipeline.route(LensTarget("9"), listOf(physical("0")))
        assertTrue(route is LensRoute.Unavailable)
    }

    @Test
    fun `hidden lens without a covering stop is unavailable`() {
        val route = LensPipeline.route(
            LensTarget("2"),
            listOf(physical("0"), physical("2", direct = false)),
        )
        assertTrue(route is LensRoute.Unavailable)
    }

    @Test
    fun `logical lens without a stop is rejected instead of guessing`() {
        val route = LensPipeline.route(
            LensTarget("4"),
            listOf(logical("4", physicalId = "2", stop = 0.621)),
        )
        assertTrue(route is LensRoute.Unavailable)
    }
}
