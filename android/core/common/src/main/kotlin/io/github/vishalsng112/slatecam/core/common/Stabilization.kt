package io.github.vishalsng112.slatecam.core.common


enum class StabilizationMode(val wireValue: String, val label: String) {
    OFF("off", "Off"),
    OIS("ois", "OIS"),
    EIS("eis", "EIS"),
    GYRO("gyro", "Gyro"),
    ;

    companion object {
        fun fromWire(value: String?): StabilizationMode =
            entries.firstOrNull { it.wireValue == value } ?: OFF

        fun available(ois: Boolean, eis: Boolean, gyro: Boolean = false): List<String> =
            buildList {
                add(OFF.wireValue)
                if (ois) add(OIS.wireValue)
                if (eis) add(EIS.wireValue)
                if (gyro) add(GYRO.wireValue)
            }
    }
}
