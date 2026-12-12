package dev.bolokit

/**
 * A speech-to-text engine that turns raw audio into text, fully offline.
 *
 * Audio is always 16-bit signed PCM, mono, at [sampleRate] Hz.
 * Bolo Kit ships [VoskEngine]. Other engines (for example Shruti) can be
 * added later by implementing this interface, without changing app code.
 *
 * An engine is not thread-safe: feed it from one thread at a time.
 */
interface SpeechEngine : AutoCloseable {

    /** Sample rate the engine expects, in Hz. */
    val sampleRate: Int

    /**
     * Feed the next block of audio.
     * Returns `true` when the speaker paused and a full sentence is ready
     * in [takeResult].
     */
    fun accept(samples: ShortArray, count: Int = samples.size): Boolean

    /** Text heard so far in the current sentence. It may still change. */
    fun partial(): String

    /** The finished sentence after [accept] returned `true`. */
    fun takeResult(): String

    /** Flush the engine at the end of the audio and return the last words. */
    fun finish(): String

    /** Forget the current sentence and start fresh. */
    fun reset()
}
