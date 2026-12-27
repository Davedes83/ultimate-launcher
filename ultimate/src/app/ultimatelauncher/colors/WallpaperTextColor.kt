package app.ultimatelauncher.colors

import androidx.annotation.StringRes
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R

/** The color of the names below the icons, and of everything else that's directly on the wallpaper. */
enum class WallpaperTextColor(@StringRes private val label: Int) {
    /** Dark on a bright wallpaper. */
    AUTO(R.string.automatic),
    LIGHT(R.string.color_light),
    DARK(R.string.color_dark),
    ;

    companion object {
        val options get() = entries.map { Option(it) { text(it.label) } }
    }
}
