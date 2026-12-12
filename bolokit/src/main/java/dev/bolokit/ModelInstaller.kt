package dev.bolokit

import android.content.Context
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Puts a speech model where the engine can read it.
 *
 * Android cannot read a model straight out of the app package, so on first
 * run the zipped model is unpacked into the app's private storage. Later runs
 * find it there and skip the work. No internet is needed.
 */
object ModelInstaller {

    private const val DONE_MARKER = ".bolokit-installed"

    /**
     * Unpack a zipped model shipped in the app's `assets` folder, for example
     * `vosk-model-small-hi-0.22.zip`. Returns the model folder.
     * Call this off the main thread: the first run takes a few seconds.
     */
    @JvmStatic
    fun fromAssets(context: Context, assetZip: String): File {
        val target = File(context.filesDir, "bolokit/" + assetZip.removeSuffix(".zip"))
        return context.assets.open(assetZip).use { install(it, target) }
    }

    /**
     * Unpack a zipped model from any stream into [target] (plain JVM, testable).
     * If the zip holds a single top-level folder, its contents become [target].
     */
    @JvmStatic
    fun install(zip: InputStream, target: File): File {
        if (File(target, DONE_MARKER).exists()) return target
        target.deleteRecursively()
        val temp = File(target.parentFile, target.name + ".partial")
        temp.deleteRecursively()
        temp.mkdirs()
        val root = temp.canonicalFile
        ZipInputStream(zip.buffered()).use { zin ->
            while (true) {
                val entry = zin.nextEntry ?: break
                val out = File(temp, entry.name).canonicalFile
                // Refuse entries that try to escape the folder ("zip slip").
                if (!out.path.startsWith(root.path + File.separator)) {
                    throw IOException("Unsafe path in model zip: ${entry.name}")
                }
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    out.outputStream().use { zin.copyTo(it) }
                }
            }
        }
        val children = temp.listFiles().orEmpty()
        val source = if (children.size == 1 && children[0].isDirectory) children[0] else temp
        if (!source.renameTo(target)) {
            source.copyRecursively(target, overwrite = true)
        }
        temp.deleteRecursively()
        File(target, DONE_MARKER).writeText("ok")
        return target
    }
}
