package app.ultimatelauncher.suggestions

import android.content.Context
import android.util.Log
import androidx.annotation.WorkerThread
import java.io.File
import java.io.IOException
import kotlin.math.abs

/**
 * Which apps were opened when. It never leaves the phone, and isn't in backups. Only one thread at a time may use it.
 */
@WorkerThread
class LaunchHistory(context: Context) {
    private val file = File(context.noBackupFilesDir, FILE_NAME)

    /** The oldest one is the first. */
    private val launches by lazy { ArrayDeque(read()) }

    val all: List<Launch> get() = launches

    /** The newest one that comes from Android, or 0. */
    val lastFromAndroid get() = launches.lastOrNull { it.isFromAndroid }?.time ?: 0L

    fun add(launch: Launch) {
        launches += launch
        // Something else may have a time in the future if the clock was wrong
        if (launches.size > MAX + SPARE) return clean()
        try {
            file.appendText(launch.toLine() + "\n")
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save the launch", e)
        }
    }

    /** Adds what Android knows, without the launches that are here already. */
    fun merge(fromAndroid: List<Launch>) {
        val own = launches.filter { !it.isFromAndroid }.groupBy { it.app }
        val new = fromAndroid.filter { launch -> own[launch.app].orEmpty().none { abs(it.time - launch.time) < SAME_MS } }
        if (new.isEmpty()) return
        launches += new
        clean()
    }

    /** Android still knows what was opened before this, but that doesn't come back either. */
    fun forget() {
        launches.clear()
        launches += Launch(NOTHING, Moment(System.currentTimeMillis()))
        clean()
    }

    val wasForgotten get() = launches.firstOrNull()?.app == NOTHING

    private fun clean() {
        val now = System.currentTimeMillis()
        val kept = launches.filter { it.time in now - MAX_AGE_MS..now + SAME_MS }.sortedBy { it.time }.takeLast(MAX)
        launches.clear()
        launches += kept
        try {
            val new = File(file.path + ".new")
            new.writeText(kept.joinToString("") { it.toLine() + "\n" })
            new.renameTo(file)
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save the launches", e)
        }
    }

    private fun read(): List<Launch> = try {
        if (file.exists()) file.useLines { lines -> lines.mapNotNull(Launch::parse).toList() } else emptyList()
    } catch (e: IOException) {
        Log.w(TAG, "Couldn't read the launches", e)
        emptyList()
    }

    private companion object {
        const val TAG = "LaunchHistory"
        const val FILE_NAME = "launches"
        const val NOTHING = ""
        const val MAX = 3000

        /** So that the file isn't written again and again when it's full. */
        const val SPARE = 300
        const val MAX_AGE_MS = 60 * 24 * 60 * 60_000L

        /** An app is on the screen a moment after the tap. */
        const val SAME_MS = 10_000L
    }
}
