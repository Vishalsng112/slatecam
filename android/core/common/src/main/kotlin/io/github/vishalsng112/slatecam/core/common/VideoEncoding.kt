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


enum class VideoColorSpace(val wireValue: String, val label: String) {
    BT709("bt709", "BT.709"),
    BT2020("bt2020", "BT.2020"),
    ;

    companion object {
        fun fromWire(value: String?): VideoColorSpace =
            entries.firstOrNull { it.wireValue == value } ?: BT709

        fun forTransfer(transfer: VideoTransfer): VideoColorSpace =
            if (transfer == VideoTransfer.HLG) BT2020 else BT709
    }
}
