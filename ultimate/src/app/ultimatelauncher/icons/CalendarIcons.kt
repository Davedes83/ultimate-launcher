package app.ultimatelauncher.icons

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageItemInfo
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import app.ultimatelauncher.settings.UltimateSettings
import java.util.Calendar

/**
 * Shows today's date on calendars that don't change their icon themselves. Some of them bring an icon for each day.
 * Others, such as the one from Samsung, only have a picture with a number that never changes.
 */
internal class CalendarIcons(private val context: Context) {
    private val packageManager = context.packageManager
    private val isOn get() = UltimateSettings.get(context).dayOnCalendars.value

    @Volatile
    private var found: Set<String>? = null

    /** The packages of all calendars. */
    val apps: Set<String> get() = if (isOn) found ?: findApps().also { found = it } else emptySet()

    fun forgetApps() {
        found = null
    }

    private fun findApps() = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR), 0)
        .mapTo(KNOWN_APPS.toMutableSet()) { it.activityInfo.packageName }

    /** Null if the icon has no day on it. [icon] is the one that never changes. */
    fun getToday(info: PackageItemInfo, app: ApplicationInfo, density: Int, icon: Drawable): Drawable? {
        if (app.packageName !in apps) return null
        return loadFromApp(info, app, density)
            // The logos of other apps can have a number in them
            ?: (icon as? AdaptiveIconDrawable)?.takeIf { app.packageName in KNOWN_APPS || app.flags and ApplicationInfo.FLAG_SYSTEM != 0 }?.let { DayPainter.paint(it, today) }
    }

    private fun loadFromApp(info: PackageItemInfo, app: ApplicationInfo, density: Int): Drawable? = try {
        val data = packageManager.getActivityInfo(ComponentName(app.packageName, info.name.orEmpty()), PackageManager.GET_META_DATA).metaData
        val pictures = listOf("${app.packageName}.dynamic_icons", "com.teslacoilsw.launcher.calendarIconArray").firstNotNullOfOrNull { key -> data?.getInt(key)?.takeIf { it != 0 } }
        pictures?.let {
            val resources = packageManager.getResourcesForApplication(app)
            val list = resources.obtainTypedArray(it)
            val picture = list.getResourceId(today - 1, 0)
            list.recycle()
            if (picture == 0) null else resources.getDrawableForDensity(picture, density, null)
        }
    } catch (_: PackageManager.NameNotFoundException) {
        null
    } catch (_: Resources.NotFoundException) {
        null
    }

    companion object {
        private val KNOWN_APPS = setOf("com.samsung.android.calendar", "com.android.calendar")

        val today get() = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
    }
}
