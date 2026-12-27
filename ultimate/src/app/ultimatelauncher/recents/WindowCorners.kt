package app.ultimatelauncher.recents

import android.content.Context
import android.os.UserManager
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.Utilities
import com.android.systemui.shared.system.QuickStepContract

/** The round corners of apps while they are swiped away: those of the phone, or what the user has chosen. */
object WindowCorners {
    /** The settings can't be read before the phone is unlocked for the first time. */
    private fun findChosen(context: Context): Float? {
        if (!context.getSystemService(UserManager::class.java).isUserUnlocked) return null
        val settings = UltimateSettings.get(context)
        return if (settings.overrideWindowCornerRadius.value) settings.windowCornerRadius.value.toFloat() else null
    }

    @JvmStatic
    fun getRadius(context: Context): Float = findChosen(context) ?: if (Utilities.ATLEAST_Q) QuickStepContract.getWindowCornerRadius(context) else 0f

    @JvmStatic
    fun arePossible(context: Context) = findChosen(context) != null || Utilities.ATLEAST_Q && QuickStepContract.supportsRoundedCornersOnWindows(context.resources)
}
