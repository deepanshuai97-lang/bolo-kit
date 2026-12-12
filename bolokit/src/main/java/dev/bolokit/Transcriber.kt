package dev.bolokit

import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream

/**
 * Turns a recorded voice note (a WAV file) into text, offline.
 * Works the same on a phone and on a computer, which is how Bolo Kit is tested.
 */
object Transcriber {

    /** Transcribe a 16-bit mono WAV file. Sentences are joined with spaces. */
    fun transcribeWav(engine: SpeechEngine, wav: File): String =
        wav.inputStream().buffered().use { transcribeWav(engine, it) }

    fun transcribeWav(engine: SpeechEngine, input: InputStream): String {
        val header = WavHeader.read(input)
        require(header.channels == 1 && header.bitsPerSample == 16) {
            "Bolo Kit needs 16-bit mono audio, got ${header.channels} channel(s), ${header.bitsPerSample}-bit"
        }
        require(header.sampleRate == engine.sampleRate) {
            "Audio is ${header.sampleRate} Hz but the engine expects ${engine.sampleRate} Hz"
        }
        val sentences = mutableListOf<String>()
        val bytes = ByteArray(8000)
        val samples = ShortArray(4000)
        var left = header.dataSize
        engine.reset()
        while (left > 0) {
            val want = minOf(bytes.size.toLong(), left).toInt()
            val n = readFully(input, bytes, want)
            if (n <= 1) break
            val count = n / 2
            for (k in 0 until count) {
                val lo = bytes[2 * k].toInt() and 0xFF
                val hi = bytes[2 * k + 1].toInt()
                samples[k] = ((hi shl 8) or lo).toShort()
            }
            if (engine.accept(samples, count)) {
                engine.takeResult().takeIf { it.isNotBlank() }?.let(sentences::add)
            }
            left -= n
        }
        engine.finish().takeIf { it.isNotBlank() }?.let(sentences::add)
        return sentences.joinToString(" ")
    }

    private fun readFully(input: InputStream, buf: ByteArray, len: Int): Int {
        var total = 0
        while (total < len) {
            val r = input.read(buf, total, len - total)
            if (r < 0) break
            total += r
        }
        return total
    }
}

/** The parts of a WAV header that Bolo Kit needs. */
internal data class WavHeader(
    val channels: Int,
    val sampleRate: Int,
    val bitsPerSample: Int,
    val dataSize: Long,
) {
    companion object {
        fun read(input: InputStream): WavHeader {
            val d = DataInputStream(input)
            fun tag(): String = String(ByteArray(4).also { d.readFully(it) }, Charsets.US_ASCII)
            fun le32(): Long = Integer.reverseBytes(d.readInt()).toLong() and 0xFFFFFFFFL
            fun le16(): Int = java.lang.Short.reverseBytes(d.readShort()).toInt() and 0xFFFF

            require(tag() == "RIFF") { "Not a WAV file" }
            le32()
            require(tag() == "WAVE") { "Not a WAV file" }
            var channels = 0
            var rate = 0
            var bits = 0
            try {
                while (true) {
                    val id = tag()
                    val size = le32()
                    when (id) {
                        "fmt " -> {
                            val format = le16()
                            require(format == 1 || format == 0xFFFE) { "Only plain PCM WAV is supported" }
                            channels = le16()
                            rate = le32().toInt()
                            le32(); le16()
                            bits = le16()
                            d.skipBytes((size - 16).toInt())
                        }
                        "data" -> return WavHeader(channels, rate, bits, size)
                        else -> d.skipBytes((size + (size and 1)).toInt())
                    }
                }
            } catch (e: EOFException) {
                throw IllegalArgumentException("WAV file has no audio data", e)
            }
        }
    }
}
