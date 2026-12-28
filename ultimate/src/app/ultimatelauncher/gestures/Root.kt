package app.ultimatelauncher.gestures

import java.io.IOException
import java.util.concurrent.TimeUnit

/** For phones whose owner has unlocked everything. All of it takes a while, so never on the main thread. */
object Root {
    private const val ANSWER_TIME = 60L // Seconds. The first time, the user is asked

    private var isAllowed: Boolean? = null

    @Synchronized
    fun isAvailable() = isAllowed ?: run("id").also { isAllowed = it }

    /** Whether the [command] has worked. */
    @JvmStatic
    fun run(command: String): Boolean = try {
        val process = ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
        process.outputStream.close()
        (process.waitFor(ANSWER_TIME, TimeUnit.SECONDS) && process.exitValue() == 0).also { process.destroy() }
    } catch (_: IOException) {
        false // There's no "su" on this phone
    }
}
