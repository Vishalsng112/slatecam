package io.github.vishalsng112.slatecam.core.ai


class NoOpAiEngine : AiEngine {

    override val capabilities: AiCapabilities = AiCapabilities()

    @Volatile
    private var config: AiConfig = AiConfig()

    override fun configure(config: AiConfig) {
        this.config = config
    }

    fun currentConfig(): AiConfig = config

    override fun submit(frame: AiFrame) = Unit

    override fun setListener(listener: AiListener?) = Unit

    override fun reset() = Unit

    override fun close() = Unit
}
