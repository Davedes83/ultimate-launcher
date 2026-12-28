package app.ultimatelauncher.online

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/** Keeps the last answers, so the launcher isn't online more often than needed. */
object AnswerCache {

    private fun getFile(context: Context, name: String) = File(context.cacheDir, "online/$name.json")

    /** Null if there is no answer, or if it's older than [maxAge] milliseconds. */
    fun get(context: Context, name: String, maxAge: Long): String? {
        val file = getFile(context, name)
        val age = System.currentTimeMillis() - file.lastModified()
        // A negative age is a changed clock
        if (age !in 0..maxAge) return null
        return try {
            AtomicFile(file).readFully().decodeToString()
        } catch (_: FileNotFoundException) {
            null
        } catch (_: IOException) {
            null
        }
    }

    fun getTime(context: Context, name: String): Long = getFile(context, name).lastModified()

    fun put(context: Context, name: String, answer: String) {
        val file = getFile(context, name)
        file.parentFile?.mkdirs()
        val atomic = AtomicFile(file)
        val stream = try {
            atomic.startWrite()
        } catch (_: IOException) {
            // No space is left. It works without the cache too
            return
        }
        try {
            stream.write(answer.encodeToByteArray())
            atomic.finishWrite(stream)
        } catch (_: IOException) {
            atomic.failWrite(stream)
        }
    }
}
