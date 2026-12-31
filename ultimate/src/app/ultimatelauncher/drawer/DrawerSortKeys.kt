package app.ultimatelauncher.drawer

import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.annotation.WorkerThread
import app.ultimatelauncher.apps.LaunchCounts
import app.ultimatelauncher.apps.UsageAccess
import com.android.launcher3.model.data.ItemInfo
import java.util.concurrent.TimeUnit

/**
 * The values that apps are sorted by, highest first. They are stored per app, or per package when
 * Android only knows them for the whole package.
 */
data class DrawerSortKeys(private val values: Map<String, Long> = emptyMap()) {

    operator fun get(app: ItemInfo): Long = app.componentKey?.let { values[it.toString()] }
        ?: app.targetPackage?.let { values[it] }
        ?: 0L

    companion object {
        private const val TAG = "DrawerSortKeys"
        private val USAGE_WINDOW_MS = TimeUnit.DAYS.toMillis(30)

        // The personal, work and search lists all ask for the same values at the same time.
        private const val CACHE_MS = 1000L
        private var cached: Triple<DrawerSortOrder, Long, DrawerSortKeys>? = null

        @WorkerThread
        @Synchronized
        fun load(context: Context, order: DrawerSortOrder): DrawerSortKeys {
            val now = SystemClock.elapsedRealtime()
            cached?.let { (cachedOrder, time, keys) ->
                if (cachedOrder == order && now - time < CACHE_MS) return keys
            }
            val values = try {
                when (order) {
                    DrawerSortOrder.NAME, DrawerSortOrder.NAME_REVERSED -> emptyMap()
                    DrawerSortOrder.MOST_USED -> loadUsage(context)
                    DrawerSortOrder.LAST_INSTALLED -> loadPackageTimes(context) { it.firstInstallTime }
                    DrawerSortOrder.LAST_UPDATED -> loadPackageTimes(context) { it.lastUpdateTime }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to load values for $order", e)
                emptyMap()
            }
            return DrawerSortKeys(values).also { cached = Triple(order, now, it) }
        }

        /** Time on screen over the last 30 days, or launches from here without usage access. */
        private fun loadUsage(context: Context): Map<String, Long> {
            val launchCounts = LaunchCounts.getInstance(context).getEntries()
                .mapValues { it.value.launchCount.toLong() }
            if (!UsageAccess.isGranted(context)) return launchCounts

            val usageStatsManager = context.getSystemService(UsageStatsManager::class.java)
                ?: return launchCounts
            val now = System.currentTimeMillis()
            return usageStatsManager.queryAndAggregateUsageStats(now - USAGE_WINDOW_MS, now)
                // The home screen itself would always come first.
                .filterKeys { it != context.packageName }
                .mapValues { TimeUnit.MILLISECONDS.toMinutes(it.value.totalTimeInForeground) }
        }

        private fun loadPackageTimes(
            context: Context,
            getTime: (android.content.pm.PackageInfo) -> Long,
        ): Map<String, Long> = context.packageManager.getInstalledPackages(0)
            .associate { it.packageName to getTime(it) }
    }
}
