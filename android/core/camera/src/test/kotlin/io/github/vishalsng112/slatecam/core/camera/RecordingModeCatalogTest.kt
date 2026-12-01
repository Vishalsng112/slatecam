package io.github.vishalsng112.slatecam.core.camera

import io.github.vishalsng112.slatecam.core.common.VideoCodec
import io.github.vishalsng112.slatecam.core.common.VideoTransfer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingModeCatalogTest {

    private fun caps(
        id: String,
        sizes: List<Pair<Int, Int>>,
        exact: Set<Int> = setOf(24, 25, 30),
        tenBit: Boolean = true,
        maxFrameRates: Map<Pair<Int, Int>, Int> = emptyMap(),
    ) = CameraCapabilities(
        cameraId = id,
        facing = "back",
        hardwareLevel = "level_3",
        sizes = sizes.map { CameraSize(it.first, it.second) },
        exactFrameRates = exact,
        tenBitClaimed = tenBit,
        afModes = listOf("auto", "continuous_video"),
        zoomRange = 1f..10f,
        maxFrameRateBySize = maxFrameRates.mapKeys {
            CameraSize(it.key.first, it.key.second)
        },
    )

    private val verifiedAll: RecordingModeCatalog.TenBitVerifier = { _, _, _ -> null }

    @Test
    fun `mode requires size and exact frame rate`() {
        val modes = RecordingModeCatalog.modesFor(
            caps("0", listOf(1920 to 1080), exact = setOf(30)),
            verifiedAll,
        )
        val fullHd30 = modes.first { it.id == "1920x1080@30/8-sdr-hevc" }
        val fullHd24 = modes.first { it.id == "1920x1080@24/8-sdr-hevc" }
        assertTrue(fullHd30.enabled)
        assertFalse(fullHd24.enabled)
        assertTrue(fullHd24.reason.contains("24 fps"))
        assertEquals(RecordingResolution.FHD_1080, fullHd30.resolution)
        assertEquals(RecordingAspect.WIDE_16_9, fullHd30.aspect)
        assertEquals(RecordingBitDepth.EIGHT, fullHd30.bitDepth)
        assertEquals(
            RecordingBitrate.forPixels(1920, 1080, 30),
            fullHd30.bitrate,
        )
    }

    @Test
    fun `unsupported aspect is disabled with a reason`() {
        val modes = RecordingModeCatalog.modesFor(
            caps("0", listOf(1920 to 1080)),
            verifiedAll,
        )
        val fourThree = modes.first { it.id == "1440x1080@30/8-sdr-hevc" }
        assertFalse(fourThree.enabled)
        assertTrue(fourThree.reason.contains("1440×1080"))
    }

    @Test
    fun `four three 4K sizes stay in the 4K family`() {
        val modes = RecordingModeCatalog.modesFor(
            caps("0", listOf(4096 to 3072, 2880 to 2160)),
            verifiedAll,
        )
        val dci = modes.first { it.id == "4096x3072@30/8-sdr-hevc" }
        val phone4k = modes.first { it.id == "2880x2160@30/8-sdr-hevc" }
        assertTrue(dci.enabled)
        assertTrue(phone4k.enabled)
        assertTrue(dci.label.contains("4:3"))
        assertTrue(phone4k.label.contains("4:3"))
        assertEquals(RecordingResolution.UHD_4K, dci.resolution)
        assertEquals(RecordingAspect.OPEN_4_3, dci.aspect)
        assertEquals(RecordingResolution.UHD_4K, phone4k.resolution)
        assertEquals(RecordingAspect.OPEN_4_3, phone4k.aspect)
    }

    @Test
    fun `ten bit needs the probe verifier`() {
        val modes = RecordingModeCatalog.modesFor(
            caps("0", listOf(1920 to 1080)),
        ) { _, _, _ -> "not verified (probe: not_run)" }

        val tenBit = modes.first { it.id == "1920x1080@30/10-hlg-hevc" }
        assertFalse(tenBit.enabled)
        assertTrue(tenBit.reason.contains("not verified"))
        assertEquals(RecordingBitDepth.TEN, tenBit.bitDepth)
    }

    @Test
    fun `common modes are the intersection across cameras`() {
        val back = caps("0", listOf(1920 to 1080), exact = setOf(24, 30))
        val aux = caps("2", listOf(1920 to 1080), exact = setOf(24), tenBit = false)
        val modes = RecordingModeCatalog.commonModes(
            listOf(back to verifiedAll, aux to verifiedAll),
        )

        val hd24 = modes.first { it.id == "1920x1080@24/8-sdr-hevc" }
        val hd30 = modes.first { it.id == "1920x1080@30/8-sdr-hevc" }
        val hd24ten = modes.first { it.id == "1920x1080@24/10-hlg-hevc" }
        assertTrue(hd24.enabled)
        assertFalse(hd30.enabled)
        assertTrue(hd30.reason.contains("2: 30 fps"))
        assertFalse(hd24ten.enabled)
        assertTrue(hd24ten.reason.contains("does not advertise 10-bit"))
    }

    @Test
    fun `device sizes and per-size frame rates are offered`() {
        val modes = RecordingModeCatalog.modesFor(
            caps(
                "0",
                sizes = listOf(1920 to 1080, 2688 to 1512),
                exact = setOf(30, 60),
                maxFrameRates = mapOf(
                    (1920 to 1080) to 60,
                    (2688 to 1512) to 30,
                ),
            ),
            verifiedAll,
        )

        val hd60 = modes.first { it.id == "1920x1080@60/8-sdr-hevc" }
        val twoPointSevenK30 = modes.first { it.id == "2688x1512@30/8-sdr-hevc" }

        assertTrue(hd60.enabled)
        assertTrue(twoPointSevenK30.enabled)
        // Dynamic sizes only list rates their own stream map supports.
        assertTrue(modes.none { it.id == "2688x1512@60/8-sdr-hevc" })
        // 10-bit stays on the probe-verified cinema rates.
        assertTrue(modes.none { it.fps == 60 && it.bitDepth.bits == 10 })
    }

    @Test
    fun `PAL high-speed rates are offered only when advertised`() {
        val modes = RecordingModeCatalog.modesFor(
            caps(
                "0",
                sizes = listOf(1920 to 1080),
                exact = setOf(25, 50, 100, 200),
                maxFrameRates = mapOf((1920 to 1080) to 240),
            ),
            verifiedAll,
        )

        val hd100 = modes.first { it.id == "1920x1080@100/8-sdr-hevc" }
        val hd200 = modes.first { it.id == "1920x1080@200/8-sdr-hevc" }
        assertTrue(hd100.enabled)
        assertTrue(hd200.enabled)
        // High-speed stays 8-bit; it is not a 10-bit cinema rate.
        assertTrue(modes.none { it.fps >= 100 && it.bitDepth.bits == 10 })
    }

    @Test
    fun `8-bit offers both codecs and 10-bit offers SDR and HLG`() {
        val modes = RecordingModeCatalog.modesFor(
            caps("0", listOf(1920 to 1080)),
            verifiedAll,
        )

        val hevc8 = modes.first { it.id == "1920x1080@30/8-sdr-hevc" }
        val avc8 = modes.first { it.id == "1920x1080@30/8-sdr-avc" }
        val hevc10Sdr = modes.first { it.id == "1920x1080@30/10-sdr-hevc" }
        val hevc10Hlg = modes.first { it.id == "1920x1080@30/10-hlg-hevc" }

        assertTrue(hevc8.enabled)
        assertTrue(avc8.enabled)
        assertTrue(hevc10Sdr.enabled)
        assertTrue(hevc10Hlg.enabled)
        assertEquals(RecordingBitDepth.TEN, hevc10Sdr.bitDepth)
        assertEquals(VideoTransfer.SDR, hevc10Sdr.transfer)
        assertEquals(VideoTransfer.HLG, hevc10Hlg.transfer)
        // Ten-bit is HEVC only.
        assertTrue(modes.none { it.bitDepth.bits == 10 && it.codec == VideoCodec.AVC })
    }

    @Test
    fun `ntsc siblings share the nominal sensor rate`() {
        val modes = RecordingModeCatalog.modesFor(
            caps("0", listOf(1920 to 1080), exact = setOf(24, 30)),
            verifiedAll,
        )
        val ntsc2997 = modes.first { it.id == "1920x1080@29.97/8-sdr-hevc" }
        assertEquals(30, ntsc2997.fps)
        assertTrue(ntsc2997.ntsc)
        assertEquals("29.97", ntsc2997.fpsLabel)

        val ntsc2398 = modes.first { it.id == "1920x1080@23.976/8-sdr-hevc" }
        assertEquals(24, ntsc2398.fps)
        assertTrue(ntsc2398.ntsc)

        val integer30 = modes.first { it.id == "1920x1080@30/8-sdr-hevc" }
        assertFalse(integer30.ntsc)
        assertTrue(modes.none { it.fps == 25 && it.ntsc })
    }

    @Test
    fun `nominal 1080 wins over a larger vendor stream`() {
        val modes = RecordingModeCatalog.modesFor(
            caps("0", listOf(2304 to 1296, 1920 to 1080), exact = setOf(30)),
            verifiedAll,
        )
        val wide = modes.filter {
            it.enabled && it.resolution == RecordingResolution.FHD_1080 &&
                it.aspect == RecordingAspect.WIDE_16_9 && it.fps == 30
        }
        assertTrue(wide.isNotEmpty())
        assertEquals(1920, wide.first().width)
        assertEquals(1080, wide.first().height)
        val nominal = modes.indexOfFirst { it.id == "1920x1080@30/8-sdr-hevc" }
        val vendor = modes.indexOfFirst { it.id == "2304x1296@30/8-sdr-hevc" }
        assertTrue(nominal in 0 until vendor)
    }

    @Test
    fun `encoder limit disables a camera mode with a reason`() {
        val modes = RecordingModeCatalog.modesFor(
            caps("0", listOf(4096 to 3072)),
            verifiedAll,
        ) { width, _, _, _, _ ->
            if (width == 4096) "encoder cannot record 4096×3072" else null
        }

        val mode = modes.first { it.id == "4096x3072@30/8-sdr-hevc" }
        assertFalse(mode.enabled)
        assertTrue(mode.reason.contains("encoder cannot"))
    }

    @Test
    fun `bitrate policy scales for ten-bit and AVC`() {
        val eight = RecordingBitrate.forPixels(1920, 1080, 30)
        val ten = RecordingBitrate.forPixels(1920, 1080, 30, bitDepth = 10)
        val avc = RecordingBitrate.forPixels(1920, 1080, 30, codec = VideoCodec.AVC)
        val sixty = RecordingBitrate.forPixels(1920, 1080, 60)

        assertTrue(ten > eight)
        assertTrue(avc > eight)
        assertTrue(sixty > eight)
    }

    @Test
    fun `modes carry codec-specific bitrate targets`() {
        val modes = RecordingModeCatalog.modesFor(
            caps("0", listOf(1920 to 1080)),
            verifiedAll,
        )
        val hevc = modes.first { it.id == "1920x1080@30/8-sdr-hevc" }
        val avc = modes.first { it.id == "1920x1080@30/8-sdr-avc" }
        val ten = modes.first { it.id == "1920x1080@30/10-sdr-hevc" }
        assertTrue(avc.bitrate > hevc.bitrate)
        assertTrue(ten.bitrate > hevc.bitrate)
    }

    @Test
    fun `bitrate control uses presets for CBR and the mode target for VBR`() {
        val modeBitrate = RecordingBitrate.forPixels(1920, 1080, 30)

        assertEquals(modeBitrate, RecordingBitrate.effectiveBps(
            BitrateControl.VBR,
            RecordingBitrate.cbrPresets.first(),
            modeBitrate,
        ))
        assertEquals(60_000_000, RecordingBitrate.effectiveBps(
            BitrateControl.CBR,
            60_000_000,
            modeBitrate,
        ))
        assertEquals(20_000_000, RecordingBitrate.cbrTarget(21_000_000))
        assertEquals(100_000_000, RecordingBitrate.cbrTarget(100_000_000))
        assertEquals(BitrateControl.CBR, BitrateControl.fromWire("cbr"))
        assertEquals(BitrateControl.VBR, BitrateControl.fromWire("unknown"))
    }
}
