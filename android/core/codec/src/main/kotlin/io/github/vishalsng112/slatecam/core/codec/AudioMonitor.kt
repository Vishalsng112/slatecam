package io.github.vishalsng112.slatecam.core.codec

import android.content.Context
import android.media.AudioRecord


class AudioMonitor(private val context: Context) {

    @Volatile
    private var running = false

    @Volatile
    private var gainDb = 0f

    @Volatile
    private var inputKey: String = AudioInputs.DEFAULT_KEY

    private var record: AudioRecord? = null
    private var thread: Thread? = null

    @Volatile
    var sourceLabel: String? = null
        private set

    @Volatile
    var format: AudioCaptureFormat? = null
        private set

    @Volatile
    var onLevel: ((AudioLevel) -> Unit)? = null

    @Volatile
    var onFailure: ((String) -> Unit)? = null

    val isRunning: Boolean get() = running

    fun start(inputKey: String?, gainDb: Float) {
        stop()
        if (!AudioInputs.hasPermission(context)) {
            onFailure?.invoke("microphone permission is not granted")
            return
        }
        this.inputKey = inputKey ?: AudioInputs.DEFAULT_KEY
        this.gainDb = gainDb

        val capture = AudioInputs.openCapture(context, this.inputKey)
        if (capture == null) {
            onFailure?.invoke("no usable audio input")
            return
        }
        val record = capture.record
        runCatching { record.startRecording() }
            .onFailure {
                runCatching { record.release() }
                onFailure?.invoke("audio input failed to start: ${it.message}")
                return
            }

        sourceLabel = capture.source
        format = capture.format
        this.record = record
        running = true
        thread = Thread(::loop, "slatecam-audio-monitor").apply { start() }
    }

    fun setGain(gainDb: Float) {
        this.gainDb = gainDb
    }

    fun stop() {
        running = false
        runCatching { record?.stop() }
        runCatching { thread?.join(750) }
        runCatching { record?.release() }
        record = null
        thread = null
        sourceLabel = null
        format = null
    }

    private fun loop() {
        val input = record ?: return
        val buffer = ByteArray(4096)
        try {
            while (running) {
                val read = input.read(buffer, 0, buffer.size)
                if (read < 0) {
                    onFailure?.invoke("audio input read failed ($read)")
                    break
                }
                if (read == 0) continue
                val level = AudioMeter.process(
                    buffer,
                    read,
                    format?.channels ?: AudioSpec.CHANNELS,
                    gainDb,
                )
                onLevel?.invoke(level)
            }
        } catch (t: Throwable) {
            if (running) onFailure?.invoke("audio monitor: ${t.message}")
        }
    }
}
