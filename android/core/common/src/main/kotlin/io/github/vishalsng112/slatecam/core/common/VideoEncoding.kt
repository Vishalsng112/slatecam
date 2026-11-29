package io.github.vishalsng112.slatecam.core.common

/**
 * Video codec offered by the recording-mode catalog and the recorder.
 *
 * The wire value is what the Pigeon contract carries; the MIME type is what
 * MediaCodec is asked for. Keeping both here means the probe, catalog, bridge
 * and recorder cannot drift apart.
 */
enum class VideoCodec(
    val wireValue: String,
    val label: String,
    val mimeType: String,
) {
    HEVC("hevc", "H.265", "video/hevc"),
    AVC("avc", "H.264", "video/avc"),
    ;

    companion object {
        fun fromWire(value: String?): VideoCodec =
            entries.firstOrNull { it.wireValue == value } ?: HEVC
    }
}

/**
 * Transfer function written into the clip.
 *
 * SDR is BT.709. HLG is the ten-bit HDR path and is only offered with HEVC.
 * A ten-bit SDR clip is HEVC Main10 with SDR transfer and colour metadata.
 */
enum class VideoTransfer(val wireValue: String, val label: String) {
    SDR("sdr", "SDR"),
    HLG("hlg", "HLG"),
    ;

    companion object {
        fun fromWire(value: String?): VideoTransfer =
            entries.firstOrNull { it.wireValue == value } ?: SDR
    }
}
