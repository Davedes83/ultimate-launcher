package app.ultimatelauncher.apps

import android.content.Context
import app.ultimatelauncher.search.HiddenApps
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.ItemInfoWithIcon
import com.android.launcher3.pm.UserCache

/** The apps that may be shown without a question for them: not the hidden ones, and none in a private or paused space. */
object ShowableApps {
    fun find(context: Context, apps: List<AppInfo>): List<AppInfo> {
        val hiddenApps = HiddenApps(UltimateSettings.get(context))
        val userCache = UserCache.INSTANCE.get(context)
        return apps.asSequence()
            .filter { hiddenApps.mayShow(it, "") }
            .filter { it.targetPackage != null && it.targetPackage != context.packageName }
            .filter { it.runtimeStatusFlags and ItemInfoWithIcon.FLAG_DISABLED_QUIET_USER == 0 }
            .filterNot { userCache.getUserInfo(it.user).isPrivate }
            .toList()
    }
}
