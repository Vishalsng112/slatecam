package io.github.vishalsng112.slatecam.core.common

/**
 * One stabilisation choice for the active lens.
 *
 * OIS and EIS are Camera2 requests. [GYRO] is reserved for the software gyro
 * engine and is only offered once an engine reports support; selecting it must
 * disable both HAL paths so they cannot fight the software warp.
 */
enum class StabilizationMode(val wireValue: String, val label: String) {
    OFF("off", "Off"),
    OIS("ois", "OIS"),
    EIS("eis", "EIS"),
    GYRO("gyro", "Gyro"),
    ;

    companion object {
        fun fromWire(value: String?): StabilizationMode =
            entries.firstOrNull { it.wireValue == value } ?: OFF

        /** Off plus the modes this lens can actually run. */
        fun available(ois: Boolean, eis: Boolean, gyro: Boolean = false): List<String> =
            buildList {
                add(OFF.wireValue)
                if (ois) add(OIS.wireValue)
                if (eis) add(EIS.wireValue)
                if (gyro) add(GYRO.wireValue)
            }
    }
}
