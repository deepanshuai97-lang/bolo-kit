package dev.bolokit

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/**
 * Reads Hindi text aloud with the phone's own built-in voice.
 *
 * It costs nothing, adds nothing to the app size and works offline once the
 * phone's Hindi voice data is installed. Most Android phones sold in India
 * already have it; if not, [openVoiceSettings] takes the user to the screen
 * where they can download it for free.
 */
class HindiSpeaker(context: Context, private val listener: Listener? = null) {

    enum class Status {
        /** Still starting up. */
        LOADING,
        /** Ready to speak Hindi. */
        READY,
        /** The Hindi voice is not downloaded yet. See [openVoiceSettings]. */
        NEEDS_VOICE_DOWNLOAD,
        /** This phone has no text-to-speech engine or it does not support Hindi. */
        NOT_SUPPORTED,
    }

    interface Listener {
        fun onStatus(status: Status) {}
        fun onDone(utteranceId: String) {}
        fun onError(utteranceId: String) {}
    }

    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val ids = AtomicInteger()

    @Volatile
    var status: Status = Status.LOADING
        private set

    private val tts: TextToSpeech = TextToSpeech(appContext) { code ->
        val newStatus = if (code == TextToSpeech.SUCCESS) chooseHindi() else Status.NOT_SUPPORTED
        status = newStatus
        main.post { listener?.onStatus(newStatus) }
    }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String) {}
            override fun onDone(utteranceId: String) {
                main.post { listener?.onDone(utteranceId) }
            }
            @Deprecated("Deprecated in Android")
            override fun onError(utteranceId: String) {
                main.post { listener?.onError(utteranceId) }
            }
            override fun onError(utteranceId: String, errorCode: Int) {
                main.post { listener?.onError(utteranceId) }
            }
        })
    }

    private fun chooseHindi(): Status {
        return when (tts.setLanguage(HINDI)) {
            TextToSpeech.LANG_MISSING_DATA -> Status.NEEDS_VOICE_DOWNLOAD
            TextToSpeech.LANG_NOT_SUPPORTED -> Status.NOT_SUPPORTED
            else -> {
                // Prefer a voice that works without internet.
                tts.voices
                    ?.filter { it.locale.language == "hi" && !it.isNetworkConnectionRequired }
                    ?.minByOrNull { it.latency }
                    ?.let { tts.voice = it }
                Status.READY
            }
        }
    }

    /** Speaking speed: 1.0 is normal, 0.8 is a bit slower and easier to follow. */
    fun setSpeed(rate: Float) {
        tts.setSpeechRate(rate)
    }

    /** Voice pitch: 1.0 is normal. */
    fun setPitch(pitch: Float) {
        tts.setPitch(pitch)
    }

    /**
     * Read [text] aloud. With [queue] false, anything still being read is cut off.
     * Returns an id that comes back in [Listener.onDone], or null if not ready.
     */
    fun speak(text: String, queue: Boolean = false): String? {
        if (status != Status.READY || text.isBlank()) return null
        val id = "bolokit-" + ids.incrementAndGet()
        val mode = if (queue) TextToSpeech.QUEUE_ADD else TextToSpeech.QUEUE_FLUSH
        // Long text is split into chunks the engine accepts.
        val chunks = splitForTts(text, TextToSpeech.getMaxSpeechInputLength())
        chunks.forEachIndexed { i, chunk ->
            val chunkId = if (i == chunks.lastIndex) id else "$id-$i"
            tts.speak(chunk, if (i == 0) mode else TextToSpeech.QUEUE_ADD, Bundle(), chunkId)
        }
        return id
    }

    val isSpeaking: Boolean get() = tts.isSpeaking

    fun stop() {
        tts.stop()
    }

    /** Opens the phone's screen for downloading voice data. Returns false if the phone has none. */
    fun openVoiceSettings(context: Context): Boolean {
        val intent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
        if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }

    /** Free the voice engine. Call from onDestroy. */
    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }

    companion object {
        @JvmField
        val HINDI: Locale = Locale("hi", "IN")

        /** Split text at sentence marks (। ? ! .) so each piece fits the engine's limit. */
        @JvmStatic
        fun splitForTts(text: String, max: Int): List<String> {
            val limit = maxOf(1, max)
            if (text.length <= limit) return listOf(text)
            val out = mutableListOf<String>()
            val current = StringBuilder()
            for (piece in text.split(Regex("(?<=[।?!.\\n])"))) {
                if (current.length + piece.length > limit && current.isNotEmpty()) {
                    out += current.toString()
                    current.clear()
                }
                var p = piece
                while (p.length > limit) {
                    val cut = p.lastIndexOf(' ', limit).takeIf { it > 0 } ?: limit
                    out += p.substring(0, cut)
                    p = p.substring(cut).trimStart()
                }
                current.append(p)
            }
            if (current.isNotBlank()) out += current.toString()
            return out.map { it.trim() }.filter { it.isNotEmpty() }
        }
    }
}
