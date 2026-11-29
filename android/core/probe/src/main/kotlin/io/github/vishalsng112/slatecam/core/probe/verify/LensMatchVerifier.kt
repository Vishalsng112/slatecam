package io.github.vishalsng112.slatecam.core.probe.verify

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.SessionConfiguration
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import io.github.vishalsng112.slatecam.core.common.LensMatch
import io.github.vishalsng112.slatecam.core.common.LensSample
import io.github.vishalsng112.slatecam.core.probe.model.CameraInfo
import io.github.vishalsng112.slatecam.core.probe.model.VerificationCheck
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit

/**
 * Measures the converged 3A state of two same-facing lenses and reports the
 * trim the automatic switch path would apply. This is a measurement, not a
 * pass/fail gate on image quality: the check passes when both cameras produced
 * a usable sample.
 */
class LensMatchVerifier(private val context: Context) {

    fun verify(cameraA: CameraInfo, cameraB: CameraInfo): VerificationCheck {
        val started = System.currentTimeMillis()
        val a = measure(cameraA)
        if (a.sample == null) {
            return failure(cameraA, cameraB, "camera ${cameraA.id}: ${a.reason}", started)
        }
        val b = measure(cameraB)
        if (b.sample == null) {
            return failure(cameraA, cameraB, "camera ${cameraB.id}: ${b.reason}", started)
        }
        val trim = LensMatch.trim(a.sample, b.sample)
        return VerificationCheck(
            id = checkId(cameraA, cameraB),
            status = "pass",
            detail = "camera ${cameraA.id}→${cameraB.id} " +
                "${LensMatch.describe(trim)} " +
                "frames=${a.frames}/${b.frames}",
            durationMs = System.currentTimeMillis() - started,
        )
    }

    private data class Measurement(
        val sample: LensSample?,
        val frames: Int,
        val reason: String? = null,
    )

    private fun measure(camera: CameraInfo): Measurement {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val thread = HandlerThread("slatecam-lens-match-${camera.id}").apply { start() }
        val handler = Handler(thread.looper)
        val executor = Executor { handler.post(it) }
        var device: CameraDevice? = null
        var session: CameraCaptureSession? = null
        var reader: ImageReader? = null
        val samples = mutableListOf<LensSample>()
        try {
            val characteristics = manager.getCameraCharacteristics(camera.id)
            val map = characteristics.get(
                CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP,
            )
            val sizes = map?.getOutputSizes(ImageFormat.YUV_420_888).orEmpty()
            val size = sizes
                .filter { it.width <= 1280 && it.height <= 720 }
                .maxByOrNull { it.width * it.height }
                ?: sizes.minByOrNull { it.width * it.height }
                ?: Size(1280, 720)
            val localReader = ImageReader.newInstance(
                size.width,
                size.height,
                ImageFormat.YUV_420_888,
                2,
            )
            reader = localReader
            localReader.setOnImageAvailableListener({ imageReader ->
                runCatching { imageReader.acquireLatestImage()?.close() }
            }, handler)

            val openLatch = CountDownLatch(1)
            var openError: String? = null
            manager.openCamera(camera.id, executor, object : CameraDevice.StateCallback() {
                override fun onOpened(cameraDevice: CameraDevice) {
                    device = cameraDevice
                    openLatch.countDown()
                }

                override fun onDisconnected(cameraDevice: CameraDevice) {
                    cameraDevice.close()
                    openError = "disconnected"
                    openLatch.countDown()
                }

                override fun onError(cameraDevice: CameraDevice, error: Int) {
                    cameraDevice.close()
                    openError = "open error $error"
                    openLatch.countDown()
                }
            })
            if (!openLatch.await(5, TimeUnit.SECONDS)) openError = "open timed out"
            val opened = device
            if (openError != null || opened == null) {
                return Measurement(null, 0, openError ?: "null device")
            }

            val sessionLatch = CountDownLatch(1)
            var sessionError: String? = null
            val configuration = SessionConfiguration(
                SessionConfiguration.SESSION_REGULAR,
                listOf(android.hardware.camera2.params.OutputConfiguration(localReader.surface)),
                executor,
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(configured: CameraCaptureSession) {
                        session = configured
                        sessionLatch.countDown()
                    }

                    override fun onConfigureFailed(failed: CameraCaptureSession) {
                        sessionError = "onConfigureFailed"
                        sessionLatch.countDown()
                    }
                },
            )
            opened.createCaptureSession(configuration)
            if (!sessionLatch.await(5, TimeUnit.SECONDS)) sessionError = "session timed out"
            val configured = session
            if (sessionError != null || configured == null) {
                return Measurement(null, 0, sessionError ?: "null session")
            }

            val builder = opened.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
            builder.addTarget(localReader.surface)
            builder.set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
            builder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            builder.set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)

            val callback = object : CameraCaptureSession.CaptureCallback() {
                override fun onCaptureCompleted(
                    session: CameraCaptureSession,
                    request: CaptureRequest,
                    result: TotalCaptureResult,
                ) {
                    val gains = result.get(CaptureResult.COLOR_CORRECTION_GAINS)
                    val exposure = result.get(CaptureResult.SENSOR_EXPOSURE_TIME)
                    val iso = result.get(CaptureResult.SENSOR_SENSITIVITY)
                    if (gains == null || exposure == null || iso == null) return
                    val sample = LensSample(
                        exposureNs = exposure,
                        iso = iso,
                        wbRed = gains.red,
                        wbGreen = gains.greenEven,
                        wbBlue = gains.blue,
                    )
                    if (sample.isValid) {
                        synchronized(samples) { samples += sample }
                    }
                }
            }

            configured.setRepeatingRequest(builder.build(), callback, handler)
            val done = CountDownLatch(1)
            handler.postDelayed({ done.countDown() }, CAPTURE_MS)
            done.await(CAPTURE_MS + 2_000L, TimeUnit.MILLISECONDS)

            val snapshot = synchronized(samples) { samples.toList() }
            if (snapshot.isEmpty()) {
                return Measurement(null, 0, "no colour gains reported")
            }
            return Measurement(snapshot.last(), snapshot.size)
        } catch (t: Throwable) {
            return Measurement(null, 0, "${t.javaClass.simpleName}: ${t.message}")
        } finally {
            runCatching { session?.close() }
            runCatching { device?.close() }
            runCatching { reader?.close() }
            handler.postDelayed({ thread.quitSafely() }, 200)
        }
    }

    private fun failure(
        a: CameraInfo,
        b: CameraInfo,
        reason: String,
        started: Long,
    ): VerificationCheck = VerificationCheck(
        id = checkId(a, b),
        status = "fail",
        detail = reason,
        durationMs = System.currentTimeMillis() - started,
    )

    private fun checkId(a: CameraInfo, b: CameraInfo): String =
        "lensMatch_c${a.id}_c${b.id}"

    private companion object {
        const val CAPTURE_MS = 1_500L
    }
}
