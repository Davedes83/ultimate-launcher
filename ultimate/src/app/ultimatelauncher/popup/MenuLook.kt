package app.ultimatelauncher.popup

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.MarginLayoutParams
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.annotation.ColorInt
import androidx.annotation.LayoutRes
import androidx.core.graphics.ColorUtils
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.core.view.setPadding
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePaddingRelative
import app.ultimatelauncher.colors.ColorSource
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.ease.SolidBackgrounds
import app.ultimatelauncher.glass.GlassDrawable
import app.ultimatelauncher.glass.GlassLook
import app.ultimatelauncher.home.launcherNullable
import app.ultimatelauncher.icons.SymbolColor
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.popup.ArrowPopup
import com.android.launcher3.shortcuts.DeepShortcutView
import kotlin.math.roundToInt

/**
 * Changes a menu into the look that the user has chosen. The menu calls it for each new row, and again when
 * it's complete.
 */
class MenuLook private constructor(private val context: Context, val style: MenuStyle, private val glass: GlassLook?, @param:ColorInt private val color: Int) {

    private val density = context.resources.displayMetrics.density

    @ColorInt
    private val textColor = when {
        glass != null -> SymbolColor.findTextColor(context, glass)
        ColorUtils.calculateLuminance(color) > BRIGHT -> DARK_TEXT
        else -> LIGHT_TEXT
    }

    /** With more rows than this, the ones that are the same for all apps become a single row of symbols. */
    val mostRows
        get() = when (style) {
            MenuStyle.CARDS, MenuStyle.ONE -> 6
            MenuStyle.COMPACT -> 9
            MenuStyle.TILES -> Int.MAX_VALUE
        }

    val hasArrow get() = style == MenuStyle.CARDS && glass == null

    val arrowColor get() = color

    /** In pixels. */
    val width
        get() = growWithText(
            context,
            when (style) {
                MenuStyle.CARDS -> USUAL_WIDTH
                MenuStyle.ONE -> 232
                MenuStyle.COMPACT -> 236
                MenuStyle.TILES -> TILES_WIDTH
            },
        )

    /** Tiles need something else to lie on. */
    @LayoutRes
    fun fit(@LayoutRes layout: Int) = if (style == MenuStyle.TILES && layout == R.layout.system_shortcut_rows_container) R.layout.menu_tiles else layout

    /** For a new [row] in the [container]. */
    fun style(row: View, container: ViewGroup) {
        if (row is DeepShortcutView) row.background = if (container is TilesLayout) createTile() else null
        row.elevation = 0f
        if (row is SymbolsLayout) row.isTiles = style == MenuStyle.TILES
        if (container is SymbolsLayout && container.isTiles) {
            row.foreground = row.background
            row.background = createTile()
            row.clipToOutline = true
        }
        when {
            row is DeepShortcutView && container is TilesLayout -> styleTile(row)
            row is DeepShortcutView -> styleRow(row)
            row is ImageView -> row.imageTintList = ColorStateList.valueOf(textColor)
        }
    }

    private fun styleRow(row: DeepShortcutView) {
        val text = row.bubbleText
        text.setTextColor(textColor)
        row.tintSymbol()
        row.layoutParams.width = width
        if (style != MenuStyle.COMPACT) return
        row.layoutParams.height = ROW_HEIGHT.px
        row.minimumHeight = 0
        text.minHeight = 0
        text.minimumHeight = 0
        text.updatePaddingRelative(start = 18.px, end = 52.px)
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
        val isSymbol = row.id != R.id.deep_shortcut_material
        row.iconView.updateLayoutParams<FrameLayout.LayoutParams> {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            marginStart = 0
            marginEnd = (if (isSymbol) 17 else 14).px
            if (!isSymbol) {
                width = 26.px
                height = 26.px
            }
        }
    }

    private fun styleTile(tile: DeepShortcutView) {
        val text = tile.bubbleText
        text.setTextColor(textColor)
        tile.tintSymbol()
        tile.minimumHeight = 0
        text.minHeight = 0
        text.minimumHeight = 0
        text.isSingleLine = false
        text.maxLines = 2
        text.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        text.textAlignment = View.TEXT_ALIGNMENT_CENTER
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        text.setPadding(4.px)
        text.updatePaddingRelative(top = 42.px)
        tile.iconView.updateLayoutParams<FrameLayout.LayoutParams> {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            marginStart = 0
            topMargin = 14.px
            width = 22.px
            height = 22.px
        }
    }

    /** The icons of shortcuts of apps have their own colors. */
    private fun DeepShortcutView.tintSymbol() {
        if (id != R.id.deep_shortcut_material) iconView.backgroundTintList = ColorStateList.valueOf(textColor)
    }

    /** Gives the whole [menu] its background. */
    fun apply(menu: ArrowPopup<*>) {
        if (style == MenuStyle.CARDS) applyCards(menu) else applySingle(menu)
        menu.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
    }

    private fun applyCards(menu: ArrowPopup<*>) {
        val cards = menu.children.filter { it.isVisible }.toList()
        cards.forEach { card ->
            setSurface(card, if (card is DeepShortcutView) 18f else CORNERS)
            if (card is ViewGroup && card !is DeepShortcutView) card.clearRows()
            card.updateLayoutParams<MarginLayoutParams> { bottomMargin = if (card === cards.last()) 0 else 5.px }
        }
    }

    private fun applySingle(menu: ArrowPopup<*>) {
        setSurface(menu, if (style == MenuStyle.COMPACT) 20f else CORNERS)
        menu.dividerDrawable = createLine()
        menu.showDividers = if (style == MenuStyle.TILES) LinearLayout.SHOW_DIVIDER_NONE else LinearLayout.SHOW_DIVIDER_MIDDLE
        // On the home screen the rows are in the menu itself
        if (style == MenuStyle.ONE && menu.children.any { it is DeepShortcutView }) menu.showDividers = LinearLayout.SHOW_DIVIDER_NONE
        menu.clearRows()
        menu.children.forEach { part ->
            if (part !is ViewGroup || part is DeepShortcutView) return@forEach
            part.background = null
            part.clearRows()
            if (style == MenuStyle.COMPACT && part is LinearLayout && part.orientation == LinearLayout.VERTICAL) {
                part.dividerDrawable = createLine()
                part.showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
            }
        }
    }

    private fun ViewGroup.clearRows() = children.forEach { row ->
        row.elevation = 0f
        (row.layoutParams as? MarginLayoutParams)?.bottomMargin = 0
    }

    private fun setSurface(view: View, corners: Float) {
        val radius = corners * density
        if (view.background !is GlassDrawable) view.background = createSurface(view, radius)
        view.outlineProvider = ViewOutlineProvider.BACKGROUND
        view.clipToOutline = true
        // One would see the shadow through the glass
        view.elevation = if (glass == null) view.resources.getDimension(R.dimen.deep_shortcuts_elevation) else 0f
    }

    private fun createSurface(view: View, radius: Float): Drawable = if (glass != null) {
        // In the app drawer there's more between the menu and the wallpaper, and the icons there would shine through
        val isOnHomeScreen = context.launcherNullable?.isInState(LauncherState.NORMAL) == true
        GlassDrawable(view, if (isOnHomeScreen) glass else glass.copy(transparency = glass.transparency.coerceAtMost(MAX_TRANSPARENCY)), radius, isOnHomeScreen)
    } else {
        GradientDrawable().apply {
            // Only "color" would be the one that the drawable has already, which is none
            setColor(this@MenuLook.color)
            cornerRadius = radius
        }
    }

    private fun createTile() = GradientDrawable().apply {
        setColor(ColorUtils.setAlphaComponent(textColor, 18))
        cornerRadius = 18 * density
    }

    private fun createLine() = GradientDrawable().apply {
        setColor(ColorUtils.setAlphaComponent(textColor, 30))
        setSize(1, (density * 0.8f).roundToInt().coerceAtLeast(1))
    }

    private val Int.px get() = (this * density).roundToInt()

    companion object {
        /** In dp. */
        const val TILES_WIDTH = 276

        /** A menu has room next to it on both sides together, also with very large text. */
        private const val SPACE_AROUND = 32
        private const val MOST_LARGE = 1.5f

        /** For a [width] in dp that is right for the normal size of texts. Returns pixels. */
        @JvmStatic
        fun growWithText(context: Context, width: Int): Int {
            val screen = context.resources.configuration
            val wanted = width * screen.fontScale.coerceIn(1f, MOST_LARGE)
            return (wanted.coerceAtMost(maxOf(width, screen.screenWidthDp - SPACE_AROUND).toFloat()) * context.resources.displayMetrics.density).roundToInt()
        }

        /** The width of menus that look like the ones of Android, in pixels. */
        @JvmStatic
        fun getUsualWidth(context: Context) = growWithText(context, USUAL_WIDTH)

        private const val USUAL_WIDTH = 216
        private const val ROW_HEIGHT = 45

        /** Below a menu are icons and their names. */
        private const val MAX_TRANSPARENCY = 0.15f
        private const val CORNERS = 26f
        private const val BRIGHT = 0.4
        private const val DARK_TEXT = 0xFF1B1C1F.toInt()
        private const val LIGHT_TEXT = 0xFFF3F3F6.toInt()

        /**
         * Returns null for the look that the menus of Android have.
         *
         * @param isOfHomeScreen is false for the menu of an icon, a folder or a widget.
         */
        @JvmStatic
        fun create(context: Context, isOfHomeScreen: Boolean): MenuLook? {
            // Not in the taskbar
            if (context.launcherNullable == null) return null
            val s = UltimateSettings.get(context)
            val style = if (isOfHomeScreen) s.homeMenuStyle.value else s.iconMenuStyle.value
            val chosen = s.menuGlass.getLook(context)
            val transparency = if (s.hasMenuTransparency.value && !SolidBackgrounds.isOn(context)) s.menuTransparency.value / 100f else null
            val isPlain = chosen == null && transparency == null && s.menuColor.value == ColorSource.Automatic
            if (style == MenuStyle.CARDS && isPlain) return null
            val color = s.menuColor.value.getColor(context, Utilities.isDarkTheme(context)).takeIf { it != 0 } ?: LauncherColors.menu(context)
            val glass = when {
                transparency != null -> chosen?.copy(transparency = transparency) ?: GlassLook.ofColor(color, transparency)
                else -> chosen?.forManyTexts(context, MAX_TRANSPARENCY)
            }
            return MenuLook(context, style, glass, color)
        }
    }
}
