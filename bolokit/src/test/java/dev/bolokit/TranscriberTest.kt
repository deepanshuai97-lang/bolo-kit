package dev.bolokit

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Uses a fake engine, so it checks the WAV reading without any model. */
class TranscriberTest {
    private fun wav(samples: ShortArray, rate: Int = 16000): ByteArray {
        val data = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        samples.forEach { data.putShort(it) }
        val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()).putInt(36 + samples.size * 2).put("WAVE".toByteArray())
        h.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(rate)
            .putInt(rate * 2).putShort(2).putShort(16)
        h.put("data".toByteArray()).putInt(samples.size * 2)
        return ByteArrayOutputStream().apply { write(h.array()); write(data.array()) }.toByteArray()
    }

    /** Says "शब्द" every 4000 loud samples and counts every sample it got. */
    private class FakeEngine : SpeechEngine {
        override val sampleRate = 16000
        var total = 0L
        var lastSample: Short = 0
        private var sinceSentence = 0
        override fun accept(samples: ShortArray, count: Int): Boolean {
            total += count
            lastSample = samples[count - 1]
            sinceSentence += count
            if (sinceSentence >= 8000) { sinceSentence = 0; return true }
            return false
        }
        override fun partial() = ""
        override fun takeResult() = "शब्द"
        override fun finish() = "अंत"
        override fun reset() { total = 0; sinceSentence = 0 }
        override fun close() {}
    }

    @Test fun readsEverySampleInOrder() {
        val samples = ShortArray(20001) { (it % 3000 - 1500).toShort() }
        val e = FakeEngine()
        val text = Transcriber.transcribeWav(e, wav(samples).inputStream())
        assertEquals(20001L, e.total)
        assertEquals(samples.last(), e.lastSample)
        assertEquals("शब्द शब्द अंत", text)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsWrongSampleRate() {
        Transcriber.transcribeWav(FakeEngine(), wav(ShortArray(10), rate = 8000).inputStream())
    }
}
