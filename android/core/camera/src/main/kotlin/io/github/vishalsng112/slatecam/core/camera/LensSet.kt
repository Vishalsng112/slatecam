package io.github.vishalsng112.slatecam.core.camera


enum class LensSetMode(val wireValue: String, val label: String) {
    SINGLE("single", "Single lens"),
    SET("set", "Lens set"),
    ;

    companion object {
        const val MIN_LENSES = 2

        fun fromWire(value: String): LensSetMode = when (value.lowercase()) {
            SET.wireValue, "movie", "vlog" -> SET
            else -> SINGLE
        }
    }
}


data class LensSet(
    val mode: LensSetMode,
    val selectedIds: List<String>,
) {
    val valid: Boolean
        get() = mode == LensSetMode.SINGLE ||
            selectedIds.size >= LensSetMode.MIN_LENSES

    val count: Int get() = selectedIds.size

    fun canDeselect(id: String): Boolean =
        mode != LensSetMode.SET || id !in selectedIds ||
            selectedIds.size > LensSetMode.MIN_LENSES

    fun toggle(id: String, selected: Boolean): LensSet {
        if (selected) {
            if (id in selectedIds) return this
            return copy(selectedIds = selectedIds + id)
        }
        if (!canDeselect(id)) return this
        return copy(selectedIds = selectedIds - id)
    }

    companion object {
        fun resolve(
            requested: LensSetMode,
            selectedIds: List<String>,
        ): LensSetMode = if (
            requested == LensSetMode.SET &&
            selectedIds.size >= LensSetMode.MIN_LENSES
        ) {
            LensSetMode.SET
        } else {
            LensSetMode.SINGLE
        }
    }
}


object LensSetModes {
    fun common(
        cameras: List<Pair<CameraCapabilities, RecordingModeCatalog.TenBitVerifier>>,
        encoderVerifier: RecordingModeCatalog.EncoderVerifier = { _, _, _, _, _ -> null },
    ): List<RecordingMode> = RecordingModeCatalog.commonModes(cameras, encoderVerifier)
}
