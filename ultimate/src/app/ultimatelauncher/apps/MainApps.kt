package app.ultimatelauncher.apps

import android.content.Context
import android.os.Process
import com.android.launcher3.model.data.AppInfo

/** Finds the app of a package. Android counts use by package, but a package can have several entries in the app drawer. */
class MainApps(private val context: Context, apps: List<AppInfo>) {
    private val byPackage = apps.filter { it.user == Process.myUserHandle() }.groupBy { it.targetPackage }

    /** If there are several, it's the [preferred] one or the one that Android opens. */
    fun find(packageName: String, preferred: (List<AppInfo>) -> AppInfo? = { null }): AppInfo? {
        val apps = byPackage[packageName] ?: return null
        if (apps.size == 1) return apps.first()
        preferred(apps)?.let { return it }
        val main = context.packageManager.getLaunchIntentForPackage(packageName)?.component
        return apps.firstOrNull { it.componentName == main } ?: apps.first()
    }
}
