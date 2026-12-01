package io.github.vishalsng112.slatecam.core.common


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


enum class VideoTransfer(val wireValue: String, val label: String) {
    SDR("sdr", "SDR"),
    HLG("hlg", "HLG"),
    ;

    companion object {
        fun fromWire(value: String?): VideoTransfer =
            entries.firstOrNull { it.wireValue == value } ?: SDR
    }
}
