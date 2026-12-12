package dev.bolokit

import org.vosk.Model
import org.vosk.Recognizer
import java.io.File

/**
 * Offline speech-to-text using Vosk (Apache 2.0).
 *
 * For Hindi use the small model "vosk-model-small-hi-0.22" (about 42 MB,
 * Apache 2.0). It understands everyday Hindi and gets roughly 1 word in 5
 * wrong on public test sets.
 *
 * Loading a model takes a second or two, so create the engine off the main
 * thread and reuse it. Call [close] when you are done to free its memory.
 */
class VoskEngine(
    modelDir: File,
    override val sampleRate: Int = 16000,
) : SpeechEngine {

    private val model: Model
    private val recognizer: Recognizer

    init {
        require(modelDir.isDirectory) { "Model folder not found: $modelDir" }
        model = Model(modelDir.absolutePath)
        recognizer = Recognizer(model, sampleRate.toFloat())
    }

    override fun accept(samples: ShortArray, count: Int): Boolean =
        recognizer.acceptWaveForm(samples, count)

    override fun partial(): String =
        VoskJson.field(recognizer.partialResult, "partial")

    override fun takeResult(): String =
        VoskJson.field(recognizer.result, "text")

    override fun finish(): String =
        VoskJson.field(recognizer.finalResult, "text")

    override fun reset() = recognizer.reset()

    override fun close() {
        recognizer.close()
        model.close()
    }
}
