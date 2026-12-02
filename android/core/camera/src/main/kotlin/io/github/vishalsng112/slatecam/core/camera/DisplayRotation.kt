package io.github.vishalsng112.slatecam.core.camera

import android.view.Surface

object DisplayRotation {

    fun isPortrait(displayRotation: Int, panelLandscape: Boolean): Boolean {
        val quarterTurn = displayRotation == Surface.ROTATION_90 ||
            displayRotation == Surface.ROTATION_270
        return if (panelLandscape) quarterTurn else !quarterTurn
    }

    fun isReverseLandscape(displayRotation: Int, panelLandscape: Boolean): Boolean =
        displayRotation == if (panelLandscape) {
            Surface.ROTATION_180
        } else {
            Surface.ROTATION_270
        }

    fun glRotation(
        sensorOrientation: Int,
        displayRotation: Int,
        panelLandscape: Boolean,
    ): Int {
        val base = ((sensorOrientation % 360) + 360) % 360
        if (isPortrait(displayRotation, panelLandscape)) return base
        return if (isReverseLandscape(displayRotation, panelLandscape)) {
            (base + 180) % 360
        } else {
            base
        }
    }
}
