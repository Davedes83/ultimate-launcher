package app.ultimatelauncher.drawer

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.ease.SolidBackgrounds
import app.ultimatelauncher.fonts.Fonts
import app.ultimatelauncher.fonts.TextRole
import app.ultimatelauncher.glass.GlassDrawable
import app.ultimatelauncher.glass.GlassLook
import app.ultimatelauncher.home.launcher
import app.ultimatelauncher.icons.SymbolColor
import app.ultimatelauncher.search.views.SearchBox
import app.ultimatelauncher.search.views.SearchButtons
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.util.Themes
import kotlin.math.roundToInt

/** The small search bar that floats over the bottom of the app drawer. The apps scroll behind it. */
@SuppressLint("ViewConstructor")
class DrawerSearchPill(context: Context, private val getSearch: () -> SearchBox) : FrameLayout(context) {

    private var isWanted = true

    init {
        inflate(context, R.layout.drawer_search_pill, this)
        contentDescription = context.getString(R.string.label_search)
        Fonts.apply(requireViewById<TextView>(R.id.search_pill_text), TextRole.BODY)
        // On a drawer with one color it needs another one
        val glass = if (SolidBackgrounds.isOn(context)) null else DrawerGlass.getLook(context)
        val textColor = glass?.let { SymbolColor.findTextColor(context, it) } ?: Themes.getAttrColor(context, android.R.attr.textColorPrimary)
        val color = if (glass == null) {
            LauncherColors.searchField(context, isBlurred = false)
        } else if (textColor == Color.WHITE) {
            DARK_GLASS
        } else {
            Color.WHITE
        }
        val shape = GradientDrawable().apply {
            cornerRadius = HEIGHT_DP * resources.displayMetrics.density
            setColor(ColorUtils.setAlphaComponent(color, OPACITY))
            if (glass == null) setStroke((resources.displayMetrics.density / 2).roundToInt().coerceAtLeast(1), ColorUtils.setAlphaComponent(textColor, 28))
        }
        // The apps scroll behind it, so glass that doesn't have the wallpaper in it needs something below it
        val content = if (glass == null) shape else LayerDrawable(arrayOf(shape, makeGlass(glass)))
        background = RippleDrawable(ColorStateList.valueOf(ColorUtils.setAlphaComponent(textColor, 40)), content, null)
        if (glass != null) requireViewById<TextView>(R.id.search_pill_text).setTextColor(textColor)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, view.height / 2f)
        }
        clipToOutline = true

        val buttons = SearchButtons(this, context.launcher, textColor.takeIf { glass != null }) { getSearch().openByUser() }
        buttons.extras.forEach { it.isVisible = true }
        buttons.addSpeech { getSearch().fill(it, showKeyboard = false) }
        setOnClickListener { getSearch().openByUser() }
    }

    private fun makeGlass(look: GlassLook) = GlassDrawable(this, look, HEIGHT_DP / 2f * resources.displayMetrics.density).also { glass ->
        UltimateSettings.get(context).drawerGlass.transparency.onChange(this) { DrawerGlass.getLook(context)?.let { glass.look = it } }
    }

    /** The search has its own text field, so this isn't needed at the same time. */
    fun setShown(isShown: Boolean, animate: Boolean) {
        if (isShown == isWanted) return
        isWanted = isShown
        animate().cancel()
        if (!animate) {
            alpha = if (isShown) 1f else 0f
            isInvisible = !isShown
            return
        }
        if (isShown) isVisible = true
        animate().alpha(if (isShown) 1f else 0f).setDuration(FADE_MS).withEndAction { isInvisible = !isShown }
    }

    companion object {
        const val HEIGHT_DP = 48
        const val MARGIN_DP = 10

        /** How much of the drawer's width it takes, up to [MAX_WIDTH_DP]. */
        const val WIDTH = 0.6f
        const val MAX_WIDTH_DP = 320

        private const val OPACITY = 0xEB
        private const val DARK_GLASS = 0xFF1B1D20.toInt()
        private const val FADE_MS = 150L
    }
}
