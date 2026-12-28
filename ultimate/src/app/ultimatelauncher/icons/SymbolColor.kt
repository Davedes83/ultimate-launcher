package app.ultimatelauncher.icons

import android.content.Context
import android.graphics.BlendMode
import android.graphics.BlendModeColorFilter
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.view.View
import android.view.ViewGroup
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import androidx.core.view.children
import app.ultimatelauncher.colors.ColorLook
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.dock.DockPicture
import app.ultimatelauncher.dock.DockStyle
import app.ultimatelauncher.dock.search.SearchBarLook
import app.ultimatelauncher.drawer.DrawerGlass
import app.ultimatelauncher.ease.SolidBackgrounds
import app.ultimatelauncher.folder.RoundFolderView
import app.ultimatelauncher.glass.FolderGlass
import app.ultimatelauncher.glass.GlassLook
import app.ultimatelauncher.glass.GlassTone
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.wallpaper.WallpaperDim
import app.ultimatelauncher.wallpaper.WallpaperLook
import com.android.launcher3.BubbleTextView
import com.android.launcher3.Hotseat
import com.android.launcher3.LauncherSettings.Favorites.CONTAINER_HOTSEAT
import com.android.launcher3.Utilities
import com.android.launcher3.icons.FastBitmapDrawable
import kotlin.math.roundToInt

/** Where an icon is, and so what is behind it. */
enum class IconPlace {
    HOME,

    /** On the home screen while it's darkened. */
    DIMMED_HOME,
    DOCK,

    /** Suggested apps in the dock have a frame. */
    SUGGESTION,
    FOLDER,
    OPEN_FOLDER,
    DRAWER,
    DRAWER_FOLDER,
    OPEN_DRAWER_FOLDER,
}

/**
 * Themed icons without a background show what is behind them. So it's not the theme of the launcher that
 * says how bright their symbols are: they're light on something dark, and dark on something bright. The theme
 * only chooses between two light and two dark ones.
 */
object SymbolColor {

    /**
     * Changes nothing if the [icon] has a background of its own.
     *
     * @param hasDarkText whether text next to it is dark, or null if it's like everywhere on the home screen.
     * @param isHardToSee what is behind it has almost the same brightness as the text next to it.
     */
    @JvmStatic
    @JvmOverloads
    fun fit(icon: Drawable?, context: Context, place: IconPlace?, hasDarkText: Boolean? = null, isHardToSee: Boolean = false) {
        if (place != null && icon.isSymbol()) (icon as FastBitmapDrawable).setSymbolColor(findColor(context, place, hasDarkText, isHardToSee))
    }

    /** For an [icon] on something on the home screen that has this [background]. */
    @JvmStatic
    fun fit(icon: Drawable?, context: Context, @ColorInt background: Int) {
        if (icon.isSymbol()) (icon as FastBitmapDrawable).setSymbolColor(findReadableOnHome(context, background))
    }

    /** For an [icon] on something with this [background], where there are also names that are dark or light. */
    fun fit(icon: Drawable?, context: Context, @ColorInt background: Int, hasDarkText: Boolean) {
        if (icon.isSymbol()) (icon as FastBitmapDrawable).setSymbolColor(findLikeText(context, background, hasDarkText))
    }

    private fun Drawable?.isSymbol() = IconStyle.isThemedBackgroundClear && this is FastBitmapDrawable && isThemed()

    /** The same for the large version of a themed icon, which consists of layers. It flies over the home screen. */
    @JvmStatic
    fun fitLayers(icon: AdaptiveIconDrawable, context: Context) = fitLayers(icon, findColor(context, IconPlace.HOME))

    fun fitLayers(icon: AdaptiveIconDrawable, context: Context, @ColorInt background: Int) = fitLayers(icon, findReadableOnHome(context, background))

    private fun fitLayers(icon: AdaptiveIconDrawable, color: Int) {
        if (IconStyle.isThemedBackgroundClear && Utilities.ATLEAST_Q) icon.foreground?.colorFilter = BlendModeColorFilter(color, BlendMode.SRC_IN)
    }

    /** @param container where the [icon] belongs, if it isn't on the screen yet. */
    @JvmStatic
    fun findPlaceOnHomeScreen(icon: View, container: Int): IconPlace {
        if (icon.parent == null) return if (container == CONTAINER_HOTSEAT) IconPlace.DOCK else IconPlace.HOME
        return generateSequence(icon.parent) { it.parent }.firstNotNullOfOrNull {
            when (it) {
                is Hotseat -> IconPlace.DOCK
                is RoundFolderView -> IconPlace.DIMMED_HOME
                else -> null
            }
        } ?: IconPlace.HOME
    }

    /** Call this when what's behind the icons in the [view] has changed. */
    @JvmStatic
    fun update(view: View) {
        when (view) {
            is BubbleTextView -> view.fitSymbol()
            is ViewGroup -> view.children.forEach(::update)
        }
    }

    /**
     * For text and icons on [glass] that is right on the wallpaper. They look like the names of the apps next to the glass
     * if they can be read like that. Very transparent glass can be rather dark although it's light, and the other
     * way round.
     */
    @ColorInt
    fun findTextColor(context: Context, glass: GlassLook): Int {
        val background = ColorUtils.setAlphaComponent(glass.over(findWallpaper(context)), 255)
        return findTextColor(glass, background, hasDarkText = ColorLook.of(context).hasDarkText)
    }

    /** @param background the color of the [glass] and what is behind it together. */
    @ColorInt
    fun findTextColor(glass: GlassLook, @ColorInt background: Int, hasDarkText: Boolean): Int {
        val like = glass.copy(isDark = !hasDarkText).textColor
        if (ColorUtils.calculateContrast(like, background) >= EASY_TO_SEE) return like
        return listOf(like, glass.copy(isDark = hasDarkText).textColor).maxBy { ColorUtils.calculateContrast(it, background) }
    }

    /** Whether something with this [color] can be seen on [glass] that is right on the wallpaper. */
    fun isVisible(context: Context, @ColorInt color: Int, glass: GlassLook): Boolean {
        val background = ColorUtils.setAlphaComponent(glass.over(findWallpaper(context)), 255)
        return ColorUtils.calculateContrast(color, background) >= LEAST
    }

    /** Whether text on [glass] that is right on the wallpaper has to be light. */
    fun needsLightText(context: Context, glass: GlassLook) = findTextColor(context, glass) == Color.WHITE

    /** Something has to be drawn again when this changes, because it depends on the wallpaper and the theme of the phone. */
    fun getState(context: Context): List<Any> = buildList {
        IconPlace.entries.mapTo(this) { findColor(context, it) }
        add(SearchBarLook(context).textColor)
        add(GlassTone.AUTO.isDark(context))
        add(GlassTone.isPhoneDark(context))
        UltimateSettings.get(context).widgetGlass.getLook(context)?.let { add(needsLightText(context, it)) }
    }

    // Finding the color

    @ColorInt
    private fun findColor(context: Context, place: IconPlace, hasDarkText: Boolean? = null, isHardToSee: Boolean = false): Int = when (place) {
        IconPlace.HOME -> onWallpaper(context, hasDarkText, isHardToSee)

        IconPlace.DIMMED_HOME -> LauncherColors.symbol(context, isDark = false)

        IconPlace.DOCK -> getDockGlass(context)?.let { onGlass(context, it) } ?: findDock(context, findWallpaper(context))?.let { findReadable(context, it) } ?: onWallpaper(context, hasDarkText, isHardToSee)

        IconPlace.SUGGESTION -> findReadable(context, LauncherColors.suggestedApp(context))

        IconPlace.FOLDER -> UltimateSettings.get(context).folderGlass.getLook(context)?.let { onGlass(context, it) }
            ?: findReadable(context, LauncherColors.folderIcon(context).over(findWallpaper(context)))

        IconPlace.OPEN_FOLDER -> FolderGlass.getOpenLook(context)?.let { onGlass(context, it) } ?: onOpenFolder(context, findWallpaper(context))

        IconPlace.DRAWER -> DrawerGlass.getLook(context)?.let { onGlass(context, it) }
            ?: if (isDrawerClear(context)) onWallpaper(context) else findReadable(context, findDrawer(context))

        IconPlace.DRAWER_FOLDER -> findReadable(context, findFolder(context, findDrawer(context)))

        IconPlace.OPEN_DRAWER_FOLDER -> onOpenFolder(context, findDrawer(context))
    }

    /** Dark or light like the names below the icons. */
    private fun onWallpaper(context: Context, hasDarkText: Boolean? = null, isHardToSee: Boolean = false): Int {
        val isDark = hasDarkText ?: ColorLook.of(context).hasDarkText
        return if (isHardToSee) LauncherColors.strongSymbol(context, isDark) else LauncherColors.symbol(context, isDark)
    }

    private fun onOpenFolder(context: Context, behind: Int): Int {
        val color = LauncherColors.folder(context).withOpacity(SolidBackgrounds.findOpacity(context, UltimateSettings.get(context).folderBackgroundOpacity.value))
        return findReadable(context, color.over(behind))
    }

    /** On [glass] that is right on the wallpaper, the icons are dark or light like the texts there. */
    private fun onGlass(context: Context, glass: GlassLook) = findLikeText(context, glass.over(findWallpaper(context)), hasDarkText = !needsLightText(context, glass))

    /** The names next to the icons say whether the color is dark or light. */
    private fun findLikeText(context: Context, @ColorInt background: Int, hasDarkText: Boolean): Int {
        val color = LauncherColors.symbol(context, hasDarkText)
        val isVisible = ColorUtils.calculateContrast(color, ColorUtils.setAlphaComponent(background, 255)) >= EASY_TO_SEE
        return if (isVisible) color else LauncherColors.strongSymbol(context, hasDarkText)
    }

    /** The wallpaper can shine through the [background]. */
    private fun findReadableOnHome(context: Context, @ColorInt background: Int) = findReadable(context, background.over(findWallpaper(context)))

    private fun findReadable(context: Context, @ColorInt background: Int): Int {
        val opaque = ColorUtils.setAlphaComponent(background, 255)
        fun best(getColor: (Context, Boolean) -> Int) = listOf(true, false).map { getColor(context, it) }.maxBy { ColorUtils.calculateContrast(it, opaque) }
        val color = best(LauncherColors::symbol)
        return if (ColorUtils.calculateContrast(color, opaque) >= EASY_TO_SEE) color else best(LauncherColors::strongSymbol)
    }

    // What's behind the icons

    /** As bright as the wallpaper is altogether: the main color of a black one with a few green lines is green. */
    internal fun findWallpaper(context: Context): Int = WallpaperDim.getColor(context).over(findBrightWallpaper(context))

    private fun findBrightWallpaper(context: Context): Int = with(WallpaperLook.get(context)) {
        averageColor?.let { return it }
        val color = ColorUtils.setAlphaComponent(mainColors.firstOrNull() ?: Color.GRAY, 255)
        val brightness = GlassLook.getBrightness(color)
        val most = if (isDark) 0.15f else 0.45f
        when {
            needsDarkText -> ColorUtils.blendARGB(color, Color.WHITE, ((0.75f - brightness) / (1 - brightness)).coerceIn(0f, 1f))
            brightness > most -> ColorUtils.blendARGB(color, Color.BLACK, 1 - most / brightness)
            else -> color
        }
    }

    /** The color of the dock with this [wallpaper] behind it, or null if the icons are directly on the wallpaper. */
    fun findDockOver(context: Context, @ColorInt wallpaper: Int): Int? = getDockGlass(context)?.over(wallpaper) ?: findDock(context, wallpaper)

    private fun findDock(context: Context, wallpaper: Int): Int? = with(UltimateSettings.get(context)) {
        if (!hotseatBG.value) return null
        val style = dockStyle.value
        val color = when (style) {
            DockStyle.COLOR -> LauncherColors.dock(context)
            DockStyle.PICTURE -> DockPicture.averageColor
            else -> style.getColors(context).let { it.getOrNull(it.size / 2) }
        }
        color?.withOpacity(SolidBackgrounds.findOpacity(context, hotseatBGAlpha.value / 100f))?.over(wallpaper)
    }

    private fun getDockGlass(context: Context): GlassLook? = with(UltimateSettings.get(context)) {
        dockStyle.value.glass?.takeIf { hotseatBG.value }?.let { dockGlass.getLook(context, it) }
    }

    private fun findFolder(context: Context, behind: Int): Int {
        val glass = UltimateSettings.get(context).folderGlass.getLook(context)
        return glass?.over(behind) ?: LauncherColors.folderIcon(context).over(behind)
    }

    private fun isDrawerClear(context: Context) = SolidBackgrounds.findOpacity(context, UltimateSettings.get(context).drawerOpacity.value) <= CLEAR_DRAWER

    private fun findDrawer(context: Context) = findDrawerOver(context, findWallpaper(context))

    /** The color of the app drawer with this [wallpaper] behind it. */
    fun findDrawerOver(context: Context, @ColorInt wallpaper: Int): Int {
        val behind = LauncherColors.drawerScrim(context).over(wallpaper)
        return DrawerGlass.getLook(context)?.over(behind) ?: LauncherColors.chosenDrawer(context, LauncherColors.drawer(context)).over(behind)
    }

    private fun Int.over(background: Int) = ColorUtils.compositeColors(this, background)

    private fun Int.withOpacity(opacity: Float) = ColorUtils.setAlphaComponent(this, (opacity * 255).roundToInt())

    /** Below this opacity the names of the apps have the color that is readable on the wallpaper, too. */
    const val CLEAR_DRAWER = 0.3f

    /** Enough for a part of a logo. */
    private const val LEAST = 2.0

    /** The one that is recommended for symbols. */
    private const val EASY_TO_SEE = 3.0
}
