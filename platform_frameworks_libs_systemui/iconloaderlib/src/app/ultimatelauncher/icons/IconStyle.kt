package app.ultimatelauncher.icons

import android.graphics.Path

/** How the user wants icons to look. The app fills it in from its settings, before it makes the first icon. */
object IconStyle {
    /** The shape of all icons in a square of 100 x 100, or null for the one of the phone. */
    @JvmStatic
    @Volatile
    var mask: Path? = null

    /** Puts icons that have a shape of their own on a background with the shape of the others. */
    @JvmStatic
    @Volatile
    var isReshapingFlatIcons = true

    /** How light that background is. At 1 it's white, and below it has the color of the icon. */
    @JvmStatic
    @Volatile
    var backgroundLightness = 1f

    @JvmStatic
    @Volatile
    var hasShadow = true

    /** Shows the dark version of all icons. It's not for themed ones, they have colors of their own. */
    @JvmStatic
    @Volatile
    var isDark = false

    /** Shows the wallpaper behind themed icons. */
    @JvmStatic
    @Volatile
    var isThemedBackgroundClear = false
}
