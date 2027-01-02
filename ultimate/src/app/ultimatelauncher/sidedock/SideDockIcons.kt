package app.ultimatelauncher.sidedock

import android.content.Context
import android.graphics.drawable.Drawable
import app.ultimatelauncher.gestures.Action
import app.ultimatelauncher.gestures.OpenApp
import app.ultimatelauncher.gestures.OpenShortcut
import app.ultimatelauncher.gestures.PanelFolder
import app.ultimatelauncher.icons.CustomIcons
import app.ultimatelauncher.icons.IconPacks
import app.ultimatelauncher.icons.PackIcon
import app.ultimatelauncher.settings.SettingsFile
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.icons.BitmapInfo
import com.android.launcher3.icons.LauncherIcons
import com.android.launcher3.util.ComponentKey

/** The icons that the user chose for what is in the dynamic panel. Everywhere else, the apps keep theirs. */
object SideDockIcons {

    /** What an icon is saved for. A folder keeps it when its name or its apps change. */
    fun getKey(action: Action) = if (action is PanelFolder) "folder:${action.id}" else SettingsFile.JSON.encodeToString(action)

    operator fun get(context: Context, action: Action): PackIcon? = UltimateSettings.get(context).sideDockIcons.value[getKey(action)]

    fun find(context: Context, key: String): Action? = UltimateSettings.get(context).sideDockItems.value.firstOrNull { getKey(it) == key }

    fun getApp(action: Action): ComponentKey? = when (action) {
        is OpenApp -> action.app
        is OpenShortcut -> action.app
        else -> null
    }

    /** Null goes back to the usual icon. Those of things that aren't in the panel any more are forgotten. */
    fun set(context: Context, key: String, icon: PackIcon?) {
        val s = UltimateSettings.get(context)
        val used = s.sideDockItems.value.mapTo(mutableSetOf(), ::getKey)
        val kept = s.sideDockIcons.value.filterKeys { it in used && it != key }
        s.sideDockIcons.set(if (icon != null) kept + (key to icon) else kept)
        CustomIcons.INSTANCE.get(context).deleteUnusedPictures()
    }

    /** Has to be called on the thread of the model. Null if it has the usual icon, or the icon pack is gone. */
    fun load(context: Context, action: Action): BitmapInfo? {
        val icon = get(context, action) ?: return null
        val picture: Drawable = IconPacks.INSTANCE.get(context).load(icon, context.resources.displayMetrics.densityDpi) ?: return null
        return LauncherIcons.obtain(context).use { it.createBadgedIconBitmap(picture) }
    }
}
