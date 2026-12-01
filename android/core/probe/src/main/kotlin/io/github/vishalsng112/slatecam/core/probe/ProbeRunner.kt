package io.github.vishalsng112.slatecam.core.probe

import android.content.Context
import io.github.vishalsng112.slatecam.core.probe.eval.PresetCatalog
import io.github.vishalsng112.slatecam.core.probe.eval.TierEvaluator
import io.github.vishalsng112.slatecam.core.probe.eval.TierInput
import io.github.vishalsng112.slatecam.core.probe.eval.VerificationCoverage
import io.github.vishalsng112.slatecam.core.probe.model.CameraInfo
import io.github.vishalsng112.slatecam.core.probe.model.ProbeReport
import io.github.vishalsng112.slatecam.core.probe.model.ReportMeta
import io.github.vishalsng112.slatecam.core.probe.model.TierVerdict
import io.github.vishalsng112.slatecam.core.probe.model.Verification
import io.github.vishalsng112.slatecam.core.probe.model.VerificationCheck
import io.github.vishalsng112.slatecam.core.probe.source.AudioSource
import io.github.vishalsng112.slatecam.core.probe.source.CameraSource
import io.github.vishalsng112.slatecam.core.probe.source.DeviceSource
import io.github.vishalsng112.slatecam.core.probe.source.DisplaySource
import io.github.vishalsng112.slatecam.core.probe.source.EncoderSource
import io.github.vishalsng112.slatecam.core.probe.source.GpuSource
import io.github.vishalsng112.slatecam.core.probe.source.SystemSource
import io.github.vishalsng112.slatecam.core.probe.verify.CameraSessionVerifier
import io.github.vishalsng112.slatecam.core.probe.verify.ConcurrentSessionVerifier
import io.github.vishalsng112.slatecam.core.probe.verify.EncoderVerifier
import io.github.vishalsng112.slatecam.core.probe.verify.LogicalZoomHandoffVerifier
import io.github.vishalsng112.slatecam.core.probe.verify.DualSessionSwitchVerifier
import io.github.vishalsng112.slatecam.core.probe.verify.LensMatchVerifier
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt
import java.time.Instant
import java.util.UUID


class ProbeRunner(private val context: Context) {

    fun run(kind: String = "summary", verify: Boolean = true): ProbeReport {
        val startedAt = System.currentTimeMillis()
        val warnings = mutableListOf<String>()

        val device = DeviceSource.read(context)
        val gpu = GpuSource.read(warnings)
        val system = SystemSource.read(context).copy(
            gles = gpu.gles,
            gpuCapabilities = gpu.capabilities,
            eglCapabilities = gpu.egl,
        )
        val displays = DisplaySource.read(context)
        val cameraSource = CameraSource(context)
        val cameras = cameraSource.read(warnings)
        val cameraAux = cameraSource.auxInfo()
        if (cameraAux != null &&
            cameraAux.allowlistedPackages.isNotEmpty() &&
            cameraAux.thisAppAllowlisted != true
        ) {
            val hiddenOpenable = cameras.filter { !it.exposed && it.openable == true }
            warnings += if (hiddenOpenable.isEmpty()) {
                "auxiliary cameras are gated by ${cameraAux.allowlistProperty}; " +
                    "this package is not allowlisted and no hidden camera was openable"
            } else {
                "OEM auxiliary allowlist (${cameraAux.allowlistProperty}) excludes this package, " +
                    "but unlisted cameras ${hiddenOpenable.joinToString(",") { it.id }} were openable"
            }
        }
        val encoders = EncoderSource().read(warnings)
        val audio = AudioSource.read(context)

        val primaryCameraInfo = cameras
            .filter { it.facing == "back" }
            .minWithOrNull(
                compareBy<CameraInfo> { if (it.role == "default") 0 else 1 }
                    .thenBy { it.id.toIntOrNull() ?: Int.MAX_VALUE },
            )
            ?: cameras.firstOrNull()

        val tenBitRatesBySize = cameras
            .flatMap { camera -> camera.presets.filterValues { it.supported }.keys }
            .mapNotNull { id -> PresetCatalog.v1.firstOrNull { it.id == id } }
            .filter { it.tenBit }
            .groupBy { it.width to it.height }
            .mapValues { (_, presets) -> presets.map { it.fps }.distinct().sortedDescending() }
        val sizesToVerify = tenBitRatesBySize.keys
            .sortedWith(
                compareByDescending<Pair<Int, Int>> { it.first.toLong() * it.second }
                    .thenByDescending { it.first },
            )
            .take(MAX_VERIFY_SIZES)
        val verificationTargets = sizesToVerify.map { size ->
            VerificationTarget(
                width = size.first,
                height = size.second,
                rates = tenBitRatesBySize.getValue(size),
            )
        }

        val encodeAttempts = mutableListOf<EncodeAttempt>()
        val passingFpsBySize = mutableMapOf<Pair<Int, Int>, Int>()
        if (verify) {
            verificationTargets.forEachIndexed { index, target ->
                for (fps in target.rates) {
                    val outcome = EncoderVerifier().verifyHevcMain10(
                        width = target.width,
                        height = target.height,
                        fps = fps,
                        checkId = checkId(
                            base = "hevc_main10_encode",
                            width = target.width,
                            height = target.height,
                            index = index,
                            fps = fps,
                            primaryFps = target.rates.first(),
                        ),
                    )
                    encodeAttempts += EncodeAttempt(
                        target.width,
                        target.height,
                        fps,
                        outcome,
                    )
                    if (outcome.check.status == "pass") {
                        passingFpsBySize[target.width to target.height] = fps
                        break
                    }
                }
            }
        }

        val avcOutcome = if (verify) {
            EncoderVerifier().verifyAvc(width = 1920, height = 1080)
        } else {
            null
        }

        val sessionResults = mutableListOf<SessionResult>()
        if (verify) {
            val sessionVerifier = CameraSessionVerifier(context)
            if (primaryCameraInfo != null) {
                sizesToVerify.forEachIndexed { index, (width, height) ->
                    val result = sessionVerifier.verifyHlg10Session(
                        width = width,
                        height = height,
                        checkId = checkId("camera_hlg10_session", width, height, index),
                        cameraId = primaryCameraInfo.id,
                    )
                    sessionResults += SessionResult(
                        primaryCameraInfo.id,
                        width,
                        height,
                        result.check,
                    )
                }
            }

            for (camera in uniqueVerificationCameras(cameras, primaryCameraInfo?.id)) {
                for ((width, height) in sizesToVerify) {
                    if (!supportsTenBitAt(camera, width, height)) continue
                    val result = sessionVerifier.verifyHlg10Session(
                        width = width,
                        height = height,
                        checkId = "camera_hlg10_session_c${camera.id}_" + sizeTag(width, height),
                        cameraId = camera.id,
                    )
                    sessionResults += SessionResult(camera.id, width, height, result.check)
                }
            }
        }
        val concurrentCheck = if (verify) ConcurrentSessionVerifier(context).verify() else null
        val dualSessionChecks = if (verify) {
            val exposed = cameras.filter { it.exposed }
            val pairs = exposed
                .flatMap { a ->
                    a.concurrentWith.mapNotNull { b ->
                        exposed.firstOrNull { it.id == b }?.let { other ->
                            listOf(a.id, other.id).sorted()
                        }
                    }
                }
                .distinct()
            pairs.map { pair ->
                DualSessionSwitchVerifier(context).verify(pair[0], pair[1])
            }
        } else {
            emptyList()
        }
        val logicalZoomChecks = if (verify) {
            cameras
                .filter { it.logicalZoom?.handoffEligible == true }
                .map { camera ->
                    LogicalZoomHandoffVerifier(context).verify(
                        camera = camera,
                        checkId = "logicalZoomHandoff_c${camera.id}",
                    )
                }
        } else {
            emptyList()
        }
        val lensMatchChecks = if (verify) {
            val verifier = LensMatchVerifier(context)
            cameras
                .filter { it.exposed }
                .groupBy { it.facing }
                .flatMap { (facing, group) ->
                    if (group.size < 2) {
                        warnings += "lens match not measured for $facing: " +
                            "only ${group.size} exposed camera"
                        emptyList()
                    } else {
                        group.sortedBy { it.id.toIntOrNull() ?: Int.MAX_VALUE }
                            .zipWithNext { a, b -> verifier.verify(a, b) }
                    }
                }
        } else {
            emptyList()
        }

        val passingEncodeSizes = passingFpsBySize.keys
        val primarySessionSizes = sessionResults
            .filter {
                it.cameraId == primaryCameraInfo?.id &&
                    it.check.status == "pass"
            }
            .map { it.width to it.height }
            .toSet()
        val primaryVerifiedSize = sizesToVerify.firstOrNull {
            it in passingEncodeSizes && it in primarySessionSizes
        }
        val main10Verified = when {
            !verify -> "not_run"
            primaryVerifiedSize != null -> "pass"
            else -> encodeAttempts.firstOrNull()?.outcome?.check?.status ?: "not_run"
        }
        val sessionVerified = when {
            !verify -> "not_run"
            primaryVerifiedSize != null -> "pass"
            else -> sessionResults
                .firstOrNull { it.cameraId == primaryCameraInfo?.id }
                ?.check?.status ?: "not_run"
        }
        val passingCodecs = encodeAttempts
            .filter { it.outcome.check.status == "pass" }
            .mapNotNull { it.outcome.passingCodec }
            .toSet()

        val passingAvcCodec = avcOutcome
            ?.takeIf { it.check.status == "pass" }
            ?.passingCodec
        val encodersWithVerification = encoders.map { encoder ->
            when (encoder.mime) {
                "video/hevc" -> {
                    val verified = if (encoder.name in passingCodecs) "pass" else "not_run"
                    encoder.copy(main10Verified = verified)
                }
                "video/avc" -> encoder.copy(
                    avcVerified = if (encoder.name == passingAvcCodec) "pass" else "not_run",
                )
                else -> encoder
            }
        }

        val verifiedRatesByCamera = buildMap<String, MutableMap<Pair<Int, Int>, Int>> {
            sessionResults.forEach { result ->
                val fps = passingFpsBySize[result.width to result.height] ?: return@forEach
                if (result.check.status == "pass") {
                    getOrPut(result.cameraId) { mutableMapOf() }[
                        result.width to result.height
                    ] = fps
                }
            }
        }

        val camerasWithVerification = cameras.map { camera ->
            camera.copy(
                presets = camera.presets.mapValues { (id, preset) ->
                    val spec = PresetCatalog.v1.firstOrNull { it.id == id }
                    val verifiedRates = verifiedRatesByCamera[camera.id].orEmpty()
                    val verifiedFps = spec?.let { verifiedRates[it.width to it.height] }
                    val covered = spec != null &&
                        VerificationCoverage.covers(verifiedFps, spec.fps)
                    if (id.endsWith("_10bit") && preset.supported && covered) {
                        preset.copy(verified = "pass")
                    } else {
                        preset
                    }
                },
            )
        }

        val hardwareHevc = encoders.any { it.mime == "video/hevc" && it.hardware }
        val hardwareHevcMain10 = encoders.any {
            it.mime == "video/hevc" && it.hardware && it.main10Claimed
        }

        val primaryCamera = primaryCameraInfo?.let { primary ->
            camerasWithVerification.firstOrNull { it.id == primary.id }
        } ?: camerasWithVerification.firstOrNull()

        val tier = if (primaryCamera == null) {
            warnings += "no camera reported by the device"
            TierVerdict(
                name = "unsupported",
                missing = listOf("no_camera"),
                reasons = listOf("no_camera_found"),
            )
        } else {
            val capabilities = primaryCamera.capabilities.toSet()
            TierEvaluator.evaluate(
                TierInput(
                    hardwareLevel = primaryCamera.hardwareLevel,
                    manualSensor = "manual_sensor" in capabilities,
                    manualPostProcessing = "manual_post_processing" in capabilities,
                    tenBit = "dynamic_range_ten_bit" in capabilities,
                    hardwareHevc = hardwareHevc,
                    hardwareHevcMain10 = hardwareHevcMain10,
                    main10Verified = main10Verified,
                    tenBitSessionVerified = sessionVerified,
                ),
            )
        }

        if (camerasWithVerification.count { it.facing == "back" } > 1) {
            warnings += "multiple back cameras; tier computed from camera ${primaryCamera?.id}"
        }

        val versionName = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "unknown"

        return ProbeReport(
            kind = kind,
            report = ReportMeta(
                id = UUID.randomUUID().toString(),
                createdAt = Instant.ofEpochMilli(startedAt).toString(),
                proberVersion = PROBER_VERSION,
                appVersion = versionName,
                durationMs = System.currentTimeMillis() - startedAt,
            ),
            device = device,
            system = system,
            displays = displays,
            cameras = camerasWithVerification,
            encoders = encodersWithVerification,
            audio = audio,
            tier = tier,
            verification = Verification(
                ran = encodeAttempts.isNotEmpty() ||
                    avcOutcome != null ||
                    sessionResults.isNotEmpty() ||
                    concurrentCheck != null ||
                    dualSessionChecks.isNotEmpty() ||
                    logicalZoomChecks.isNotEmpty() ||
                    lensMatchChecks.isNotEmpty(),
                checks = encodeAttempts.map { it.outcome.check } +
                    listOfNotNull(avcOutcome?.check) +
                    sessionResults.map { it.check } +
                    listOfNotNull(concurrentCheck) +
                    dualSessionChecks +
                    logicalZoomChecks +
                    lensMatchChecks,
            ),
            cameraAux = cameraAux,
            warnings = warnings,
        )
    }

    fun runJson(kind: String = "summary", verify: Boolean = true): String =
        json.encodeToString(run(kind, verify))

    private data class SessionResult(
        val cameraId: String,
        val width: Int,
        val height: Int,
        val check: VerificationCheck,
    )

    private data class VerificationTarget(
        val width: Int,
        val height: Int,
        val rates: List<Int>,
    )

    private data class EncodeAttempt(
        val width: Int,
        val height: Int,
        val fps: Int,
        val outcome: EncoderVerifier.Outcome,
    )


    private fun uniqueVerificationCameras(
        cameras: List<CameraInfo>,
        primaryId: String?,
    ): List<CameraInfo> {
        val seen = mutableSetOf<String>()
        return cameras
            .asSequence()
            .filter { it.id != primaryId && (it.exposed || it.openable == true) }
            .sortedWith(
                compareByDescending<CameraInfo> { it.exposed }
                    .thenBy { it.id.toIntOrNull() ?: Int.MAX_VALUE },
            )
            .filter { camera ->
                val key = "${camera.facing}:${camera.role}:" +
                    ((camera.focalLength35mmEquiv ?: 0.0).roundToInt())
                seen.add(key)
            }
            .toList()
    }

    private fun supportsTenBitAt(camera: CameraInfo, width: Int, height: Int): Boolean =
        camera.presets.any { (id, info) ->
            info.supported && PresetCatalog.v1.firstOrNull { it.id == id }?.let {
                it.tenBit && it.width == width && it.height == height
            } == true
        }

    companion object {
        const val PROBER_VERSION = "1.16.0"


        private const val MAX_VERIFY_SIZES = 6

        private fun checkId(
            base: String,
            width: Int,
            height: Int,
            index: Int,
            fps: Int? = null,
            primaryFps: Int? = null,
        ): String {
            val sizeId = if (index == 0) base else "${base}_${sizeTag(width, height)}"
            return if (fps != null && primaryFps != null && fps != primaryFps) {
                "${sizeId}_${fps}p"
            } else {
                sizeId
            }
        }

        private fun sizeTag(width: Int, height: Int): String = when (width to height) {
            3840 to 2160 -> "uhd"
            1920 to 1080 -> "fhd"
            1440 to 1080 -> "fhd43"
            else -> "${width}x$height"
        }

        val json: Json = Json {
            prettyPrint = true
            encodeDefaults = true
            explicitNulls = false
            ignoreUnknownKeys = true
        }
    }
}
