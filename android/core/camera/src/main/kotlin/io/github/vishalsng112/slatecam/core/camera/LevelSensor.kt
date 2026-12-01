package io.github.vishalsng112.slatecam.core.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.WindowManager
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Gravity-referenced roll for the level overlay.
 *
 * The rotation vector is the primary source: it is already fused and stable.
 * Devices without one fall back to the accelerometer. The result is remapped to
 * the current display rotation so portrait and landscape share the same
 * horizon, and lightly low-passed so the line does not jitter.
 */
class LevelSensor(context: Context) {
    private val manager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private val rotationMatrix = FloatArray(9)
    private val remapped = FloatArray(9)
    private val orientation = FloatArray(3)

    private var listener: SensorEventListener? = null
    private var filteredRoll = 0f
    private var filteredPitch = 0f
    private var hasReading = false

    fun isAvailable(): Boolean =
        manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null ||
            manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null

    fun start(onReading: (Float, Float) -> Unit): Boolean {
        stop()
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?: return false
        hasReading = false
        val callback = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val (rawRoll, rawPitch) = if (event.sensor.type ==
                    Sensor.TYPE_ROTATION_VECTOR
                ) {
                    fromRotationVector(event.values)
                } else {
                    fromAccelerometer(event.values)
                }
                if (!hasReading) {
                    filteredRoll = rawRoll
                    filteredPitch = rawPitch
                    hasReading = true
                } else {
                    filteredRoll += (rawRoll - filteredRoll) * SMOOTHING
                    filteredPitch += (rawPitch - filteredPitch) * SMOOTHING
                }
                onReading(normalize(filteredRoll), filteredPitch)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        listener = callback
        manager.registerListener(callback, sensor, SensorManager.SENSOR_DELAY_GAME)
        return true
    }

    fun stop() {
        listener?.let { manager.unregisterListener(it) }
        listener = null
    }

    private fun fromRotationVector(values: FloatArray): Pair<Float, Float> {
        SensorManager.getRotationMatrixFromVector(rotationMatrix, values)
        val (axisX, axisY) = when (displayRotation()) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }
        SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remapped)
        SensorManager.getOrientation(remapped, orientation)
        return Math.toDegrees(orientation[2].toDouble()).toFloat() to
            Math.toDegrees(orientation[1].toDouble()).toFloat()
    }

    private fun fromAccelerometer(values: FloatArray): Pair<Float, Float> {
        val gx = values[0]
        val gy = values[1]
        val gz = values[2]
        val baseRoll = Math.toDegrees(
            atan2(-gx.toDouble(), gy.toDouble()),
        ).toFloat()
        val basePitch = Math.toDegrees(
            atan2(gz.toDouble(), sqrt((gx * gx + gy * gy).toDouble())),
        ).toFloat()
        val offset = when (displayRotation()) {
            Surface.ROTATION_90 -> -90f
            Surface.ROTATION_180 -> 180f
            Surface.ROTATION_270 -> 90f
            else -> 0f
        }
        return normalize(baseRoll + offset) to basePitch
    }

    private fun displayRotation(): Int = runCatching {
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.rotation
    }.getOrDefault(Surface.ROTATION_0)

    private fun normalize(degrees: Float): Float {
        var value = degrees % 360f
        if (value > 180f) value -= 360f
        if (value < -180f) value += 360f
        return value
    }

    private companion object {
        const val SMOOTHING = 0.25f
    }
}
