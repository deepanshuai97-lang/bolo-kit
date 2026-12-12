package dev.bolokit

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.os.Process

/**
 * Listens to the microphone and turns Hindi speech into text, offline.
 *
 * The app must hold the RECORD_AUDIO permission before calling [start].
 * All callbacks arrive on the main thread.
 *
 * ```
 * val engine = VoskEngine(ModelInstaller.fromAssets(context, "vosk-model-small-hi-0.22.zip"))
 * val listener = HindiListener(context, engine)
 * listener.start(object : HindiListener.Callback {
 *     override fun onPartial(text: String) { liveView.text = text }
 *     override fun onSentence(text: String) { chatView.append(text) }
 * })
 * ```
 */
class HindiListener(
    context: Context,
    private val engine: SpeechEngine,
) {

    interface Callback {
        /** Words heard so far. They may still change. */
        fun onPartial(text: String) {}

        /** A finished sentence, sent each time the speaker pauses. */
        fun onSentence(text: String)

        /** Listening stopped, either because [stop] was called or after [error]. */
        fun onStopped() {}

        /** Something went wrong, for example the microphone is busy. */
        fun onError(error: Exception) {}
    }

    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    @Volatile
    private var running = false
    private var thread: Thread? = null

    val isListening: Boolean get() = running

    /** Start listening. Does nothing if already listening. */
    fun start(callback: Callback) {
        if (running) return
        if (appContext.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            main.post { callback.onError(SecurityException("RECORD_AUDIO permission is not granted")) }
            return
        }
        running = true
        thread = Thread({ loop(callback) }, "bolokit-listener").apply { start() }
    }

    /** Stop listening. The last words arrive in [Callback.onSentence] before [Callback.onStopped]. */
    fun stop() {
        running = false
    }

    /**
     * Wait until the listening thread has finished. Call this (off the main
     * thread) before closing the engine, so no audio is fed to a closed engine.
     */
    fun awaitStopped(timeoutMs: Long = 2000) {
        thread?.join(timeoutMs)
    }

    @SuppressLint("MissingPermission") // Checked in start().
    private fun loop(callback: Callback) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val rate = engine.sampleRate
        val minBuf = AudioRecord.getMinBufferSize(
            rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
        )
        // About 0.1 s of audio per read keeps the text feeling live without using much CPU.
        val block = rate / 10
        var record: AudioRecord? = null
        try {
            if (minBuf <= 0) throw IllegalStateException("This phone cannot record at $rate Hz")
            record = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                rate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf, block * 2 * 2),
            )
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                throw IllegalStateException("Microphone is not available")
            }
            engine.reset()
            record.startRecording()
            val buf = ShortArray(block)
            var lastPartial = ""
            while (running) {
                val n = record.read(buf, 0, buf.size)
                if (n < 0) throw IllegalStateException("Microphone read failed ($n)")
                if (n == 0) continue
                if (engine.accept(buf, n)) {
                    val text = engine.takeResult()
                    lastPartial = ""
                    if (text.isNotBlank()) main.post { callback.onSentence(text) }
                } else {
                    val p = engine.partial()
                    if (p != lastPartial) {
                        lastPartial = p
                        main.post { callback.onPartial(p) }
                    }
                }
            }
            val last = engine.finish()
            if (last.isNotBlank()) main.post { callback.onSentence(last) }
        } catch (e: Exception) {
            main.post { callback.onError(e) }
        } finally {
            running = false
            try { record?.stop() } catch (_: IllegalStateException) {}
            record?.release()
            main.post { callback.onStopped() }
        }
    }
}
