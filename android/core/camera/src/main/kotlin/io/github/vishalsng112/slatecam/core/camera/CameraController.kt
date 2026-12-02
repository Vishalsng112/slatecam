package io.github.vishalsng112.slatecam.core.camera

import android.content.Context
import android.graphics.Rect
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.DynamicRangeProfiles
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.SessionConfiguration
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.util.Range
import android.util.Size
import android.view.Surface
import io.github.vishalsng112.slatecam.core.common.FlickerGrid
import io.github.vishalsng112.slatecam.core.common.StabilizationMode
import io.github.vishalsng112.slatecam.core.common.LensSample
import io.github.vishalsng112.slatecam.core.common.ShutterAngle
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class CameraUiState(
    val isOpen: Boolean,
    val error: String? = null,
    val cameraId: String = "0",
    val cameraIds: List<String> = emptyList(),
    val cameraLabels: List<String> = emptyList(),
    val iso: Int,
    val isoMin: Int,
    val isoMax: Int,
    val shutterNs: Long,
    val shutterMinNs: Long,
    val shutterMaxNs: Long,
    val focusDiopters: Float,
    val focusMin: Float,
    val focusMax: Float,
    val focusShiftSpeed: Float = 2f,
    val whiteBalanceMode: String,
    val whiteBalanceModes: List<String>,
    val whiteBalanceKelvin: Int = ManualWhiteBalance.DEFAULT_KELVIN,
    val whiteBalanceTint: Int = ManualWhiteBalance.DEFAULT_TINT,
    val manualWhiteBalanceSupported: Boolean = false,
    val autoExposure: Boolean,
    val autoFocus: Boolean,
    val autoFocusSupported: Boolean = true,
    val focusMode: String = FocusMode.CONTINUOUS,
    val focusModes: List<String> = emptyList(),
    val focusLocked: Boolean = false,
    val focusLockAvailable: Boolean = false,
    val focusAreaMode: String = FocusAreaMode.WIDE.wire,
    val focusAreaModes: List<String> = FocusAreaMode.wireValues,
    val focusAreaAvailable: Boolean = false,
    val focusAreaReason: String = "",
    val afState: String = "inactive",
    val aeLocked: Boolean = false,
    val aeLockAvailable: Boolean = false,
    val previewWidth: Int,
    val previewHeight: Int,
    val previewRotationDegrees: Int,
    val glRotationDegrees: Int = 0,
    val encoderRotationDegrees: Int = 0,
    val recordingOrientationHint: Int = 0,
    val previewQuarterTurns: Int = 0,
    val zoomRatio: Float = 1f,
    val zoomMin: Float = 1f,
    val zoomMax: Float = 1f,
    val activePhysicalCameraId: String? = null,
    val isTenBit: Boolean = false,
    val shutterAngle: Float = 0f,
    val frameRate: Int = 30,
    val edgeMode: String = "off",
    val edgeModes: List<String> = emptyList(),
    val noiseReduction: String = "off",
    val noiseReductionModes: List<String> = emptyList(),
    val hotPixelMode: String = "off",
    val hotPixelModes: List<String> = emptyList(),
    val aberrationMode: String = "off",
    val aberrationModes: List<String> = emptyList(),
    val distortionMode: String = "off",
    val distortionModes: List<String> = emptyList(),
    val antibanding: String = "auto",
    val antibandingModes: List<String> = emptyList(),
    val shadingCorrection: Boolean = true,
    val shadingSupported: Boolean = false,
    val oisSupported: Boolean = false,
    val oisEnabled: Boolean = false,
    val eisSupported: Boolean = false,
    val eisEnabled: Boolean = false,
    val torchAvailable: Boolean = false,
    val torchEnabled: Boolean = false,
    val torchMode: String = "off",
    val stabilizationMode: String = StabilizationMode.OFF.wireValue,
    val exposureMode: String = ExposureMode.AE.wireValue,
    val exposureModes: List<String> = ExposureMode.wireValues,
) {
    val stabilizationModes: List<String>
        get() = StabilizationMode.available(
            ois = oisSupported,
            eis = eisSupported,
        )
}


private val TORCH_MODES = setOf("off", "on", "auto")

class CameraController(private val context: Context) {

    fun interface Listener {
        fun onState(state: CameraUiState)
    }

    var listener: Listener? = null

    var onExposureFrame: ((iso: Int, shutterNs: Long) -> Unit)? = null

    private val thread = HandlerThread("slatecam-camera").apply { start() }
    private val handler = Handler(thread.looper)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val callbackExecutor = Executor { command -> handler.post(command) }

    private var device: CameraDevice? = null
    private var currentCharacteristics: CameraCharacteristics? = null
    private var session: CameraCaptureSession? = null
    private var builder: CaptureRequest.Builder? = null
    private var previewSurface: Surface? = null

    private var previewSize = Size(1920, 1080)
    private var open = false
    private var errorMessage: String? = null
    private var cameraId = "0"
    private var preferredCameraId: String? = null
    private var activePhysicalCameraId: String? = null
    private var availableCameraIds: List<String> = emptyList()
    private var availableCameraLabels: List<String> = emptyList()

    private var isoMin = 100
    private var isoMax = 3200
    private var shutterMinNs = 1_000L
    private var shutterMaxNs = 1_000_000_000L
    private var sensorShutterMaxNs = 1_000_000_000L
    private val focus = FocusController { ensureFocusRamp() }
    private var wbModes: List<String> = listOf("auto")
    private var fpsRange: Range<Int>? = null

    private var iso = 400
    private var shutterNs = 1_000_000_000L / 50
    private var wbMode = "auto"
    private var wbKelvin = ManualWhiteBalance.DEFAULT_KELVIN
    private var wbTint = ManualWhiteBalance.DEFAULT_TINT
    private var wbRedGain = 1f
    private var wbGreenGain = 1f
    private var wbBlueGain = 1f
    private var gainsSeen = false
    private var lensSampleFrames = 0
    @Volatile
    private var latestLensSample: LensSample? = null
    private var manualWbSupported = false
    private var manualPreset = "daylight"
    private var manualPresetCct = 5500

    private var autoExposure = true
    private var exposureMode = ExposureMode.AE
    private val exposureController = ExposureController(deadBandEv = 0.15f)
    private val aeHold = AeHoldController()
    private var aeLockApplied = false
    private var lastMeteringNs = 0L
    private var lastMeterLogMs = 0L
    private var aeCompensationSteps = 0
    private var aeCompensationMin = 0
    private var aeCompensationMax = 0
    private var aeCompensationStepEv = 0f
    private var aeCompensationAccumulator = 0f
    private var lastPCompensationMs = 0L
    private var exposureEmitPending = false

    private var lastWbLog: String? = null
    private var focusRampScheduled = false
    private var lastFocusRampMs = 0L
    private var rotationDegrees = 0
    private var glRotationDegrees = 0
    private var encoderRotationDegrees = 0
    private var recordingOrientationHint = 0
    private var previewQuarterTurns = 0
    private var takeOrientation: TakeOrientation? = null
    private var initialized = false
    private var wantsTenBit = false
    private var tenBitActive = false
    private var retriedStandard = false

    private var edgeModes: List<String> = emptyList()
    private var noiseReductionModes: List<String> = emptyList()
    private var antibandingModes: List<String> = emptyList()
    private var hotPixelModes: List<String> = emptyList()
    private var hotPixelMode = "off"
    private var hotPixelChosen = false

    private var aberrationChosen = false
    private var distortionChosen = false
    private var aberrationMode = "off"
    private var distortionMode = "off"
    private var shadingModes: List<String> = emptyList()
    private var shadingCorrection = true
    private var shadingSupported = false
    private var oisModes: List<String> = emptyList()
    private var oisSupported = false
    private var oisEnabled = true
    private var videoStabilizationModes: List<String> = emptyList()
    private var eisSupported = false
    private var eisEnabled = true
    private var torchAvailable = false
    private var torchEnabled = false
    private var torchMode = "off"
    private var torchDarkFrames = 0
    private var torchBrightFrames = 0
    private var torchOnSinceMs = 0L
    private var stabilizationMode = StabilizationMode.OFF.wireValue
    private var stabilizationInitialized = false
    private var aberrationModes: List<String> = emptyList()
    private var distortionModes: List<String> = emptyList()

    private var edgeMode = "off"
    private var noiseReduction = "off"
    private var antibanding = "auto"
    private var modesVerified = false
    private var frameRate = 30
    private var timestampRealtime = false

    private val zoomRamp = SmoothZoom()
    private var zoomAnimating = false
    private var lastZoomTickMs = 0L
    private var zoomMin = 1f
    private var zoomMax = 1f
    private var zoomByRatioControl = false
    private var activeArray: Rect? = null
    private var sensorOrientation = 0
    private var lensFacing = CameraCharacteristics.LENS_FACING_BACK
    private var maxAfRegions = 0
    private var afRegion: Rect? = null

    private var targetFps = 30

    val isTimestampRealtime: Boolean get() = timestampRealtime

    val isTenBitActive: Boolean get() = tenBitActive


    fun latestLensSample(): LensSample? = latestLensSample

    fun open(
        previewTarget: Surface,
        width: Int,
        height: Int,
        tenBit: Boolean = false,
        cameraIdOverride: String? = null,
    ) {
        handler.post {
            try {
                closeInternal()
                previewSurface = previewTarget
                previewSize = Size(width, height)
                wantsTenBit = tenBit
                tenBitActive = false
                retriedStandard = false
                errorMessage = null

                val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                readCameraList(manager)
                val selectedId = cameraIdOverride
                    ?: preferredCameraId
                    ?: selectCamera(manager)
                val switchingCamera = selectedId != cameraId
                cameraId = selectedId
                preferredCameraId = selectedId
                activePhysicalCameraId = null
                wbRedGain = 1f
                wbGreenGain = 1f
                wbBlueGain = 1f
                gainsSeen = false
                lensSampleFrames = 0
                latestLensSample = null
                val characteristics = manager.getCameraCharacteristics(selectedId)
                currentCharacteristics = characteristics
                readCapabilities(characteristics)
                if (switchingCamera) {
                    zoomRamp.snapTo(1f)
                } else {
                    zoomRamp.stop()
                }

                manager.openCamera(selectedId, callbackExecutor, object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        device = camera
                        createSession()
                    }

                    override fun onDisconnected(camera: CameraDevice) {
                        camera.close()
                        device = null
                        open = false
                        errorMessage = "camera disconnected"
                        emit()
                    }

                    override fun onError(camera: CameraDevice, code: Int) {
                        camera.close()
                        device = null
                        open = false
                        errorMessage = "camera error $code"
                        emit()
                    }
                })
            } catch (t: Throwable) {
                open = false
                errorMessage = "${t.javaClass.simpleName}: ${t.message}"
                android.util.Log.w(
                    "SlateCam",
                    "open camera ${cameraId} failed: $errorMessage",
                )
                emit()
            }
        }
    }

    fun close() {
        handler.post {
            closeInternal()
            emit()
        }
    }


    fun closeBlocking(timeoutMs: Long = 2_000) {
        val latch = CountDownLatch(1)
        handler.post {
            closeInternal()
            emit()
            latch.countDown()
        }
        latch.await(timeoutMs, TimeUnit.MILLISECONDS)
    }

    fun refreshState() {
        handler.post { emit() }
    }

    fun setIso(value: Int) {
        handler.post {
            iso = value.coerceIn(isoMin, isoMax)
            exposureMode = ExposureMode.MANUAL
            autoExposure = false
            aeHold.reset()
            aeLockApplied = false
            applyAndEmit()
        }
    }

    private fun clampShutter(ns: Long): Long = ns.coerceIn(shutterMinNs, shutterMaxNs)

    private fun refreshShutterCeiling() {
        shutterMaxNs = ExposureLimits.clampExposure(
            sensorShutterMaxNs,
            antibanding,
            targetFps,
        )
        shutterNs = clampShutter(shutterNs)
    }

    fun setShutterNs(value: Long) {
        handler.post {
            shutterNs = clampShutter(value)
            android.util.Log.i(
                "SlateCamExposure",
                "shutter requested=$value applied=$shutterNs antibanding=$antibanding",
            )
            if (exposureMode != ExposureMode.SHUTTER_PRIORITY) {
                exposureMode = ExposureMode.MANUAL
            }
            autoExposure = false
            aeHold.reset()
            aeLockApplied = false
            lastMeteringNs = 0L
            applyAndEmit()
        }
    }

    fun setShutterAngle(degrees: Float) {
        handler.post {
            shutterNs = clampShutter(ShutterAngle.exposureNs(degrees, frameRate))
            if (exposureMode != ExposureMode.SHUTTER_PRIORITY) {
                exposureMode = ExposureMode.MANUAL
            }
            autoExposure = false
            aeHold.reset()
            aeLockApplied = false
            lastMeteringNs = 0L
            applyAndEmit()
        }
    }


    fun setTorchMode(mode: String) {
        handler.post {
            if (!torchAvailable) {
                emit()
                return@post
            }
            if (mode !in TORCH_MODES) return@post
            if (torchMode == mode) {
                emit()
                return@post
            }
            torchMode = mode
            torchDarkFrames = 0
            torchBrightFrames = 0
            val target = when (mode) {
                "on" -> true
                "off" -> false
                else -> torchEnabled
            }
            if (target != torchEnabled) {
                torchEnabled = target
                if (target) torchOnSinceMs = SystemClock.elapsedRealtime()
                applyTorch()
            } else {
                emit()
            }
        }
    }

    private fun applyTorch() {
        if (open) {
            applyAndEmit()
        } else {
            runCatching {
                val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                manager.setTorchMode(cameraId, torchEnabled)
            }.onFailure {
                android.util.Log.w("SlateCam", "torch ${if (torchEnabled) "on" else "off"} failed: ${it.message}")
            }
            emit()
        }
    }


    private fun evaluateTorchAuto(nowMs: Long) {
        if (torchMode != "auto" || !torchAvailable) return
        val dark = iso >= isoMax * 0.60f
        val bright = iso <= isoMax * 0.15f
        if (torchEnabled) {
            torchBrightFrames = if (bright) torchBrightFrames + 1 else 0
            torchDarkFrames = 0
            if (torchBrightFrames >= 90 && nowMs - torchOnSinceMs >= 3_000L) {
                torchEnabled = false
                torchBrightFrames = 0
                applyAndEmit()
            }
        } else {
            torchDarkFrames = if (dark) torchDarkFrames + 1 else 0
            torchBrightFrames = 0
            if (torchDarkFrames >= 20) {
                torchEnabled = true
                torchOnSinceMs = nowMs
                torchDarkFrames = 0
                applyAndEmit()
            }
        }
    }

    fun setExposureMode(mode: String) {
        val selected = ExposureMode.fromWire(mode)
        handler.post {
            exposureMode = selected
            autoExposure = selected == ExposureMode.AE ||
                selected == ExposureMode.PROGRAM
            aeHold.reset()
            aeLockApplied = false
            lastMeteringNs = 0L
            if (!autoExposure) shutterNs = clampShutter(shutterNs)
            if (selected == ExposureMode.AE || selected == ExposureMode.PROGRAM) {
                aeCompensationSteps = 0
                aeCompensationAccumulator = 0f
            }
            applyAndEmit()
        }
    }


    fun setCameraId(id: String, allowUnlisted: Boolean = false) {
        handler.post {
            if (id == cameraId) return@post
            if (!allowUnlisted && id !in availableCameraIds) return@post

            preferredCameraId = id
            val target = previewSurface
            val width = previewSize.width
            val height = previewSize.height
            val tenBit = wantsTenBit
            if (open && target != null) {
                open(target, width, height, tenBit, id)
            } else {
                cameraId = id
                emit()
            }
        }
    }


    fun setZoomRatio(ratio: Float) {
        handler.post {
            if (!zoomRamp.retarget(ratio)) {
                if (zoomAnimating) {
                    stopZoomRamp()
                    applyAndEmit()
                }
                return@post
            }
            if (!zoomAnimating) {
                zoomAnimating = true
                lastZoomTickMs = SystemClock.elapsedRealtime()
                handler.postDelayed(zoomRampTick, ZOOM_TICK_MS)
            }
        }
    }


    private val zoomRampTick = object : Runnable {
        override fun run() {
            if (!zoomAnimating) return
            if (!open) {
                zoomAnimating = false
                return
            }
            val now = SystemClock.elapsedRealtime()
            val dt = (now - lastZoomTickMs) / 1000f
            lastZoomTickMs = now
            val moving = zoomRamp.advance(dt)
            zoomAnimating = moving
            applyAndEmit()
            if (moving) handler.postDelayed(this, ZOOM_TICK_MS)
        }
    }

    private fun stopZoomRamp() {
        zoomAnimating = false
        handler.removeCallbacks(zoomRampTick)
        zoomRamp.stop()
    }

    fun setFrameRate(fps: Int) {
        targetFps = fps.coerceIn(1, 240)
        handler.post {
            val characteristics = currentCharacteristics ?: return@post
            fpsRange = pickFpsRange(characteristics, targetFps)
            frameRate = fpsRange?.upper ?: targetFps
            refreshShutterCeiling()
            applyAndEmit()
        }
    }

    fun configure(
        width: Int,
        height: Int,
        fps: Int,
        tenBit: Boolean,
        cameraIdOverride: String? = null,
    ) {
        targetFps = fps.coerceIn(1, 240)
        handler.post {
            previewSize = Size(width, height)
            wantsTenBit = tenBit
            val target = previewSurface
            if (open && target != null) {
                open(target, width, height, tenBit, cameraIdOverride ?: cameraId)
            } else {
                emit()
            }
        }
    }


    fun setTenBit(enabled: Boolean) {
        handler.post {
            if (wantsTenBit == enabled) return@post
            val target = previewSurface ?: return@post
            open(target, previewSize.width, previewSize.height, enabled, cameraId)
        }
    }


    fun submitMetering(lumaGrid: FloatArray, gridWidth: Int, gridHeight: Int) {
        if (gridWidth <= 0 || gridHeight <= 0 ||
            lumaGrid.size < gridWidth * gridHeight
        ) {
            return
        }
        handler.post {
            if (session == null || builder == null) return@post
            val sample = ExposureMeter.measure(
                MeteringMode.MULTI,
                lumaGrid,
                gridWidth,
                gridHeight,
            ) ?: return@post

            if (autoExposure && exposureMode == ExposureMode.AE) {
                aeHold.onLuma(sample.measuredLuma)
                return@post
            }
            if (exposureMode == ExposureMode.MANUAL) return@post
            if (aeHold.operatorLocked) return@post

            val now = SystemClock.elapsedRealtimeNanos()
            val elapsed = if (lastMeteringNs == 0L) {
                DEFAULT_METERING_SECONDS
            } else {
                ((now - lastMeteringNs) / 1_000_000_000f)
            }
            lastMeteringNs = now

            val nowMs = SystemClock.elapsedRealtime()
            if (nowMs - lastMeterLogMs >= 1_000L) {
                lastMeterLogMs = nowMs
                android.util.Log.i(
                    "SlateCamMeter",
                    "measured=${sample.measuredLuma} target=${sample.targetLuma} " +
                        "ev=${sample.errorEv} exposure=${exposureMode.wireValue} " +
                        "iso=$iso comp=$aeCompensationSteps",
                )
            }

            if (exposureMode == ExposureMode.PROGRAM && autoExposure) {
                if (aeCompensationMax <= aeCompensationMin ||
                    aeCompensationStepEv <= 0f
                ) {
                    return@post
                }
                val nowMs = SystemClock.elapsedRealtime()
                if (nowMs - lastPCompensationMs < 200L) return@post
                lastPCompensationMs = nowMs
                if (kotlin.math.abs(sample.errorEv) < P_DEAD_BAND_EV) {
                    aeCompensationAccumulator = 0f
                    return@post
                }
                val correctionEv = exposureController.correctionEv(
                    sample,
                    P_UPDATE_SECONDS,
                    METERING_SPEED,
                )
                if (correctionEv == 0f) return@post
                aeCompensationAccumulator += correctionEv / aeCompensationStepEv
                val deltaSteps = aeCompensationAccumulator
                    .roundToInt()
                    .coerceIn(-1, 1)
                if (deltaSteps == 0) return@post
                val next = (aeCompensationSteps + deltaSteps)
                    .coerceIn(aeCompensationMin, aeCompensationMax)
                aeCompensationAccumulator -= deltaSteps
                if (next != aeCompensationSteps) {
                    aeCompensationSteps = next
                    applyAndEmit()
                } else {
                    aeCompensationAccumulator = 0f
                }
                return@post
            }

            val next = exposureController.nextIso(
                sample,
                iso,
                isoMin,
                isoMax,
                elapsed,
                METERING_SPEED,
            )
            if (next != iso) {
                iso = next
                applyAndEmit()
            }
        }
    }


    fun setFocusPoint(bufferX: Float, bufferY: Float) {
        handler.post {
            when (focus.onPointFocus(SystemClock.elapsedRealtime())) {
                FocusController.PointFocus.IGNORE -> return@post
                FocusController.PointFocus.HARDWARE -> {
                    if (maxAfRegions <= 0) return@post
                    if (focus.isContinuous) {
                        if (!focus.setAreaPoint(bufferX, bufferY, maxAfRegions)) {
                            return@post
                        }
                    } else {
                        afRegion = activeRegionFor(bufferX, bufferY, LEGACY_AF_REGION_FRACTION)
                            ?: return@post
                    }
                    refreshAfRegion()
                    applyAndEmit()
                    if (focus.consumeTrigger()) triggerAf()
                }
            }
        }
    }


    private fun activeRegionFor(
        bufferX: Float,
        bufferY: Float,
        fraction: Float = LEGACY_AF_REGION_FRACTION,
    ): Rect? {
        val array = activeArray ?: return null
        if (previewSize.width <= 0 || previewSize.height <= 0) return null
        val streamAspect = previewSize.width.toFloat() / previewSize.height
        val activeAspect = array.width().toFloat() / array.height()
        val base = if (streamAspect > activeAspect) {
            val height = (array.width() / streamAspect).roundToInt().coerceAtLeast(1)
            Rect(
                array.left,
                array.centerY() - height / 2,
                array.right,
                array.centerY() + height / 2,
            )
        } else {
            val width = (array.height() * streamAspect).roundToInt().coerceAtLeast(1)
            Rect(
                array.centerX() - width / 2,
                array.top,
                array.centerX() + width / 2,
                array.bottom,
            )
        }
        val zoom = zoomRamp.value.coerceAtLeast(1f)
        val cropWidth = (base.width() / zoom).roundToInt().coerceAtLeast(1)
        val cropHeight = (base.height() / zoom).roundToInt().coerceAtLeast(1)
        val crop = Rect(
            base.centerX() - cropWidth / 2,
            base.centerY() - cropHeight / 2,
            base.centerX() + cropWidth / 2,
            base.centerY() + cropHeight / 2,
        )
        val x = (crop.left + bufferX.coerceIn(0f, 1f) * crop.width()).roundToInt()
        val y = (crop.top + (1f - bufferY.coerceIn(0f, 1f)) * crop.height()).roundToInt()
        val half = (kotlin.math.min(crop.width(), crop.height()) *
            fraction.coerceIn(MIN_AF_REGION_FRACTION, 1f) / 2f)
            .roundToInt()
            .coerceAtLeast(4)
        val centerX = x.coerceIn(crop.left + half, (crop.right - half).coerceAtLeast(crop.left + half))
        val centerY = y.coerceIn(crop.top + half, (crop.bottom - half).coerceAtLeast(crop.top + half))
        return Rect(
            centerX - half,
            centerY - half,
            centerX + half,
            centerY + half,
        )
    }

    fun setFocusAreaMode(value: String) {
        handler.post {
            if (!focus.setAreaMode(value, maxAfRegions)) return@post
            refreshAfRegion()
            applyAndEmit()
        }
    }

    private fun refreshAfRegion() {
        if (!focus.isContinuous) return
        if (maxAfRegions <= 0) {
            afRegion = null
            return
        }
        afRegion = when (focus.areaMode) {
            FocusAreaMode.WIDE -> activeRegionFor(0.5f, 0.5f, 0.8f)
            FocusAreaMode.CENTER -> activeRegionFor(0.5f, 0.5f, focus.areaMode.fraction)
            else -> activeRegionFor(focus.areaX, focus.areaY, focus.areaMode.fraction)
        }
    }

    private fun triggerAf() {
        val request = builder ?: return
        val captureSession = session ?: return
        android.util.Log.i(
            "SlateCamFocus",
            "trigger mode=${focus.mode} region=${afRegion != null}",
        )
        runCatching {
            request.set(CaptureRequest.CONTROL_AF_TRIGGER, CameraMetadata.CONTROL_AF_TRIGGER_START)
            captureSession.capture(request.build(), null, handler)
            request.set(CaptureRequest.CONTROL_AF_TRIGGER, CameraMetadata.CONTROL_AF_TRIGGER_IDLE)
            captureSession.setRepeatingRequest(request.build(), captureCallback, handler)
        }
    }

    fun setFocusDiopters(value: Float) {
        handler.post {
            afRegion = null
            if (focus.selectManual(value, SystemClock.elapsedRealtime())) {
                applyAndEmit()
            }
        }
    }

    fun setFocusPullDiopters(value: Float) {
        handler.post {
            afRegion = null
            if (focus.setManualImmediate(value, SystemClock.elapsedRealtime())) {
                applyAndEmit()
            }
        }
    }

    private fun ensureFocusRamp() {
        if (!focus.isRamping || focusRampScheduled) return
        focusRampScheduled = true
        lastFocusRampMs = SystemClock.elapsedRealtime()
        handler.postDelayed(focusRampTick, FOCUS_RAMP_MS)
    }

    private val focusRampTick = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            val seconds = ((now - lastFocusRampMs).coerceAtLeast(1L)) / 1000f
            lastFocusRampMs = now
            val moving = focus.advanceRamp(seconds, now)
            applyAndEmit()
            if (moving) {
                handler.postDelayed(this, FOCUS_RAMP_MS)
            } else {
                focusRampScheduled = false
            }
        }
    }

    fun setWhiteBalanceMode(mode: String) {
        handler.post {
            val manual = mode == ManualWhiteBalance.WIRE_VALUE
            if (manual.not() && mode !in wbModes) return@post
            if (manual && !manualWbSupported) return@post
            val preset = ManualWhiteBalance.presetForMode(mode)
            val presetValues = preset?.let { it.cct to ManualWhiteBalance.DEFAULT_TINT }
            val unchanged = wbMode == mode &&
                (presetValues == null || (wbKelvin to wbTint) == presetValues)
            if (unchanged) return@post
            if (presetValues != null) {
                wbKelvin = presetValues.first
                wbTint = presetValues.second
            }
            wbMode = mode
            applyAndEmit()
        }
    }


    fun setManualWhiteBalance(kelvin: Int, tint: Int) {
        handler.post {
            wbKelvin = ManualWhiteBalance.clampKelvin(kelvin)
            wbTint = ManualWhiteBalance.clampTint(tint)
            val previousPreset = manualPreset
            if (!manualWbSupported || !selectManualPreset()) {
                emit()
                return@post
            }
            val changed = wbMode != ManualWhiteBalance.WIRE_VALUE ||
                previousPreset != manualPreset
            wbMode = ManualWhiteBalance.WIRE_VALUE
            if (changed) applyAndEmit() else emit()
        }
    }


    private fun selectManualPreset(): Boolean {
        val preset = ManualWhiteBalance.presetFor(wbKelvin, wbModes) ?: return false
        manualPreset = preset.mode
        manualPresetCct = preset.cct
        return true
    }


    fun restoreWhiteBalance(mode: String, kelvin: Int, tint: Int) {
        handler.post {
            wbKelvin = ManualWhiteBalance.clampKelvin(kelvin)
            wbTint = ManualWhiteBalance.clampTint(tint)
            wbMode = mode
            emit()
        }
    }


    fun setFocusLock(enabled: Boolean) {
        handler.post {
            if (focus.setLensLock(enabled)) {
                android.util.Log.i(
                    "SlateCamFocusLock",
                    "locked=${focus.lensLocked} diopters=${focus.lockDiopters} " +
                        "mode=${focus.mode}",
                )
                applyAndEmit()
            }
        }
    }


    fun setAeLock(enabled: Boolean) {
        handler.post {
            val supported = exposureMode == ExposureMode.AE ||
                exposureMode == ExposureMode.PROGRAM
            if (enabled && !supported) return@post
            if (enabled == aeHold.operatorLocked) return@post
            aeHold.setOperatorLock(enabled)
            aeLockApplied = aeHold.lockRequested
            lastMeteringNs = 0L
            android.util.Log.i(
                "SlateCamAeLock",
                "locked=$enabled exposure=${exposureMode.wireValue}",
            )
            applyAndEmit()
        }
    }

    fun setFocusMode(mode: String) {
        handler.post {
            if (!focus.selectMode(mode, SystemClock.elapsedRealtime())) return@post
            if (focus.mode == FocusMode.MANUAL) {
                afRegion = null
            }
            android.util.Log.i(
                "SlateCamFocus",
                "mode=${focus.mode} available=${focus.availableModes} " +
                    "afRegion=${afRegion != null}",
            )
            applyAndEmit()
            if (focus.consumeTrigger()) triggerAf()
        }
    }

    fun restoreFocusMode(mode: String) {
        focus.restorePreferredMode(mode)
    }

    private fun availableStabilizationModes(): List<String> =
        StabilizationMode.available(
            ois = oisSupported,
            eis = eisSupported,
        )


    fun setStabilization(mode: String) {
        handler.post {
            val requested = StabilizationMode.fromWire(mode)
            val resolved = if (requested.wireValue in availableStabilizationModes()) {
                requested
            } else {
                StabilizationMode.OFF
            }
            if (stabilizationMode == resolved.wireValue) return@post
            stabilizationMode = resolved.wireValue
            oisEnabled = resolved == StabilizationMode.OIS
            eisEnabled = resolved == StabilizationMode.EIS
            applyAndEmit()
        }
    }

    fun setEdgeMode(mode: String) {
        handler.post {
            if (mode !in edgeModes) return@post
            edgeMode = mode
            applyAndEmit()
        }
    }

    fun setNoiseReduction(mode: String) {
        handler.post {
            if (mode !in noiseReductionModes) return@post
            noiseReduction = mode
            applyAndEmit()
        }
    }

    fun setHotPixelMode(mode: String) {
        handler.post {
            if (mode !in hotPixelModes) return@post
            hotPixelMode = mode
            hotPixelChosen = true
            applyAndEmit()
        }
    }

    fun setAberrationMode(mode: String) {
        handler.post {
            if (mode !in aberrationModes) return@post
            aberrationMode = mode
            aberrationChosen = true
            applyAndEmit()
        }
    }

    fun setDistortionMode(mode: String) {
        handler.post {
            if (mode !in distortionModes) return@post
            distortionMode = mode
            distortionChosen = true
            applyAndEmit()
        }
    }

    fun setAntibanding(mode: String) {
        handler.post {
            if (mode !in antibandingModes) return@post
            antibanding = mode
            refreshShutterCeiling()
            android.util.Log.i(
                "SlateCamExposure",
                "antibanding=$mode shutterNs=$shutterNs",
            )
            applyAndEmit()
        }
    }


    fun setShadingCorrection(enabled: Boolean) {
        handler.post {
            if (shadingCorrection == enabled) return@post
            shadingCorrection = enabled
            applyAndEmit()
        }
    }

    fun shutdown() {
        handler.post {
            closeInternal()
            emit()
            thread.quitSafely()
        }
    }

    private fun selectCamera(manager: CameraManager): String {
        val ids = manager.cameraIdList
        val back = ids.firstOrNull { id ->
            runCatching {
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            }.getOrDefault(false)
        }
        return back ?: ids.firstOrNull() ?: error("no cameras available")
    }

    private fun readCameraList(manager: CameraManager) {
        val ids = runCatching { manager.cameraIdList.toList() }.getOrDefault(emptyList())
        availableCameraIds = ids
        availableCameraLabels = ids.map { id ->
            val facing = runCatching {
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.LENS_FACING)
            }.getOrNull()
            val facingName = when (facing) {
                CameraCharacteristics.LENS_FACING_FRONT -> "front"
                CameraCharacteristics.LENS_FACING_BACK -> "back"
                CameraCharacteristics.LENS_FACING_EXTERNAL -> "external"
                else -> "camera"
            }
            "$id · $facingName"
        }
    }

    private fun readCapabilities(characteristics: CameraCharacteristics) {
        torchAvailable =
            characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        if (!torchAvailable) torchEnabled = false
        aeHold.reset()
        aeLockApplied = false
        val sens = characteristics.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
        isoMin = sens?.lower ?: 100
        isoMax = sens?.upper ?: 3200

        val exposure = characteristics.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
        shutterMinNs = exposure?.lower ?: 1_000L
        sensorShutterMaxNs = exposure?.upper ?: 1_000_000_000L

        val compensation = characteristics.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)
        aeCompensationStepEv = characteristics
            .get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)
            ?.toFloat()
            ?.takeIf { it > 0f }
            ?: 0f
        if (compensation != null && aeCompensationStepEv > 0f) {
            aeCompensationMin = compensation.lower
            aeCompensationMax = compensation.upper
        } else {
            aeCompensationMin = 0
            aeCompensationMax = 0
        }
        aeCompensationSteps = aeCompensationSteps.coerceIn(aeCompensationMin, aeCompensationMax)
        aeCompensationAccumulator = 0f

        focus.bind(
            halModes = characteristics.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)
                ?.map { FocusMode.halName(it) }
                ?.filterNotNull()
                ?.distinct()
                ?: emptyList(),
            minimumFocusDistance = characteristics
                .get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)
                ?: 0f,
        )

        oisModes = characteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
            ?.map(::oisModeName)
            ?.distinct()
            ?: emptyList()
        oisSupported = "on" in oisModes
        videoStabilizationModes =
            characteristics.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)
                ?.map(::videoStabilizationName)
                ?.distinct()
                ?: emptyList()
        eisSupported = "on" in videoStabilizationModes

        wbModes = characteristics.get(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES)
            ?.map(::awbModeName)
            ?.distinct()
            ?: listOf("auto")
        manualWbSupported = selectManualPreset()

        wbMode = ManualWhiteBalance.restoreMode(wbMode, wbModes, manualWbSupported)
        ManualWhiteBalance.presetForMode(wbMode)?.let { preset ->
            wbKelvin = preset.cct
            wbTint = ManualWhiteBalance.DEFAULT_TINT
        }
        if (!initialized) {
            iso = 400.coerceIn(isoMin, isoMax)
            shutterNs = (1_000_000_000L / 50).coerceIn(shutterMinNs, shutterMaxNs)
            focus.resetLensPosition()
            initialized = true
        } else {
            iso = iso.coerceIn(isoMin, isoMax)
            shutterNs = shutterNs.coerceIn(shutterMinNs, shutterMaxNs)
        }

        fpsRange = pickFpsRange(characteristics, targetFps)
        frameRate = fpsRange?.upper ?: targetFps
        timestampRealtime = characteristics.get(CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE) ==
            CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE_REALTIME
        if (!stabilizationInitialized) {
            stabilizationMode = when {
                oisSupported -> StabilizationMode.OIS.wireValue
                eisSupported -> StabilizationMode.EIS.wireValue
                else -> StabilizationMode.OFF.wireValue
            }
            stabilizationInitialized = true
        } else if (stabilizationMode !in availableStabilizationModes()) {
            stabilizationMode = StabilizationMode.OFF.wireValue
        }
        oisEnabled = stabilizationMode == StabilizationMode.OIS.wireValue
        eisEnabled = stabilizationMode == StabilizationMode.EIS.wireValue

        val zoomRange = characteristics.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)
        zoomByRatioControl = zoomRange != null && zoomRange.upper > zoomRange.lower
        zoomMin = zoomRange?.lower ?: 1f
        zoomMax = zoomRange?.upper
            ?: (characteristics.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1f)
        activeArray = characteristics.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
        sensorOrientation = characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
        lensFacing = characteristics.get(CameraCharacteristics.LENS_FACING)
            ?: CameraCharacteristics.LENS_FACING_BACK
        maxAfRegions = characteristics.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AF) ?: 0
        focus.ensureAreaMode(maxAfRegions)
        afRegion = null
        zoomRamp.setBounds(zoomMin, zoomMax)

        edgeModes = characteristics.get(CameraCharacteristics.EDGE_AVAILABLE_EDGE_MODES)
            ?.map(::edgeModeName) ?: emptyList()
        noiseReductionModes = characteristics.get(
            CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES,
        )?.map(::noiseReductionName) ?: emptyList()
        antibandingModes = characteristics.get(
            CameraCharacteristics.CONTROL_AE_AVAILABLE_ANTIBANDING_MODES,
        )?.map(::antibandingName) ?: emptyList()
        hotPixelModes = characteristics.get(CameraCharacteristics.HOT_PIXEL_AVAILABLE_HOT_PIXEL_MODES)
            ?.map(::hotPixelName) ?: emptyList()
        shadingModes = characteristics.get(CameraCharacteristics.SHADING_AVAILABLE_MODES)
            ?.map(::shadingName) ?: emptyList()
        shadingSupported = ShadingCorrection.isSupported(shadingModes)
        aberrationModes = characteristics.get(
            CameraCharacteristics.COLOR_CORRECTION_AVAILABLE_ABERRATION_MODES,
        )?.map(::aberrationName) ?: emptyList()
        distortionModes = characteristics.get(
            CameraCharacteristics.DISTORTION_CORRECTION_AVAILABLE_MODES,
        )?.map(::distortionName) ?: emptyList()

        if (!initialized) {
            edgeMode = "off".takeIf { it in edgeModes }
                ?: edgeModes.firstOrNull() ?: "off"
            noiseReduction = "off".takeIf { it in noiseReductionModes }
                ?: noiseReductionModes.firstOrNull() ?: "off"
            hotPixelMode = preferredMode(hotPixelModes, "fast", "high_quality")
            aberrationMode = preferredMode(aberrationModes, "fast", "high_quality")
            distortionMode = preferredMode(distortionModes, "high_quality", "fast")
            antibanding = when {
                "auto" in antibandingModes -> "auto"
                FlickerGrid.stepNs("auto") == FlickerGrid.SIXTY_HZ_STEP_NS &&
                    "60hz" in antibandingModes -> "60hz"
                "50hz" in antibandingModes -> "50hz"
                else -> antibandingModes.firstOrNull() ?: "auto"
            }
        } else {
            if (edgeMode !in edgeModes) edgeMode = "off"
            if (noiseReduction !in noiseReductionModes) noiseReduction = "off"
            if (!hotPixelChosen) {
                hotPixelMode = preferredMode(hotPixelModes, "fast", "high_quality")
            } else if (hotPixelMode !in hotPixelModes) {
                hotPixelMode = preferredMode(hotPixelModes, "fast", "high_quality")
            }
            if (!aberrationChosen) {
                aberrationMode = preferredMode(aberrationModes, "fast", "high_quality")
            } else if (aberrationMode !in aberrationModes) {
                aberrationMode = preferredMode(aberrationModes, "fast", "high_quality")
            }
            if (!distortionChosen) {
                distortionMode = preferredMode(distortionModes, "high_quality", "fast")
            } else if (distortionMode !in distortionModes) {
                distortionMode = preferredMode(distortionModes, "high_quality", "fast")
            }
        }

        refreshShutterCeiling()

        updateDisplayRotation(characteristics)
    }



    fun lockTakeOrientation() {
        handler.post {
            val characteristics = currentCharacteristics ?: return@post
            takeOrientation = TakeOrientation(
                rotationDegrees = rotationDegrees,
                glRotationDegrees = glRotationDegrees,
                recordingOrientationHint = recordingOrientationHint,
                previewQuarterTurns = previewQuarterTurns,
                sensorOrientation =
                    characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0,
            )
            emit()
        }
    }

    fun lockTakeOrientation(orientation: TakeOrientation) {
        handler.post {
            takeOrientation = orientation
            currentCharacteristics?.let { updateDisplayRotation(it) }
            emit()
        }
    }

    fun takeOrientationSnapshot(): TakeOrientation? = takeOrientation

    fun unlockTakeOrientation() {
        handler.post {
            takeOrientation = null
            currentCharacteristics?.let { updateDisplayRotation(it) }
            emit()
        }
    }

    fun refreshDisplayRotation() {
        handler.post {
            val characteristics = currentCharacteristics ?: return@post
            updateDisplayRotation(characteristics)
            emit()
        }
    }

    private fun updateDisplayRotation(characteristics: CameraCharacteristics) {
        rotationDegrees = displayRotationDegrees(characteristics)
        val displayRotation = currentDisplayRotation()
        val panelLandscape = panelLandscape()
        val sensor =
            characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
        glRotationDegrees = DisplayRotation.glRotation(
            sensorOrientation = sensor,
            displayRotation = displayRotation,
            panelLandscape = panelLandscape,
        )
        val displayTurns = (recordingHintFor(characteristics) / 90) % 4
        if (DisplayRotation.isPortrait(displayRotation, panelLandscape)) {
            recordingOrientationHint = displayTurns * 90
            previewQuarterTurns = displayTurns
        } else {
            recordingOrientationHint = 0
            previewQuarterTurns = 0
        }
        encoderRotationDegrees = glRotationDegrees
        if (takeOrientation != null) {
            val locked = takeOrientation!!.forSensor(sensor)
            rotationDegrees = locked.rotationDegrees
            glRotationDegrees = locked.glRotationDegrees
            recordingOrientationHint = locked.recordingOrientationHint
            previewQuarterTurns = locked.previewQuarterTurns
            encoderRotationDegrees = glRotationDegrees
        }
        android.util.Log.i(
            "SlateCam",
            "preview rotation=$rotationDegrees gl=$glRotationDegrees " +
                "encode=$encoderRotationDegrees hint=$recordingOrientationHint " +
                "sensor=${characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION)} " +
                "display=${currentDisplayRotation()}",
        )
    }

    private fun recordingHintFor(characteristics: CameraCharacteristics): Int {
        val sensor = characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
        val facing = characteristics.get(CameraCharacteristics.LENS_FACING)
        val display = when (currentDisplayRotation()) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
        return if (facing == CameraCharacteristics.LENS_FACING_FRONT) {
            (sensor + display + 180) % 360
        } else {
            (sensor - display + 360) % 360
        }
    }


    private fun currentDisplayRotation(): Int = runCatching {
        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.rotation
    }.getOrDefault(Surface.ROTATION_0)

    private fun panelLandscape(): Boolean = runCatching {
        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager
        @Suppress("DEPRECATION")
        val mode = windowManager.defaultDisplay.mode
        mode.physicalWidth > mode.physicalHeight
    }.getOrDefault(false)

    private fun displayRotationDegrees(characteristics: CameraCharacteristics): Int {
        val sensor = characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
        val facing = characteristics.get(CameraCharacteristics.LENS_FACING)
        val display = currentDisplayRotation()
        return if (facing == CameraCharacteristics.LENS_FACING_FRONT) {
            when (display) {
                Surface.ROTATION_90 -> (sensor + 90) % 360
                Surface.ROTATION_180 -> (sensor + 180) % 360
                Surface.ROTATION_270 -> (sensor + 270) % 360
                else -> sensor % 360
            }
        } else {
            when (display) {
                Surface.ROTATION_90 -> (360 - sensor) % 360
                Surface.ROTATION_180 -> (sensor + 180) % 360
                Surface.ROTATION_270 -> (sensor + 90) % 360
                else -> sensor % 360
            }
        }
    }

    private fun pickFpsRange(
        characteristics: CameraCharacteristics,
        target: Int,
    ): Range<Int>? {
        val ranges = characteristics.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
            ?: return null
        return ranges.firstOrNull { it.lower == target && it.upper == target }
            ?: ranges.filter { target in it }.minByOrNull { it.upper - it.lower }
            ?: ranges.filter { it.upper <= target }.maxByOrNull { it.upper }
            ?: ranges.maxByOrNull { it.upper }
    }

    private fun createSession() {
        val camera = device ?: return
        val target = previewSurface ?: return

        val useTenBit = wantsTenBit && !retriedStandard
        val output = OutputConfiguration(target)
        val profileApplied = if (useTenBit) {
            runCatching { output.setDynamicRangeProfile(DynamicRangeProfiles.HLG10) }.isSuccess
        } else {
            false
        }

        val configuration = SessionConfiguration(
            SessionConfiguration.SESSION_REGULAR,
            listOf(output),
            callbackExecutor,
            object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(configured: CameraCaptureSession) {
                    tenBitActive = useTenBit && profileApplied
                    session = configured
                    startPreview()
                }

                override fun onConfigureFailed(failed: CameraCaptureSession) {
                    if (useTenBit) {
                        retriedStandard = true
                        tenBitActive = false
                        createSession()
                    } else {
                        open = false
                        errorMessage = "session configuration failed"
                        emit()
                    }
                }
            },
        )

        runCatching { camera.createCaptureSession(configuration) }
            .onFailure {
                open = false
                errorMessage = "createCaptureSession: ${it.message}"
                emit()
            }
    }

    private fun startPreview() {
        val camera = device ?: return
        val target = previewSurface ?: return
        val captureSession = session ?: return

        try {
            val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
            request.addTarget(target)
            applyControls(request)
            modesVerified = false
            captureSession.setRepeatingRequest(request.build(), captureCallback, handler)
            builder = request
            open = true
            errorMessage = null
            emit()
        } catch (t: Throwable) {
            open = false
            errorMessage = "preview start: ${t.message}"
            emit()
        }
    }

    private fun applyControls(request: CaptureRequest.Builder) {
        request.set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO)

        if (zoomByRatioControl) {
            request.set(CaptureRequest.CONTROL_ZOOM_RATIO, zoomRamp.value)
        } else {
            activeArray?.let { array ->
                request.set(CaptureRequest.SCALER_CROP_REGION, cropRegion(array, zoomRamp.value))
            }
        }

        if (autoExposure) {
            request.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            if (aeCompensationMax > aeCompensationMin && aeCompensationStepEv > 0f) {
                request.set(
                    CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION,
                    aeCompensationSteps,
                )
            }
            request.set(CaptureRequest.CONTROL_AE_LOCK, aeHold.lockRequested)
        } else {
            request.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
            request.set(CaptureRequest.SENSOR_SENSITIVITY, iso)
            request.set(CaptureRequest.SENSOR_EXPOSURE_TIME, shutterNs)
        }
        fpsRange?.let { request.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, it) }

        if (torchAvailable) {
            request.set(
                CaptureRequest.FLASH_MODE,
                if (torchEnabled) {
                    CaptureRequest.FLASH_MODE_TORCH
                } else {
                    CaptureRequest.FLASH_MODE_OFF
                },
            )
        }

        focus.applyTo(request, afRegion, maxAfRegions)

        if (oisSupported) {
            request.set(
                CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                if (stabilizationMode == StabilizationMode.OIS.wireValue) {
                    CameraCharacteristics.LENS_OPTICAL_STABILIZATION_MODE_ON
                } else {
                    CameraCharacteristics.LENS_OPTICAL_STABILIZATION_MODE_OFF
                },
            )
        }
        if (eisSupported) {
            request.set(
                CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                if (stabilizationMode == StabilizationMode.EIS.wireValue) {
                    CameraCharacteristics.CONTROL_VIDEO_STABILIZATION_MODE_ON
                } else {
                    CameraCharacteristics.CONTROL_VIDEO_STABILIZATION_MODE_OFF
                },
            )
        }

        if (wbMode == ManualWhiteBalance.WIRE_VALUE) {
            request.set(CaptureRequest.CONTROL_AWB_MODE, awbModeValue(manualPreset))
            val log = "manual ${wbKelvin}K tint=$wbTint preset=$manualPreset cct=$manualPresetCct"
            if (log != lastWbLog) {
                lastWbLog = log
                android.util.Log.i("SlateCam", "wb: $log")
            }
        } else {
            request.set(CaptureRequest.CONTROL_AWB_MODE, awbModeValue(wbMode))
        }


        if (edgeMode in edgeModes) {
            request.set(CaptureRequest.EDGE_MODE, edgeModeValue(edgeMode))
        }
        if (noiseReduction in noiseReductionModes) {
            request.set(CaptureRequest.NOISE_REDUCTION_MODE, noiseReductionValue(noiseReduction))
        }
        if (antibanding in antibandingModes) {
            request.set(
                CaptureRequest.CONTROL_AE_ANTIBANDING_MODE,
                antibandingValue(antibanding),
            )
        }
        if (hotPixelMode in hotPixelModes) {
            request.set(CaptureRequest.HOT_PIXEL_MODE, hotPixelValue(hotPixelMode))
        }
        shadingRequestedMode()?.let {
            request.set(CaptureRequest.SHADING_MODE, shadingModeValue(it))
        }
        if (aberrationMode in aberrationModes) {
            request.set(
                CaptureRequest.COLOR_CORRECTION_ABERRATION_MODE,
                aberrationValue(aberrationMode),
            )
        }
        if (distortionMode in distortionModes) {
            request.set(
                CaptureRequest.DISTORTION_CORRECTION_MODE,
                distortionValue(distortionMode),
            )
        }
    }

    private fun cropRegion(array: Rect, ratio: Float): Rect {
        val safe = ratio.coerceAtLeast(1f)
        val width = (array.width() / safe).roundToInt().coerceAtLeast(1)
        val height = (array.height() / safe).roundToInt().coerceAtLeast(1)
        val centerX = array.centerX()
        val centerY = array.centerY()
        return Rect(
            centerX - width / 2,
            centerY - height / 2,
            centerX + width / 2,
            centerY + height / 2,
        )
    }

    private fun applyAndEmit() {
        val request = builder
        val captureSession = session
        if (request != null && captureSession != null) {
            runCatching {
                refreshAfRegion()
                applyControls(request)
                captureSession.setRepeatingRequest(request.build(), captureCallback, handler)
            }.onFailure { errorMessage = it.message }
        }
        emit()
    }

    private fun closeInternal() {
        disableTorch()
        stopZoomRamp()
        runCatching { session?.close() }
        runCatching { device?.close() }
        session = null
        device = null
        builder = null
        previewSurface = null
        activePhysicalCameraId = null
        open = false
    }

    private fun disableTorch() {
        if (!torchEnabled) return
        torchEnabled = false
        if (!open) {
            runCatching {
                val manager =
                    context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                manager.setTorchMode(cameraId, false)
            }
        }
    }


    private fun scheduleExposureEmit() {
        if (exposureEmitPending) return
        exposureEmitPending = true
        handler.postDelayed(
            {
                exposureEmitPending = false
                emit()
            },
            EXPOSURE_EMIT_MS,
        )
    }

    private fun emit() {
        val state = CameraUiState(
            isOpen = open,
            error = errorMessage,
            cameraId = cameraId,
            cameraIds = availableCameraIds,
            cameraLabels = availableCameraLabels,
            iso = iso,
            isoMin = isoMin,
            isoMax = isoMax,
            shutterNs = shutterNs,
            shutterMinNs = shutterMinNs,
            shutterMaxNs = shutterMaxNs,
            focusDiopters = focus.diopters,
            focusMin = 0f,
            focusMax = focus.maxDiopters,
            focusShiftSpeed = focus.shiftSpeed,
            whiteBalanceMode = wbMode,
            whiteBalanceModes = wbModes.filter { it != "off" },
            whiteBalanceKelvin = wbKelvin,
            whiteBalanceTint = wbTint,
            manualWhiteBalanceSupported = manualWbSupported,
            autoExposure = autoExposure,
            autoFocus = focus.autoFocus,
            autoFocusSupported = focus.autoFocusSupported,
            focusMode = focus.mode,
            focusModes = focus.availableModes,
            focusLocked = focus.lensLocked,
            focusLockAvailable = focus.lockAvailable,
            focusAreaMode = focus.areaMode.wire,
            focusAreaModes = if (maxAfRegions > 0) {
                FocusAreaMode.wireValues
            } else {
                listOf(FocusAreaMode.WIDE.wire)
            },
            focusAreaAvailable = maxAfRegions > 0,
            focusAreaReason = if (maxAfRegions > 0) {
                ""
            } else {
                "This lens exposes no AF regions"
            },
            afState = focus.afState,
            aeLocked = aeHold.operatorLocked,
            aeLockAvailable = exposureMode == ExposureMode.AE ||
                exposureMode == ExposureMode.PROGRAM,
            previewWidth = previewSize.width,
            previewHeight = previewSize.height,
            previewRotationDegrees = rotationDegrees,
            glRotationDegrees = glRotationDegrees,
            encoderRotationDegrees = encoderRotationDegrees,
            recordingOrientationHint = recordingOrientationHint,
            previewQuarterTurns = previewQuarterTurns,
            zoomRatio = zoomRamp.value,
            zoomMin = zoomMin,
            zoomMax = zoomMax,
            activePhysicalCameraId = activePhysicalCameraId,
            isTenBit = tenBitActive,
            shutterAngle = ShutterAngle.degrees(shutterNs, frameRate),
            frameRate = frameRate,
            edgeMode = edgeMode,
            edgeModes = edgeModes,
            noiseReduction = noiseReduction,
            noiseReductionModes = noiseReductionModes,
            hotPixelMode = hotPixelMode,
            hotPixelModes = hotPixelModes,
            aberrationMode = aberrationMode,
            aberrationModes = aberrationModes,
            distortionMode = distortionMode,
            distortionModes = distortionModes,
            antibanding = antibanding,
            antibandingModes = antibandingModes,
            shadingCorrection = shadingCorrection,
            shadingSupported = shadingSupported,
            oisSupported = oisSupported,
            oisEnabled = oisEnabled,
            eisSupported = eisSupported,
            eisEnabled = eisEnabled,
            torchAvailable = torchAvailable,
            torchEnabled = torchEnabled,
            torchMode = torchMode,
            stabilizationMode = stabilizationMode,
            exposureMode = exposureMode.wireValue,
            exposureModes = ExposureMode.wireValues,
        )
        mainHandler.post { listener?.onState(state) }
    }

    private fun awbModeName(mode: Int): String = when (mode) {
        CameraCharacteristics.CONTROL_AWB_MODE_OFF -> "off"
        CameraCharacteristics.CONTROL_AWB_MODE_AUTO -> "auto"
        CameraCharacteristics.CONTROL_AWB_MODE_INCANDESCENT -> "incandescent"
        CameraCharacteristics.CONTROL_AWB_MODE_FLUORESCENT -> "fluorescent"
        CameraCharacteristics.CONTROL_AWB_MODE_WARM_FLUORESCENT -> "warm_fluorescent"
        CameraCharacteristics.CONTROL_AWB_MODE_DAYLIGHT -> "daylight"
        CameraCharacteristics.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT -> "cloudy"
        CameraCharacteristics.CONTROL_AWB_MODE_TWILIGHT -> "twilight"
        CameraCharacteristics.CONTROL_AWB_MODE_SHADE -> "shade"
        else -> "mode_$mode"
    }

    private fun awbModeValue(mode: String): Int = when (mode) {
        "off" -> CameraCharacteristics.CONTROL_AWB_MODE_OFF
        "incandescent" -> CameraCharacteristics.CONTROL_AWB_MODE_INCANDESCENT
        "fluorescent" -> CameraCharacteristics.CONTROL_AWB_MODE_FLUORESCENT
        "warm_fluorescent" -> CameraCharacteristics.CONTROL_AWB_MODE_WARM_FLUORESCENT
        "daylight" -> CameraCharacteristics.CONTROL_AWB_MODE_DAYLIGHT
        "cloudy" -> CameraCharacteristics.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
        "twilight" -> CameraCharacteristics.CONTROL_AWB_MODE_TWILIGHT
        "shade" -> CameraCharacteristics.CONTROL_AWB_MODE_SHADE
        else -> CameraCharacteristics.CONTROL_AWB_MODE_AUTO
    }

    private val captureCallback = object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(
            session: CameraCaptureSession,
            request: CaptureRequest,
            result: TotalCaptureResult,
        ) {
            result.get(CaptureResult.SENSOR_SENSITIVITY)?.let { frameIso ->
                result.get(CaptureResult.SENSOR_EXPOSURE_TIME)?.let { frameShutter ->
                    onExposureFrame?.invoke(frameIso, frameShutter)
                }
            }

            result.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID)?.let {
                if (it != activePhysicalCameraId) {
                    activePhysicalCameraId = it
                    android.util.Log.i(
                        "SlateCamLens",
                        "camera=$cameraId activePhysical=$it zoom=${zoomRamp.value}",
                    )
                    emit()
                }
            }

            if (autoExposure && exposureMode == ExposureMode.AE) {
                val aeState = result.get(CaptureResult.CONTROL_AE_STATE)
                aeHold.onFrame(
                    converged = aeState == CaptureResult.CONTROL_AE_STATE_CONVERGED,
                    locked = aeState == CaptureResult.CONTROL_AE_STATE_LOCKED,
                )
                if (aeHold.lockRequested != aeLockApplied) {
                    aeLockApplied = aeHold.lockRequested
                    android.util.Log.i(
                        "SlateCamAeHold",
                        "aeLock=${aeLockApplied} iso=$iso shutterNs=$shutterNs",
                    )
                    applyAndEmit()
                }
            }

            if (autoExposure) {
                var exposureChanged = false
                result.get(CaptureResult.SENSOR_EXPOSURE_TIME)?.let {
                    if (it > shutterMaxNs + 1_000_000L) {
                        autoExposure = false
                        shutterNs = clampShutter(shutterMaxNs)
                        applyAndEmit()
                    } else {
                        val next = it.coerceIn(shutterMinNs, shutterMaxNs)
                        if (next != shutterNs) {
                            shutterNs = next
                            exposureChanged = true
                        }
                    }
                }
                result.get(CaptureResult.SENSOR_SENSITIVITY)?.let {
                    val next = it.coerceIn(isoMin, isoMax)
                    if (next != iso) {
                        iso = next
                        exposureChanged = true
                    }
                }
                if (exposureChanged) scheduleExposureEmit()
            }
            evaluateTorchAuto(SystemClock.elapsedRealtime())

            val afState = result.get(CaptureResult.CONTROL_AF_STATE)
            result.get(CaptureResult.LENS_FOCUS_DISTANCE)?.let {
                val wasRelocking = focus.isRelocking
                focus.onCaptureResult(
                    it,
                    SystemClock.elapsedRealtime(),
                    afState,
                )
                if (wasRelocking && !focus.isRelocking) {
                    android.util.Log.i(
                        "SlateCamFocusLock",
                        "tap relock=${focus.lensLocked} diopters=${focus.lockDiopters}",
                    )
                    applyAndEmit()
                }
            }
            if (focus.onAfState(afState)) emit()

            result.get(CaptureResult.COLOR_CORRECTION_GAINS)?.let { gains ->
                val red = gains.red
                val green = gains.greenEven
                val blue = gains.blue
                if (red > 0f && green > 0f && blue > 0f) {
                    wbRedGain = red
                    wbGreenGain = green
                    wbBlueGain = blue
                    gainsSeen = true
                }
            }
            if (gainsSeen) {
                latestLensSample = LensSample(
                    exposureNs = shutterNs,
                    iso = iso,
                    wbRed = wbRedGain,
                    wbGreen = wbGreenGain,
                    wbBlue = wbBlueGain,
                )
                if (lensSampleFrames < LENS_SAMPLE_FRAMES) {
                    lensSampleFrames++
                    if (lensSampleFrames == LENS_SAMPLE_FRAMES) emit()
                }
            }

            if (modesVerified) return
            modesVerified = true
            checkApplied("EDGE_MODE", edgeMode, result.get(CaptureResult.EDGE_MODE), edgeModeValue(edgeMode))
            checkApplied(
                "NOISE_REDUCTION_MODE",
                noiseReduction,
                result.get(CaptureResult.NOISE_REDUCTION_MODE),
                noiseReductionValue(noiseReduction),
            )
            checkApplied(
                "ANTIBANDING",
                antibanding,
                result.get(CaptureResult.CONTROL_AE_ANTIBANDING_MODE),
                antibandingValue(antibanding),
            )
            if (hotPixelMode in hotPixelModes) {
                checkApplied(
                    "HOT_PIXEL_MODE",
                    hotPixelMode,
                    result.get(CaptureResult.HOT_PIXEL_MODE),
                    hotPixelValue(hotPixelMode),
                )
            }
            shadingRequestedMode()?.let { requested ->
                checkApplied(
                    "SHADING_MODE",
                    requested,
                    result.get(CaptureResult.SHADING_MODE),
                    shadingModeValue(requested),
                )
            }
            if (aberrationMode in aberrationModes) {
                checkApplied(
                    "ABERRATION_MODE",
                    aberrationMode,
                    result.get(CaptureResult.COLOR_CORRECTION_ABERRATION_MODE),
                    aberrationValue(aberrationMode),
                )
            }
            if (distortionMode in distortionModes) {
                checkApplied(
                    "DISTORTION_CORRECTION_MODE",
                    distortionMode,
                    result.get(CaptureResult.DISTORTION_CORRECTION_MODE),
                    distortionValue(distortionMode),
                )
            }
        }
    }

    private fun checkApplied(name: String, requested: String, applied: Int?, expected: Int) {
        if (applied == null || applied == expected) return
        android.util.Log.w(
            "SlateCam",
            "HAL ignored $name=$requested (applied=$applied, requested=$expected)",
        )
    }

    private fun preferredMode(
        available: List<String>,
        first: String,
        second: String,
    ): String = when {
        first in available -> first
        second in available -> second
        "off" in available -> "off"
        else -> available.firstOrNull() ?: "off"
    }

    private fun hotPixelValue(mode: String): Int = when (mode) {
        "fast" -> CameraCharacteristics.HOT_PIXEL_MODE_FAST
        "high_quality" -> CameraCharacteristics.HOT_PIXEL_MODE_HIGH_QUALITY
        else -> CameraCharacteristics.HOT_PIXEL_MODE_OFF
    }

    private fun aberrationValue(mode: String): Int = when (mode) {
        "fast" -> CameraCharacteristics.COLOR_CORRECTION_ABERRATION_MODE_FAST
        "high_quality" ->
            CameraCharacteristics.COLOR_CORRECTION_ABERRATION_MODE_HIGH_QUALITY
        else -> CameraCharacteristics.COLOR_CORRECTION_ABERRATION_MODE_OFF
    }

    private fun distortionValue(mode: String): Int = when (mode) {
        "fast" -> CameraCharacteristics.DISTORTION_CORRECTION_MODE_FAST
        "high_quality" -> CameraCharacteristics.DISTORTION_CORRECTION_MODE_HIGH_QUALITY
        else -> CameraCharacteristics.DISTORTION_CORRECTION_MODE_OFF
    }

    private fun edgeModeName(value: Int): String = when (value) {
        CameraCharacteristics.EDGE_MODE_OFF -> "off"
        CameraCharacteristics.EDGE_MODE_FAST -> "fast"
        CameraCharacteristics.EDGE_MODE_HIGH_QUALITY -> "high_quality"
        CameraCharacteristics.EDGE_MODE_ZERO_SHUTTER_LAG -> "zero_shutter_lag"
        else -> "mode_$value"
    }

    private fun edgeModeValue(mode: String): Int = when (mode) {
        "off" -> CameraCharacteristics.EDGE_MODE_OFF
        "fast" -> CameraCharacteristics.EDGE_MODE_FAST
        "high_quality" -> CameraCharacteristics.EDGE_MODE_HIGH_QUALITY
        "zero_shutter_lag" -> CameraCharacteristics.EDGE_MODE_ZERO_SHUTTER_LAG
        else -> CameraCharacteristics.EDGE_MODE_OFF
    }

    private fun noiseReductionName(value: Int): String = when (value) {
        CameraCharacteristics.NOISE_REDUCTION_MODE_OFF -> "off"
        CameraCharacteristics.NOISE_REDUCTION_MODE_FAST -> "fast"
        CameraCharacteristics.NOISE_REDUCTION_MODE_HIGH_QUALITY -> "high_quality"
        CameraCharacteristics.NOISE_REDUCTION_MODE_ZERO_SHUTTER_LAG -> "zero_shutter_lag"
        else -> "mode_$value"
    }

    private fun noiseReductionValue(mode: String): Int = when (mode) {
        "off" -> CameraCharacteristics.NOISE_REDUCTION_MODE_OFF
        "fast" -> CameraCharacteristics.NOISE_REDUCTION_MODE_FAST
        "high_quality" -> CameraCharacteristics.NOISE_REDUCTION_MODE_HIGH_QUALITY
        "zero_shutter_lag" -> CameraCharacteristics.NOISE_REDUCTION_MODE_ZERO_SHUTTER_LAG
        else -> CameraCharacteristics.NOISE_REDUCTION_MODE_OFF
    }

    private fun antibandingName(value: Int): String = when (value) {
        CameraCharacteristics.CONTROL_AE_ANTIBANDING_MODE_OFF -> "off"
        CameraCharacteristics.CONTROL_AE_ANTIBANDING_MODE_50HZ -> "50hz"
        CameraCharacteristics.CONTROL_AE_ANTIBANDING_MODE_60HZ -> "60hz"
        CameraCharacteristics.CONTROL_AE_ANTIBANDING_MODE_AUTO -> "auto"
        else -> "mode_$value"
    }

    private fun antibandingValue(mode: String): Int = when (mode) {
        "off" -> CameraCharacteristics.CONTROL_AE_ANTIBANDING_MODE_OFF
        "50hz" -> CameraCharacteristics.CONTROL_AE_ANTIBANDING_MODE_50HZ
        "60hz" -> CameraCharacteristics.CONTROL_AE_ANTIBANDING_MODE_60HZ
        else -> CameraCharacteristics.CONTROL_AE_ANTIBANDING_MODE_AUTO
    }

    private fun hotPixelName(value: Int): String = when (value) {
        CameraCharacteristics.HOT_PIXEL_MODE_OFF -> "off"
        CameraCharacteristics.HOT_PIXEL_MODE_FAST -> "fast"
        CameraCharacteristics.HOT_PIXEL_MODE_HIGH_QUALITY -> "high_quality"
        else -> "mode_$value"
    }

    private fun oisModeName(mode: Int): String = when (mode) {
        CameraCharacteristics.LENS_OPTICAL_STABILIZATION_MODE_OFF -> "off"
        CameraCharacteristics.LENS_OPTICAL_STABILIZATION_MODE_ON -> "on"
        else -> "mode_$mode"
    }

    private fun videoStabilizationName(mode: Int): String = when (mode) {
        CameraCharacteristics.CONTROL_VIDEO_STABILIZATION_MODE_OFF -> "off"
        CameraCharacteristics.CONTROL_VIDEO_STABILIZATION_MODE_ON -> "on"
        CameraCharacteristics.CONTROL_VIDEO_STABILIZATION_MODE_PREVIEW_STABILIZATION -> "preview"
        else -> "mode_$mode"
    }

    private fun shadingName(value: Int): String = when (value) {
        CameraCharacteristics.SHADING_MODE_OFF -> ShadingCorrection.OFF
        CameraCharacteristics.SHADING_MODE_FAST -> ShadingCorrection.FAST
        CameraCharacteristics.SHADING_MODE_HIGH_QUALITY -> ShadingCorrection.HIGH_QUALITY
        else -> "mode_$value"
    }

    private fun shadingModeValue(mode: String): Int = when (mode) {
        ShadingCorrection.OFF -> CameraCharacteristics.SHADING_MODE_OFF
        ShadingCorrection.FAST -> CameraCharacteristics.SHADING_MODE_FAST
        ShadingCorrection.HIGH_QUALITY -> CameraCharacteristics.SHADING_MODE_HIGH_QUALITY
        else -> CameraCharacteristics.SHADING_MODE_OFF
    }

    private fun shadingRequestedMode(): String? =
        ShadingCorrection.requestedMode(shadingModes, shadingCorrection)

    private fun aberrationName(value: Int): String = when (value) {
        CameraCharacteristics.COLOR_CORRECTION_ABERRATION_MODE_OFF -> "off"
        CameraCharacteristics.COLOR_CORRECTION_ABERRATION_MODE_FAST -> "fast"
        CameraCharacteristics.COLOR_CORRECTION_ABERRATION_MODE_HIGH_QUALITY -> "high_quality"
        else -> "mode_$value"
    }

    private fun distortionName(value: Int): String = when (value) {
        CameraCharacteristics.DISTORTION_CORRECTION_MODE_OFF -> "off"
        CameraCharacteristics.DISTORTION_CORRECTION_MODE_FAST -> "fast"
        CameraCharacteristics.DISTORTION_CORRECTION_MODE_HIGH_QUALITY -> "high_quality"
        else -> "mode_$value"
    }

    companion object {
        private const val LEGACY_AF_REGION_FRACTION = 0.20f

        private const val MIN_AF_REGION_FRACTION = 0.08f
        private const val DEFAULT_METERING_SECONDS = 0.5f
        private const val P_DEAD_BAND_EV = 0.20f
        private const val P_UPDATE_SECONDS = 0.5f
        private const val METERING_SPEED = 0.35f
        private const val ZOOM_TICK_MS = 33L
        private const val FOCUS_RAMP_MS = 33L

        private const val EXPOSURE_EMIT_MS = 100L

        private const val LENS_SAMPLE_FRAMES = 8
    }
}
