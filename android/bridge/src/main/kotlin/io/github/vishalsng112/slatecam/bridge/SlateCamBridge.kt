package io.github.vishalsng112.slatecam.bridge

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaMuxer
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import android.os.SystemClock
import android.provider.MediaStore
import android.view.Surface
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.view.TextureRegistry
import io.github.vishalsng112.slatecam.bridge.pigeon.CameraState
import io.github.vishalsng112.slatecam.bridge.pigeon.CameraTelemetry
import io.github.vishalsng112.slatecam.bridge.pigeon.AudioInputOption
import io.github.vishalsng112.slatecam.bridge.pigeon.AudioTelemetry
import io.github.vishalsng112.slatecam.bridge.pigeon.LensOption
import io.github.vishalsng112.slatecam.bridge.pigeon.LevelTelemetry
import io.github.vishalsng112.slatecam.bridge.pigeon.MediaClip
import io.github.vishalsng112.slatecam.bridge.pigeon.MediaStorageInfo
import io.github.vishalsng112.slatecam.bridge.pigeon.PictureProfileInfo
import io.github.vishalsng112.slatecam.bridge.pigeon.ProfileSettings as PigeonProfileSettings
import io.github.vishalsng112.slatecam.bridge.pigeon.RecordingMode
import io.github.vishalsng112.slatecam.bridge.pigeon.LensSetLens
import io.github.vishalsng112.slatecam.bridge.pigeon.ShootProfile
import io.github.vishalsng112.slatecam.bridge.pigeon.SlateCamFlutterApi
import io.github.vishalsng112.slatecam.bridge.pigeon.SlateCamHostApi
import io.github.vishalsng112.slatecam.core.camera.CameraCapabilitiesReader
import io.github.vishalsng112.slatecam.core.camera.CameraController
import io.github.vishalsng112.slatecam.core.camera.LevelSensor
import io.github.vishalsng112.slatecam.core.camera.CameraUiState
import io.github.vishalsng112.slatecam.core.camera.BitrateControl
import io.github.vishalsng112.slatecam.core.camera.FocusMode
import io.github.vishalsng112.slatecam.core.camera.LensPipeline
import io.github.vishalsng112.slatecam.core.camera.LensCandidate
import io.github.vishalsng112.slatecam.core.camera.LensRoute
import io.github.vishalsng112.slatecam.core.camera.LensTarget
import io.github.vishalsng112.slatecam.core.camera.ManualWhiteBalance
import io.github.vishalsng112.slatecam.core.camera.LensSet
import io.github.vishalsng112.slatecam.core.camera.LensSetModes
import io.github.vishalsng112.slatecam.core.camera.LensSetMode
import io.github.vishalsng112.slatecam.core.common.LensMatch
import io.github.vishalsng112.slatecam.core.common.LensSample
import io.github.vishalsng112.slatecam.core.common.LensTrim

import io.github.vishalsng112.slatecam.core.common.SceneColor
import io.github.vishalsng112.slatecam.core.common.TakeTimer
import io.github.vishalsng112.slatecam.core.common.VideoCodec
import io.github.vishalsng112.slatecam.core.common.VideoTransfer
import io.github.vishalsng112.slatecam.core.common.ZebraLevel
import io.github.vishalsng112.slatecam.core.camera.RecordingAspect
import io.github.vishalsng112.slatecam.core.camera.RecordingBitDepth
import io.github.vishalsng112.slatecam.core.camera.RecordingBitrate
import io.github.vishalsng112.slatecam.core.camera.RecordingMode as CoreRecordingMode
import io.github.vishalsng112.slatecam.core.camera.RecordingModeCatalog
import io.github.vishalsng112.slatecam.core.camera.RecordingResolution
import io.github.vishalsng112.slatecam.core.codec.AudioInputs
import io.github.vishalsng112.slatecam.core.codec.AudioLevel
import io.github.vishalsng112.slatecam.core.codec.AudioMonitor
import io.github.vishalsng112.slatecam.core.codec.AudioSpec
import io.github.vishalsng112.slatecam.core.codec.BitratePolicy
import io.github.vishalsng112.slatecam.core.codec.ClipRecorder
import io.github.vishalsng112.slatecam.core.codec.GyroRecorder
import io.github.vishalsng112.slatecam.core.codec.VideoEncoderCapabilities
import io.github.vishalsng112.slatecam.core.device.CapabilityGates
import io.github.vishalsng112.slatecam.core.device.DeviceDatabaseRepository
import io.github.vishalsng112.slatecam.core.device.DeviceDatabaseSnapshot
import io.github.vishalsng112.slatecam.core.device.FeatureGate
import io.github.vishalsng112.slatecam.core.device.QuirkActions
import io.github.vishalsng112.slatecam.core.gpu.GlPreviewRenderer
import io.github.vishalsng112.slatecam.core.profile.BlackGammaRange
import io.github.vishalsng112.slatecam.core.profile.ColorMode
import io.github.vishalsng112.slatecam.core.profile.GammaPreset
import io.github.vishalsng112.slatecam.core.profile.InputProfile
import io.github.vishalsng112.slatecam.core.profile.KneeMode
import io.github.vishalsng112.slatecam.core.profile.KneeSensitivity
import io.github.vishalsng112.slatecam.core.profile.Lut3D
import io.github.vishalsng112.slatecam.core.profile.LutLibrary
import io.github.vishalsng112.slatecam.core.profile.PictureProfile
import io.github.vishalsng112.slatecam.core.profile.PictureProfileLibrary
import io.github.vishalsng112.slatecam.core.profile.ProfileKind
import io.github.vishalsng112.slatecam.core.profile.ProfileSettings as CoreProfileSettings
import io.github.vishalsng112.slatecam.core.profile.UserPictureProfile
import io.github.vishalsng112.slatecam.core.storage.MediaLibrary
import io.github.vishalsng112.slatecam.core.probe.model.CameraInfo
import io.github.vishalsng112.slatecam.core.probe.eval.LensEligibility
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executor
import kotlin.math.roundToInt

/**
 * The single place where Flutter meets Kotlin. Everything else stays native.
 *
 * Commands arrive through a Pigeon HostApi; state is pushed back through a
 * Pigeon FlutterApi. Dart never holds authoritative camera state and never sees
 * a pixel.
 */
class SlateCamBridge private constructor(
    private val context: Context,
    private val engine: FlutterEngine,
    private val textureRegistry: TextureRegistry,
    private val renderer: GlPreviewRenderer,
    controllerInput: CameraController,
) : SlateCamHostApi {

    private var controller: CameraController = controllerInput
    private var texture: TextureRegistry.SurfaceTextureEntry? = null
    private var previewSurface: Surface? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val recorder = ClipRecorder(context)
    private val gyro = GyroRecorder(context)
    private val audioMonitor = AudioMonitor(context)
    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var audioInputOptions: List<AudioInputOption> = emptyList()
    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            onAudioDevicesChanged()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            onAudioDevicesChanged()
        }
    }

    @Volatile
    private var audioLevel: AudioLevel = AudioLevel.SILENT

    @Volatile
    private var audioActive = false

    @Volatile
    private var audioError: String? = null

    @Volatile
    private var audioSource: String? = null

    @Volatile
    private var audioSampleRate = AudioSpec.SAMPLE_RATE

    @Volatile
    private var audioChannels = AudioSpec.CHANNELS

    private var audioTicker = false
    private val audioTick = object : Runnable {
        override fun run() {
            pushAudio()
            if (audioTicker) mainHandler.postDelayed(this, 100L)
        }
    }
    private val deviceDatabase = DeviceDatabaseRepository(context)
    private val mediaLibrary = MediaLibrary(context)
    private var deviceSnapshot: DeviceDatabaseSnapshot = deviceDatabase.snapshot()
    private var lastCameraId: String? = null
    private var standbyController: CameraController? = null
    private var standbyCameraId: String? = null
    private var activeSlot = 0

    @Volatile
    private var standbyState: CameraUiState? = null

    private val mainListener = CameraController.Listener(::handleControllerState)

    private val standbyListener = CameraController.Listener { state ->
        standbyState = state
    }
    private var switchPump: SwitchFramePump? = null
    private var switchPumpTarget: String? = null
    private var switchPumpZoom: Float? = null
    private var switchPumpStartReceived = 0L
    private var switchPumpReleased = false
    private var pendingZoom: Pair<String, Float>? = null
    private var failedLogicalId: String? = null
    private var lastAppliedProfile: InputProfile = InputProfile.IDENTITY
    private var baseInputProfile: InputProfile = InputProfile.IDENTITY
    private var lensTrim: LensTrim = LensTrim.IDENTITY
    private var sceneTrim: LensTrim = LensTrim.IDENTITY
    private var sceneTrimFrom: LensTrim = LensTrim.IDENTITY
    private var sceneTrimTarget: LensTrim = LensTrim.IDENTITY
    private var sceneTrimStep = 0
    private var pendingLensMatchFrom: LensSample? = null
    private var pendingLensMatchFromId: String? = null
    private var activeScene: SceneColor? = null
    private var activeSceneId: String? = null
    private var pendingRefineFrom: SceneColor? = null
    private var pendingRefineFromId: String? = null
    private val pendingRefineSamples = mutableListOf<SceneColor>()
    private var appliedQuirkIds: Set<String> = emptySet()
    private var deviceReportRunning = false
    private var deviceReportPath: String? =
        File(context.filesDir, DeviceDatabaseRepository.LATEST_REPORT_NAME)
            .takeIf { it.isFile }
            ?.absolutePath
            ?: deviceSnapshot.lastReportPath
    private var deviceReportError: String? = null

    /** Selected recording mode id; resolved to a default when null or stale. */
    private var selectedModeId: String? = null

    /** single | movie. Movie uses the common mode across a set of lenses. */
    private var lensSetMode: String = SHOOT_SINGLE
    private val shootPrefs = context.getSharedPreferences(PREFS_SHOOT, Context.MODE_PRIVATE)
    private var audioInputKey: String =
        shootPrefs.getString(KEY_AUDIO_INPUT, AudioInputs.DEFAULT_KEY)
            ?: AudioInputs.DEFAULT_KEY
    private var audioGainDb: Float = shootPrefs.getFloat(KEY_AUDIO_GAIN, 0f)
    private var audioLimiterEnabled: Boolean =
        shootPrefs.getBoolean(KEY_AUDIO_LIMITER, true)
    private var previewQuality = shootPrefs.getString(KEY_PREVIEW_QUALITY, "full") ?: "full"
    private var bitrateControl = BitrateControl.fromWire(
        shootPrefs.getString(KEY_BITRATE_MODE, BitrateControl.VBR.wireValue)
            ?: BitrateControl.VBR.wireValue,
    )
    private var bitrateCbrBps = RecordingBitrate.cbrTarget(
        shootPrefs.getInt(KEY_BITRATE_CBR, RecordingBitrate.cbrPresets.first()),
    )
    private var previewOutputWidth = 0
    private var previewOutputHeight = 0
    private val pictureProfiles = loadPictureProfiles()
    private var creativeLutId = shootPrefs.getString(KEY_CREATIVE_LUT, null)
        ?.takeIf { it.isNotBlank() && it != "none" }
    private var modesCacheKey: String? = null
    private var modesCache: List<RecordingMode> = emptyList()
    private var analysisOverlayVisible = false
    private var levelVisible = false
    private var lastLevelPushMs = 0L
    private val levelSensor = LevelSensor(context)

    /** Main10/HLG was actually used for the clip in flight. */
    private var activeRecordingTenBit = false

    private var flutterApi: SlateCamFlutterApi? = null
    /** Renderer + preview surface are started; independent of a transient session reopen. */
    private var pipelineActive = false
    private var rotationRefreshPending = false
    private var resumeOnReturn = false
    private var lastState: CameraUiState? = null

    private val takeTimer = TakeTimer()
    private var takeWasPaused = false
    private var clipPath: String? = null
    private var recordingError: String? = null
    private var gyroSampleCount = 0

    private var activeDestination: Destination? = null
    private var pendingPfd: ParcelFileDescriptor? = null

    private var powerManager: PowerManager? = null
    private var thermalListener: PowerManager.OnThermalStatusChangedListener? = null

    private var profileId = loadActiveProfileId()
    private var zebraEnabled = false
    private var zebraThreshold = ZebraLevel.clamp(
        shootPrefs.getFloat(KEY_ZEBRA_THRESHOLD, 0.9f),
    )
    private var falseColorEnabled = false
    private var peakingEnabled = false
    private var peakingSensitivity = 0.5f
    private var peakingStrength = 0.8f
    private var lutEntries: List<LutLibrary.Entry> = emptyList()
    @Volatile private var lutImporting = false
    @Volatile private var lutError: String? = null
    private var probeMode = false

    /**
     * Set by the activity: runtime permissions can only be requested from an
     * activity, while the bridge only holds an application context.
     */
    var permissionRequester: (() -> Unit)? = null

    /** Set by the activity: it owns the window and can change requestedOrientation. */
    var orientationToggler: (() -> Unit)? = null

    /** Launches the system document picker; the activity returns a URI. */
    var lutPicker: (() -> Unit)? = null


    private var histogramBins: List<Int> = emptyList()
    private var waveformBins: List<Int> = emptyList()
    private var lastAnalysisPublishMs = 0L

    private val tick = object : Runnable {
        override fun run() {
            if (recorder.isRecording) {
                pushTelemetry()
                mainHandler.postDelayed(this, 1_000)
            }
        }
    }

    init {
        controller.restoreWhiteBalance(
            shootPrefs.getString(KEY_WHITE_BALANCE, "auto") ?: "auto",
            shootPrefs.getInt(KEY_WHITE_BALANCE_KELVIN, ManualWhiteBalance.DEFAULT_KELVIN),
            shootPrefs.getInt(KEY_WHITE_BALANCE_TINT, ManualWhiteBalance.DEFAULT_TINT),
        )
        controller.restoreFocusSettings(
            shootPrefs.getFloat(KEY_FOCUS_SENSITIVITY, 0.5f),
            shootPrefs.getFloat(KEY_FOCUS_SPEED, 0.5f),
        )
        val savedFocusMode = shootPrefs.getString(KEY_FOCUS_MODE, null)
        val safDefaultApplied = shootPrefs.getBoolean(KEY_FOCUS_SAF_DEFAULT, false)
        // The old build wrote its CAF default as if it were an operator choice.
        // Ignore that stored value once, so the new SAF default takes effect;
        // explicit AF/MF/SAF choices are kept.
        if (savedFocusMode != null &&
            (savedFocusMode != FocusMode.CONTINUOUS || safDefaultApplied)
        ) {
            controller.restoreFocusMode(savedFocusMode)
        }
        if (!safDefaultApplied) {
            shootPrefs.edit().putBoolean(KEY_FOCUS_SAF_DEFAULT, true).apply()
        }
        applyDeviceSnapshot(deviceSnapshot)
        refreshAudioOptions()
        runCatching {
            audioManager.registerAudioDeviceCallback(audioDeviceCallback, mainHandler)
        }
        controller.listener = mainListener
        controller.onExposureFrame = { iso, shutterNs ->
            renderer.setExposureFrame(iso, shutterNs)
        }
        applyProfileById(profileId)

        renderer.setAnalysisEnabled(true)
        renderer.onAnalysis = { analysis ->
            controller.submitMetering(
                analysis.lumaGrid,
                analysis.gridWidth,
                analysis.gridHeight,
            )
            controller.submitFocus(analysis.focusScore)
            val scene = SceneColor(
                red = analysis.meanRed,
                green = analysis.meanGreen,
                blue = analysis.meanBlue,
            )
            mainHandler.post { onSceneAnalysis(scene) }
            val now = SystemClock.elapsedRealtime()
            if (now - lastAnalysisPublishMs >= 500L) {
                lastAnalysisPublishMs = now
                histogramBins = analysis.histogram.toList()
                waveformBins = analysis.waveform.toList()
                mainHandler.post { pushTelemetry(analysis = true) }
            }
        }
    }

    fun attach(api: SlateCamFlutterApi) {
        flutterApi = api
    }

    fun registerThermalGuard() {
        val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val listener = PowerManager.OnThermalStatusChangedListener { status ->
            if (status >= PowerManager.THERMAL_STATUS_SEVERE && recorder.isRecording) {
                recordingError = "recording stopped: thermal status $status"
                stopRecording()
            }
        }
        power.addThermalStatusListener(Executor { mainHandler.post(it) }, listener)
        powerManager = power
        thermalListener = listener
    }

    override fun openCamera(): Long {
        val texture = ensureTexture()
        if (!pipelineActive) {
            check(hasCameraPermission()) { "camera permission is not granted" }
            val mode = activeMode()
            controller.setFrameRate(mode.fps.toInt())
            val width = mode.width.toInt()
            val height = mode.height.toInt()
            val (previewWidth, previewHeight) = previewOutputFor(width, height)
            previewOutputWidth = previewWidth
            previewOutputHeight = previewHeight
            try {
                renderer.start(
                    prepareTextureSurface(previewWidth, previewHeight),
                    width,
                    height,
                    previewWidth,
                    previewHeight,
                )
                val cameraSurface = renderer.activeCameraSurface
                    ?: throw IllegalStateException("GL pipeline did not expose a camera surface")
                controller.open(
                    cameraSurface,
                    width,
                    height,
                    tenBit = mode.bitDepth == 10L &&
                        mode.transfer == VideoTransfer.HLG.wireValue,
                    cameraIdOverride = openingCameraId(),
                )
            } catch (error: Throwable) {
                // A failed attempt (denied permission, busy camera, bad mode)
                // must not wedge the pipeline. Drop the half-open session and
                // GL state so the next open starts from a clean slate.
                pipelineActive = false
                resumeOnReturn = false
                runCatching { controller.close() }
                runCatching { renderer.reset() }
                throw error
            }
            pipelineActive = true
        }
        refreshAudioOptions()
        startAudioMonitor()
        return texture.id()
    }

    override fun cameraPermissionGranted(): Boolean = hasCameraPermission()

    override fun requestCameraPermissions() {
        permissionRequester?.invoke()
    }

    private fun hasCameraPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    override fun closeCamera() {
        if (recorder.isRecording) stopRecording()
        stopAudioMonitor()
        stopSwitchPump()
        closeStandby()
        controller.close()
        pipelineActive = false
        stopAudioTicker()
    }

    override fun setIso(iso: Long) {
        clearLensMatch()
        controller.setIso(iso.toInt())
    }

    override fun setShutterNs(nanoseconds: Long) {
        clearLensMatch()
        controller.setShutterNs(nanoseconds)
    }

    override fun setShutterAngle(degrees: Double) {
        clearLensMatch()
        controller.setShutterAngle(degrees.toFloat())
    }

    override fun setFocusDiopters(diopters: Double) {
        // Manual focus is the `off` mode; moving the slider is an explicit
        // mode choice and persists like any other.
        shootPrefs.edit().putString(KEY_FOCUS_MODE, FocusMode.MANUAL).apply()
        controller.setFocusDiopters(diopters.toFloat())
    }

    override fun setWhiteBalanceMode(mode: String) {
        clearLensMatch()
        if (mode != ManualWhiteBalance.WIRE_VALUE) {
            shootPrefs.edit().putString(KEY_WHITE_BALANCE, mode).apply()
        }
        controller.setWhiteBalanceMode(mode)
    }

    override fun setManualWhiteBalance(kelvin: Long, tint: Long) {
        clearLensMatch()
        val temperature = ManualWhiteBalance.clampKelvin(kelvin.toInt())
        val trim = ManualWhiteBalance.clampTint(tint.toInt())
        shootPrefs.edit()
            .putString(KEY_WHITE_BALANCE, ManualWhiteBalance.WIRE_VALUE)
            .putInt(KEY_WHITE_BALANCE_KELVIN, temperature)
            .putInt(KEY_WHITE_BALANCE_TINT, trim)
            .apply()
        controller.setManualWhiteBalance(temperature, trim)
    }

    override fun setAnalysisOverlayVisible(visible: Boolean) {
        if (analysisOverlayVisible == visible) return
        analysisOverlayVisible = visible
        pushTelemetry(analysis = visible)
    }

    override fun setLevelOverlayVisible(visible: Boolean) {
        if (levelVisible == visible) return
        levelVisible = visible
        if (visible) {
            val started = levelSensor.start { roll, pitch ->
                val now = SystemClock.elapsedRealtime()
                if (now - lastLevelPushMs < LEVEL_PUSH_INTERVAL_MS) return@start
                lastLevelPushMs = now
                val api = flutterApi ?: return@start
                scope.launch {
                    runCatching {
                        api.onLevel(
                            LevelTelemetry(
                                available = true,
                                rollDegrees = roll.toDouble(),
                                pitchDegrees = pitch.toDouble(),
                            ),
                        )
                    }.onFailure {
                        android.util.Log.w("SlateCam", "onLevel failed: ${it.message}")
                    }
                }
            }
            if (!started) levelVisible = false
        } else {
            levelSensor.stop()
        }
        pushState()
    }

    override fun setFocusShiftSensitivity(value: Double) {
        val clamped = value.toFloat().coerceIn(0f, 1f)
        shootPrefs.edit().putFloat(KEY_FOCUS_SENSITIVITY, clamped).apply()
        controller.setFocusShiftSensitivity(clamped)
    }

    override fun setFocusTransitionSpeed(value: Double) {
        val clamped = value.toFloat().coerceIn(0f, 1f)
        shootPrefs.edit().putFloat(KEY_FOCUS_SPEED, clamped).apply()
        controller.setFocusTransitionSpeed(clamped)
    }

    override fun setExposureMode(mode: String) {
        clearLensMatch()
        controller.setExposureMode(mode)
    }

    override fun setTorchMode(mode: String) {
        controller.setTorchMode(mode)
    }

    override fun setCameraId(id: String) {
        android.util.Log.i(
            "SlateCam",
            "setCameraId id=$id recording=${recorder.isRecording} " +
                "standby=$standbyCameraId ready=${standbyState?.isOpen}",
        )
        if (recorder.isRecording && standbyCameraId == id && standbyState?.isOpen == true) {
            switchToStandby()
            return
        }
        applyLensRoute(
            LensPipeline.route(LensTarget(id), lensCandidates()),
            allowUnlisted = false,
        )
    }

    /**
     * Lens selection for the shoot card. A hidden lens is allowed only when the
     * probe reports it reachable, directly or through a logical zoom stop; that
     * keeps vendor gating evidence in the report rather than in device code.
     */
    override fun selectLens(id: String) {
        if (lensSetLenses().none { it.id == id }) return
        applyLensRoute(
            LensPipeline.route(LensTarget(id), lensCandidates()),
            allowUnlisted = true,
        )
    }

    /**
     * A logical-camera stop switches the session only when the logical camera
     * is not active, then drives CONTROL_ZOOM_RATIO. Once the logical camera is
     * active the HAL hands off between physical lenses with no session work.
     */
    override fun selectLensStop(id: String, ratio: Double) {
        applyLensRoute(
            LensPipeline.route(LensTarget(id, stopRatio = ratio), lensCandidates()),
            allowUnlisted = true,
        )
    }

    /**
     * Every lens entry point resolves through [LensPipeline] and then this one
     * applier. The UI cannot create a second switching path.
     */
    private fun applyLensRoute(route: LensRoute, allowUnlisted: Boolean) {
        when (route) {
            is LensRoute.Direct ->
                requestLensSwitch(route.cameraId, allowUnlisted, route.zoomRatio?.toFloat())
            is LensRoute.LogicalStop -> {
                if (lastState?.cameraId == route.cameraId) {
                    android.util.Log.i(
                        "SlateCam",
                        "lens stop camera=${route.cameraId} ratio=${route.stopRatio} " +
                            "active=${lastState?.cameraId}",
                    )
                    controller.setZoomRatio(route.stopRatio.toFloat())
                    return
                }
                android.util.Log.i(
                    "SlateCam",
                    "lens stop switch camera=${route.cameraId} ratio=${route.stopRatio}",
                )
                val zoom = route.stopRatio.toFloat()
                if (requestLensSwitch(route.cameraId, allowUnlisted = true, targetZoom = zoom)) {
                    pendingZoom = route.cameraId to zoom
                }
            }
            is LensRoute.Unavailable ->
                android.util.Log.w("SlateCamLens", "lens route unavailable: ${route.reason}")
        }
    }

    private fun lensCandidates(): List<LensCandidate> {
        val report = deviceSnapshot.probeReport ?: return emptyList()
        val physical = report.cameras.map { camera ->
            LensCandidate(
                id = camera.id,
                physicalId = camera.id,
                logical = false,
                directReachable = camera.exposed || camera.openable == true,
                intrinsicZoomRatio = camera.intrinsicZoomRatio,
            )
        }
        val logical = lensOptions()
            .filter { it.logical }
            .map { option ->
                LensCandidate(
                    id = option.id,
                    physicalId = option.physicalCameraId,
                    logical = true,
                    directReachable = false,
                    stopRatio = option.stopRatio,
                )
            }
        return physical + logical
    }

    /**
     * In movie mode a lens switch during recording is allowed only when the
     * target camera supports the active common mode. Nothing closes the
     * recorder; in single mode a switch while recording is rejected instead of
     * silently ending the clip.
     */
    private fun requestLensSwitch(
        id: String,
        allowUnlisted: Boolean,
        targetZoom: Float? = null,
    ): Boolean {
        if (id == lastState?.cameraId) return false
        // Capture the outgoing lens before any controller call can reset its
        // 3A sample. The incoming sample is picked up when it converges.
        rememberLensMatchSource()
        val caps = CameraCapabilitiesReader.read(context, id)
        if (caps == null) {
            android.util.Log.w("SlateCamLens", "switch $id failed: no capabilities")
            recordingError = "cannot read capabilities for camera $id"
            pushState()
            return false
        }

        val current = activeMode()
        val targetModes = RecordingModeCatalog.modesFor(
            caps,
            tenBitVerifier(id),
            encoderVerifier,
        )
        val compatible = targetModes.firstOrNull { it.id == current.id && it.enabled }

        if (recorder.isRecording) {
            if (lensSetMode != SHOOT_MOVIE) {
                recordingError = "stop recording or enable Movie mode to switch lenses"
                pushState()
                return false
            }
            if (id !in shootCameraIds()) {
                val coveredBySelected = lensOptions().any {
                    it.logical && it.id == id && it.physicalCameraId in shootCameraIds()
                }
                if (!coveredBySelected) {
                    recordingError = "lens $id is not part of the Vlog set"
                    pushState()
                    return false
                }
            }
            if (compatible == null) {
                recordingError = "lens $id cannot match ${current.label}"
                pushState()
                return false
            }
            recordingError = null
            beginSwitchPump(id, targetZoom)
            controller.setCameraId(id, allowUnlisted = true)
            pushState()
            return true
        }

        // Not recording: switch the mode with the lens when the current one is
        // not supported. This is the fragmentation fix: never ask a new camera
        // for a size, rate or bit depth it does not have.
        if (compatible == null) {
            val fallback = preferredDefaultCore(targetModes)
            if (fallback == null) {
                android.util.Log.w(
                    "SlateCamLens",
                    "switch $id failed: no usable mode (current ${current.id})",
                )
                recordingError = "camera $id has no usable recording mode"
                pushState()
                return false
            }
            selectedModeId = fallback.id
            android.util.Log.i(
                "SlateCamLens",
                "switch $id fallback mode ${fallback.id}",
            )
            if (pipelineActive) {
                resizePreview(fallback.width, fallback.height)
            }
            controller.configure(
                fallback.width,
                fallback.height,
                fallback.fps,
                fallback.bitDepth.bits == 10 &&
                    fallback.transfer == VideoTransfer.HLG,
                cameraIdOverride = id,
            )
            recordingError = null
            pushState()
            return true
        }
        recordingError = null
        android.util.Log.i("SlateCamLens", "switch $id mode ${current.id}")
        controller.setCameraId(id, allowUnlisted)
        pushState()
        return true
    }

    override fun setZoom(ratio: Double) {
        controller.setZoomRatio(ratio.toFloat())
    }

    override fun setPreviewQuality(quality: String) {
        val normalized = when (quality) {
            "1080", "720" -> quality
            else -> "full"
        }
        if (previewQuality == normalized) return
        previewQuality = normalized
        shootPrefs.edit().putString(KEY_PREVIEW_QUALITY, normalized).apply()
        val state = lastState
        if (pipelineActive && state != null) {
            resizePreview(state.previewWidth, state.previewHeight)
        }
        pushState()
    }

    override fun toggleOrientation() {
        mainHandler.post { orientationToggler?.invoke() }
    }

    override fun setFocusPoint(x: Double, y: Double) {
        val nx = x.toFloat().coerceIn(0f, 1f)
        val ny = y.toFloat().coerceIn(0f, 1f)
        renderer.setFocusRoi(nx, ny)
        val buffer = renderer.viewfinderToBuffer(nx, ny)
        controller.setFocusPoint(buffer[0], buffer[1])
    }

    override fun setFocusMode(mode: String) {
        shootPrefs.edit().putString(KEY_FOCUS_MODE, mode).apply()
        controller.setFocusMode(mode)
    }

    override fun setProfile(profileId: String) {
        if (!isKnownProfile(profileId)) return
        applyProfileById(profileId)
        pushState()
    }

    override fun setProfileSettings(settings: PigeonProfileSettings) {
        val core = settings.toCore().normalized()
        if (!pictureProfiles.updateSettings(profileId, core)) {
            // Built-in profiles are read-only.
            pushState()
            return
        }
        persistPictureProfiles()
        applyProfileById(profileId)
        pushState()
    }

    override fun resetProfile() {
        if (!pictureProfiles.resetSettings(profileId)) return
        persistPictureProfiles()
        applyProfileById(profileId)
        pushState()
    }

    override fun resetProfileParameter(key: String) {
        if (!pictureProfiles.resetParameter(profileId, key)) return
        persistPictureProfiles()
        applyProfileById(profileId)
        pushState()
    }

    override fun createPictureProfile(name: String): String {
        var id: String
        do {
            id = "look-${UUID.randomUUID().toString().take(8)}"
        } while (pictureProfiles.get(id) != null)
        pictureProfiles.add(id, name, CoreProfileSettings.IDENTITY)
        persistPictureProfiles()
        applyProfileById(id)
        pushState()
        return id
    }

    override fun renamePictureProfile(id: String, name: String) {
        if (!pictureProfiles.rename(id, name)) return
        persistPictureProfiles()
        if (profileId == id) applyProfileById(id)
        pushState()
    }

    override fun deletePictureProfile(id: String) {
        if (!pictureProfiles.delete(id)) return
        shootPrefs.edit()
            .remove(profileNameKey(id))
            .remove(profileSettingsKey(id))
            .apply()
        persistPictureProfiles()
        if (profileId == id) applyProfileById(PictureProfile.STANDARD.id)
        pushState()
    }

    override fun setCreativeLut(lutId: String) {
        creativeLutId = lutId.takeIf { id ->
            id != "none" && lutEntries.any { it.id == id }
        }
        shootPrefs.edit().apply {
            if (creativeLutId == null) remove(KEY_CREATIVE_LUT)
            else putString(KEY_CREATIVE_LUT, creativeLutId)
        }.apply()
        applyCreativeLut()
        pushState()
    }

    override fun importLut() {
        if (lutImporting) return
        val picker = lutPicker
        if (picker == null) {
            lutError = "LUT picker is unavailable"
            pushState()
            return
        }
        lutImporting = true
        lutError = null
        pushState()
        picker.invoke()
    }

    /** Called by the activity with the document the operator picked. */
    fun importLut(uri: Uri) {
        Thread({
            try {
                val name = lutDisplayName(uri) ?: "lut.cube"
                require(name.endsWith(".cube", ignoreCase = true)) {
                    "choose a .cube LUT file"
                }
                val directory = File(context.filesDir, "luts").apply { mkdirs() }
                val base = name
                    .substringBeforeLast('.')
                    .replace(Regex("[^A-Za-z0-9 _-]"), "_")
                    .ifBlank { "lut" }
                var target = File(directory, "$base.cube")
                var suffix = 2
                while (target.exists()) {
                    target = File(directory, "$base ($suffix).cube")
                    suffix++
                }
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } ?: error("cannot read the selected file")
                if (target.length() > MAX_LUT_BYTES) {
                    target.delete()
                    error("file is larger than 32 MB")
                }
                if (Lut3D.parse(target.readText()) == null) {
                    target.delete()
                    error("not a valid .cube LUT")
                }
                mainHandler.post {
                    refreshLuts()
                    creativeLutId = "lut:" + target.nameWithoutExtension
                    shootPrefs.edit()
                        .putString(KEY_CREATIVE_LUT, creativeLutId)
                        .apply()
                    applyCreativeLut()
                    lutImporting = false
                    lutError = null
                    pushState()
                }
            } catch (t: Throwable) {
                mainHandler.post {
                    lutImporting = false
                    lutError = "LUT import failed: ${t.message}"
                    pushState()
                }
            }
        }, "slatecam-lut-import").start()
    }

    /** Clears the importing flag when the document picker is dismissed. */
    fun cancelLutImport() {
        lutImporting = false
        pushState()
    }

    private fun lutDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment

    private fun persistPictureProfiles() {
        persistPictureProfiles(pictureProfiles)
    }

    private fun persistPictureProfiles(library: PictureProfileLibrary) {
        val editor = shootPrefs.edit()
        val profiles = library.all()
        editor.putString(KEY_PICTURE_PROFILE_IDS, profiles.joinToString(",") { it.id })
        profiles.forEach { profile ->
            editor.putString(profileNameKey(profile.id), profile.name)
            editor.putString(profileSettingsKey(profile.id), encodeSettings(profile.settings))
        }
        editor.apply()
    }

    private fun loadPictureProfiles(): PictureProfileLibrary {
        val library = PictureProfileLibrary()
        val rawIds = shootPrefs.getString(KEY_PICTURE_PROFILE_IDS, null)
        if (rawIds == null) {
            // One-time seed: keep the pre-library custom look as "Custom".
            library.add("custom", "Custom", decodeSettings(shootPrefs.getString(KEY_CUSTOM_PROFILE, null)))
            persistPictureProfiles(library)
            shootPrefs.edit().remove(KEY_CUSTOM_PROFILE).apply()
            return library
        }
        val restored = rawIds.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { id ->
                val name = shootPrefs.getString(profileNameKey(id), null) ?: return@mapNotNull null
                val settings = decodeSettings(shootPrefs.getString(profileSettingsKey(id), null))
                UserPictureProfile(id, name, settings)
            }
        library.restore(restored)
        if (library.all().isEmpty()) {
            library.add("custom", "Custom", CoreProfileSettings.IDENTITY)
            persistPictureProfiles(library)
        }
        return library
    }

    private fun loadActiveProfileId(): String {
        val saved = shootPrefs.getString(KEY_PROFILE, null) ?: return PictureProfile.STANDARD.id
        return if (isKnownProfile(saved)) saved else PictureProfile.STANDARD.id
    }

    private fun isKnownProfile(id: String): Boolean =
        id == PictureProfile.STANDARD.id ||
            id == PictureProfile.SLATE_LOOK.id ||
            id == PictureProfile.CINE.id ||
            pictureProfiles.get(id) != null

    private fun profileNameKey(id: String): String = "picture_profile_name_$id"

    private fun profileSettingsKey(id: String): String = "picture_profile_settings_$id"

    override fun setZebra(enabled: Boolean) {
        zebraEnabled = enabled
        renderer.setZebra(enabled, zebraThreshold)
        pushState()
    }

    override fun setZebraThreshold(threshold: Double) {
        zebraThreshold = ZebraLevel.clamp(threshold.toFloat())
        renderer.setZebra(zebraEnabled, zebraThreshold)
        shootPrefs.edit()
            .putFloat(KEY_ZEBRA_THRESHOLD, zebraThreshold)
            .apply()
        pushState()
    }

    override fun setFalseColor(enabled: Boolean) {
        falseColorEnabled = enabled
        renderer.setFalseColor(enabled)
        pushState()
    }

    override fun setPeaking(enabled: Boolean, sensitivity: Double, strength: Double) {
        peakingEnabled = enabled
        peakingSensitivity = sensitivity.toFloat().coerceIn(0f, 1f)
        peakingStrength = strength.toFloat().coerceIn(0.1f, 1f)
        renderer.setPeaking(peakingEnabled, peakingSensitivity, peakingStrength)
        pushState()
    }

    override fun setEdgeMode(mode: String) {
        controller.setEdgeMode(mode)
    }

    override fun setNoiseReduction(mode: String) {
        controller.setNoiseReduction(mode)
    }

    override fun setHotPixelMode(mode: String) {
        controller.setHotPixelMode(mode)
    }

    override fun setAberrationMode(mode: String) {
        controller.setAberrationMode(mode)
    }

    override fun setDistortionMode(mode: String) {
        controller.setDistortionMode(mode)
    }

    override fun setAntibanding(mode: String) {
        controller.setAntibanding(mode)
    }

    override fun setShadingCorrection(enabled: Boolean) {
        val id = lastState?.cameraId ?: lastCameraId ?: return
        val disabled = (shootPrefs.getStringSet(KEY_SHADING_OFF, emptySet()) ?: emptySet())
            .toMutableSet()
        if (enabled) disabled.remove(id) else disabled.add(id)
        shootPrefs.edit().putStringSet(KEY_SHADING_OFF, disabled).apply()
        controller.setShadingCorrection(enabled)
        pushState()
    }

    override fun setStabilizationMode(mode: String) {
        controller.setStabilization(mode)
        // The controller resolves unsupported modes; apply the gyro path from
        // the emitted state so OIS/EIS and the sensor never disagree.
        pushState()
    }

    /** Vignette correction is on unless this sensor was explicitly turned off. */
    private fun shadingEnabledFor(cameraId: String): Boolean =
        enabledFor(KEY_SHADING_OFF, cameraId)

    private fun enabledFor(key: String, cameraId: String): Boolean =
        cameraId !in (shootPrefs.getStringSet(key, emptySet()) ?: emptySet())

    override fun setDeviceReportOptIn(enabled: Boolean) {
        deviceDatabase.setReportOptIn(enabled)
        deviceSnapshot = snapshotFor(lastCameraId)
        pushState()
    }

    override fun runDeviceReport() {
        if (deviceReportRunning) return

        deviceReportRunning = true
        deviceReportError = null
        // Running the scan answers the first-run prompt either way.
        deviceDatabase.dismissReportPrompt()
        val reopen = pipelineActive
        if (recorder.isRecording) stopRecording()
        stopAudioMonitor()
        stopAudioTicker()
        // The prober must see an idle Camera2 service. close() only posts the
        // release to the camera thread, so wait for it before opening hidden
        // lenses; otherwise a busy/vendor-hidden lens is recorded as not
        // openable and disappears from the Vlog set on that scan.
        closeStandby(blocking = true)
        controller.closeBlocking()
        pushState()

        Thread({
            // Local capability data is setup, not telemetry: the newest report
            // is always written on device. Opt-in only controls the archived
            // history that the share sheet can export later.
            val outcome = runCatching { deviceDatabase.runReport(requireOptIn = false) }
            mainHandler.post {
                outcome.onSuccess { result ->
                    deviceReportPath = result.archived?.absolutePath ?: result.latest.absolutePath
                    modesCacheKey = null
                    deviceSnapshot = snapshotFor(lastCameraId)
                }.onFailure { error ->
                    deviceReportError = error.message ?: "device report failed"
                }
                deviceReportRunning = false
                if (reopen) reopenCamera()
                pushState()
            }
        }, "slatecam-device-report").start()
    }

    override fun dismissDeviceReportPrompt() {
        deviceDatabase.dismissReportPrompt()
        deviceSnapshot = snapshotFor(lastCameraId)
        pushState()
    }

    override fun shareDeviceReport(): Boolean {
        val source = File(context.filesDir, DeviceDatabaseRepository.LATEST_REPORT_NAME)
        if (!source.isFile) return false
        return runCatching {
            val directory = File(context.cacheDir, "report-share").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val target = File(directory, "slatecam-probe-$stamp.json")
            source.copyTo(target, overwrite = true)
            val uri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                target,
            )
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "SlateCam device report")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(send, "Share device report")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            true
        }.getOrDefault(false)
    }

    override fun reloadDeviceDatabase() {
        if (recorder.isRecording) stopRecording()
        modesCacheKey = null
        deviceDatabase.reload()
        deviceSnapshot = snapshotFor(lastCameraId)
        deviceReportPath = latestReportPath()
        applyDeviceSnapshot(deviceSnapshot)
        if (pipelineActive) reopenCamera()
        pushState()
    }

    override fun reloadLuts() {
        refreshLuts()
        pushState()
    }

    override fun isProbeMode(): Boolean = probeMode

    override fun listMediaClips(): List<MediaClip> = mediaLibrary.list().map { clip ->
        MediaClip(
            id = clip.id,
            name = clip.name,
            uri = clip.uri,
            durationMs = clip.durationMs,
            sizeBytes = clip.sizeBytes,
            width = clip.width.toLong(),
            height = clip.height.toLong(),
            dateAddedMs = clip.dateAddedMs,
        )
    }

    override fun mediaStorageInfo(): MediaStorageInfo {
        val info = mediaLibrary.storage()
        return MediaStorageInfo(
            freeBytes = info.freeBytes,
            totalBytes = info.totalBytes,
        )
    }

    override fun mediaClipThumbnail(id: String): String? = mediaLibrary.thumbnail(id)

    override fun deleteMediaClip(id: String): Boolean = mediaLibrary.delete(id)

    override fun shareMediaClip(id: String): Boolean = mediaLibrary.share(id)

    override fun listAudioInputs(): List<AudioInputOption> {
        refreshAudioOptions()
        return audioInputOptions
    }

    override fun setAudioInput(key: String) {
        if (recorder.isRecording) {
            audioError = "Stop recording to change the audio input."
            pushState()
            return
        }
        audioInputKey = key.ifBlank { AudioInputs.DEFAULT_KEY }
        shootPrefs.edit().putString(KEY_AUDIO_INPUT, audioInputKey).apply()
        audioError = null
        restartAudioMonitor()
        pushState()
    }

    override fun setAudioGain(db: Double) {
        audioGainDb = db.toFloat().coerceIn(MIN_AUDIO_GAIN_DB, MAX_AUDIO_GAIN_DB)
        shootPrefs.edit().putFloat(KEY_AUDIO_GAIN, audioGainDb).apply()
        audioMonitor.setGain(audioGainDb)
        if (recorder.isRecording) recorder.setAudioGain(audioGainDb)
        pushState()
    }

    override fun setAudioLimiter(enabled: Boolean) {
        audioLimiterEnabled = enabled
        shootPrefs.edit().putBoolean(KEY_AUDIO_LIMITER, enabled).apply()
        if (recorder.isRecording) recorder.setAudioLimiter(enabled)
        pushState()
    }

    override fun refreshAudioInputs() {
        refreshAudioOptions()
        if (pipelineActive && !recorder.isRecording) restartAudioMonitor()
        pushState()
    }

    private fun refreshAudioOptions() {
        val options = mutableListOf(
            AudioInputOption(
                key = AudioInputs.DEFAULT_KEY,
                name = "System default",
                type = "Automatic",
                detail = "platform route",
            ),
        )
        AudioInputs.list(context).forEach { input ->
            options += AudioInputOption(
                key = input.key,
                name = input.name,
                type = input.type,
                detail = input.detail,
            )
        }
        audioInputOptions = options
    }

    private fun restartAudioMonitor() {
        stopAudioMonitor()
        startAudioMonitor()
    }

    /**
     * Hotplug: refresh the choices, fall back to the platform route when the
     * selected device disappeared, and restart metering. Never interrupts a
     * take; the recorder keeps its route until stop.
     */
    private fun onAudioDevicesChanged() {
        refreshAudioOptions()
        if (!recorder.isRecording &&
            audioInputKey != AudioInputs.DEFAULT_KEY &&
            audioInputOptions.none { it.key == audioInputKey }
        ) {
            audioInputKey = AudioInputs.DEFAULT_KEY
            shootPrefs.edit().putString(KEY_AUDIO_INPUT, audioInputKey).apply()
        }
        if (pipelineActive && !recorder.isRecording) restartAudioMonitor()
        pushState()
    }

    private fun startAudioMonitor() {
        if (!pipelineActive || recorder.isRecording) return
        if (!AudioInputs.hasPermission(context)) {
            audioActive = false
            audioError = "Microphone permission is not granted."
            return
        }
        audioMonitor.onLevel = { level -> audioLevel = level }
        audioMonitor.onFailure = { message ->
            mainHandler.post {
                audioActive = false
                audioLevel = AudioLevel.SILENT
                audioError = message
                pushState()
            }
        }
        audioMonitor.start(audioInputKey, audioGainDb)
        audioActive = audioMonitor.isRunning
        audioSource = audioMonitor.sourceLabel
        audioMonitor.format?.let {
            audioSampleRate = it.sampleRate
            audioChannels = it.channels
        }
        audioError = if (audioActive) null else "Audio input is unavailable."
        startAudioTicker()
    }

    private fun stopAudioMonitor() {
        audioMonitor.onLevel = null
        audioMonitor.onFailure = null
        audioMonitor.stop()
        audioActive = false
        audioSource = null
        audioLevel = AudioLevel.SILENT
    }

    private fun startAudioTicker() {
        if (audioTicker) return
        audioTicker = true
        mainHandler.post(audioTick)
    }

    private fun stopAudioTicker() {
        audioTicker = false
        mainHandler.removeCallbacks(audioTick)
    }

    private fun pushAudio() {
        val api = flutterApi ?: return
        val level = audioLevel
        val telemetry = AudioTelemetry(
            peakDbL = level.peakDbL.toDouble(),
            peakDbR = level.peakDbR.toDouble(),
            rmsDbL = level.rmsDbL.toDouble(),
            rmsDbR = level.rmsDbR.toDouble(),
            clipped = level.clipped,
            active = audioActive,
        )
        scope.launch { runCatching { api.onAudio(telemetry) } }
    }

    fun setProbeMode(enabled: Boolean) {
        probeMode = enabled
    }

    private fun refreshLuts() {
        lutEntries = LutLibrary.scan(File(context.filesDir, "luts"))
        if (creativeLutId != null && lutEntries.none { it.id == creativeLutId }) {
            creativeLutId = null
            shootPrefs.edit().remove(KEY_CREATIVE_LUT).apply()
        }
        applyCreativeLut()
    }

    private fun applyProfileById(id: String) {
        val user = pictureProfiles.get(id)
        val profile = if (user != null) {
            PictureProfile(user.id, ProfileKind.CUSTOM, user.settings)
        } else {
            PictureProfile.byId(id)
        }
        applyProfile(profile)
    }

    private fun activeSettings(): CoreProfileSettings =
        pictureProfiles.get(profileId)?.settings ?: PictureProfile.byId(profileId).settings

    private fun pictureProfileInfos(): List<PictureProfileInfo> = buildList {
        add(PictureProfileInfo(PictureProfile.STANDARD.id, "Standard", true))
        add(PictureProfileInfo(PictureProfile.SLATE_LOOK.id, "SlateLook", true))
        add(PictureProfileInfo(PictureProfile.CINE.id, "Cine", true))
        pictureProfiles.all().forEach { profile ->
            add(PictureProfileInfo(profile.id, profile.name, false))
        }
    }

    private fun applyCreativeLut() {
        // Standard is the sensor pass-through; a creative LUT is a look and
        // must never contaminate it.
        val kind = if (pictureProfiles.get(profileId) != null) {
            ProfileKind.CUSTOM
        } else {
            PictureProfile.byId(profileId).kind
        }
        if (kind == ProfileKind.STANDARD) {
            renderer.setLut(0, null)
            return
        }
        val entry = creativeLutId?.let { id -> lutEntries.firstOrNull { it.id == id } }
        if (entry != null) {
            renderer.setLut(entry.lut.size, entry.lut.copyData())
        } else {
            renderer.setLut(0, null)
        }
    }

    /** Device-testing hook: apply profile/zebra from launch intent extras. */
    fun applyStartupOverrides(
        profile: String?,
        zebra: Boolean,
        zebraThreshold: Float = 0.7f,
        falseColor: Boolean = false,
        peaking: Boolean = false,
        peakingSensitivity: Float = 0.5f,
        level: Boolean = false,
    ) {
        if (profile != null) applyProfileById(profile)
        if (falseColor) {
            falseColorEnabled = true
            renderer.setFalseColor(true)
        }
        if (peaking) {
            peakingEnabled = true
            this.peakingSensitivity = peakingSensitivity.coerceIn(0f, 1f)
            renderer.setPeaking(true, this.peakingSensitivity, peakingStrength)
        }
        if (zebra) {
            zebraEnabled = true
            this.zebraThreshold = ZebraLevel.clamp(zebraThreshold)
            renderer.setZebra(true, this.zebraThreshold)
            pushState()
        }
        if (level) setLevelOverlayVisible(true)
    }

    private fun applyProfile(profile: PictureProfile) {
        profileId = profile.id
        shootPrefs.edit().putString(KEY_PROFILE, profile.id).apply()
        val look = profile.render()
        renderer.applyProfile(
            blackLevel = look.blackLevel,
            gammaPower = look.gammaPower,
            gammaContrast = look.gammaContrast,
            gammaToe = look.gammaToe,
            gammaShoulder = look.gammaShoulder,
            blackGammaWidth = look.blackGammaWidth,
            blackGammaLevel = look.blackGammaLevel,
            kneePoint = look.kneePoint,
            kneeSlope = look.kneeSlope,
            colorMatrix = look.colorMatrix,
            colorOps = look.colorOps,
            colorPhase = look.colorPhase,
            colorDepths = look.colorDepths,
            saturation = look.saturation,
            monochrome = look.monochrome,
        )
        applyCreativeLut()
    }

    /**
     * Manual white balance keeps a HAL preset as the colour base and applies
     * only the kelvin/tint residual in the scene-linear shader. Computing the
     * residual here keeps the camera module free of renderer concerns and the
     * Flutter UI free of colour maths.
     */
    private fun applyManualWhiteBalance(state: CameraUiState) {
        if (state.whiteBalanceMode != ManualWhiteBalance.WIRE_VALUE) {
            renderer.setManualWhiteBalance(1f, 1f)
            return
        }
        val preset = ManualWhiteBalance.presetFor(
            state.whiteBalanceKelvin,
            state.whiteBalanceModes,
        ) ?: run {
            renderer.setManualWhiteBalance(1f, 1f)
            return
        }
        val gains = ManualWhiteBalance.residualGains(
            state.whiteBalanceKelvin,
            state.whiteBalanceTint,
            preset.cct,
        )
        renderer.setManualWhiteBalance(gains.red, gains.blue)
    }

    private fun sessionOpen(): Boolean = lastState?.isOpen == true

    private fun handleControllerState(state: CameraUiState) {
        val previous = lastState
        val cameraChanged = state.cameraId != lastCameraId
        val openChanged = previous?.isOpen != state.isOpen
        val configChanged = previous != null && (
            previous.whiteBalanceMode != state.whiteBalanceMode ||
                previous.focusMode != state.focusMode ||
                previous.exposureMode != state.exposureMode ||
                previous.edgeMode != state.edgeMode ||
                previous.noiseReduction != state.noiseReduction ||
                previous.hotPixelMode != state.hotPixelMode ||
                previous.aberrationMode != state.aberrationMode ||
                previous.distortionMode != state.distortionMode ||
                previous.antibanding != state.antibanding ||
                previous.shadingCorrection != state.shadingCorrection ||
                previous.oisEnabled != state.oisEnabled ||
                previous.eisEnabled != state.eisEnabled ||
                previous.torchEnabled != state.torchEnabled ||
                previous.torchMode != state.torchMode ||
                previous.torchAvailable != state.torchAvailable ||
                previous.frameRate != state.frameRate ||
                previous.previewWidth != state.previewWidth ||
                previous.previewHeight != state.previewHeight ||
                previous.previewRotationDegrees != state.previewRotationDegrees ||
                previous.recordingOrientationHint != state.recordingOrientationHint ||
                previous.activePhysicalCameraId != state.activePhysicalCameraId
            )
        lastState = state
        if (!state.isOpen) {
            pendingZoom?.let { (id, _) ->
                failedLogicalId = id
                pendingZoom = null
            }
        } else {
            pendingZoom?.let { (id, ratio) ->
                if (state.cameraId == id) {
                    pendingZoom = null
                    controller.setZoomRatio(ratio)
                }
            }
        }
        if (cameraChanged) {
            lastCameraId = state.cameraId
            // A trim measured for the previous lens must not follow the new
            // one. Reset, apply the device base profile, then measure the new
            // lens once its 3A gains are available.
            lensTrim = LensTrim.IDENTITY
            mainHandler.removeCallbacks(sceneTrimTick)
            sceneTrim = LensTrim.IDENTITY
            sceneTrimTarget = LensTrim.IDENTITY
            sceneTrimStep = SCENE_TRIM_STEPS
            pendingRefineSamples.clear()
            refreshDeviceSnapshot(state.cameraId)
            // In single mode the 10-bit gate follows the active camera.
            // In movie mode the selected common mode owns the decision, so
            // a lens switch must not silently change bit depth.
            if (lensSetMode == SHOOT_SINGLE) {
                val mode = activeMode()
                val wantsHlg = mode.bitDepth == 10L &&
                    mode.transfer == VideoTransfer.HLG.wireValue
                controller.setTenBit(wantsHlg && tenBitGate(state.cameraId).available)
            }
            controller.setShadingCorrection(shadingEnabledFor(state.cameraId))
            renderer.setFocusRoi(0.5f, 0.5f)
        }
        applyPendingLensMatch()
        renderer.setTenBitSource(state.isTenBit)
        renderer.setDisplayRotation(state.previewRotationDegrees)
        renderer.setGlRotation(state.glRotationDegrees)
        renderer.setEncoderRotation(state.encoderRotationDegrees)
        applyManualWhiteBalance(state)
        if (cameraChanged || openChanged || configChanged) {
            pushState()
        } else {
            pushTelemetry()
        }
    }

    /**
     * Dual-session switching is limited to exposed cameras the platform reports
     * as concurrent, with the same recording mode. The standby is prewarmed
     * while recording; a switch swaps renderer source and controller ownership.
     */
    private fun maybeStartStandby() {
        if (!sessionOpen() || standbyController != null) return
        val state = lastState ?: return
        val activeId = state.cameraId
        val report = deviceSnapshot.probeReport ?: return
        val active = report.cameras.firstOrNull { it.id == activeId } ?: return
        val mode = activeMode()
        val target = active.concurrentWith
            .mapNotNull { id -> report.cameras.firstOrNull { it.id == id } }
            .filter { it.exposed }
            .filter {
                CapabilityGates.dualSessionSwitch(
                    identity = deviceSnapshot.identity,
                    report = report,
                    cameraA = active.id,
                    cameraB = it.id,
                ).available
            }
            .filter { candidate ->
                RecordingModeCatalog.modesFor(
                    CameraCapabilitiesReader.read(context, candidate.id) ?: return@filter false,
                    tenBitVerifier(candidate.id),
                ).any { it.id == mode.id && it.enabled }
            }
            .firstOrNull { it.facing != active.facing }
            ?: return
        startStandby(target.id, mode)
    }

    private fun startStandby(targetId: String, mode: RecordingMode) {
        if (standbyController != null || targetId == lastState?.cameraId) return
        val slot = 1 - activeSlot
        val surface = if (slot == 0) {
            renderer.cameraSurface
        } else {
            renderer.secondaryCameraSurface
        } ?: return
        val standby = CameraController(context)
        standby.listener = standbyListener
        standbyState = null
        standbyCameraId = targetId
        standby.open(
            surface,
            mode.width.toInt(),
            mode.height.toInt(),
            tenBit = mode.bitDepth == 10L,
            cameraIdOverride = targetId,
        )
        standby.setFrameRate(mode.fps.toInt())
        val state = lastState
        if (state != null) {
            standby.setExposureMode(state.exposureMode)
            if (state.exposureMode == "M" || state.exposureMode == "S") {
                standby.setIso(state.iso)
                standby.setShutterNs(state.shutterNs)
            }
            standby.setWhiteBalanceMode(state.whiteBalanceMode)
            if (state.whiteBalanceMode == ManualWhiteBalance.WIRE_VALUE) {
                standby.setManualWhiteBalance(state.whiteBalanceKelvin, state.whiteBalanceTint)
            }
            standby.setFocusMode(state.focusMode)
            if (!state.autoFocus) standby.setFocusDiopters(state.focusDiopters)
            standby.setZoomRatio(1f)
        }
        standbyController = standby
        android.util.Log.i("SlateCam", "standby camera=$targetId slot=$slot mode=${mode.id}")
    }

    private fun switchToStandby() {
        val next = standbyController ?: return
        val nextState = standbyState
        if (nextState?.isOpen != true) {
            recordingError = "standby camera is not ready"
            pushState()
            return
        }
        val target = 1 - activeSlot
        val old = controller
        val oldState = lastState
        val take = old.takeOrientationSnapshot()
        // Capture before the controller swap: after it `controller` is the
        // incoming lens.
        pendingLensMatchFrom = old.latestLensSample()
        pendingLensMatchFromId = oldState?.cameraId
        pendingRefineFrom = activeScene
        pendingRefineFromId = activeSceneId
        pendingRefineSamples.clear()
        // The standby stream is already running, but its first frames after
        // activation may still carry the previous surface transform. Gate them
        // like any other lens switch.
        beginSwitchPump(nextState.cameraId)
        renderer.setActiveCamera(target)
        old.listener = standbyListener
        next.listener = mainListener
        controller = next
        standbyController = old
        standbyCameraId = oldState?.cameraId
        standbyState = oldState
        activeSlot = target
        lastCameraId = nextState.cameraId
        val lockedTake = take?.let { orientation ->
            val sensor = deviceSnapshot.probeReport
                ?.cameras
                ?.firstOrNull { it.id == nextState.cameraId }
                ?.sensor
                ?.orientationDeg
                ?: orientation.sensorOrientation
            orientation.forSensor(sensor)
        }
        lastState = if (lockedTake != null) {
            nextState.copy(
                previewRotationDegrees = lockedTake.rotationDegrees,
                glRotationDegrees = lockedTake.glRotationDegrees,
                recordingOrientationHint = lockedTake.recordingOrientationHint,
                previewQuarterTurns = lockedTake.previewQuarterTurns,
            )
        } else {
            nextState
        }
        if (lockedTake != null) next.lockTakeOrientation(lockedTake)
        // The standby has been looking at the same scene as the outgoing lens.
        // Use its converged 3A reading to trim the new stream before the next
        // frame is encoded.
        lensTrim = LensTrim.IDENTITY
        refreshDeviceSnapshot(nextState.cameraId)
        applyPendingLensMatch()
        controller.refreshState()
        pushState()
        android.util.Log.i(
            "SlateCam",
            "dual switch active=${nextState.cameraId} slot=$target",
        )
    }

    private fun closeStandby(blocking: Boolean = false) {
        val standby = standbyController ?: return
        standby.listener = null
        if (blocking) standby.closeBlocking() else standby.close()
        standbyController = null
        standbyCameraId = null
        standbyState = null
    }

    private fun refreshDeviceSnapshot(cameraId: String?) {
        deviceSnapshot = snapshotFor(cameraId)
        deviceReportPath = latestReportPath()
        applyDeviceSnapshot(deviceSnapshot)
    }

    /** Newest local report wins over any older opt-in archive path. */
    private fun latestReportPath(): String? =
        File(context.filesDir, DeviceDatabaseRepository.LATEST_REPORT_NAME)
            .takeIf { it.isFile }
            ?.absolutePath
            ?: deviceSnapshot.lastReportPath

    /**
     * Calibration lookup prefers the probe-stable lens key over the Camera2 ID,
     * because vendor camera IDs can be renumbered between boots.
     */
    private fun snapshotFor(cameraId: String?) = deviceDatabase.snapshot(
        cameraId,
        deviceDatabase.latestReport()
            ?.cameras
            ?.firstOrNull { it.id == cameraId }
            ?.let(::lensKey),
    )

    private fun applyDeviceSnapshot(snapshot: DeviceDatabaseSnapshot) {
        baseInputProfile = snapshot.calibration?.toInputProfile() ?: InputProfile.IDENTITY
        applyInputProfile()

        val quirkIds = snapshot.quirks.map { it.id }.toSet()
        if (quirkIds != appliedQuirkIds) {
            appliedQuirkIds = quirkIds
            snapshot.quirks.firstOrNull { it.action == QuirkActions.FORCE_ANTIBANDING }
                ?.value
                ?.let(controller::setAntibanding)
            if (snapshot.quirks.any { it.action == QuirkActions.DISABLE_NOISE_REDUCTION }) {
                controller.setNoiseReduction("off")
            }
        }
    }

    /**
     * Applies the device calibration with the live lens trim layered on top.
     * The base profile is per camera; the trim is only valid for the switch
     * that measured it and is cleared when the user changes exposure or WB.
     */
    private fun applyInputProfile() {
        val total = lensTrim.combinedWith(sceneTrim)
        val profile = baseInputProfile.withLensTrim(
            exposureGain = total.exposureGain,
            wbRedGain = 1f,
            wbBlueGain = 1f,
        )
        if (profile == lastAppliedProfile) return
        lastAppliedProfile = profile
        renderer.setInputProfile(
            profile.matrixArray(),
            profile.exposureTrim,
            profile.saturationTrim,
            profile.wbROffset,
            profile.wbBOffset,
            profile.shadowLift,
        )
    }

    private fun applyPendingLensMatch() {
        val from = pendingLensMatchFrom ?: return
        val fromId = pendingLensMatchFromId ?: return
        val toState = lastState ?: return
        if (!toState.isOpen || fromId == toState.cameraId) return
        if (!sameFacing(fromId, toState.cameraId)) {
            pendingLensMatchFrom = null
            pendingLensMatchFromId = null
            android.util.Log.i(
                "SlateCamLens",
                "skip match $fromId->${toState.cameraId}: different facing",
            )
            return
        }
        val to = controller.latestLensSample() ?: return
        pendingLensMatchFrom = null
        pendingLensMatchFromId = null
        val trim = LensMatch.trim(from, to)
        lensTrim = trim
        applyInputProfile()
        android.util.Log.i(
            "SlateCamLens",
            "match $fromId->${toState.cameraId} ${LensMatch.describe(trim)}",
        )
    }

    private fun facingOf(id: String?): String? =
        deviceSnapshot.probeReport?.cameras?.firstOrNull { it.id == id }?.facing

    private fun sameFacing(a: String?, b: String?): Boolean {
        val fa = facingOf(a) ?: return true
        val fb = facingOf(b) ?: return true
        return fa == fb
    }

    private fun rememberLensMatchSource() {
        pendingLensMatchFrom = controller.latestLensSample()
        pendingLensMatchFromId = lastState?.cameraId
        pendingRefineFrom = activeScene
        pendingRefineFromId = activeSceneId
        pendingRefineSamples.clear()
        android.util.Log.i(
            "SlateCamLens",
            "source ${lastState?.cameraId} sample=${pendingLensMatchFrom != null} " +
                "scene=${activeScene != null}",
        )
    }

    private fun clearLensMatch() {
        pendingLensMatchFrom = null
        pendingLensMatchFromId = null
        pendingRefineFrom = null
        pendingRefineFromId = null
        pendingRefineSamples.clear()
        mainHandler.removeCallbacks(sceneTrimTick)
        sceneTrim = LensTrim.IDENTITY
        sceneTrimTarget = LensTrim.IDENTITY
        sceneTrimStep = SCENE_TRIM_STEPS
        if (lensTrim.isIdentity) {
            applyInputProfile()
            return
        }
        lensTrim = LensTrim.IDENTITY
        applyInputProfile()
    }

    /**
     * Post-switch scene pass. The outgoing and incoming lenses see the same
     * frame; a small residual in mean luma / neutral chromaticity refines the
     * metadata trim. Wait for several stable frames and give up on a moving
     * scene instead of chasing it.
     */
    private fun onSceneAnalysis(scene: SceneColor) {
        val cameraId = lastState?.cameraId
        val from = pendingRefineFrom
        if (from == null || cameraId == null || cameraId == pendingRefineFromId) {
            if (from != null && cameraId == pendingRefineFromId) {
                pendingRefineFrom = null
                pendingRefineFromId = null
                pendingRefineSamples.clear()
            }
            activeScene = scene
            activeSceneId = cameraId
            return
        }
        if (pendingRefineSamples.isEmpty()) {
            android.util.Log.i(
                "SlateCamLens",
                "scene $pendingRefineFromId->$cameraId first sample " +
                    "fromValid=${from.isValid} sceneValid=${scene.isValid} " +
                    "luma=${"%.3f".format(scene.luma)}",
            )
        }
        if (!from.isValid || !scene.isValid) return
        if (!sameFacing(pendingRefineFromId, cameraId)) {
            pendingRefineFrom = null
            pendingRefineFromId = null
            pendingRefineSamples.clear()
            activeScene = scene
            activeSceneId = cameraId
            return
        }

        pendingRefineSamples += scene
        if (pendingRefineSamples.size == 1) {
            android.util.Log.i(
                "SlateCamLens",
                "scene $pendingRefineFromId->$cameraId luma=${"%.3f".format(scene.luma)}",
            )
        }
        if (pendingRefineSamples.size < SCENE_REFINE_SAMPLES) return

        val recent = pendingRefineSamples.takeLast(SCENE_REFINE_STABLE)
        val luma = recent.map { it.luma }
        val stable = (luma.max() - luma.min()) <= SCENE_REFINE_TOLERANCE
        if (!stable) {
            if (pendingRefineSamples.size >= SCENE_REFINE_GIVE_UP) {
                pendingRefineSamples.clear()
                pendingRefineFrom = null
                pendingRefineFromId = null
                activeScene = scene
                activeSceneId = cameraId
            }
            return
        }

        val incoming = SceneColor(
            red = recent.map { it.red }.average().toFloat(),
            green = recent.map { it.green }.average().toFloat(),
            blue = recent.map { it.blue }.average().toFloat(),
        )
        val refine = LensMatch.refine(from, incoming)
        pendingRefineSamples.clear()
        pendingRefineFrom = null
        pendingRefineFromId = null
        activeScene = incoming
        activeSceneId = cameraId
        if (!refine.isIdentity) {
            android.util.Log.i(
                "SlateCamLens",
                "refine ${LensMatch.describe(refine)}",
            )
            animateSceneTrim(refine)
        }
    }

    private fun animateSceneTrim(target: LensTrim) {
        sceneTrimFrom = sceneTrim
        sceneTrimTarget = target
        sceneTrimStep = 0
        mainHandler.removeCallbacks(sceneTrimTick)
        mainHandler.post(sceneTrimTick)
    }

    private val sceneTrimTick = object : Runnable {
        override fun run() {
            sceneTrimStep++
            val t = sceneTrimStep / SCENE_TRIM_STEPS.toFloat()
            sceneTrim = LensTrim.lerp(sceneTrimFrom, sceneTrimTarget, t)
            applyInputProfile()
            if (sceneTrimStep < SCENE_TRIM_STEPS) {
                mainHandler.postDelayed(this, SCENE_TRIM_MS)
            }
        }
    }

    private fun reopenCamera() {
        val surface = renderer.activeCameraSurface ?: return
        val mode = activeMode()
        controller.setFrameRate(mode.fps.toInt())
        controller.open(
            surface,
            mode.width.toInt(),
            mode.height.toInt(),
            tenBit = mode.bitDepth == 10L,
        )
        pipelineActive = true
        refreshAudioOptions()
        startAudioMonitor()
    }

    /**
     * The live 10-bit decision for this device, camera and recording size. It is
     * derived from the probe report plus any device quirk, never from a model
     * name, so the same build behaves honestly on every device.
     */
    private fun tenBitGate(
        width: Int,
        height: Int,
        fps: Int,
        cameraId: String?,
    ): FeatureGate {
        val verified = CapabilityGates.tenBitRecording(
            identity = deviceSnapshot.identity,
            quirks = deviceSnapshot.quirks,
            report = deviceSnapshot.probeReport,
            cameraId = cameraId,
            width = width,
            height = height,
            fps = fps,
        )
        return verified
    }

    private fun tenBitGate(cameraId: String?): FeatureGate {
        val state = lastState
        if (state != null && state.previewWidth > 0 && state.previewHeight > 0) {
            return tenBitGate(
                state.previewWidth,
                state.previewHeight,
                state.frameRate,
                cameraId,
            )
        }
        val mode = activeMode()
        return tenBitGate(
            mode.width.toInt(),
            mode.height.toInt(),
            mode.fps.toInt(),
            cameraId,
        )
    }

    override fun startRecording() {
        if (!sessionOpen()) {
            recordingError = "camera is not open"
            pushState()
            return
        }
        if (recorder.isRecording) return

        val mode = activeMode()
        val name = "SlateCam_" +
            SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".mp4"

        try {
            stopAudioMonitor()
            recorder.onAudioLevel = { level -> audioLevel = level }
            recorder.onAudioFailure = { message ->
                audioActive = false
                audioError = message
                mainHandler.post { pushState() }
            }
            recorder.setAudioGain(audioGainDb)
            // Lock the take's MP4 orientation and preview quarter turn before
            // the first frame. Lens switches may change the incoming stream,
            // but must not change the orientation mid-clip.
            controller.lockTakeOrientation()
            val started = startRecorder(name, mode)
            audioError = if (recorder.audioStarted) {
                null
            } else {
                "Recording without audio: microphone is unavailable or permission was denied."
            }
            audioActive = recorder.audioStarted
            audioSource = recorder.audioSource
            recorder.audioFormat?.let {
                audioSampleRate = it.sampleRate
                audioChannels = it.channels
            }
            startAudioTicker()
            activeDestination = started.destination
            activeRecordingTenBit = started.video.tenBit
            renderer.onFirstEncoderFrame = {
                recorder.setVideoOrigin(
                    if (controller.isTimestampRealtime) {
                        android.os.SystemClock.elapsedRealtimeNanos()
                    } else {
                        System.nanoTime()
                    },
                )
            }
            renderer.attachEncoderSurface(started.surface, started.video.hlg)
            renderer.setEncoderFrameRate(mode.fps.toInt(), mode.ntsc)
            renderer.startEncoderTimestampCapture()
            clipPath = null
            recordingError = null
            takeTimer.start(SystemClock.elapsedRealtime())
            takeWasPaused = false
            gyroSampleCount = 0
            if (controller.isTimestampRealtime && gyro.isAvailable()) {
                gyro.start()
            } else {
                android.util.Log.w(
                    "SlateCam",
                    "gyro metadata disabled (realtime sensor timestamp required)",
                )
            }
            mainHandler.post(tick)
            maybeStartStandby()
            pushState()
        } catch (t: Throwable) {
            controller.unlockTakeOrientation()
            recordingError = "recording failed to start: ${t.message}"
            pushState()
        }
    }

    override fun pauseRecording() {
        if (!recorder.isRecording) return
        if (!takeTimer.pause(SystemClock.elapsedRealtime())) return
        takeWasPaused = true
        recorder.pause()
        renderer.setEncoderPaused(true)
        audioLevel = AudioLevel.SILENT
        pushState()
    }

    override fun resumeRecording() {
        if (!recorder.isRecording) return
        if (!takeTimer.resume(SystemClock.elapsedRealtime())) return
        recorder.resume()
        renderer.setEncoderPaused(false)
        pushState()
    }

    override fun stopRecording() {
        if (!recorder.isRecording) return
        stopSwitchPump()
        renderer.detachEncoderSurface()

        Thread({
            val finalized = recorder.stop()
            val frameTimestamps = renderer.stopEncoderTimestampCapture()
            val samples = gyro.stop()
            if (samples > 0 && takeWasPaused) {
                android.util.Log.i(
                    "SlateCam",
                    "gyro sidecar skipped: the take was paused",
                )
            } else if (samples > 0) {
                val base = activeDestination?.label
                    ?.substringAfterLast('/')
                    ?.removeSuffix(".mp4")
                    ?: "clip-${System.currentTimeMillis()}"
                val file = File(File(context.filesDir, "gyro"), "$base.gyro.json")
                val frames = gyro.writeAlignedSidecar(
                    file = file,
                    fps = lastState?.frameRate ?: 30,
                    frameTimestampsNs = frameTimestamps,
                )
                android.util.Log.i(
                    "SlateCam",
                    "gyro sidecar: raw=$samples frames=$frames path=${file.absolutePath}",
                )
            }
            gyroSampleCount = samples
            takeWasPaused = false
            commitDestination(activeDestination, finalized)
            activeDestination = null
            activeRecordingTenBit = false
            recorder.onAudioLevel = null
            recorder.onAudioFailure = null
            audioLevel = AudioLevel.SILENT
            audioActive = false
            audioSource = null
            mainHandler.post {
                closeStandby()
                controller.unlockTakeOrientation()
                if (rotationRefreshPending) {
                    rotationRefreshPending = false
                    controller.refreshDisplayRotation()
                }
                if (pipelineActive) startAudioMonitor()
                pushState()
            }
        }, "slatecam-finalize").start()

        takeTimer.reset()
        pushState()
    }

    fun dispose() {
        stopSwitchPump()
        closeStandby()
        stopAudioMonitor()
        stopAudioTicker()
        runCatching { audioManager.unregisterAudioDeviceCallback(audioDeviceCallback) }
        levelSensor.stop()
        if (recorder.isRecording) {
            renderer.detachEncoderSurface()
            val destination = activeDestination
            val finalized = recorder.stop()
            gyro.stop()
            commitDestination(destination, finalized)
            activeDestination = null
        }
        thermalListener?.let { listener ->
            runCatching { powerManager?.removeThermalStatusListener(listener) }
        }
        controller.shutdown()
        renderer.close()
        previewSurface?.release()
        previewSurface = null
        texture?.release()
        texture = null
        scope.cancel()
    }

    private data class Destination(
        val muxer: MediaMuxer,
        val uri: Uri?,
        val file: File?,
        val label: String,
    )

    private data class VideoTake(
        val codec: VideoCodec,
        val bitDepth: Int,
        val transfer: VideoTransfer,
    ) {
        val tenBit: Boolean get() = bitDepth >= 10
        val hlg: Boolean get() = transfer == VideoTransfer.HLG
    }

    private data class StartedRecorder(
        val surface: Surface,
        val destination: Destination,
        val video: VideoTake,
    )

    private fun startRecorder(name: String, mode: RecordingMode): StartedRecorder {
        var video = VideoTake(
            codec = VideoCodec.fromWire(mode.codec),
            bitDepth = mode.bitDepth.toInt(),
            transfer = VideoTransfer.fromWire(mode.transfer),
        )
        // HLG is a camera-session property; without the HLG session the take
        // cannot honestly carry HLG, so fall back to 8-bit SDR.
        if (video.hlg && !controller.isTenBitActive) {
            video = video.copy(bitDepth = 8, transfer = VideoTransfer.SDR)
        }
        val desiredBitrate = RecordingBitrate.effectiveBps(
            bitrateControl,
            bitrateCbrBps,
            mode.bitrate.toInt(),
        )
        val selection = encoderSelection(mode)
            ?: throw IllegalStateException(
                "no hardware ${mode.codec} encoder accepts this mode",
            )
        val bitrate = BitratePolicy.clamp(desiredBitrate, selection.bitrateRange)
        val constantBitrate = bitrateControl == BitrateControl.CBR
        android.util.Log.i(
            "SlateCam",
            "bitrate encoder=${selection?.name} range=${selection?.bitrateRange} " +
                "desired=$desiredBitrate target=$bitrate cbr=$constantBitrate",
        )
        var destination = openDestination(name)
        // Camera2 sensors produce landscape frames. The take orientation is
        // the MP4 hint; portrait playback swaps the effective axes.
        val orientationHint = lastState?.recordingOrientationHint ?: 0

        val surface = try {
            recorder.start(
                mode.width.toInt(),
                mode.height.toInt(),
                mode.fps.toInt(),
                bitrate,
                video.codec,
                video.tenBit,
                video.hlg,
                destination.muxer,
                orientationHint = orientationHint,
                audio = ClipRecorder.AudioConfig(audioInputKey, audioGainDb, audioLimiterEnabled),
                constantBitrate = constantBitrate,
                timerRealtime = controller.isTimestampRealtime,
                encoderName = selection.name,
            )
        } catch (first: Throwable) {
            // Main10 configure can be refused; retry as 8-bit SDR in the same
            // codec with a clean sink.
            if (!video.tenBit) throw first
            abandon(destination)
            video = video.copy(bitDepth = 8, transfer = VideoTransfer.SDR)
            val retrySelection = encoderSelection(mode, bitDepth = 8)
            val retryBitrate = BitratePolicy.clamp(
                desiredBitrate,
                retrySelection?.bitrateRange,
            )
            destination = openDestination(name)
            try {
                recorder.start(
                    mode.width.toInt(),
                    mode.height.toInt(),
                    mode.fps.toInt(),
                    retryBitrate,
                    video.codec,
                    false,
                    false,
                    destination.muxer,
                    orientationHint = orientationHint,
                    audio = ClipRecorder.AudioConfig(audioInputKey, audioGainDb, audioLimiterEnabled),
                    constantBitrate = constantBitrate,
                    timerRealtime = controller.isTimestampRealtime,
                    encoderName = retrySelection?.name,
                )
            } catch (second: Throwable) {
                abandon(destination)
                throw second
            }
        }

        return StartedRecorder(surface, destination, video)
    }

    /** MediaStore first so clips appear in galleries; app storage as a fallback. */
    private fun openDestination(name: String): Destination =
        runCatching { openMediaStoreDestination(name) }.getOrNull()
            ?: openFileDestination(name)

    private fun openMediaStoreDestination(name: String): Destination? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/SlateCam")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: return null
        val pfd = resolver.openFileDescriptor(uri, "rw") ?: run {
            resolver.delete(uri, null, null)
            return null
        }
        val muxer = runCatching {
            MediaMuxer(pfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        }.getOrElse {
            runCatching { pfd.close() }
            resolver.delete(uri, null, null)
            return null
        }
        pendingPfd = pfd
        return Destination(
            muxer = muxer,
            uri = uri,
            file = null,
            label = "${Environment.DIRECTORY_MOVIES}/SlateCam/$name",
        )
    }

    private fun openFileDestination(name: String): Destination {
        val directory = File(context.filesDir, "recordings").apply { mkdirs() }
        val file = File(directory, name)
        return Destination(
            muxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4),
            uri = null,
            file = file,
            label = file.absolutePath,
        )
    }

    private fun abandon(destination: Destination?) {
        runCatching { destination?.muxer?.release() }
        runCatching { pendingPfd?.close() }
        pendingPfd = null
        destination?.uri?.let { uri ->
            runCatching { context.contentResolver.delete(uri, null, null) }
        }
        destination?.file?.let { file -> runCatching { file.delete() } }
    }

    private fun commitDestination(destination: Destination?, finalized: Boolean) {
        runCatching { pendingPfd?.close() }
        pendingPfd = null
        if (destination == null) return

        if (!finalized) {
            recordingError = recorder.lastError ?: "recording failed"
            clipPath = null
            abandon(destination)
            return
        }

        val uri = destination.uri
        if (uri != null) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.IS_PENDING, 0)
            }
            runCatching { context.contentResolver.update(uri, values, null, null) }
            clipPath = destination.label
        } else {
            clipPath = destination.file?.absolutePath
        }
        recorder.lastError?.let { recordingError = it }
    }

    /**
     * The activity rotated but stayed alive. Preview rotation follows the
     * display immediately; a take keeps the orientation it started with.
     */
    fun onDisplayRotationChanged() {
        if (recorder.isRecording) {
            rotationRefreshPending = true
            return
        }
        controller.refreshDisplayRotation()
    }

    /** Releases the camera when the app leaves the foreground. */
    fun pause() {
        resumeOnReturn = pipelineActive
        if (recorder.isRecording) stopRecording()
        closeStandby()
        stopAudioMonitor()
        stopAudioTicker()
        controller.close()
        pipelineActive = false
    }

    /** Reopens the camera if it was open before backgrounding. */
    fun resume() {
        if (!resumeOnReturn || pipelineActive) return
        resumeOnReturn = false
        reopenCamera()
    }

    /**
     * One selectable logical camera. The primary is the eligible back logical
     * camera with the widest range; a physical camera duplicate is never
     * preferred over its logical parent.
     */
    private fun primaryLogicalCamera(): CameraInfo? {
        val cameras = deviceSnapshot.probeReport?.cameras ?: return null
        return cameras
            .asSequence()
            .filter { it.facing == "back" && (it.exposed || it.openable == true) }
            .filter { it.id != failedLogicalId }
            .filter { it.logicalZoom?.handoffEligible == true }
            .filter {
                CapabilityGates.logicalZoomHandoff(
                    identity = deviceSnapshot.identity,
                    report = deviceSnapshot.probeReport,
                    cameraId = it.id,
                ).available
            }
            .maxWithOrNull(
                compareBy<CameraInfo> { if (it.role == "default") 1 else 0 }
                    .thenBy {
                        (it.logicalZoom?.ratioRange?.max ?: 0f) -
                            (it.logicalZoom?.ratioRange?.min ?: 0f)
                    }
                    .thenBy { it.id },
            )
    }

    /**
     * On first open prefer the logical camera so the lens chips and recording
     * start on the session that can hand off without reopening. A physical
     * lens already covered by that session migrates to it; macro and other
     * uncovered lenses keep their own session.
     */
    private fun openingCameraId(): String? {
        val logical = primaryLogicalCamera()
        val current = lastCameraId
        if (logical == null) {
            return if (current != null && current == failedLogicalId) {
                fallbackBackCameraId()
            } else {
                null
            }
        }
        if (current == null) return logical.id
        if (current == logical.id) return null
        val covered = logical.logicalZoom?.stops.orEmpty().any {
            it.physicalId == current
        }
        return if (covered) logical.id else null
    }

    /**
     * Back lenses offered by the zoom control. A logical multi-camera becomes
     * one option per reachable zoom stop; physical lenses it covers are not
     * duplicated. Macro and uncovered lenses stay as session-switch fallbacks.
     */
    private fun lensOptions(): List<LensOption> {
        val cameras = deviceSnapshot.probeReport?.cameras ?: return emptyList()
        val logical = primaryLogicalCamera()
        val covered = mutableSetOf<String>()
        val options = mutableListOf<LensOption>()

        if (logical != null) {
            logical.logicalZoom?.stops.orEmpty()
                .filter { it.role != "macro" }
                .sortedBy { it.ratio }
                .forEach { stop ->
                    if (stop.physicalId.isNotBlank()) covered += stop.physicalId
                    val physical = logical.physicalCameras.firstOrNull {
                        it.id == stop.physicalId
                    }
                    val focal = physical?.focalLength35mmEquiv
                        ?: if (stop.role == "default") logical.focalLength35mmEquiv else null
                    options += LensOption(
                        id = logical.id,
                        label = lensStopLabel(stop.ratio, focal),
                        role = stop.role,
                        facing = logical.facing,
                        zoomRatio = stop.ratio,
                        focalLength35mm = focal ?: 0.0,
                        openable = logical.openable ?: logical.exposed,
                        exposed = logical.exposed,
                        logical = true,
                        stopRatio = stop.ratio,
                        physicalCameraId = stop.physicalId,
                    )
                }
        }

        val seen = mutableSetOf<String>()
        cameras
            .asSequence()
            .filter { it.facing == "back" }
            .filter { it.role in LENS_ROLES }
            // A hidden macro is a secondary fixed-focus sensor. Opening it
            // invalidates the vendor camera list for the process (POCO X6 Pro
            // camera 3); keep it out of the session-switch UI until a stability
            // verdict exists. Hidden ultrawide/tele remain eligible.
            .filter { LensEligibility.isZoomLens(it) }
            .filter { it.id !in covered }
            .filter { it.id != logical?.id }
            .filter { !it.logicalMultiCamera }
            .sortedWith(
                compareBy<CameraInfo> { if (it.role == "macro") 1 else 0 }
                    .thenBy { it.intrinsicZoomRatio ?: 1.0 },
            )
            .filter { camera ->
                val key = camera.role + ":" +
                    ((camera.focalLength35mmEquiv ?: 0.0).roundToInt())
                seen.add(key)
            }
            .forEach { camera ->
                options += LensOption(
                    id = camera.id,
                    label = lensLabel(camera),
                    role = camera.role,
                    facing = camera.facing,
                    zoomRatio = camera.intrinsicZoomRatio ?: 1.0,
                    focalLength35mm = camera.focalLength35mmEquiv ?: 0.0,
                    openable = camera.openable ?: camera.exposed,
                    exposed = camera.exposed,
                    logical = false,
                    stopRatio = 0.0,
                    physicalCameraId = camera.id,
                )
            }

        return options.sortedWith(
            compareBy<LensOption> { if (it.role == "macro") 1 else 0 }
                .thenBy { it.zoomRatio },
        )
    }

    private fun fallbackBackCameraId(): String? {
        val cameras = deviceSnapshot.probeReport?.cameras ?: return null
        return cameras
            .asSequence()
            .filter { it.facing == "back" && it.exposed }
            .filter { it.role != "macro" }
            .sortedWith(
                compareBy<CameraInfo> { if (it.role == "default") 0 else 1 }
                    .thenBy { kotlin.math.abs((it.intrinsicZoomRatio ?: 1.0) - 1.0) }
                    .thenBy { it.id },
            )
            .firstOrNull()
            ?.id
    }

    private fun lensStopLabel(ratio: Double, focalMm: Double?): String {
        val ratioText = if (ratio >= 10.0) {
            "${ratio.roundToInt()}×"
        } else {
            String.format(Locale.US, "%.1f×", ratio)
        }
        val millimeters = focalMm?.roundToInt() ?: 0
        return if (millimeters > 0) "$ratioText · ${millimeters}mm" else ratioText
    }

    private fun lensLabel(camera: CameraInfo): String {
        if (camera.role == "macro") return "MACRO"
        val ratio = camera.intrinsicZoomRatio ?: 1.0
        val ratioText = if (ratio >= 10.0) {
            "${ratio.roundToInt()}×"
        } else {
            String.format(Locale.US, "%.1f×", ratio)
        }
        val millimeters = camera.focalLength35mmEquiv?.roundToInt() ?: 0
        return if (millimeters > 0) "$ratioText · ${millimeters}mm" else ratioText
    }

    override fun selectRecordingMode(id: String) {
        val modes = recordingModes()
        val mode = modes.firstOrNull { it.id == id }
        if (mode == null) {
            // The sheet can hold a snapshot from a just-changed lens; fail
            // visibly instead of silently ignoring the tap.
            android.util.Log.w(
                "SlateCam",
                "recording mode $id is not in the current catalog: " +
                    modes.joinToString { it.id },
            )
            recordingError = "That recording mode is not available on this lens."
            pushState()
            return
        }
        if (!mode.enabled) {
            recordingError = mode.reason
            pushState()
            return
        }
        if (recorder.isRecording) stopRecording()
        selectedModeId = mode.id
        applyMode(mode)
        pushState()
    }

    override fun setRecordingBitrate(mode: String, targetBps: Long) {
        if (recorder.isRecording) {
            recordingError = "stop recording to change the bitrate"
            pushState()
            return
        }
        val control = BitrateControl.fromWire(mode)
        // The UI lists the presets that fit the selected encoder, including
        // its range endpoints on a narrow encoder. Do not snap back to the
        // global preset list before clamping, or a 1 Mbps endpoint becomes
        // 20 Mbps and then clamps to the encoder ceiling.
        val requested = if (control == BitrateControl.CBR) {
            targetBps.toInt()
        } else {
            bitrateCbrBps
        }
        val target = clampBitrate(requested, activeMode())
        bitrateControl = control
        bitrateCbrBps = target
        shootPrefs.edit()
            .putString(KEY_BITRATE_MODE, control.wireValue)
            .putInt(KEY_BITRATE_CBR, target)
            .apply()
        recordingError = null
        pushState()
    }

    override fun setLensSetMode(mode: String) {
        val requested = LensSetMode.fromWire(mode)
        val resolved = LensSet.resolve(requested, shootCameraIds())
        if (requested == LensSetMode.SET && resolved != LensSetMode.SET) {
            recordingError = "Vlog needs at least two selected lenses"
            pushState()
            return
        }
        if (resolved.wireValue == lensSetMode) return
        if (recorder.isRecording) stopRecording()
        lensSetMode = resolved.wireValue
        recordingError = null
        selectedModeId = null
        applyMode(activeMode())
        pushState()
    }

    override fun setLensInSet(id: String, selected: Boolean) {
        if (recorder.isRecording) {
            recordingError = "stop recording to edit the Vlog set"
            pushState()
            return
        }
        if (id !in eligibleShootCameras().map { it.id }) return

        val set = LensSet(
            mode = LensSetMode.fromWire(lensSetMode),
            selectedIds = effectiveShootIds(),
        )
        if (!selected && !set.canDeselect(id)) {
            recordingError = "Vlog needs at least two selected lenses"
            pushState()
            return
        }
        val updated = set.toggle(id, selected)
        val current = updated.selectedIds.toSet()
        shootPrefs.edit().putStringSet(KEY_SHOOT_LENSES, current).apply()
        updateActiveProfile(current)
        modesCacheKey = null
        recordingError = null

        if (lensSetMode == SHOOT_MOVIE) {
            selectedModeId = null
            applyMode(activeMode())
        }
        pushState()
    }

    /**
     * Movie-mode switches recreate the camera session. Keep the encoder alive
     * with the last frame until the new session streams.
     */
    private val switchPumpTick = object : Runnable {
        override fun run() {
            val pump = switchPump ?: return
            if (!recorder.isRecording) {
                stopSwitchPump()
                return
            }
            val state = lastState
            val targetReady = LensSwitchReadiness.isReady(
                activeCameraId = state?.cameraId,
                targetId = switchPumpTarget,
                isOpen = state?.isOpen == true,
                pendingZoom = pendingZoom != null,
                zoomRatio = state?.zoomRatio ?: 0f,
                targetZoom = switchPumpZoom,
                receivedFrames = renderer.cameraFramesReceived(),
                startReceivedFrames = switchPumpStartReceived,
            )
            if (targetReady && !switchPumpReleased) {
                // The incoming lens has a stable stream and zoom. Let its
                // frames through; the pump keeps repeating until the first
                // rendered frame plus the grace window, then stops.
                switchPumpReleased = true
                renderer.holdCameraFrames(false)
            }
            val decision = pump.tick(
                nowMs = SystemClock.elapsedRealtime(),
                targetReady = targetReady,
                frameCount = renderer.cameraFramesRendered(),
            )
            when (decision) {
                SwitchFramePump.Decision.REPEAT -> {
                    renderer.repeatLastFrame()
                    mainHandler.postDelayed(this, pump.frameIntervalMs)
                }
                SwitchFramePump.Decision.HOLD ->
                    mainHandler.postDelayed(this, pump.frameIntervalMs)
                SwitchFramePump.Decision.DONE -> stopSwitchPump()
            }
        }
    }

    private fun beginSwitchPump(targetId: String, targetZoom: Float? = null) {
        val fps = activeMode().fps.toInt().coerceAtLeast(1)
        val pump = SwitchFramePump(frameIntervalMs = (1000L / fps).coerceAtLeast(1L))
        pump.start(SystemClock.elapsedRealtime(), renderer.cameraFramesRendered())
        switchPump = pump
        switchPumpTarget = targetId
        switchPumpZoom = targetZoom
        switchPumpStartReceived = renderer.cameraFramesReceived()
        switchPumpReleased = false
        renderer.holdCameraFrames(true)
        mainHandler.removeCallbacks(switchPumpTick)
        mainHandler.postDelayed(switchPumpTick, pump.frameIntervalMs)
    }

    private fun stopSwitchPump() {
        mainHandler.removeCallbacks(switchPumpTick)
        switchPump?.cancel()
        switchPump = null
        switchPumpTarget = null
        switchPumpZoom = null
        switchPumpReleased = false
        renderer.holdCameraFrames(false)
    }

    private fun applyMode(mode: RecordingMode) {
        val width = mode.width.toInt()
        val height = mode.height.toInt()
        // Resize the preview surface on every mode change. A configure posts a
        // close/open on the camera thread, and `sessionOpen()` is false during
        // that gap; gating this on the live session left the producer and GL
        // window at the previous aspect ratio after the first switch.
        if (pipelineActive) {
            resizePreview(width, height)
        }
        // Only HLG needs a ten-bit camera session. A ten-bit SDR clip uses the
        // standard session and gets its depth from the Main10 encoder.
        controller.configure(
            width,
            height,
            mode.fps.toInt(),
            mode.bitDepth == 10L && mode.transfer == VideoTransfer.HLG.wireValue,
        )
        // Keep the stored CBR target inside the encoder for this mode.
        bitrateCbrBps = clampBitrate(bitrateCbrBps, mode)
    }

    /**
     * Resizes the preview for a new recording mode.
     *
     * `SurfaceProducer.setSize` does not retarget the GL renderer. The existing
     * EGL window surface keeps the buffer size it was created with, so a 16:9
     * surface asked to show 4:3 would only fill the left 75% of the texture and
     * letterbox the rest. Force a fresh producer surface and recreate the EGL
     * window surface at the new size; the camera SurfaceTexture buffer and the
     * camera session are updated separately.
     */
    private fun resizePreview(width: Int, height: Int) {
        val (previewWidth, previewHeight) = previewOutputFor(width, height)
        previewOutputWidth = previewWidth
        previewOutputHeight = previewHeight
        renderer.setCaptureSize(width, height)
        renderer.setPreviewSize(previewWidth, previewHeight)
        renderer.updateTarget(prepareTextureSurface(previewWidth, previewHeight))
    }

    /**
     * Viewfind resolution limit. The camera stream and encoder stay at the
     * recording size; only the preview surface is downsampled.
     */
    private fun previewOutputFor(width: Int, height: Int): Pair<Int, Int> {
        val limit = when (previewQuality) {
            "1080" -> 1080
            "720" -> 720
            else -> height
        }
        if (limit <= 0 || limit >= height) return width to height
        val scale = limit.toFloat() / height
        val rawWidth = (width * scale).roundToInt().coerceAtLeast(2)
        val rawHeight = limit.coerceAtLeast(2)
        return (rawWidth - rawWidth % 2) to (rawHeight - rawHeight % 2)
    }

    /**
     * Creates the legacy SurfaceTexture entry lazily, after the Flutter view
     * is attached. The SurfaceTexture path is the stable external-texture path
     * for both debug and release; the SurfaceProducer path aborts in a release
     * platform-view check.
     */
    private fun ensureTexture(): TextureRegistry.SurfaceTextureEntry {
        texture?.let { return it }
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "preview texture must be created on the main thread"
        }
        val created = textureRegistry.createSurfaceTexture()
        texture = created
        return created
    }

    private fun prepareTextureSurface(width: Int, height: Int): Surface {
        val entry = ensureTexture()
        entry.surfaceTexture().setDefaultBufferSize(width, height)
        val surface = Surface(entry.surfaceTexture())
        previewSurface?.release()
        previewSurface = surface
        return surface
    }

    fun requestFrame() {
        // The legacy SurfaceTexture path is driven by the GL swap; the engine
        // consumes the buffer without an explicit schedule call.
    }

    /** Creates the preview texture after the Flutter view is attached. */
    fun prepareTexture() {
        ensureTexture()
    }

    private fun recordingModes(): List<RecordingMode> {
        val cacheKey = "$lensSetMode|${lastCameraId}|" +
            "${deviceSnapshot.probeReport?.report?.id}|" +
            effectiveShootIds().joinToString(",")
        if (cacheKey == modesCacheKey) return modesCache
        val pairs = if (lensSetMode == SHOOT_MOVIE) {
            shootCameraIds().mapNotNull { id ->
                CameraCapabilitiesReader.read(context, id)?.let { it to tenBitVerifier(id) }
            }
        } else {
            val id = lastCameraId ?: "0"
            CameraCapabilitiesReader.read(context, id)?.let {
                listOf(it to tenBitVerifier(id))
            } ?: emptyList()
        }

        val modes = if (lensSetMode == SHOOT_MOVIE) {
            LensSetModes.common(pairs, encoderVerifier)
        } else {
            pairs.firstOrNull()?.let { (caps, verifier) ->
                RecordingModeCatalog.modesFor(caps, verifier, encoderVerifier)
            } ?: emptyList()
        }

        val converted = modes.map { mode ->
            RecordingMode(
                id = mode.id,
                label = mode.label,
                resolution = mode.resolution.label,
                aspect = mode.aspect.label,
                width = mode.width.toLong(),
                height = mode.height.toLong(),
                fps = mode.fps.toLong(),
                fpsLabel = mode.fpsLabel,
                ntsc = mode.ntsc,
                bitrate = mode.bitrate.toLong(),
                bitDepth = mode.bitDepth.bits.toLong(),
                codec = mode.codec.wireValue,
                transfer = mode.transfer.wireValue,
                enabled = mode.enabled,
                reason = mode.reason,
            )
        }
        modesCacheKey = cacheKey
        modesCache = converted
        return converted
    }

    /**
     * Every lens that can join a shoot set: probe-visible or probe-openable,
     * non-macro, de-duplicated by facing/role/focal length.
     */
    private fun eligibleShootCameras(): List<CameraInfo> {
        val report = deviceSnapshot.probeReport ?: return emptyList()
        val byId = report.cameras.associateBy { it.id }
        // A hidden physical lens can be unreachable as a direct Camera2 ID yet
        // still be reachable through an eligible logical camera's zoom stop.
        // Pull those physical cameras in from the probed handoff data instead
        // of relying on the direct openability verdict alone.
        val reachableThroughLogical = report.cameras
            .filter {
                LensEligibility.isShootLens(it) &&
                    it.logicalZoom?.handoffEligible == true
            }
            .flatMap { logical ->
                logical.logicalZoom?.stops.orEmpty()
                    .filter { it.role != "macro" && it.physicalId.isNotBlank() }
                    .mapNotNull { stop -> byId[stop.physicalId] }
            }
        val reachableIds = reachableThroughLogical.map { it.id }.toSet()
        val seen = mutableSetOf<String>()
        return (report.cameras + reachableThroughLogical)
            .filter { it.id in reachableIds || LensEligibility.isShootLens(it) }
            .distinctBy { it.id }
            .sortedWith(
                compareByDescending<CameraInfo> { it.facing == "back" }
                    .thenBy { it.intrinsicZoomRatio ?: 1.0 },
            )
            .filter { camera ->
                seen.add(lensKey(camera))
            }
    }

    private fun lensKey(camera: CameraInfo): String =
        shootLensKey(camera.facing, camera.role, camera.focalLength35mmEquiv)

    private fun eligibleLensRefs(): List<ShootLensRef> =
        eligibleShootCameras().map { ShootLensRef(it.id, lensKey(it)) }

    private val profileStore by lazy {
        ShootProfileStore(
            storage = object : ShootProfileStorage {
                override fun readProfiles(): String? =
                    shootPrefs.getString(KEY_SHOOT_PROFILES, null)

                override fun writeProfiles(raw: String) {
                    shootPrefs.edit().putString(KEY_SHOOT_PROFILES, raw).apply()
                }

                override fun readActive(): String? =
                    shootPrefs.getString(KEY_ACTIVE_PROFILE, null)

                override fun writeActive(id: String) {
                    shootPrefs.edit().putString(KEY_ACTIVE_PROFILE, id).apply()
                }
            },
        )
    }

    private fun ensureProfiles(): MutableList<ShootProfileEntry> {
        val eligible = eligibleLensRefs()
        if (eligible.isEmpty()) return profileStore.profiles()
        val selected = effectiveShootIds().toSet().ifEmpty { eligible.map { it.id }.toSet() }
        return profileStore.ensure(profileStore.keysOf(selected, eligible))
    }

    private fun profileInfos(): List<ShootProfile> {
        val eligible = eligibleLensRefs()
        return ensureProfiles().map { profile ->
            ShootProfile(
                id = profile.id,
                name = profile.name,
                lensCount = profileStore.keyCount(profile, eligible).toLong(),
            )
        }
    }

    private fun activeProfileId(): String {
        val profiles = ensureProfiles()
        val active = profileStore.activeId()
        return when {
            active != null && profiles.any { it.id == active } -> active
            else -> profiles.firstOrNull()?.id ?: ""
        }
    }

    private fun updateActiveProfile(selectedIds: Set<String>) {
        ensureProfiles()
        profileStore.updateActive(profileStore.keysOf(selectedIds, eligibleLensRefs()))
    }

    override fun saveShootProfile(name: String) {
        if (recorder.isRecording) {
            recordingError = "stop recording to edit shoot profiles"
            pushState()
            return
        }
        ensureProfiles()
        val keys = profileStore.keysOf(effectiveShootIds().toSet(), eligibleLensRefs())
        if (profileStore.save(name, keys) == null) return
        recordingError = null
        pushState()
    }

    override fun applyShootProfile(id: String) {
        if (recorder.isRecording) {
            recordingError = "stop recording to switch shoot profiles"
            pushState()
            return
        }
        val profiles = ensureProfiles()
        val profile = profiles.firstOrNull { it.id == id } ?: return
        val selectedIds = profileStore.selectionOf(profile, eligibleLensRefs())
        if (!profileStore.setActive(profile.id)) return
        shootPrefs.edit().putStringSet(KEY_SHOOT_LENSES, selectedIds).apply()
        modesCacheKey = null
        if (lensSetMode == SHOOT_MOVIE) {
            if (selectedIds.size < 2) {
                lensSetMode = SHOOT_SINGLE
                recordingError = "Vlog needs at least two selected lenses"
            }
            selectedModeId = null
            applyMode(activeMode())
        }
        pushState()
    }

    override fun renameShootProfile(id: String, name: String) {
        if (!profileStore.rename(id, name)) return
        pushState()
    }

    override fun deleteShootProfile(id: String) {
        if (recorder.isRecording) {
            recordingError = "stop recording to edit shoot profiles"
            pushState()
            return
        }
        ensureProfiles()
        when (val result = profileStore.delete(id)) {
            DeleteResult.LastProfile -> {
                recordingError = "keep at least one shoot profile"
                pushState()
            }
            DeleteResult.NotFound -> Unit
            is DeleteResult.Deleted -> {
                val profile = profileStore.profiles()
                    .firstOrNull { it.id == result.activeId } ?: return
                val selectedIds = profileStore.selectionOf(profile, eligibleLensRefs())
                shootPrefs.edit().putStringSet(KEY_SHOOT_LENSES, selectedIds).apply()
                modesCacheKey = null
                if (lensSetMode == SHOOT_MOVIE) {
                    if (selectedIds.size < 2) {
                        lensSetMode = SHOOT_SINGLE
                        recordingError = "Vlog needs at least two selected lenses"
                    }
                    selectedModeId = null
                    applyMode(activeMode())
                }
                pushState()
            }
        }
    }

    /** Effective set: persisted selection intersected with eligible lenses. */
    private fun effectiveShootIds(): List<String> {
        val eligible = eligibleShootCameras()
        if (!shootPrefs.contains(KEY_SHOOT_LENSES)) return eligible.map { it.id }
        val saved = shootPrefs.getStringSet(KEY_SHOOT_LENSES, emptySet()).orEmpty()
        return eligible.filter { it.id in saved }.map { it.id }
    }

    private fun shootCameraIds(): List<String> = effectiveShootIds()

    private fun lensSetLenses(): List<LensSetLens> {
        val selected = effectiveShootIds().toSet()
        return eligibleShootCameras().map { camera ->
            val mm = camera.focalLength35mmEquiv?.roundToInt() ?: 0
            val label = if (mm > 0) {
                "${camera.facing} · ${mm}mm"
            } else {
                "${camera.facing} · ${camera.role}"
            }
            LensSetLens(
                id = camera.id,
                label = label,
                facing = camera.facing,
                role = camera.role,
                selected = camera.id in selected,
            )
        }
    }

    private fun encoderSelection(
        mode: RecordingMode,
        bitDepth: Int = mode.bitDepth.toInt(),
    ): VideoEncoderCapabilities.Selection? =
        VideoEncoderCapabilities.select(
            width = mode.width.toInt(),
            height = mode.height.toInt(),
            fps = mode.fps.toInt(),
            bitDepth = bitDepth,
            codec = VideoCodec.fromWire(mode.codec),
        )

    private fun bitrateRange(mode: RecordingMode): IntRange? =
        encoderSelection(mode)?.bitrateRange

    private fun clampBitrate(desired: Int, mode: RecordingMode): Int =
        BitratePolicy.clamp(desired, bitrateRange(mode))

    private fun cbrPresetsFor(mode: RecordingMode): List<Int> =
        BitratePolicy.presetsWithin(RecordingBitrate.cbrPresets, bitrateRange(mode))

    private val encoderVerifier: RecordingModeCatalog.EncoderVerifier =
        { width, height, fps, bitDepth, codec ->
            VideoEncoderCapabilities.reasonFor(
                width,
                height,
                fps,
                bitDepth,
                codec,
            )
        }

    private fun tenBitVerifier(cameraId: String): RecordingModeCatalog.TenBitVerifier =
        { width, height, fps ->
            val report = deviceSnapshot.probeReport
            when {
                deviceSnapshot.forceEightBit -> "10-bit withheld by a device quirk"
                report == null -> "run the device report to verify 10-bit"
                !report.device.deviceKey.equals(
                    deviceSnapshot.identity.deviceKey,
                    ignoreCase = true,
                ) -> "report is for another device"
                else -> {
                    val camera = report.cameras.firstOrNull { it.id == cameraId }
                    if (camera == null) {
                        "camera $cameraId is missing from the device report"
                    } else {
                        val presetId = if (fps in setOf(24, 25, 30)) {
                            when {
                                width == 3840 && height == 2160 -> "uhd${fps}_10bit"
                                width == 4096 && height == 2160 &&
                                    fps == 24 -> "dci4k24_10bit"
                                width == 1920 && height == 1080 -> "fhd${fps}_10bit"
                                width == 1440 && height == 1080 -> "fhd43_${fps}_10bit"
                                width == 4096 && height == 3072 -> "dci43_${fps}_10bit"
                                width == 3840 && height == 2880 -> "uhd43_${fps}_10bit"
                                width == 2880 && height == 2160 -> "qhd43_${fps}_10bit"
                                else -> null
                            }
                        } else {
                            null
                        }
                        if (presetId == null) {
                            "10-bit ${width}×$height at ${fps} fps is not probe-verified"
                        } else {
                            val preset = camera.presets[presetId]
                            when {
                                preset == null -> "$presetId is missing from the report"
                                preset.supported != true ->
                                    preset.detail ?: preset.reason ?: "unsupported"
                                preset.verified != "pass" ->
                                    "not verified (probe: ${preset.verified})"
                                else -> null
                            }
                        }
                    }
                }
            }
        }

    /**
     * The default shoot mode is 16:9 1080p-class at 30 fps, preferring the
     * 8-bit SDR path so a fresh open records without the HLG gate. 10-bit
     * stays one tap away where the probe verifies it. Open-gate 4:3 is the
     * fallback on cameras that do not offer a wide 1080 mode.
     *
     * The preference is a target, not a requirement: if the camera has no
     * 1920×1080 or 1440×1080 mode, the closest enabled wide size at 30 fps
     * (then any rate) wins. No fixed size from the test bench is ever requested
     * blindly.
     */
    private fun preferredDefault(modes: List<RecordingMode>): RecordingMode? {
        fun pick(width: Long, height: Long, tenBit: Boolean? = null) =
            modes.firstOrNull {
                it.enabled && it.width == width && it.height == height &&
                    it.fps == 30L && !it.ntsc &&
                    it.codec == VideoCodec.HEVC.wireValue &&
                    it.transfer == VideoTransfer.SDR.wireValue &&
                    (tenBit == null || it.bitDepth == if (tenBit) 10L else 8L)
            }

        fun closest(
            targetPixels: Long,
            aspect: String,
            maxFps: Long,
            bitDepth: Long,
        ): RecordingMode? = modes.asSequence()
            .filter {
                it.enabled && it.aspect == aspect && it.fps <= maxFps &&
                    it.bitDepth == bitDepth &&
                    it.codec == VideoCodec.HEVC.wireValue &&
                    it.transfer == VideoTransfer.SDR.wireValue
            }
            .minWithOrNull(
                compareBy<RecordingMode> {
                    kotlin.math.abs(it.width * it.height - targetPixels)
                }.thenByDescending { it.fps }
                    .thenBy { if (it.ntsc) 1 else 0 },
            )

        // 16:9 is the public 1.0 default. Prefer the widest 1080-class mode,
        // then the open-gate 4:3 fallback on cameras that do not offer it.
        return pick(1920, 1080, tenBit = false)
            ?: pick(1920, 1080)
            ?: pick(1440, 1080, tenBit = false)
            ?: pick(1440, 1080)
            ?: closest(2_073_600L, "16:9", 30, 8)
            ?: closest(2_073_600L, "16:9", 60, 8)
            ?: closest(1_555_200L, "4:3", 30, 8)
            ?: modes.filter { it.enabled }
                .minByOrNull { kotlin.math.abs(it.width * it.height - 2_073_600L) }
            ?: modes.firstOrNull { it.enabled }
    }

    /**
     * Core-mode variant used while a lens switch is being staged, before the
     * Pigeon snapshot exists. Same policy as [preferredDefault].
     */
    private fun preferredDefaultCore(modes: List<CoreRecordingMode>): CoreRecordingMode? {
        fun pick(width: Int, height: Int, tenBit: Boolean? = null) =
            modes.firstOrNull {
                it.enabled && it.width == width && it.height == height &&
                    it.fps == 30 && !it.ntsc &&
                    it.codec == VideoCodec.HEVC &&
                    it.transfer == VideoTransfer.SDR &&
                    (tenBit == null || it.bitDepth == if (tenBit) {
                        RecordingBitDepth.TEN
                    } else {
                        RecordingBitDepth.EIGHT
                    })
            }

        fun closest(
            targetPixels: Long,
            aspect: RecordingAspect,
            maxFps: Int,
            bitDepth: RecordingBitDepth,
        ): CoreRecordingMode? = modes.asSequence()
            .filter {
                it.enabled && it.aspect == aspect && it.fps <= maxFps &&
                    it.bitDepth == bitDepth &&
                    it.codec == VideoCodec.HEVC &&
                    it.transfer == VideoTransfer.SDR
            }
            .minWithOrNull(
                compareBy<CoreRecordingMode> {
                    kotlin.math.abs(
                        it.width.toLong() * it.height - targetPixels,
                    )
                }.thenByDescending { it.fps }
                    .thenBy { if (it.ntsc) 1 else 0 },
            )

        return pick(1920, 1080, tenBit = false)
            ?: pick(1920, 1080)
            ?: pick(1440, 1080, tenBit = false)
            ?: pick(1440, 1080)
            ?: closest(2_073_600L, RecordingAspect.WIDE_16_9, 30, RecordingBitDepth.EIGHT)
            ?: closest(2_073_600L, RecordingAspect.WIDE_16_9, 60, RecordingBitDepth.EIGHT)
            ?: closest(1_555_200L, RecordingAspect.OPEN_4_3, 30, RecordingBitDepth.EIGHT)
            ?: modes.filter { it.enabled }
                .minByOrNull { kotlin.math.abs(
                    it.width.toLong() * it.height - 2_073_600L,
                ) }
            ?: modes.firstOrNull { it.enabled }
    }

    private fun activeMode(): RecordingMode {
        val modes = recordingModes()
        return modes.firstOrNull { it.id == selectedModeId }
            ?: preferredDefault(modes)
            ?: fallbackMode()
    }

    /**
     * Last resort when the catalog has no enabled mode at all. Read the live
     * stream sizes instead of assuming the test bench's 1920×1080 exists.
     */
    private fun fallbackMode(): RecordingMode {
        val caps = lastCameraId?.let { CameraCapabilitiesReader.read(context, it) }
        val size = caps?.sizes?.firstOrNull()
        val width = size?.width ?: 1920
        val height = size?.height ?: 1080
        val fps = caps?.maxFrameRateAt(width, height)
            ?.coerceIn(24, 30)
            ?: 30
        return RecordingMode(
            id = RecordingModeCatalog.id(
                width,
                height,
                fps.toString(),
                RecordingBitDepth.EIGHT,
                VideoCodec.HEVC,
                VideoTransfer.SDR,
            ),
            label = "$width×$height · ${fps}p · " +
                "${RecordingAspect.forSize(width, height).label} · " +
                "8-bit SDR · ${VideoCodec.HEVC.label}",
            resolution = RecordingResolution.forHeight(height).label,
            aspect = RecordingAspect.forSize(width, height).label,
            width = width.toLong(),
            height = height.toLong(),
            fps = fps.toLong(),
            fpsLabel = fps.toString(),
            ntsc = false,
            bitrate = RecordingBitrate.forPixels(
                width,
                height,
                fps,
                RecordingBitDepth.EIGHT.bits,
                VideoCodec.HEVC,
            ).toLong(),
            bitDepth = 8L,
            codec = VideoCodec.HEVC.wireValue,
            transfer = VideoTransfer.SDR.wireValue,
            enabled = true,
            reason = "",
        )
    }

    private fun pushState() {
        val api = flutterApi ?: return
        val state = lastState ?: return
        val elapsedSeconds = if (recorder.isRecording) {
            takeTimer.elapsedSeconds(SystemClock.elapsedRealtime())
        } else {
            0
        }
        val grant = tenBitGate(state.cameraId)
        val mode = activeMode()
        val pigeon = state.toPigeon(
            isRecording = recorder.isRecording,
            isRecordingPaused = recorder.isPaused,
            recordingSeconds = elapsedSeconds,
            clipPath = clipPath,
            recordingError = recordingError ?: recorder.lastError,
            tenBit = state.isTenBit || (recorder.isRecording && activeRecordingTenBit),
            hlgAvailable = grant.available,
            hlgReason = grant.reason,
            lenses = lensOptions(),
            recordingMode = mode.id,
            recordingModes = recordingModes(),
            bitrateMode = bitrateControl.wireValue,
            bitrateTarget = clampBitrate(
                RecordingBitrate.effectiveBps(
                    bitrateControl,
                    bitrateCbrBps,
                    mode.bitrate.toInt(),
                ),
                mode,
            ),
            bitratePresets = cbrPresetsFor(mode),
            lensSetMode = lensSetMode,
            lensSetLenses = lensSetLenses(),
            shootProfiles = profileInfos(),
            activeShootProfile = activeProfileId(),
        )
        scope.launch {
            runCatching { api.onState(pigeon) }
        }
    }

    /**
     * Small, high-frequency snapshot for the viewfinder readouts. The full
     * [CameraState] is too heavy to send at analysis/exposure rates: its
     * serialisation blocked the platform thread long enough for the preview to
     * miss presentation slots. Configuration changes still use [pushState].
     */
    private fun pushTelemetry(analysis: Boolean = false) {
        val api = flutterApi ?: return
        val state = lastState ?: return
        val elapsedSeconds = if (recorder.isRecording) {
            takeTimer.elapsedSeconds(SystemClock.elapsedRealtime())
        } else {
            0
        }
        val grant = tenBitGate(state.cameraId)
        val telemetry = CameraTelemetry(
            iso = state.iso.toLong(),
            shutterNs = state.shutterNs,
            shutterAngle = state.shutterAngle.toDouble(),
            focusDiopters = state.focusDiopters.toDouble(),
            whiteBalanceMode = state.whiteBalanceMode,
            whiteBalanceKelvin = state.whiteBalanceKelvin.toLong(),
            whiteBalanceTint = state.whiteBalanceTint.toLong(),
            zoomRatio = state.zoomRatio.toDouble(),
            isRecording = recorder.isRecording,
            isRecordingPaused = recorder.isPaused,
            recordingSeconds = elapsedSeconds.toLong(),
            clipPath = clipPath,
            recordingError = recordingError ?: recorder.lastError,
            frameRate = state.frameRate.toLong(),
            gyroSampleCount = gyroSampleCount.toLong(),
            exposureMode = state.exposureMode,
            zebra = zebraEnabled,
            falseColor = falseColorEnabled,
            peaking = peakingEnabled,
            peakingSensitivity = peakingSensitivity.toDouble(),
            peakingStrength = peakingStrength.toDouble(),
            tenBit = state.isTenBit || (recorder.isRecording && activeRecordingTenBit),
            hlgAvailable = grant.available,
            hlgReason = grant.reason,
            activePhysicalCameraId = state.activePhysicalCameraId,
            histogram = if (analysisOverlayVisible && analysis) {
                histogramBins.map { it.toLong() }
            } else {
                emptyList()
            },
            waveform = if (analysisOverlayVisible && analysis) {
                waveformBins.map { it.toLong() }
            } else {
                emptyList()
            },
            waveformColumns = WAVEFORM_COLUMNS.toLong(),
            waveformBins = WAVEFORM_BINS.toLong(),
        )
        scope.launch { runCatching { api.onTelemetry(telemetry) } }
    }

    private fun CameraUiState.toPigeon(
        isRecording: Boolean,
        isRecordingPaused: Boolean,
        recordingSeconds: Int,
        clipPath: String?,
        recordingError: String?,
        tenBit: Boolean,
        hlgAvailable: Boolean,
        hlgReason: String,
        lenses: List<LensOption>,
        recordingMode: String,
        recordingModes: List<RecordingMode>,
        bitrateMode: String,
        bitrateTarget: Int,
        bitratePresets: List<Int>,
        lensSetMode: String,
        lensSetLenses: List<LensSetLens>,
        shootProfiles: List<ShootProfile>,
        activeShootProfile: String,
    ) = CameraState(
        isOpen = isOpen,
        error = error,
        cameraId = cameraId,
        activePhysicalCameraId = activePhysicalCameraId,
        cameraIds = cameraIds,
        cameraLabels = cameraLabels,
        iso = iso.toLong(),
        isoMin = isoMin.toLong(),
        isoMax = isoMax.toLong(),
        shutterNs = shutterNs,
        shutterMinNs = shutterMinNs,
        shutterMaxNs = shutterMaxNs,
        focusDiopters = focusDiopters.toDouble(),
        focusMin = focusMin.toDouble(),
        focusMax = focusMax.toDouble(),
        focusShiftSpeed = focusShiftSpeed.toDouble(),
        whiteBalanceMode = whiteBalanceMode,
        whiteBalanceModes = whiteBalanceModes,
        whiteBalanceKelvin = whiteBalanceKelvin.toLong(),
        whiteBalanceTint = whiteBalanceTint.toLong(),
        manualWhiteBalanceSupported = manualWhiteBalanceSupported,
        autoExposure = autoExposure,
        autoFocus = autoFocus,
        autoFocusSupported = autoFocusSupported,
        focusMode = focusMode,
        focusModes = focusModes,
        focusShiftSensitivity = focusShiftSensitivity.toDouble(),
        focusTransitionSpeed = focusTransitionSpeed.toDouble(),
        previewWidth = previewWidth.toLong(),
        previewHeight = previewHeight.toLong(),
        previewOutputWidth = this@SlateCamBridge.previewOutputWidth.toLong(),
        previewOutputHeight = this@SlateCamBridge.previewOutputHeight.toLong(),
        previewQuality = this@SlateCamBridge.previewQuality,
        previewRotationDegrees = previewRotationDegrees.toLong(),
        recordingOrientationHint = recordingOrientationHint.toLong(),
        previewQuarterTurns = previewQuarterTurns.toLong(),
        zoomRatio = zoomRatio.toDouble(),
        zoomMin = zoomMin.toDouble(),
        zoomMax = zoomMax.toDouble(),
        lenses = lenses,
        recordingMode = recordingMode,
        recordingModes = recordingModes,
        bitrateMode = bitrateMode,
        bitrateTarget = bitrateTarget.toLong(),
        bitratePresets = bitratePresets.map { it.toLong() },
        lensSetMode = lensSetMode,
        lensSetLenses = lensSetLenses,
        shootProfiles = shootProfiles,
        activeShootProfile = activeShootProfile,
        tenBit = tenBit,
        hlgAvailable = hlgAvailable,
        hlgReason = hlgReason,
        isRecording = isRecording,
        isRecordingPaused = isRecordingPaused,
        recordingSeconds = recordingSeconds.toLong(),
        clipPath = clipPath,
        recordingError = recordingError,
        shutterAngle = shutterAngle.toDouble(),
        frameRate = frameRate.toLong(),
        gyroSampleCount = gyroSampleCount.toLong(),
        profile = profileId,
        pictureProfiles = pictureProfileInfos(),
        profileSettings = activeSettings().toPigeon(),
        creativeLut = creativeLutId ?: "none",
        creativeLuts = listOf("none") + lutEntries.map { it.id },
        lutImporting = lutImporting,
        lutError = lutError,
        zebra = zebraEnabled,
        zebraThreshold = zebraThreshold.toDouble(),
        levelSupported = levelSensor.isAvailable(),
        levelVisible = levelVisible,
        falseColor = falseColorEnabled,
        peaking = peakingEnabled,
        peakingSensitivity = peakingSensitivity.toDouble(),
        peakingStrength = peakingStrength.toDouble(),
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
        stabilizationModes = stabilizationModes,
        exposureMode = exposureMode,
        exposureModes = exposureModes,
        deviceKey = deviceSnapshot.identity.deviceKey,
        deviceQuirks = deviceSnapshot.quirks.map { it.id },
        deviceCalibrationActive = deviceSnapshot.calibration != null,
        deviceCalibrationSource = deviceSnapshot.calibrationSource,
        deviceDatabaseVersion = deviceSnapshot.databaseVersion.toLong(),
        deviceReportOptIn = deviceSnapshot.reportOptIn,
        deviceReportRunning = deviceReportRunning,
        deviceReportReady = deviceSnapshot.probeReport != null,
        deviceReportAtMs = deviceSnapshot.latestReportAtMs?.takeIf { it > 0L },
        deviceReportPromptDismissed = deviceSnapshot.reportPromptDismissed,
        deviceReportPath = deviceReportPath,
        deviceReportError = deviceReportError,
        audioInputs = audioInputOptions,
        audioInputKey = audioInputKey,
        audioGainDb = audioGainDb.toDouble(),
        audioLimiter = audioLimiterEnabled,
        audioPermissionGranted = AudioInputs.hasPermission(context),
        audioAvailable = audioActive,
        audioError = audioError,
        audioSource = audioSource,
        audioSampleRate = audioSampleRate.toLong(),
        audioChannels = audioChannels.toLong(),
        histogram = histogramBins.map { it.toLong() },
        waveform = waveformBins.map { it.toLong() },
        waveformColumns = WAVEFORM_COLUMNS.toLong(),
        waveformBins = WAVEFORM_BINS.toLong(),
    )

    companion object {
        private val SHOOT_SINGLE = LensSetMode.SINGLE.wireValue
        private val SHOOT_MOVIE = LensSetMode.SET.wireValue
        private const val PREFS_SHOOT = "shoot-profile"
        private const val KEY_SHOOT_LENSES = "shoot_lenses"
        private const val KEY_SHOOT_PROFILES = "shoot_profiles"
        private const val KEY_ACTIVE_PROFILE = "active_profile"
        private const val KEY_SHADING_OFF = "shading_off_cameras"

        private const val KEY_WHITE_BALANCE = "white_balance_mode"
        private const val KEY_WHITE_BALANCE_KELVIN = "white_balance_kelvin"
        private const val KEY_WHITE_BALANCE_TINT = "white_balance_tint"
        private const val KEY_FOCUS_SENSITIVITY = "focus_shift_sensitivity"
        private const val KEY_FOCUS_SPEED = "focus_transition_speed"
        private const val KEY_FOCUS_MODE = "focus_mode"
        private const val KEY_FOCUS_SAF_DEFAULT = "focus_saf_default"
        private const val KEY_PREVIEW_QUALITY = "preview_quality"
        private const val KEY_BITRATE_MODE = "bitrate_mode"
        private const val KEY_BITRATE_CBR = "bitrate_cbr_bps"
        private const val KEY_ZEBRA_THRESHOLD = "zebra_threshold"
        private const val MAX_LUT_BYTES = 32L * 1024L * 1024L
        private const val LEVEL_PUSH_INTERVAL_MS = 33L
        private const val KEY_CUSTOM_PROFILE = "custom_picture_profile"
        private const val KEY_PICTURE_PROFILE_IDS = "picture_profile_ids"
        private const val KEY_CREATIVE_LUT = "creative_lut"
        private const val KEY_PROFILE = "picture_profile"
        private const val KEY_AUDIO_INPUT = "audio_input"
        private const val KEY_AUDIO_GAIN = "audio_gain_db"
        private const val KEY_AUDIO_LIMITER = "audio_limiter"
        private const val MIN_AUDIO_GAIN_DB = -12f
        private const val MAX_AUDIO_GAIN_DB = 24f
        private const val WAVEFORM_COLUMNS = 64
        private const val WAVEFORM_BINS = 16
        private const val SCENE_REFINE_SAMPLES = 10
        private const val SCENE_REFINE_STABLE = 6
        private const val SCENE_REFINE_TOLERANCE = 0.015f
        private const val SCENE_REFINE_GIVE_UP = 24
        private const val SCENE_TRIM_STEPS = 8
        private const val SCENE_TRIM_MS = 32L
        private val LENS_ROLES = setOf("default", "ultrawide", "tele", "macro")

        fun install(engine: FlutterEngine, context: Context): SlateCamBridge {
            val controller = CameraController(context)
            val mainHandler = Handler(Looper.getMainLooper())
            var bridgeRef: SlateCamBridge? = null
            val renderer = GlPreviewRenderer {
                // SurfaceProducer frames are scheduled from the platform thread.
                mainHandler.post { bridgeRef?.requestFrame() }
            }

            val bridge = SlateCamBridge(
                context,
                engine,
                engine.renderer,
                renderer,
                controller,
            )
            bridgeRef = bridge

            SlateCamHostApi.setUp(engine.dartExecutor.binaryMessenger, bridge)
            bridge.attach(SlateCamFlutterApi(engine.dartExecutor.binaryMessenger))
            bridge.registerThermalGuard()
            bridge.refreshLuts()
            return bridge
        }
    }
}

private fun CoreProfileSettings.toPigeon(): PigeonProfileSettings = PigeonProfileSettings(
    blackLevel = blackLevel.toLong(),
    gamma = gamma.wire,
    blackGammaRange = blackGammaRange.wire,
    blackGammaLevel = blackGammaLevel.toLong(),
    kneeMode = kneeMode.wire,
    kneeAutoMaxPoint = kneeAutoMaxPoint.toLong(),
    kneeAutoSensitivity = kneeAutoSensitivity.wire,
    kneePoint = kneePoint.toLong(),
    kneeSlope = kneeSlope.toLong(),
    colorMode = colorMode.wire,
    saturation = saturation.toLong(),
    colorPhase = colorPhase.toLong(),
    colorDepthR = colorDepthR.toLong(),
    colorDepthG = colorDepthG.toLong(),
    colorDepthB = colorDepthB.toLong(),
    colorDepthC = colorDepthC.toLong(),
    colorDepthM = colorDepthM.toLong(),
    colorDepthY = colorDepthY.toLong(),
)

private fun PigeonProfileSettings.toCore(): CoreProfileSettings = CoreProfileSettings(
    blackLevel = blackLevel.toInt(),
    gamma = GammaPreset.fromWire(gamma),
    blackGammaRange = BlackGammaRange.fromWire(blackGammaRange),
    blackGammaLevel = blackGammaLevel.toInt(),
    kneeMode = KneeMode.fromWire(kneeMode),
    kneeAutoMaxPoint = kneeAutoMaxPoint.toInt(),
    kneeAutoSensitivity = KneeSensitivity.fromWire(kneeAutoSensitivity),
    kneePoint = kneePoint.toInt(),
    kneeSlope = kneeSlope.toInt(),
    colorMode = ColorMode.fromWire(colorMode),
    saturation = saturation.toInt(),
    colorPhase = colorPhase.toInt(),
    colorDepthR = colorDepthR.toInt(),
    colorDepthG = colorDepthG.toInt(),
    colorDepthB = colorDepthB.toInt(),
    colorDepthC = colorDepthC.toInt(),
    colorDepthM = colorDepthM.toInt(),
    colorDepthY = colorDepthY.toInt(),
)

private fun encodeSettings(settings: CoreProfileSettings): String = listOf(
    settings.blackLevel,
    settings.gamma.wire,
    settings.blackGammaRange.wire,
    settings.blackGammaLevel,
    settings.kneeMode.wire,
    settings.kneeAutoMaxPoint,
    settings.kneeAutoSensitivity.wire,
    settings.kneePoint,
    settings.kneeSlope,
    settings.colorMode.wire,
    settings.saturation,
    settings.colorPhase,
    settings.colorDepthR,
    settings.colorDepthG,
    settings.colorDepthB,
    settings.colorDepthC,
    settings.colorDepthM,
    settings.colorDepthY,
).joinToString("|")

private fun decodeSettings(raw: String?): CoreProfileSettings {
    if (raw.isNullOrBlank()) return CoreProfileSettings.IDENTITY
    val parts = raw.split("|")
    if (parts.size != 18) return CoreProfileSettings.IDENTITY
    return runCatching {
        CoreProfileSettings(
            blackLevel = parts[0].toInt(),
            gamma = GammaPreset.fromWire(parts[1]),
            blackGammaRange = BlackGammaRange.fromWire(parts[2]),
            blackGammaLevel = parts[3].toInt(),
            kneeMode = KneeMode.fromWire(parts[4]),
            kneeAutoMaxPoint = parts[5].toInt(),
            kneeAutoSensitivity = KneeSensitivity.fromWire(parts[6]),
            kneePoint = parts[7].toInt(),
            kneeSlope = parts[8].toInt(),
            colorMode = ColorMode.fromWire(parts[9]),
            saturation = parts[10].toInt(),
            colorPhase = parts[11].toInt(),
            colorDepthR = parts[12].toInt(),
            colorDepthG = parts[13].toInt(),
            colorDepthB = parts[14].toInt(),
            colorDepthC = parts[15].toInt(),
            colorDepthM = parts[16].toInt(),
            colorDepthY = parts[17].toInt(),
        ).normalized()
    }.getOrDefault(CoreProfileSettings.IDENTITY)
}
