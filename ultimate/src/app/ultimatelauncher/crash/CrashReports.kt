package app.ultimatelauncher.crash

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import com.android.launcher3.BuildConfig
import com.android.launcher3.R
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * Writes down why the launcher crashed, so the user can pass it on. The report stays on the phone until
 * the user shares it.
 */
object CrashReports {

    private const val TAG = "CrashReports"
    private const val CHANNEL = "crashes"
    private const val NOTIFICATION = 7101

    /** The channels of the launcher's first versions. */
    private val OLD_CHANNELS = listOf("${BuildConfig.APPLICATION_ID}.BugReport", "${BuildConfig.APPLICATION_ID}.status")

    private fun getFile(context: Context) = File(context.cacheDir, "logs/crash.txt")

    /** Only call this once in each process. */
    fun install(context: Context) {
        val next = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                write(context, thread, error)
                notify(context, getFile(context), context.getString(R.string.crash_title))
            } catch (e: Throwable) {
                Log.e(TAG, "Couldn't write the report", e)
            } finally {
                // Android stops the process here, otherwise the launcher would hang
                next?.uncaughtException(thread, error)
            }
        }
    }

    /** When the launcher crashed last, in milliseconds, or null if it didn't. */
    fun getLastCrash(context: Context): Long? = getFile(context).lastModified().takeIf { it > 0 }

    fun delete(context: Context) {
        getFile(context).delete()
        context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION)
    }

    /** Lets the user choose an app to send the report with. */
    fun createShareIntent(context: Context): Intent = createShareIntent(context, getFile(context), context.getString(R.string.crash_report_share))

    /** Also for other reports in the same folder. */
    internal fun createShareIntent(context: Context, file: File, title: String): Intent {
        val uri = FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        return Intent.createChooser(send, title)
    }

    private fun write(context: Context, thread: Thread, error: Throwable) {
        val file = getFile(context)
        if (file.parentFile?.isDirectory != true && file.parentFile?.mkdirs() != true) throw IOException("No folder for the report")
        file.writeText(
            buildString {
                appendLine(describePhone())
                appendLine("${LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS)}, thread ${thread.name}")
                appendLine()
                append(Log.getStackTraceString(error))
            },
        )
    }

    /** The version, the phone and its Android. */
    internal fun describePhone() = """
        Ultimate Launcher ${BuildConfig.VERSION_DISPLAY_NAME}
        Android ${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT}), ${Build.DISPLAY}
        ${Build.MANUFACTURER} ${Build.MODEL}
    """.trimIndent()

    /** Offers to share the report in the [file]. */
    internal fun notify(context: Context, file: File, title: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        OLD_CHANNELS.forEach(manager::deleteNotificationChannel)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.crash_channel), NotificationManager.IMPORTANCE_DEFAULT))
        val share = PendingIntent.getActivity(context, 0, createShareIntent(context, file, context.getString(R.string.crash_report_share)), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        manager.notify(
            NOTIFICATION,
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_home_monochrome)
                .setContentTitle(title)
                .setContentText(context.getString(R.string.crash_text))
                .setContentIntent(share)
                .setAutoCancel(true)
                .build(),
        )
    }
}
