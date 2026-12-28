package app.ultimatelauncher.settings

import android.os.Build
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R

/** When the search finds apps that are hidden from the app drawer. */
object HiddenAppsInSearch {
    const val NEVER = "off"
    const val IF_NAME_TYPED = "if_name_typed"
    const val ALWAYS = "on"

    internal val options = listOf(
        Option(NEVER) { text(R.string.never_choice) },
        Option(IF_NAME_TYPED) { text(R.string.hidden_apps_show_name_typed) },
        Option(ALWAYS) { text(R.string.always_choice) },
    )
}

object ThemeChoice {
    const val LIGHT = "light"
    const val DARK = "dark"
    const val SYSTEM = "system"

    internal val options = listOfNotNull(
        Option(LIGHT) { text(R.string.theme_light) },
        Option(DARK) { text(R.string.theme_dark) },
        // Before Android 9 the phone doesn't have a dark theme, only a wallpaper that asks for one
        Option(SYSTEM) { text(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) R.string.theme_system_default else R.string.theme_follow_wallpaper) }
            .takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 },
    )
}
