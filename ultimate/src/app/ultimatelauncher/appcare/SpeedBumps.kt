package app.ultimatelauncher.appcare

import android.content.Context
import android.os.SystemClock
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.model.data.ItemInfo

/** Asks for a short pause before opening apps that the user wants to use less. */
object SpeedBumps {

    /** After opening an app, it doesn't ask again for a while. */
    private const val ALLOWED_MS = 5 * 60_000L

    private val allowedUntil = mutableMapOf<String, Long>()

    /** Shows the pause if [item] needs one. In that case [open] is called later, or never. */
    fun intercept(launcher: HomeActivity, item: ItemInfo?, open: () -> Unit): Boolean {
        val packageName = item?.getSlowPackage(launcher) ?: return false
        if (SystemClock.elapsedRealtime() < (allowedUntil[packageName] ?: 0L)) return false
        SpeedBumpSheet.show(launcher, packageName, item.user) {
            allowedUntil[packageName] = SystemClock.elapsedRealtime() + ALLOWED_MS
            open()
        }
        return true
    }

    private fun ItemInfo.getSlowPackage(context: Context): String? {
        val opensApp = itemType == Favorites.ITEM_TYPE_APPLICATION || itemType == Favorites.ITEM_TYPE_DEEP_SHORTCUT
        if (!opensApp) return null
        val packageName = targetPackage ?: return null
        return packageName.takeIf { it in UltimateSettings.get(context).slowApps.value }
    }
}
