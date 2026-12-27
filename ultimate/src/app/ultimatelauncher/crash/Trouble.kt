package app.ultimatelauncher.crash

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.annotation.WorkerThread
import androidx.core.content.edit
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.themes.Look
import com.android.launcher3.BuildConfig
import com.android.launcher3.R
import com.android.launcher3.Utilities
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.concurrent.Executors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Remembers what happened around a change of the theme, and where the launcher was when it didn't respond. A freeze leaves
 * nothing else behind. The notes stay on the phone until the user shares them.
 */
object Trouble {
    private const val TAG = "Trouble"

    /** In bytes. Older notes go away. */
    private const val MOST = 64 * 1024L

    /** How long the launcher is watched after something that needs much work. It would use the battery all the time. */
    private const val WATCH = 60_000L
    private const val STEP = 500L

    /** Android itself asks the user after five seconds. */
    private const val FREEZE = 2_500L
    private const val FRAMES = 40
    private const val EXITS = 6
    private const val TRACE_LINES = 70
    private const val TOLD = "last_stop_told"

    private val writer = Executors.newSingleThreadExecutor { Thread(it, TAG).apply { priority = Thread.MIN_PRIORITY } }
    private val main = Handler(Looper.getMainLooper())
    private var file: File? = null

    @Volatile
    private var watchedUntil = 0L

    @Volatile
    private var answered = 0L
    private var isWatching = false

    private fun getFile(context: Context) = File(context.cacheDir, "logs/trouble.txt")

    private fun getPreferences(context: Context) = context.getSharedPreferences("trouble", Context.MODE_PRIVATE)

    /** Only call this once in each process. */
    fun install(context: Context) {
        file = getFile(context)
        if (Utilities.ATLEAST_R) writer.execute { tellAboutFreeze(context) }
    }

    fun note(text: String) {
        val time = now()
        writer.execute {
            val file = file ?: return@execute
            try {
                file.parentFile?.mkdirs()
                if (file.length() > MOST) file.writeText(file.readText().takeLast((MOST / 2).toInt()).substringAfter('\n'))
                file.appendText("$time $text\n")
            } catch (e: IOException) {
                Log.w(TAG, "Can't write the note", e)
            }
        }
    }

    /** Notes who wants the home screen to start again. */
    fun noteRequest() = note("start again because of " + Throwable().stackTrace.drop(3).take(7).joinToString(" < ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" })

    private fun now() = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS).toString()

    // Freezes

    /** Notes where the main thread is if it doesn't respond during the next minute. */
    fun watch() {
        answered = SystemClock.uptimeMillis()
        watchedUntil = answered + WATCH
        synchronized(this) {
            if (isWatching) return
            isWatching = true
        }
        Thread(::keepWatching, "$TAG watch").start()
    }

    private fun keepWatching() {
        var noted = 0L
        while (true) {
            main.post { answered = SystemClock.uptimeMillis() }
            Thread.sleep(STEP)
            val now = SystemClock.uptimeMillis()
            val last = answered
            if (now - last > FREEZE && noted != last) {
                noted = last
                note("doesn't respond at\n" + Looper.getMainLooper().thread.stackTrace.take(FRAMES).joinToString("\n") { "    $it" })
            } else if (noted != 0L && now - last < STEP * 2) {
                note("responds again after ${now - noted} ms")
                noted = 0
            }
            // It keeps watching a freeze until the end
            if (now > watchedUntil && noted == 0L) {
                synchronized(this) { isWatching = false }
                return
            }
        }
    }

    // What Android knows

    /** After a crash there's already another report. */
    @RequiresApi(30)
    @WorkerThread
    private fun tellAboutFreeze(context: Context) {
        val last = findExits(context).firstOrNull() ?: return
        val preferences = getPreferences(context)
        if (last.reason != ApplicationExitInfo.REASON_ANR || last.timestamp <= preferences.getLong(TOLD, 0)) return
        preferences.edit { putLong(TOLD, last.timestamp) }
        try {
            CrashReports.notify(context, write(context), context.getString(R.string.trouble_title))
        } catch (e: IOException) {
            Log.w(TAG, "Can't write the report", e)
        }
    }

    @RequiresApi(30)
    private fun findExits(context: Context): List<ApplicationExitInfo> = try {
        context.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(null, 0, EXITS)
    } catch (e: RuntimeException) {
        Log.w(TAG, "Android doesn't tell why the launcher stopped", e)
        emptyList()
    }

    @RequiresApi(30)
    private fun describe(exit: ApplicationExitInfo): String {
        val time = LocalDateTime.ofInstant(Instant.ofEpochMilli(exit.timestamp), ZoneId.systemDefault()).truncatedTo(ChronoUnit.SECONDS)
        val trace = if (exit.reason == ApplicationExitInfo.REASON_ANR) readMainThread(exit) else ""
        return "$time reason ${exit.reason}.${exit.status}, importance ${exit.importance}, ${exit.pss / 1024} MB: ${exit.description}\n$trace"
    }

    /** The other threads would make the report very long. */
    @RequiresApi(30)
    private fun readMainThread(exit: ApplicationExitInfo): String = try {
        exit.traceInputStream?.bufferedReader()?.useLines { lines ->
            lines.dropWhile { !it.startsWith("\"main\"") }.takeWhile { it.isNotBlank() }.take(TRACE_LINES).joinToString("") { "$it\n" }
        }.orEmpty()
    } catch (e: IOException) {
        Log.w(TAG, "Can't read the trace", e)
        ""
    }

    // The report

    /** Lets the user choose an app to send everything with. */
    suspend fun createShareIntent(context: Context): Intent = withContext(Dispatchers.IO) { CrashReports.createShareIntent(context, write(context), context.getString(R.string.trouble_share)) }

    @WorkerThread
    private fun write(context: Context): File {
        val report = File(context.cacheDir, "logs/problems.txt")
        report.parentFile?.mkdirs()
        report.writeText(
            buildString {
                appendLine(CrashReports.describePhone())
                appendLine()
                appendLine("Look: ${Look.now(UltimateSettings.get(context)).toText()}")
                appendLine()
                appendLine("Last stops of ${BuildConfig.APPLICATION_ID}:")
                if (Utilities.ATLEAST_R) findExits(context).forEach { appendLine(describe(it)) }
                appendLine()
                appendLine("Notes:")
                append(getFile(context).takeIf { it.exists() }?.readText().orEmpty())
            },
        )
        return report
    }
}
