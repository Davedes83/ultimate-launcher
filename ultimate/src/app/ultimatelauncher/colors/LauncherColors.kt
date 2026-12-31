package app.ultimatelauncher.colors

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import app.ultimatelauncher.colors.Family.NEUTRAL
import app.ultimatelauncher.colors.Family.NEUTRAL_VARIANT
import app.ultimatelauncher.colors.Family.PRIMARY
import app.ultimatelauncher.colors.Family.SECONDARY
import app.ultimatelauncher.colors.Family.TERTIARY
import app.ultimatelauncher.ease.SolidBackgrounds
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.icons.DotRenderer
import com.android.launcher3.util.Themes
import kotlin.math.roundToInt

/** What the colors of the launcher depend on. */
class ColorLook(
    val palette: Palette,
    val isDark: Boolean,
    /** Text on the wallpaper is dark. That's independent of [isDark]. */
    val hasDarkText: Boolean,
    /** Dark backgrounds are really black. */
    val isBlack: Boolean,
) {
    companion object {
        private const val DARK = 1
        private const val DARK_TEXT = 2

        /** The theme of the [context] says how it has to look. */
        fun of(context: Context): ColorLook {
            val mode = Themes.getAttrInteger(context, R.attr.uiColorMode)
            return create(context, isDark = mode and DARK != 0, hasDarkText = mode and DARK_TEXT != 0)
        }

        fun create(context: Context, isDark: Boolean, hasDarkText: Boolean = false) = ColorLook(
            Palettes.get(context).current,
            isDark,
            hasDarkText,
            isBlack = isDark && UltimateSettings.get(context).pureBlack.value,
        )
    }
}

/** All colors of the home screen, the app drawer, the search and the menus. The settings have their own ones. */
@Suppress("TooManyFunctions")
object LauncherColors {

    // On the wallpaper

    @JvmStatic
    fun onWallpaper(context: Context) = context.pick { palette.blackOrWhite(!hasDarkText) ?: palette[PRIMARY, if (hasDarkText) 900 else 100] }

    /** For text on something that has the color [onWallpaper]. */
    @JvmStatic
    fun onWallpaperInverse(context: Context) = context.pick { palette.blackOrWhite(hasDarkText) ?: palette[PRIMARY, if (hasDarkText) 100 else 900] }

    @JvmStatic
    fun pageDots(context: Context) = context.pick { palette.blackOrWhite(isDark) ?: palette[PRIMARY, if (isDark) 500 else 600] }

    /** Behind the icons of suggested apps. */
    @JvmStatic
    fun suggestedApp(context: Context) = context.pick { palette[PRIMARY, 300] }

    /** The background and the symbol of an icon in the colors of the launcher. */
    @JvmStatic
    fun themedIcon(context: Context, isDark: Boolean): IntArray = Palettes.get(context).current.let {
        val symbol = it.blackOrWhite(isDark) ?: it[PRIMARY, if (isDark) 200 else 700]
        intArrayOf(if (isDark) it[SECONDARY, 800] else it[PRIMARY, 100], symbol)
    }

    /**
     * For an icon that has no background of its own.
     *
     * @param isDark says what is readable on the background. The theme makes it a clear or a deep color.
     */
    fun symbol(context: Context, isDark: Boolean): Int {
        val tone = if (Utilities.isDarkTheme(context.applicationContext)) (if (isDark) 900 else 300) else (if (isDark) 600 else 50)
        return Palettes.get(context).current.let { it.blackOrWhite(!isDark) ?: it[PRIMARY, tone] }
    }

    /** The same for a background of medium brightness, where the usual color can't be seen well. */
    fun strongSymbol(context: Context, isDark: Boolean) = Palettes.get(context).current.let { it.blackOrWhite(!isDark) ?: it[PRIMARY, if (isDark) 900 else 50] }

    /** Sets the colors of a notification dot and of the number on it. The user can choose both. */
    @JvmStatic
    fun setDotColors(context: Context, dot: DotRenderer.DrawParams) = with(UltimateSettings.get(context)) {
        dot.dotColor = notificationDotColor.value.getColor(context).takeIf { it != 0 } ?: button(context)
        dot.counterColor = notificationDotTextColor.value.getColor(context).takeIf { it != 0 } ?: readableOn(dot.dotColor)
    }

    /** Black or white, whatever is easier to read on this [background]. */
    private fun readableOn(@ColorInt background: Int): Int {
        val opaque = ColorUtils.setAlphaComponent(background, 255)
        return listOf(BLACK, Color.WHITE).maxBy { ColorUtils.calculateContrast(it, opaque) }
    }

    // Main colors

    @JvmStatic
    fun accent(context: Context) = accent(ColorLook.of(context))

    fun accent(look: ColorLook) = look.pick { palette.blackOrWhite(isDark) ?: palette[PRIMARY, if (isDark) 100 else 600] }

    /** Buttons and everything that's selected. */
    @JvmStatic
    fun button(context: Context) = context.pick { palette.blackOrWhite(isDark) ?: palette[PRIMARY, if (isDark) 200 else 600] }

    @JvmStatic
    fun text(context: Context) = context.pick { palette[NEUTRAL, if (isDark) 50 else 900] }

    @JvmStatic
    fun secondaryText(context: Context) = context.pick { if (isDark) palette[NEUTRAL_VARIANT, 200] else SECONDARY_TEXT }

    @JvmStatic
    fun textOnButton(context: Context) = context.pick { palette[NEUTRAL, if (isDark) 900 else 50] }

    // Backgrounds

    @JvmStatic
    fun background(context: Context) = context.pick { black(6f) ?: palette[NEUTRAL, if (isDark) 900 else 50] }

    @JvmStatic
    fun floatingBackground(context: Context) = context.pick { black(8f) ?: palette[NEUTRAL_VARIANT, if (isDark) 900 else 50] }

    @JvmStatic
    fun surface(context: Context) = context.pick { surface() }

    private fun ColorLook.surface() = black(0f) ?: palette.getTone(NEUTRAL, if (isDark) 6f else 98f)

    @JvmStatic
    fun brightSurface(context: Context) = context.pick { black(17f) ?: palette.getTone(NEUTRAL_VARIANT, if (isDark) 24f else 98f) }

    @JvmStatic
    fun card(context: Context) = context.pick { palette.getTone(NEUTRAL, if (isDark) 22f else 90f) }

    /** A row in a list on a [surface]. */
    @JvmStatic
    fun listRow(context: Context) = context.pick { if (isDark) palette[NEUTRAL_VARIANT, 800] else palette[NEUTRAL, 10] }

    /** For something on the home screen that has one color, without the theme of the [context]. */
    fun plain(context: Context, isDark: Boolean) = ColorLook.create(context, isDark).pick { black(10f) ?: palette.getTone(if (isDark) NEUTRAL_VARIANT else NEUTRAL, if (isDark) 14f else 95f) }

    /** For closed folders on something [plain]. */
    fun solidFolder(context: Context, isDark: Boolean) = ColorLook.create(context, isDark).pick { palette.getTone(SECONDARY, if (isDark) 28f else 85f) }

    /** Darkens what's behind a sheet. */
    @JvmStatic
    fun sheetScrim(context: Context) = BLACK.withOpacity(0.32f)

    /** Darkens the wallpaper behind a menu. */
    @JvmStatic
    fun menuScrim(context: Context) = context.pick { palette[NEUTRAL, 900] }

    // App drawer

    /** Between the wallpaper and the drawer. */
    @JvmStatic
    fun drawerScrim(context: Context) = DRAWER_SCRIM

    @JvmStatic
    fun drawer(context: Context) = context.pick { black(0f) ?: palette.getTone(NEUTRAL_VARIANT, if (isDark) 6f else 87f) }

    /** @param isBlurred is true if the wallpaper shines through and Android blurs it. */
    @JvmStatic
    fun drawerPanel(context: Context, isBlurred: Boolean) = context.pick {
        when {
            isBlurred -> ColorUtils.compositeColors(palette[PRIMARY, if (isDark) 800 else 100].withOpacity(0.32f), surface().withOpacity(0.32f))
            else -> black(0f) ?: palette[SECONDARY, if (isDark) 800 else 200]
        }
    }

    /** Returns the [default] or the color that the user chose instead, with the opacity that they chose. */
    @JvmStatic
    fun chosenDrawer(context: Context, @ColorInt default: Int) = with(UltimateSettings.get(context)) {
        val color = appDrawerBackgroundColor.value.getColor(context).takeIf { it != 0 } ?: default
        color.withOpacity(SolidBackgrounds.findOpacity(context, drawerOpacity.value))
    }

    /** Behind what stays at the top while the apps scroll. */
    @JvmStatic
    fun drawerHeader(context: Context) = context.pick { black(12f) ?: palette.getTone(NEUTRAL, if (isDark) 10f else 90f) }

    /** The selected tab. The user can choose its color. */
    @JvmStatic
    fun selectedTab(context: Context) = context.pick {
        val source = UltimateSettings.get(context).workProfileTabBackgroundColor.value
        palette.blackOrWhiteFor(source, isDark) ?: source.getColor(context, isDark).takeIf { it != 0 } ?: button(context)
    }

    /** The other tab has the color [unselected]. */
    @JvmStatic
    fun tabText(context: Context, @ColorInt unselected: Int): ColorStateList {
        val neutral = Palettes.get(context).current
        val selected = if (ColorUtils.calculateLuminance(selectedTab(context)) > BRIGHT) neutral[NEUTRAL, 900] else neutral[NEUTRAL, 50]
        return ColorStateList(arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf()), intArrayOf(selected, unselected))
    }

    // Search

    /** The cards with the results. */
    @JvmStatic
    fun result(context: Context, isBlurred: Boolean) = context.pick { surface().withOpacity(if (isBlurred) 0.54f else 1f) }

    /** The result that opens with the enter key. */
    @JvmStatic
    fun bestResult(context: Context, isBlurred: Boolean) = context.pick {
        when {
            !isBlurred -> palette[NEUTRAL, if (isDark) 700 else 0]
            isDark -> palette[PRIMARY, 100].withOpacity(0.15f)
            else -> palette[NEUTRAL, 0].withOpacity(0.32f)
        }
    }

    @JvmStatic
    fun searchField(context: Context, isBlurred: Boolean) = context.pick {
        (if (isDark) palette[NEUTRAL, 800] else palette.getTone(NEUTRAL_VARIANT, 98f)).withOpacity(if (isBlurred) 0.54f else 1f)
    }

    /**
     * The four colors of the symbols in the search bar of the dock.
     *
     * @param isOnDark whether the search bar is dark. Glass can be, no matter which theme the launcher has.
     */
    fun searchSymbols(context: Context, isOnDark: Boolean): List<Int> = with(Palettes.get(context).current) {
        blackOrWhite(isOnDark)?.let { color -> return List(4) { color } }
        if (isOnDark) {
            listOf(this[TERTIARY, 100], this[PRIMARY, 300], this[SECONDARY, 10], this[PRIMARY, 200])
        } else {
            listOf(this[TERTIARY, 400], this[PRIMARY, 500], this[SECONDARY, 300], this[PRIMARY, 600])
        }
    }

    // Folders

    @JvmStatic
    fun folder(context: Context) = context.pick {
        ownFolderColor(context, isDark) ?: palette.getTone(if (isDark) NEUTRAL_VARIANT else NEUTRAL, if (isDark) 12f else 94f)
    }

    /** The dock with one color. */
    @ColorInt
    fun dock(context: Context) = UltimateSettings.get(context).hotseatBackgroundColor.value.getColor(context).takeIf { it != 0 } ?: plain(context, ColorLook.of(context).isDark)

    /** Behind the small icons of a closed folder, with the opacity that the user chose. */
    @JvmStatic
    fun folderIcon(context: Context) = context.pick {
        val color = ownFolderColor(context, isDark) ?: if (isDark) palette.getTone(NEUTRAL, 12f) else palette[SECONDARY, 200]
        color.withOpacity(SolidBackgrounds.findOpacity(context, UltimateSettings.get(context).folderPreviewBackgroundOpacity.value))
    }

    private fun ownFolderColor(context: Context, isDark: Boolean) = UltimateSettings.get(context).folderColor.value.getColor(context, isDark).takeIf { it != 0 }

    @JvmStatic
    fun folderOutline(context: Context) = FOLDER_OUTLINE

    // Menus of icons

    @JvmStatic
    fun menu(context: Context) = context.pick { black(12f) ?: if (isDark) palette[NEUTRAL_VARIANT, 800] else palette[SECONDARY, 50] }

    /** The rows of a menu, from the one next to the icon to the last one. */
    @JvmStatic
    fun menuShades(context: Context): IntArray = with(ColorLook.of(context)) {
        val family = if (isDark) NEUTRAL_VARIANT else SECONDARY
        val tones = if (isDark) floatArrayOf(20f, 15f, 10f) else floatArrayOf(98f, 95f, 90f)
        tones.map { palette.getTone(family, it) }.toIntArray()
    }

    /** Lines, and what shows a touch. */
    @JvmStatic
    fun menuTouch(context: Context) = context.pick { palette[NEUTRAL_VARIANT, if (isDark) 700 else 300] }

    // Recent apps

    /** Without the transparency that the user can choose. */
    @JvmStatic
    fun recentsBackground(context: Context) = context.pick { black(0f) ?: if (isDark) palette[NEUTRAL, 800] else palette.getTone(NEUTRAL_VARIANT, 87f) }

    @JvmStatic
    fun recentsScrim(context: Context) = recentsBackground(context).withChosenOpacity(context)

    @JvmStatic
    fun recentsScrimOverBlur(context: Context) = context.pick { (if (isDark) BLACK else Color.WHITE).withOpacity(0.5f) }.withChosenOpacity(context)

    /** The windows in the picture of a desktop. */
    @JvmStatic
    fun desktopWindow(context: Context) = context.pick { palette[NEUTRAL_VARIANT, 300] }

    private fun Int.withChosenOpacity(context: Context) = with(UltimateSettings.get(context)) {
        if (recentsTranslucentBackground.value) withOpacity(recentsTranslucentBackgroundAlpha.value) else this@withChosenOpacity
    }

    // Helpers

    private inline fun Context.pick(choose: ColorLook.() -> Int) = ColorLook.of(this).choose()

    private inline fun ColorLook.pick(choose: ColorLook.() -> Int) = choose()

    /** What a background is with the black theme. A [lightness] above 0 sets things apart from the black around them. */
    private fun ColorLook.black(lightness: Float) = when {
        !isBlack -> null
        lightness == 0f -> BLACK
        else -> palette.getTone(NEUTRAL, lightness)
    }

    @ColorInt
    private fun Int.withOpacity(opacity: Float) = ColorUtils.setAlphaComponent(this, (opacity * 255).toInt())

    private const val BLACK = Color.BLACK
    private const val SECONDARY_TEXT = 0xDE000000.toInt()
    private const val DRAWER_SCRIM = 0x66404040
    private const val FOLDER_OUTLINE = 0xFFF5F5F5.toInt()
    private const val BRIGHT = 0.5
}
