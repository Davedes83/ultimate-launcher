package app.ultimatelauncher.theme

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import app.ultimatelauncher.settings.ThemeChoice
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.Utilities

/**
 * The launcher can be light while the phone is dark, and the other way round. Colors that Android chooses by the
 * mode of the phone have to follow the launcher then.
 */
object ThemeMode {

    /** Has to be called before anything else uses the resources of the [activity]. */
    fun apply(activity: Activity) {
        if (UltimateSettings.get(activity.baseContext).launcherTheme.value == ThemeChoice.SYSTEM) return
        val mode = if (Utilities.isDarkTheme(activity.baseContext)) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        activity.applyOverrideConfiguration(
            Configuration().apply {
                // Only this one changes
                fontScale = 0f
                uiMode = mode
            },
        )
    }

    /** Whether the [activity] was made for the other mode. */
    fun isOutdated(activity: Activity) = isNight(activity) != Utilities.isDarkTheme(activity.applicationContext)

    private fun isNight(context: Context) = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
}
