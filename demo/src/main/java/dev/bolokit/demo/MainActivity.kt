package dev.bolokit.demo

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Debug
import android.os.SystemClock
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import dev.bolokit.HindiListener
import dev.bolokit.HindiSpeaker
import dev.bolokit.ModelInstaller
import dev.bolokit.SpeechEngine
import dev.bolokit.VoskEngine
import java.io.FileNotFoundException
import java.util.concurrent.Executors

/**
 * A one-screen demo: tap to speak Hindi and see the words, type Hindi and hear it.
 * Uses plain Android views, with no extra libraries, to stay small on budget phones.
 */
class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var transcript: TextView
    private lateinit var partial: TextView
    private lateinit var listenButton: Button
    private lateinit var input: EditText

    private val worker = Executors.newSingleThreadExecutor()
    private var engine: SpeechEngine? = null
    private var listener: HindiListener? = null
    private lateinit var speaker: HindiSpeaker

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        status = findViewById(R.id.status)
        transcript = findViewById(R.id.transcript)
        partial = findViewById(R.id.partial)
        listenButton = findViewById(R.id.listen)
        input = findViewById(R.id.input)

        speaker = HindiSpeaker(this, object : HindiSpeaker.Listener {
            override fun onStatus(status: HindiSpeaker.Status) = showSpeakerStatus(status)
        })
        speaker.setSpeed(0.9f)

        listenButton.setOnClickListener { toggleListening() }
        findViewById<Button>(R.id.speak).setOnClickListener {
            when (speaker.status) {
                HindiSpeaker.Status.NEEDS_VOICE_DOWNLOAD -> speaker.openVoiceSettings(this)
                else -> speaker.speak(input.text.toString())
            }
        }

        loadModel()
    }

    private fun loadModel() {
        status.setText(R.string.loading_model)
        worker.execute {
            val start = SystemClock.elapsedRealtime()
            try {
                val dir = ModelInstaller.fromAssets(this, MODEL_ZIP)
                val e = VoskEngine(dir)
                val ms = SystemClock.elapsedRealtime() - start
                val mem = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
                // These lines are what the phone tests in the README read.
                Log.i(TAG, "model ready in $ms ms, app memory (PSS) ${mem.totalPss / 1024} MB")
                runOnUiThread {
                    if (isDestroyed) { e.close(); return@runOnUiThread }
                    engine = e
                    listener = HindiListener(this, e)
                    listenButton.isEnabled = true
                    status.setText(R.string.ready)
                }
            } catch (e: FileNotFoundException) {
                Log.e(TAG, "model missing", e)
                runOnUiThread { status.setText(R.string.model_missing) }
            } catch (e: Exception) {
                Log.e(TAG, "model failed", e)
                runOnUiThread { status.text = e.message ?: e.toString() }
            }
        }
    }

    private fun toggleListening() {
        val l = listener ?: return
        if (l.isListening) {
            l.stop()
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC)
            return
        }
        listenButton.setText(R.string.stop)
        status.setText(R.string.listening)
        l.start(object : HindiListener.Callback {
            override fun onPartial(text: String) {
                partial.text = text
            }

            override fun onSentence(text: String) {
                partial.text = ""
                transcript.append(if (transcript.text.isEmpty()) text else "\n$text")
            }

            override fun onStopped() {
                listenButton.setText(R.string.listen)
                status.setText(R.string.ready)
                val mem = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
                Log.i(TAG, "listening stopped, app memory (PSS) ${mem.totalPss / 1024} MB")
            }

            override fun onError(error: Exception) {
                status.text = error.message ?: error.toString()
            }
        })
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, results: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, results)
        if (requestCode != REQ_MIC) return
        if (results.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            toggleListening()
        } else {
            status.setText(R.string.need_mic)
        }
    }

    private fun showSpeakerStatus(s: HindiSpeaker.Status) {
        when (s) {
            HindiSpeaker.Status.NEEDS_VOICE_DOWNLOAD -> status.setText(R.string.voice_missing)
            HindiSpeaker.Status.NOT_SUPPORTED -> status.setText(R.string.voice_unsupported)
            else -> Unit
        }
    }

    override fun onStop() {
        super.onStop()
        listener?.stop()
        speaker.stop()
    }

    override fun onDestroy() {
        super.onDestroy()
        val l = listener
        l?.stop()
        speaker.shutdown()
        val e = engine
        engine = null
        // Wait for the listening thread to end before freeing the model.
        worker.execute {
            l?.awaitStopped()
            e?.close()
        }
        worker.shutdown()
    }

    companion object {
        private const val TAG = "BoloKit"
        private const val REQ_MIC = 1
        private const val MODEL_ZIP = "vosk-model-small-hi-0.22.zip"
    }
}
