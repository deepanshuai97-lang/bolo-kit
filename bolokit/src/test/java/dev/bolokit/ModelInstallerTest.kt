package dev.bolokit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ModelInstallerTest {
    private fun zip(vararg files: Pair<String, String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { z ->
            for ((name, body) in files) {
                z.putNextEntry(ZipEntry(name))
                z.write(body.toByteArray())
                z.closeEntry()
            }
        }
        return bytes.toByteArray()
    }

    private fun tempDir() = Files.createTempDirectory("bolokit").toFile()

    @Test fun unpacksSingleTopFolder() {
        val target = File(tempDir(), "model")
        ModelInstaller.install(zip("vosk-model/am/final.mdl" to "x", "vosk-model/conf/mfcc.conf" to "y").inputStream(), target)
        assertEquals("x", File(target, "am/final.mdl").readText())
        assertEquals("y", File(target, "conf/mfcc.conf").readText())
        assertFalse(File(target.parentFile, "model.partial").exists())
    }

    @Test fun secondRunSkipsWork() {
        val target = File(tempDir(), "model")
        ModelInstaller.install(zip("m/a.txt" to "first").inputStream(), target)
        ModelInstaller.install(zip("m/a.txt" to "second").inputStream(), target)
        assertEquals("first", File(target, "a.txt").readText())
    }

    @Test fun refusesZipSlip() {
        val base = tempDir()
        try {
            ModelInstaller.install(zip("../../evil.txt" to "bad").inputStream(), File(base, "model"))
            fail("expected an error")
        } catch (e: IOException) {
            assertTrue(e.message!!.contains("Unsafe"))
        }
        assertFalse(File(base.parentFile, "evil.txt").exists())
    }
}
