package app.ultimatelauncher.recents

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.util.Phone
import com.android.launcher3.R

/** What the buttons under the recent apps can do. The [id] is saved in the order of the buttons. */
enum class RecentsButton(val id: Int, @StringRes val label: Int, @DrawableRes val symbol: Int, @StringRes val summary: Int) {
    SCREENSHOT(0, R.string.action_screenshot, R.drawable.ic_screenshot, R.string.recents_screenshot_description),
    SHARE(1, R.string.action_share, R.drawable.ic_share, R.string.recents_share_description),
    LENS(2, R.string.action_lens, R.drawable.ic_lens, R.string.recents_lens_description),
    KEEP(3, R.string.recents_lock_unlock, R.drawable.ic_locked_recents, R.string.recents_lock_unlock_description),
    CLEAR_ALL(4, R.string.recents_clear_all, R.drawable.ic_clear_all_recents, R.string.recents_clear_all_description),
    ;

    fun getSetting(settings: UltimateSettings) = when (this) {
        SCREENSHOT -> settings.recentsActionScreenshot
        SHARE -> settings.recentsActionShare
        LENS -> settings.recentsActionLens
        KEEP -> settings.recentsActionLocked
        CLEAR_ALL -> settings.recentsActionClearAll
    }

    /** OnePlus has its own way to take pictures of the recent apps, and Lens is an app of its own. */
    private fun isPossible(context: Context) = when (this) {
        SCREENSHOT -> !Phone.isOnePlus
        LENS -> context.packageManager.getLaunchIntentForPackage("com.google.ar.lens") != null
        else -> true
    }

    companion object {
        /** Every button that works on this phone, in the [order] the user has chosen. */
        fun list(context: Context, order: String): List<RecentsButton> {
            val ids = order.split(',').mapNotNull { it.trim().toIntOrNull() }
            return entries.filter { it.isPossible(context) }.sortedBy { button -> ids.indexOf(button.id).takeIf { it >= 0 } ?: entries.size }
        }

        fun formatOrder(buttons: List<RecentsButton>) = buttons.joinToString(",") { it.id.toString() }
    }
}
