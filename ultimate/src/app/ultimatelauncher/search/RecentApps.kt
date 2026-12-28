package app.ultimatelauncher.search

import android.app.usage.UsageStatsManager
import android.content.Context
import android.util.Log
import androidx.annotation.WorkerThread
import app.ultimatelauncher.apps.LaunchCounts
import app.ultimatelauncher.apps.MainApps
import app.ultimatelauncher.apps.ShowableApps
import app.ultimatelauncher.apps.UsageAccess
import com.android.launcher3.model.data.AppInfo
import java.util.concurrent.TimeUnit

/**
 * Finds the apps used last, newest first.
 *
 * With usage access this covers every app, however it was opened. Without it, it covers the apps
 * that were opened from the launcher.
 */
object RecentApps {

    private const val TAG = "RecentApps"
    private val USAGE_WINDOW_MS = TimeUnit.DAYS.toMillis(7)

    @WorkerThread
    fun find(context: Context, allApps: List<AppInfo>, maxCount: Int): List<AppInfo> {
        val apps = ShowableApps.find(context, allApps)
        val launches = LaunchCounts.getInstance(context).getEntries()

        val lastUsed = HashMap<AppInfo, Long>()
        apps.forEach { app ->
            launches[app.toComponentKey().toString()]?.let { lastUsed[app] = it.lastLaunch }
        }

        if (UsageAccess.isGranted(context)) {
            val mainApps = MainApps(context, apps)
            getLastTimesUsed(context).forEach { (packageName, time) ->
                val app = mainApps.find(packageName) { several -> several.filter { it in lastUsed }.maxByOrNull(lastUsed::getValue) } ?: return@forEach
                lastUsed[app] = maxOf(time, lastUsed[app] ?: 0L)
            }
        }

        return lastUsed.entries
            .sortedByDescending { it.value }
            .take(maxCount)
            .map { it.key }
    }

    private fun getLastTimesUsed(context: Context): Map<String, Long> {
        val usageStatsManager = context.getSystemService(UsageStatsManager::class.java) ?: return emptyMap()
        val now = System.currentTimeMillis()
        return try {
            usageStatsManager.queryAndAggregateUsageStats(now - USAGE_WINDOW_MS, now)
                .mapValues { it.value.lastTimeUsed }
                .filterValues { it > 0L }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to query usage stats", e)
            emptyMap()
        }
    }
}
