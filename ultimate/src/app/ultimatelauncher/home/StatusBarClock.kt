package app.ultimatelauncher.home

import android.content.Context
import android.provider.Settings
import android.util.Log
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherState

/**
 * Hides the clock in the status bar on the first page, which can show a clock of its own. Android only allows this if the
 * launcher belongs to the system.
 */
object StatusBarClock {
    /** The setting of Android with the names of all hidden icons. */
    private const val HIDDEN_ICONS = "icon_blacklist"
    private const val CLOCK = "clock"

    /** Call this when the page changes, or what the launcher shows. */
    @JvmStatic
    @JvmOverloads
    fun update(launcher: Launcher, state: LauncherState = launcher.stateManager.state) {
        if (!RecentsProvider.isActive) return
        val isFree = state != LauncherState.ALL_APPS && !state.isRecentsViewVisible
        setHidden(launcher, isFree && launcher.workspace.currentPage == 0 && UltimateSettings.get(launcher).statusBarClock.value)
    }

    private fun setHidden(context: Context, isHidden: Boolean) {
        try {
            val old = Settings.Secure.getString(context.contentResolver, HIDDEN_ICONS).orEmpty().split(',').filter(String::isNotEmpty)
            val new = old - CLOCK + if (isHidden) listOf(CLOCK) else emptyList()
            if (new.toSet() != old.toSet()) Settings.Secure.putString(context.contentResolver, HIDDEN_ICONS, new.joinToString(","))
        } catch (e: SecurityException) {
            Log.w("StatusBarClock", "Android doesn't allow this", e)
        }
    }
}
