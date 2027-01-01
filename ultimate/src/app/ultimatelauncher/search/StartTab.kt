package app.ultimatelauncher.search

import android.content.Context
import android.os.Process
import androidx.annotation.StringRes
import androidx.annotation.WorkerThread
import app.ultimatelauncher.apps.LaunchCounts
import app.ultimatelauncher.apps.ShowableApps
import app.ultimatelauncher.drawer.DrawerSortKeys
import app.ultimatelauncher.drawer.DrawerSortOrder
import com.android.launcher3.R
import com.android.launcher3.model.data.AppInfo
import java.util.concurrent.TimeUnit

/** The apps that the search shows before anything is typed. It always opens with the first tab. */
enum class StartTab(@param:StringRes val label: Int) {
    RECENT(R.string.search_tab_recent) {
        override fun find(context: Context, allApps: List<AppInfo>, maxCount: Int) = RecentApps.find(context, allApps, maxCount)
    },
    MOST_USED(R.string.search_tab_most_used) {
        override fun find(context: Context, allApps: List<AppInfo>, maxCount: Int): List<AppInfo> {
            val usage = DrawerSortKeys.load(context, DrawerSortOrder.MOST_USED)
            return findOnePerPackage(context, allApps).filter { usage[it] > 0 }.sortedByDescending { usage[it] }.take(maxCount)
        }
    },

    /** Installed apps come before updated ones, because many apps can get an update in one night. */
    NEW(R.string.category_new) {
        override fun find(context: Context, allApps: List<AppInfo>, maxCount: Int): List<AppInfo> {
            val installed = DrawerSortKeys.load(context, DrawerSortOrder.LAST_INSTALLED)
            val updated = DrawerSortKeys.load(context, DrawerSortOrder.LAST_UPDATED)
            val start = System.currentTimeMillis() - NEW_MS
            val (new, old) = findOnePerPackage(context, allApps).partition { installed[it] > start }
            return (new.sortedByDescending { installed[it] } + old.sortedByDescending { updated[it] }).take(maxCount)
        }
    }, ;

    @WorkerThread
    abstract fun find(context: Context, allApps: List<AppInfo>, maxCount: Int): List<AppInfo>

    private companion object {
        val NEW_MS = TimeUnit.DAYS.toMillis(30)

        /** Android only knows the times for a whole package. Of several icons, also of the one for work, the one opened most counts. */
        fun findOnePerPackage(context: Context, allApps: List<AppInfo>): List<AppInfo> {
            val launches = LaunchCounts.getInstance(context).getEntries()
            return ShowableApps.find(context, allApps)
                .sortedWith(compareByDescending<AppInfo> { launches[it.toComponentKey().toString()]?.launchCount ?: 0 }.thenBy { it.user != Process.myUserHandle() })
                .distinctBy { it.targetPackage }
        }
    }
}
