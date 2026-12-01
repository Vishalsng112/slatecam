package io.github.vishalsng112.slatecam.core.device

import io.github.vishalsng112.slatecam.core.probe.eval.PresetCatalog
import io.github.vishalsng112.slatecam.core.probe.model.ProbeReport


data class FeatureGate(
    val available: Boolean,
    val reason: String,
)


object CapabilityGates {


    fun logicalZoomHandoff(
        identity: DeviceIdentity,
        report: ProbeReport?,
        cameraId: String,
    ): FeatureGate {
        if (report == null) {
            return FeatureGate(false, "run the device report to verify logical zoom handoff")
        }
        if (!report.device.deviceKey.equals(identity.deviceKey, ignoreCase = true)) {
            return FeatureGate(
                false,
                "latest report is for ${report.device.deviceKey}; " +
                    "run the device report on this device",
            )
        }
        val camera = report.cameras.firstOrNull { it.id == cameraId }
            ?: return FeatureGate(false, "camera $cameraId is missing from the probe report")
        if (camera.logicalZoom?.handoffEligible != true) {
            return FeatureGate(
                false,
                camera.logicalZoom?.reason?.takeIf { it.isNotBlank() }
                    ?: "camera $cameraId has no eligible logical zoom range",
            )
        }
        val check = report.verification.checks.firstOrNull {
            it.id == "logicalZoomHandoff_c$cameraId"
        } ?: return FeatureGate(
            false,
            "logical zoom handoff was not exercised; re-run the device report",
        )
        if (check.status != "pass") {
            return FeatureGate(
                false,
                "logical zoom handoff ${check.status}: ${check.detail ?: "no detail"}",
            )
        }
        return FeatureGate(true, check.detail ?: "logical zoom handoff verified")
    }


    fun dualSessionSwitch(
        identity: DeviceIdentity,
        report: ProbeReport?,
        cameraA: String,
        cameraB: String,
    ): FeatureGate {
        if (report == null) {
            return FeatureGate(false, "run the device report to verify dual-session switching")
        }
        if (!report.device.deviceKey.equals(identity.deviceKey, ignoreCase = true)) {
            return FeatureGate(
                false,
                "latest report is for ${report.device.deviceKey}; " +
                    "run the device report on this device",
            )
        }
        val a = minOf(cameraA, cameraB)
        val b = maxOf(cameraA, cameraB)
        val check = report.verification.checks.firstOrNull {
            it.id == "dualSessionSwitch_c${a}_c$b"
        } ?: return FeatureGate(
            false,
            "dual-session switch was not exercised for cameras $a+$b; re-run the device report",
        )
        if (check.status != "pass") {
            return FeatureGate(
                false,
                "dual-session switch ${check.status}: ${check.detail ?: "no detail"}",
            )
        }
        return FeatureGate(true, check.detail ?: "dual-session switch verified")
    }


    fun recommendedTenBitProfile(
        identity: DeviceIdentity,
        report: ProbeReport?,
        cameraId: String?,
    ): String {
        if (report == null) return ""
        if (!report.device.deviceKey.equals(identity.deviceKey, ignoreCase = true)) return ""
        val camera = if (cameraId.isNullOrBlank()) {
            report.cameras.firstOrNull { it.facing == "back" }
        } else {
            report.cameras.firstOrNull { it.id == cameraId }
        } ?: return ""
        return camera.dynamicRange.recommendedProfile
            ?.takeIf { it == "hlg10" || it == "hdr10" }
            ?: ""
    }

    fun tenBitRecording(
        identity: DeviceIdentity,
        quirks: List<QuirkEntry>,
        report: ProbeReport?,
        cameraId: String?,
        width: Int,
        height: Int,
        fps: Int,
    ): FeatureGate {        quirks.firstOrNull { it.action == QuirkActions.FORCE_8BIT }?.let { quirk ->
            val why = quirk.reason.takeIf { it.isNotBlank() } ?: quirk.id
            return FeatureGate(false, "10-bit withheld by device quirk ${quirk.id}: $why")
        }

        if (report == null) {
            return FeatureGate(false, "run the device report to verify 10-bit recording")
        }

        if (!report.device.deviceKey.equals(identity.deviceKey, ignoreCase = true)) {
            return FeatureGate(
                false,
                "latest report is for ${report.device.deviceKey}; " +
                    "run the device report on this device",
            )
        }

        if (report.tier.name != "cinema") {
            val why = (report.tier.missing + report.tier.unverified + report.tier.reasons)
                .distinct()
            val suffix = if (why.isEmpty()) "" else " (${why.joinToString(", ")})"
            return FeatureGate(false, "device tier is ${report.tier.name}$suffix")
        }

        val preset = PresetCatalog.v1.firstOrNull {
            it.tenBit && it.width == width && it.height == height && it.fps == fps
        } ?: return FeatureGate(false, "no 10-bit preset at ${width}x$height @ ${fps}p")

        val camera = report.cameras.firstOrNull { it.id == cameraId }
            ?: report.cameras.firstOrNull { it.facing == "back" }
            ?: return FeatureGate(false, "no camera data in the probe report")

        val verdict = camera.presets[preset.id]
            ?: return FeatureGate(
                false,
                "${preset.id} is missing from the probe report; re-run it",
            )

        if (!verdict.supported) {
            return FeatureGate(
                false,
                verdict.detail ?: verdict.reason ?: "${preset.id} is unsupported",
            )
        }

        if (verdict.verified != "pass") {
            return FeatureGate(
                false,
                "${preset.id} is not verified on camera ${camera.id} " +
                    "(probe: ${verdict.verified})",
            )
        }

        return FeatureGate(true, "${preset.id} verified on camera ${camera.id}")
    }
}
