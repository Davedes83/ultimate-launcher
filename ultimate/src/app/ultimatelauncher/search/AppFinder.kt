package app.ultimatelauncher.search

import android.content.Context
import androidx.annotation.WorkerThread
import app.ultimatelauncher.apps.LaunchCounts
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.ItemInfoWithIcon
import com.android.launcher3.pm.UserCache

/** Finds apps by their name and nicknames. */
class AppFinder(private val context: Context) {
    private val settings = UltimateSettings.get(context)
    private val userCache = UserCache.INSTANCE.get(context)

    private class Match(val app: AppInfo, val rating: Int, val launchCount: Int)

    /** The best ones come first, and of equally good ones those that are opened most. */
    @WorkerThread
    fun find(apps: List<AppInfo>, name: String): List<AppInfo> {
        val matcher = TextMatcher(name, allowsTypos = settings.enableFuzzySearch.value)
        val hiddenApps = HiddenApps(settings)
        val launches = LaunchCounts.getInstance(context).getEntries()
        val matches = apps.mapNotNull { app ->
            val names = listOf(app.title.toString()) + AppNicknames.get(context, app.toComponentKey())
            val rating = names.mapNotNull(matcher::rate).minOrNull() ?: return@mapNotNull null
            if (!hiddenApps.mayShow(app, name) || isInLockedSpace(app)) return@mapNotNull null
            Match(app, rating, launches[app.toComponentKey().toString()]?.launchCount ?: 0)
        }
        // A guess is only useful if nothing fits
        val certain = matches.filter { it.rating < TextMatcher.TYPO }.ifEmpty { matches }
        return certain.sortedWith(compareBy({ it.rating }, { -it.launchCount }, { it.app.title.toString() })).map { it.app }
    }

    private fun isInLockedSpace(app: AppInfo) = app.runtimeStatusFlags and ItemInfoWithIcon.FLAG_DISABLED_QUIET_USER != 0 && userCache.getUserInfo(app.user).isPrivate
}
