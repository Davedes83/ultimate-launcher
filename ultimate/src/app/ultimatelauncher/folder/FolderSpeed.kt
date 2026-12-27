package app.ultimatelauncher.folder

import android.content.Context
import androidx.annotation.StringRes
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R

/** How fast folders open and close. It changes the usual time by [extraTime] milliseconds. */
enum class FolderSpeed(val extraTime: Int, @param:StringRes val label: Int) {
    SLOW(100, R.string.folder_animation_speed_slow),
    NORMAL(0, R.string.folder_animation_speed_default),
    FAST(-100, R.string.folder_animation_speed_fast),
    ;

    companion object {
        @JvmStatic
        fun getExtraTime(context: Context) = UltimateSettings.get(context).folderAnimationSpeed.value.extraTime

        @JvmStatic
        fun getTime(context: Context): Int = with(context.resources) {
            (getInteger(R.integer.config_materialFolderExpandDuration) + getExtraTime(context)).coerceAtLeast(getInteger(R.integer.config_folderDelay))
        }
    }
}
