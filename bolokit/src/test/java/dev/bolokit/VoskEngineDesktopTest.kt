package dev.bolokit

import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Loads a real Vosk model on a computer and reports time and memory.
 * Runs only when -PmodelDir=/path/to/unpacked/model is given.
 */
class VoskEngineDesktopTest {
    private fun rssMb(): Long {
        val status = File("/proc/self/status")
        if (!status.exists()) return -1
        val line = status.readLines().firstOrNull { it.startsWith("VmRSS:") } ?: return -1
        return line.split(Regex("\\s+"))[1].toLong() / 1024
    }

    @Test fun loadsModelAndHandlesSilence() {
        val dir = System.getProperty("bolokit.modelDir")
        assumeTrue("set -PmodelDir to run", dir != null)
        org.vosk.LibVosk.setLogLevel(org.vosk.LogLevel.WARNINGS)
        val before = rssMb()
        val t0 = System.nanoTime()
        VoskEngine(File(dir!!)).use { engine ->
            val loadMs = (System.nanoTime() - t0) / 1_000_000
            val afterLoad = rssMb()
            // 10 seconds of near-silence, fed in 0.1 s blocks like the microphone loop does.
            val block = ShortArray(1600) { ((it * 7919) % 21 - 10).toShort() }
            val t1 = System.nanoTime()
            repeat(100) { engine.accept(block, block.size) }
            val text = engine.finish()
            val decodeMs = (System.nanoTime() - t1) / 1_000_000
            val peak = File("/proc/self/status").readLines().first { it.startsWith("VmHWM:") }
                .split(Regex("\\s+"))[1].toLong() / 1024
            println("RESULT model_load_ms=$loadMs rss_before_mb=$before rss_after_load_mb=$afterLoad " +
                "peak_rss_mb=$peak decode_10s_audio_ms=$decodeMs text='$text'")
            assertEquals("", text)
        }
    }
}
