package app.ultimatelauncher.icons

import android.content.Context
import androidx.annotation.StringRes
import com.android.launcher3.R
import com.android.launcher3.Utilities

/** When the icons have a black background. */
enum class DarkIcons(@StringRes val label: Int) {
    OFF(R.string.dark_icons_off),
    IN_DARK_MODE(R.string.dark_icons_in_dark_mode),
    ALWAYS(R.string.dark_icons_always),
    ;

    fun areDark(context: Context) = this == ALWAYS || this == IN_DARK_MODE && Utilities.isDarkTheme(context.applicationContext)
}
