package app.ultimatelauncher.drawer

import android.content.Context
import android.content.res.ColorStateList
import android.view.View
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import app.ultimatelauncher.colors.ColorLook
import app.ultimatelauncher.ease.SolidBackgrounds
import app.ultimatelauncher.icons.SymbolColor
import app.ultimatelauncher.settings.UltimateSettings

private const val BRIGHT = 0.4
private const val DARK_TEXT = 0xFF1F1F1F.toInt()
private const val LIGHT_TEXT = 0xFFF5F5F5.toInt()
private const val LINE_OPACITY = 0x66

/** The names of the apps stay easy to read if the user has chosen the background of the drawer. */
fun applyDrawerText(view: TextView) {
    findDrawerTextColor(view.context)?.let(view::setTextColor)
}

/** The line at the top of the drawer, which is held to close it. */
fun applyDrawerHandle(handle: View) {
    val color = findDrawerLineColor(handle.context) ?: return
    handle.backgroundTintList = ColorStateList.valueOf(color)
}

/** The color for lines on the background that the user has chosen, or null if the one of the theme fits. */
@ColorInt
fun findDrawerLineColor(context: Context): Int? = findDrawerTextColor(context)?.let { ColorUtils.setAlphaComponent(it, LINE_OPACITY) }

/** The color for text on the background that the user has chosen, or null if the one of the theme fits. */
@ColorInt
fun findDrawerTextColor(context: Context): Int? {
    DrawerGlass.getLook(context)?.let { return SymbolColor.findTextColor(context, it) }
    val s = UltimateSettings.get(context)
    val background = s.appDrawerBackgroundColor.value.getColor(context)
    val isBright = when {
        // The wallpaper is what one sees
        SolidBackgrounds.findOpacity(context, s.drawerOpacity.value) <= SymbolColor.CLEAR_DRAWER -> ColorLook.of(context).hasDarkText

        background != 0 -> ColorUtils.calculateLuminance(background) > BRIGHT

        else -> return null
    }
    return if (isBright) DARK_TEXT else LIGHT_TEXT
}
