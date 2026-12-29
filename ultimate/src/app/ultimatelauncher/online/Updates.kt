package app.ultimatelauncher.online

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.WorkerThread
import androidx.core.net.toUri
import app.ultimatelauncher.Edition
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.BuildConfig
import com.android.launcher3.R
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Tells the user when there is a new version on GitHub. It only opens the page, and downloads or installs nothing itself.
 *
 * Google Play doesn't allow apps to get updates from anywhere else, so all of this is off if the launcher came from there.
 */
object Updates {
    const val PAGE = "https://github.com/Davedes83/ultimate-launcher/releases/latest"
    private const val NEWEST = "https://api.github.com/repos/Davedes83/ultimate-launcher/releases/latest"
    private const val PLAY_STORE = "com.android.vending"
    private const val JOB = 1032
    private const val CHANNEL = "updates"
    private const val NOTIFICATION = 7102

    /** Like "1.0.2", without the commit. */
    private val installed = BuildConfig.VERSION_DISPLAY_NAME.substringBefore(' ')

    fun isPossible(context: Context): Boolean {
        if (Edition.isPlay) return false
        val packages = context.packageManager
        val source = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            packages.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            packages.getInstallerPackageName(context.packageName)
        }
        return source != PLAY_STORE
    }

    /** Makes Android do what the settings say. */
    fun update(context: Context) {
        if (getAvailable(context) == null) context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION)
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        if (!UltimateSettings.get(context).checkForUpdates.value || !Online.isOn(context) || !isPossible(context)) return scheduler.cancel(JOB)
        // Starting again would also start the time again
        if (scheduler.getPendingJob(JOB) != null) return
        val service = ComponentName(context, UpdateService::class.java)
        val job = JobInfo.Builder(JOB, service).setPeriodic(TimeUnit.DAYS.toMillis(1)).setPersisted(true).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
        scheduler.schedule(job.build())
    }

    /** The newer version that the last check found, or null if this is the newest one. */
    fun getAvailable(context: Context): String? = UltimateSettings.get(context).newestVersion.value.takeIf { isNewer(it, installed) }

    /** Asks GitHub. Returns false if there was no answer. */
    suspend fun check(context: Context): Boolean {
        val newest = Online.findNewestVersion(context) ?: return false
        UltimateSettings.get(context).newestVersion.set(newest)
        return true
    }

    /** Only once for each version. */
    internal fun notifyOnce(context: Context) {
        val settings = UltimateSettings.get(context)
        val version = getAvailable(context) ?: return
        if (settings.announcedVersion.value == version) return
        settings.announcedVersion.set(version)
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.updates_label), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context, 0, Intent(Intent.ACTION_VIEW, PAGE.toUri()), PendingIntent.FLAG_IMMUTABLE)
        manager.notify(
            NOTIFICATION,
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_home_monochrome)
                .setContentTitle(context.getString(R.string.updates_ready, version))
                .setContentText(context.getString(R.string.updates_ready_description))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }

    @WorkerThread
    internal fun load(context: Context): String = JSONObject(Http.get(context, NEWEST)).getString("tag_name").removePrefix("v")

    internal fun isNewer(version: String, than: String): Boolean {
        val new = parse(version) ?: return false
        val old = parse(than) ?: return false
        for (i in 0 until maxOf(new.size, old.size)) {
            val difference = new.getOrElse(i) { 0 } - old.getOrElse(i) { 0 }
            if (difference != 0) return difference > 0
        }
        return false
    }

    /** Null if it isn't a version like 1.2.3. */
    private fun parse(version: String): List<Int>? = version.split('.').map { it.toIntOrNull() ?: return null }
}

/** Android starts this once a day. */
class UpdateService : JobService() {
    private val scope = MainScope()

    override fun onStartJob(params: JobParameters): Boolean {
        scope.launch {
            if (Updates.check(applicationContext)) Updates.notifyOnce(applicationContext)
            jobFinished(params, false)
        }
        return true
    }

    /** True starts it again later. */
    override fun onStopJob(params: JobParameters): Boolean {
        scope.cancel()
        return true
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
