package io.github.vishalsng112.slatecam.core.probe

import io.github.vishalsng112.slatecam.core.probe.model.EglCapabilitiesInfo
import io.github.vishalsng112.slatecam.core.probe.model.GlesInfo
import io.github.vishalsng112.slatecam.core.probe.model.GpuCapabilitiesInfo
import io.github.vishalsng112.slatecam.core.probe.model.ProbeReport
import io.github.vishalsng112.slatecam.core.probe.model.Verification
import io.github.vishalsng112.slatecam.core.probe.model.VerificationCheck
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test


class ProbeReportRoundTripTest {

    private fun sample(name: String): String {
        val stream = checkNotNull(
            javaClass.classLoader?.getResourceAsStream("samples/$name"),
        ) { "sample report missing from test resources: $name" }
        return stream.bufferedReader().use { it.readText() }
    }

    private fun unverified() = sample("poco-x6-pro-2311DRK48I.json")
    private fun verified() = sample("poco-x6-pro-2311DRK48I-verified.json")

    @Test
    fun `real device report round-trips`() {
        val original = ProbeRunner.json.decodeFromString<ProbeReport>(unverified())

        assertEquals("slatecam.probe", original.schema)
        assertEquals("1.1.0", original.schemaVersion)
        assertEquals("xiaomi/duchamp", original.device.deviceKey)
        assertEquals(36, original.device.sdk)
        assertEquals(2, original.cameras.size)

        val encoded = ProbeRunner.json.encodeToString(original)
        val decoded = ProbeRunner.json.decodeFromString<ProbeReport>(encoded)
        assertEquals(original.tier, decoded.tier)
        assertEquals(original.cameras.map { it.id }, decoded.cameras.map { it.id })

        assertEquals(null, original.displays.first().maxRefreshHz)
        assertEquals(null, original.verification.checks.firstOrNull()?.width)
    }

    @Test
    fun `gpu and egl blocks are absent in old reports`() {
        val report = ProbeRunner.json.decodeFromString<ProbeReport>(unverified())
        assertEquals(null, report.system.gles)
        assertEquals(null, report.system.gpuCapabilities)
        assertEquals(null, report.system.eglCapabilities)
    }

    @Test
    fun `gpu capability blocks round-trip`() {
        val original = ProbeRunner.json.decodeFromString<ProbeReport>(unverified())
        val extended = original.copy(
            system = original.system.copy(
                gles = GlesInfo(
                    version = "OpenGL ES 3.2",
                    vendor = "Qualcomm",
                    renderer = "Adreno (TM) 740",
                    shadingLanguageVersion = "OpenGL ES GLSL ES 3.20",
                    extensions = listOf("GL_EXT_color_buffer_float"),
                    maxTextureSize = 16384,
                    maxRenderbufferSize = 16384,
                ),
                gpuCapabilities = GpuCapabilitiesInfo(
                    floatRenderTargets = true,
                    halfFloatRenderTargets = true,
                    bt2020Linear = true,
                    bt2020Pq = false,
                    bt2020Hlg = true,
                    tenBitConfig = true,
                ),
                eglCapabilities = EglCapabilitiesInfo(
                    version = "1.5",
                    vendor = "Android",
                    extensions = listOf("EGL_KHR_gl_colorspace"),
                    glColorspace = true,
                    tenBitWindowConfig = true,
                ),
            ),
        )

        val decoded = ProbeRunner.json.decodeFromString<ProbeReport>(
            ProbeRunner.json.encodeToString(extended),
        )
        assertEquals(extended.system.gles, decoded.system.gles)
        assertEquals(extended.system.gpuCapabilities, decoded.system.gpuCapabilities)
        assertEquals(extended.system.eglCapabilities, decoded.system.eglCapabilities)
    }

    @Test
    fun `verification rate round-trips`() {
        val original = ProbeRunner.json.decodeFromString<ProbeReport>(unverified())
        val extended = original.copy(
            verification = Verification(
                ran = true,
                checks = listOf(
                    VerificationCheck(
                        id = "hevc_main10_encode_uhd",
                        status = "pass",
                        detail = "3840x2160@60: test",
                        width = 3840,
                        height = 2160,
                        fps = 60,
                    ),
                ),
            ),
        )

        val decoded = ProbeRunner.json.decodeFromString<ProbeReport>(
            ProbeRunner.json.encodeToString(extended),
        )
        assertEquals(60, decoded.verification.checks.single().fps)
    }

    @Test
    fun `new colour-control fields are absent in old reports`() {
        val report = ProbeRunner.json.decodeFromString<ProbeReport>(unverified())
        val back = report.cameras.first { it.facing == "back" }
        val controls = checkNotNull(back.controls)
        assertTrue(controls.toneMapModes.isEmpty())
        assertTrue(controls.colorCorrectionModes.isEmpty())
        assertEquals(null, controls.maxToneMapCurvePoints)
    }

    @Test
    fun `poco exposes ten-bit capture but no Main10 encoder claim`() {
        val report = ProbeRunner.json.decodeFromString<ProbeReport>(unverified())
        val back = report.cameras.first { it.facing == "back" }

        assertTrue(back.dynamicRange.tenBitStreams)
        assertTrue(back.presets.getValue("uhd30_10bit").supported)
        assertEquals("capability_only", back.presets.getValue("uhd30_10bit").basis)

        val hevc = report.encoders.filter { it.mime == "video/hevc" && it.hardware }
        assertTrue(hevc.isNotEmpty())
        assertFalse(hevc.any { it.main10Claimed })
        assertEquals("standard", report.tier.name)
        assertTrue(report.tier.missing.contains("hevc_main10_encoder"))
        assertFalse(report.verification.ran)
    }

    @Test
    fun `4K60 is correctly rejected on the poco`() {
        val report = ProbeRunner.json.decodeFromString<ProbeReport>(unverified())
        val back = report.cameras.first { it.facing == "back" }
        val uhd60 = back.presets.getValue("uhd60_8bit")

        assertFalse(uhd60.supported)
        assertEquals("fps_out_of_range", uhd60.reason)
    }

    @Test
    fun `verified encode reaches cinema without an advertised Main10 profile`() {
        val report = ProbeRunner.json.decodeFromString<ProbeReport>(verified())

        assertEquals("cinema", report.tier.name)
        assertTrue(report.tier.missing.isEmpty())
        assertTrue(report.tier.unverified.isEmpty())
        assertTrue(report.verification.ran)
        assertEquals("1.3.0", report.schemaVersion)

        val back = report.cameras.first { it.facing == "back" }
        val controls = back.controls!!
        assertEquals(-24, controls.exposureCompensation!!.min)
        assertEquals(24, controls.exposureCompensation!!.max)
        assertEquals(true, controls.aeLockAvailable)
        assertEquals(true, controls.awbLockAvailable)
        assertEquals(1, controls.maxRegions!!.af)
        assertEquals("uncalibrated", controls.focusDistanceCalibration)
        assertTrue(controls.aeTargetFpsRanges.any { it.min == 24 && it.max == 24 })
        assertEquals(1.0f, back.zoom!!.ratioRange!!.min, 0.001f)
        assertEquals(10.0f, back.zoom!!.ratioRange!!.max, 0.001f)
        assertEquals("hlg10", back.dynamicRange.recommendedProfile)

        val display = report.displays.first()
        assertTrue(display.refreshHz in listOf(60, 120))
        assertEquals(120, display.maxRefreshHz)

        val check = report.verification.checks.first { it.id == "hevc_main10_encode" }
        assertEquals("pass", check.status)
        assertEquals(3840, check.width)
        assertEquals(2160, check.height)

        val session = report.verification.checks.first { it.id == "camera_hlg10_session" }
        assertEquals("pass", session.status)
        assertEquals(3840, session.width)
        assertEquals(2160, session.height)
        assertTrue(session.detail!!.contains("HLG10"))

        val passing = report.encoders.filter {
            it.mime == "video/hevc" && it.main10Verified == "pass"
        }
        assertEquals(1, passing.size)
        assertFalse(passing.first().main10Claimed)
    }

    @Test
    fun `verification promotes only supported presets at the encoded size`() {
        val report = ProbeRunner.json.decodeFromString<ProbeReport>(verified())
        val back = report.cameras.first { it.facing == "back" }

        val uhd = back.presets.getValue("uhd30_10bit")
        assertTrue(uhd.supported)
        assertEquals("capability_only", uhd.basis)
        assertEquals("pass", uhd.verified)

        assertFalse(back.presets.getValue("uhd60_10bit").supported)
        assertEquals("not_run", back.presets.getValue("uhd60_10bit").verified)

        assertEquals("not_run", back.presets.getValue("fhd30_10bit").verified)
    }

    @Test
    fun `pad 3 claims and verifies Main10 on android 17`() {
        val report = ProbeRunner.json.decodeFromString<ProbeReport>(sample("oneplus-pad-3-opd2415.json"))

        assertEquals("oneplus/op6190l1", report.device.deviceKey)
        assertEquals(37, report.device.sdk)
        assertEquals("cinema", report.tier.name)
        assertTrue(report.tier.missing.isEmpty())

        val hevc = report.encoders.filter { it.mime == "video/hevc" && it.hardware }
        assertTrue(hevc.isNotEmpty())
        assertTrue(hevc.all { it.main10Claimed })

        val check = report.verification.checks.first { it.id == "hevc_main10_encode" }
        assertEquals("pass", check.status)
        assertTrue(check.detail!!.contains("c2.qti.hevc.encoder"))

        val controls = report.cameras.first().controls
        assertEquals(null, controls?.exposureCompensation)
        assertEquals(null, controls?.maxRegions)
        assertEquals(null, report.cameras.first().zoom?.ratioRange)
    }

    @Test
    fun `both vendors reach cinema with opposite claim behaviour`() {
        val poco = ProbeRunner.json.decodeFromString<ProbeReport>(verified())
        val pad = ProbeRunner.json.decodeFromString<ProbeReport>(sample("oneplus-pad-3-opd2415.json"))

        assertEquals("cinema", poco.tier.name)
        assertEquals("cinema", pad.tier.name)

        assertFalse(poco.encoders.any { it.mime == "video/hevc" && it.hardware && it.main10Claimed })
        assertTrue(pad.encoders.any { it.mime == "video/hevc" && it.hardware && it.main10Claimed })

        assertTrue(poco.verification.ran && pad.verification.ran)
    }

    @Test
    fun `tablet camera is limited to 4K30 and has no high-speed modes`() {
        val report = ProbeRunner.json.decodeFromString<ProbeReport>(sample("oneplus-pad-3-opd2415.json"))
        val back = report.cameras.first { it.facing == "back" }

        assertTrue(back.presets.getValue("uhd24_10bit").supported)
        assertEquals("fps_out_of_range", back.presets.getValue("uhd60_8bit").reason)
        assertEquals("no_stream_config", back.presets.getValue("fhd120_8bit").reason)
    }

    @Test
    fun `unknown fields from a newer prober are ignored, not fatal`() {
        val root = ProbeRunner.json
            .parseToJsonElement(sample("oneplus-pad-3-opd2415.json"))
            .jsonObject

        val extended = JsonObject(
            root + mapOf(
                "future_root_field" to JsonPrimitive(1),
                "future_object" to buildJsonObject {
                    put("nested", 2)
                    put("also_unknown", true)
                },
            ),
        )

        val decoded = ProbeRunner.json.decodeFromString<ProbeReport>(extended.toString())
        assertEquals("oneplus/op6190l1", decoded.device.deviceKey)
        assertEquals("cinema", decoded.tier.name)
    }

    @Test
    fun `a report missing optional sections still decodes`() {
        val root = ProbeRunner.json
            .parseToJsonElement(sample("oneplus-pad-3-opd2415.json"))
            .jsonObject

        val withoutAudio = JsonObject(root - "audio")

        val decoded = ProbeRunner.json.decodeFromString<ProbeReport>(withoutAudio.toString())
        assertEquals(null, decoded.audio)
        assertEquals(2, decoded.cameras.size)
    }
}
