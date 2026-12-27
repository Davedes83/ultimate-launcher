package app.ultimatelauncher.apps

import android.content.pm.LauncherApps
import android.view.View
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.lock.AppLock
import com.android.launcher3.model.data.WorkspaceItemInfo
import com.android.launcher3.util.ComponentKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Opens an app, from [view] if there is one. With what the launcher knows about the app, so that a locked one stays locked. */
fun HomeActivity.openApp(key: ComponentKey, view: View? = null) {
    val apps = appsView.appsStore
    val app = apps.getApp(key) ?: apps.apps.firstOrNull { it.targetPackage == key.componentName.packageName && it.user == key.user }
    if (app != null) {
        startActivitySafely(view, app.intent, app)
    } else {
        // For example while the list of apps is still empty
        AppLock.runUnlocked(this, key.componentName.packageName, key.user) {
            getSystemService(LauncherApps::class.java).startMainActivity(key.componentName, key.user, null, null)
        }
    }
}

/** Opens something from the menu of an [app]. An app can remove its shortcuts, and then the app itself opens. */
suspend fun HomeActivity.openShortcut(app: ComponentKey, id: String, view: View? = null) {
    val shortcut = withContext(Dispatchers.IO) {
        AppShortcuts.find(this@openShortcut, app, id)?.takeIf { it.isEnabled }?.let { WorkspaceItemInfo(it, this@openShortcut) }
    }
    if (shortcut != null) startActivitySafely(view, shortcut.intent, shortcut) else openApp(app, view)
}
