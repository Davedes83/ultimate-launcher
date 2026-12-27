package app.ultimatelauncher.apps

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.UserHandle
import android.util.Log
import androidx.annotation.WorkerThread
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.pm.UserCache
import com.android.launcher3.shortcuts.ShortcutKey
import com.android.launcher3.shortcuts.ShortcutRequest
import com.android.launcher3.util.ComponentKey

/** What is in the menus of apps, for example "New chat". Android only tells it to the home app. */
@WorkerThread
object AppShortcuts {

    fun findAll(context: Context, app: ComponentKey): List<ShortcutInfo> = query {
        ShortcutRequest(context, app.user).withContainer(app.componentName).query(ShortcutRequest.PUBLISHED).filter { it.isEnabled }
    }

    /** The apps that have any. */
    fun findApps(context: Context): Set<ComponentKey> = UserCache.INSTANCE.get(context).userProfiles.flatMap { user ->
        query { ShortcutRequest(context, user).query(ShortcutRequest.PUBLISHED).filter { it.isEnabled } }
            .mapNotNull { shortcut -> shortcut.activity?.let { ComponentKey(it, user) } }
    }.toSet()

    fun find(context: Context, app: ComponentKey, id: String): ShortcutInfo? = query {
        ShortcutRequest(context, app.user).forPackage(app.componentName.packageName, id).query(ShortcutRequest.ALL)
    }.firstOrNull()

    /** Makes the app keep the shortcut, for example one for a chat, which otherwise disappears after a while. */
    fun keep(context: Context, app: ComponentKey, id: String) {
        val packageName = app.componentName.packageName
        try {
            val kept = ShortcutRequest(context, app.user).forPackage(packageName).query(ShortcutRequest.PINNED).map { it.id }
            if (id !in kept) context.getSystemService(LauncherApps::class.java).pinShortcuts(packageName, kept + id, app.user)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Can't keep $id of $app", e)
        }
    }

    /** The ones that the settings use. The launcher lets go of all others that aren't on the home screen. */
    @JvmStatic
    fun getUsed(context: Context, user: UserHandle): List<ShortcutKey> = UltimateSettings.get(context).findUsedShortcuts()
        .filter { (app, _) -> app.user == user }
        .map { (app, id) -> ShortcutKey(app.componentName.packageName, user, id) }

    private fun query(block: () -> List<ShortcutInfo>): List<ShortcutInfo> = try {
        block()
    } catch (e: RuntimeException) {
        Log.w(TAG, "Android doesn't tell the shortcuts", e)
        emptyList()
    }

    private const val TAG = "AppShortcuts"
}
