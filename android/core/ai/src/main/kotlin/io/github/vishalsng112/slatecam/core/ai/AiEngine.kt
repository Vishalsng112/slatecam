package io.github.vishalsng112.slatecam.core.ai


enum class AiFeature {
    SUBJECT_TRACKING,
    FOCUS_ASSIST,
}

data class AiCapabilities(
    val available: Boolean = false,
    val features: Set<AiFeature> = emptySet(),
    val backend: String = "none",
)


data class AiConfig(
    val enabled: Boolean = false,
    val features: Set<AiFeature> = setOf(AiFeature.SUBJECT_TRACKING, AiFeature.FOCUS_ASSIST),
    val maxFramesPerSecond: Int = DEFAULT_MAX_FPS,
) {
    init {
        require(maxFramesPerSecond > 0) { "maxFramesPerSecond must be positive" }
    }

    companion object {
        const val DEFAULT_MAX_FPS: Int = 10
    }
}

enum class AiTextureTarget {
    EXTERNAL_OES,
    TEXTURE_2D,
}


data class AiFrame(
    val textureId: Int,
    val textureTarget: AiTextureTarget = AiTextureTarget.EXTERNAL_OES,
    val width: Int,
    val height: Int,
    val timestampNs: Long,
    val rotationDegrees: Int = 0,
) {
    init {
        require(width > 0 && height > 0) { "frame dimensions must be positive" }
        require(rotationDegrees in setOf(0, 90, 180, 270)) {
            "rotationDegrees must be 0, 90, 180 or 270"
        }
    }
}

data class NormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    init {
        require(left in 0f..1f && right in 0f..1f && top in 0f..1f && bottom in 0f..1f) {
            "normalised rect coordinates must be in 0..1"
        }
        require(left < right && top < bottom) { "rect must have positive area" }
    }
}

data class SubjectTrack(
    val id: Int,
    val label: String,
    val confidence: Float,
    val bounds: NormalizedRect,
) {
    init {
        require(confidence in 0f..1f) { "confidence must be in 0..1" }
    }
}


data class FocusSuggestion(
    val diopters: Float,
    val confidence: Float,
    val subjectId: Int? = null,
) {
    init {
        require(diopters >= 0f) { "dioptres must not be negative" }
        require(confidence in 0f..1f) { "confidence must be in 0..1" }
    }
}

data class AiFrameResult(
    val timestampNs: Long,
    val subjects: List<SubjectTrack> = emptyList(),
    val focusSuggestion: FocusSuggestion? = null,
    val processingLatencyMs: Long? = null,
)

fun interface AiListener {
    fun onResult(result: AiFrameResult)
}


interface AiEngine : AutoCloseable {
    val capabilities: AiCapabilities

    fun configure(config: AiConfig)

    fun submit(frame: AiFrame)

    fun setListener(listener: AiListener?)

    fun reset()
}
