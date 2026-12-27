package app.ultimatelauncher.appcare

import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.os.Process
import android.text.format.DateUtils
import android.util.Log
import androidx.annotation.WorkerThread
import androidx.core.graphics.drawable.toBitmap

/** An app that the user installed, with its size and when it was last opened. */
class InstalledApp(
    val packageName: String,
    val label: String,
    val icon: Bitmap,
    /** The app itself with its data. */
    val sizeBytes: Long,
    /** 0 if Android doesn't remember that it was ever opened. */
    val lastUsed: Long,
    val installed: Long,
) {
    /** A new app isn't unused only because it wasn't opened yet. */
    val unusedSince get() = maxOf(lastUsed, installed)

    fun isUnused(now: Long) = now - unusedSince > UNUSED_MS

    companion object {
        const val UNUSED_DAYS = 60
        private const val UNUSED_MS = UNUSED_DAYS * DateUtils.DAY_IN_MILLIS
    }
}

object AppJanitor {

    private const val TAG = "AppJanitor"

    /** Android keeps yearly totals for two years. */
    private const val HISTORY_MS = 2 * 365 * DateUtils.DAY_IN_MILLIS
    private const val ICON_SIZE_PX = 128

    /** The apps with an icon that the user can uninstall. This needs usage access. */
    @WorkerThread
    fun getApps(context: Context): List<InstalledApp> {
        val packageManager = context.packageManager
        val storage = context.getSystemService(StorageStatsManager::class.java)
        val now = System.currentTimeMillis()
        val usage = context.getSystemService(UsageStatsManager::class.java).queryAndAggregateUsageStats(now - HISTORY_MS, now)
        val user = Process.myUserHandle()

        return context.getSystemService(LauncherApps::class.java).getActivityList(null, user)
            .distinctBy { it.applicationInfo.packageName }
            .filter { it.applicationInfo.packageName != context.packageName }
            .filter { it.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
            .mapNotNull { activity ->
                val app = activity.applicationInfo
                try {
                    val size = storage.queryStatsForPackage(app.storageUuid, app.packageName, user)
                    InstalledApp(
                        packageName = app.packageName,
                        label = app.loadLabel(packageManager).toString(),
                        icon = app.loadIcon(packageManager).toBitmap(ICON_SIZE_PX, ICON_SIZE_PX),
                        // The data includes the cache
                        sizeBytes = size.appBytes + size.dataBytes,
                        lastUsed = usage[app.packageName]?.lastTimeUsed ?: 0L,
                        installed = activity.firstInstallTime,
                    )
                } catch (e: Exception) {
                    // It was removed in the meantime, or it's on a card that isn't there
                    Log.w(TAG, "Couldn't read ${app.packageName}", e)
                    null
                }
            }
    }
}
