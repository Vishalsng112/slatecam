package io.github.vishalsng112.slatecam.core.common


object AvcSps {
    data class Info(
        val profileIdc: Int,
        val levelIdc: Int,
    ) {
        val profileName: String
            get() = when (profileIdc) {
                66 -> "Baseline"
                77 -> "Main"
                88 -> "Extended"
                100 -> "High"
                110 -> "High 10"
                122 -> "High 4:2:2"
                244 -> "High 4:4:4"
                else -> "Profile $profileIdc"
            }

        val level: String
            get() = "${levelIdc / 10}.${levelIdc % 10}"
    }

    fun parse(bytes: ByteArray): Info? {
        if (bytes.size >= 4 && bytes[0].toInt() and 0xff == 1) {
            return info(
                bytes[1].toInt() and 0xff,
                bytes[3].toInt() and 0xff,
            )
        }
        var index = 0
        while (index + 4 < bytes.size) {
            val startCodeLength = when {
                bytes[index] == 0.toByte() &&
                    bytes[index + 1] == 0.toByte() &&
                    bytes[index + 2] == 1.toByte() -> 3
                bytes[index] == 0.toByte() &&
                    bytes[index + 1] == 0.toByte() &&
                    bytes[index + 2] == 0.toByte() &&
                    bytes[index + 3] == 1.toByte() -> 4
                else -> 0
            }
            if (startCodeLength > 0) {
                val header = index + startCodeLength
                if (header + 3 < bytes.size &&
                    bytes[header].toInt() and 0x1f == 7
                ) {
                    return info(
                        bytes[header + 1].toInt() and 0xff,
                        bytes[header + 3].toInt() and 0xff,
                    )
                }
                index = header
            } else {
                index++
            }
        }
        return null
    }

    private fun info(profileIdc: Int, levelIdc: Int): Info? {
        if (profileIdc == 0 || levelIdc !in 10..62) return null
        return Info(profileIdc, levelIdc)
    }
}
