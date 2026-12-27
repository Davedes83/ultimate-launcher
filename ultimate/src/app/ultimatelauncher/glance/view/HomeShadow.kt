package app.ultimatelauncher.glance.view

import android.content.Context
import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import app.ultimatelauncher.colors.TextHalo
import com.android.launcher3.R
import com.android.launcher3.util.Themes

/** What is behind a text or a symbol that is right on the wallpaper, so that one can see it everywhere. */
class HomeShadow(context: Context) {

    /** One layer of it. [offset] is how far it is below the text and to the right of it. */
    class Layer(val radius: Float, val offset: Float, @param:ColorInt val color: Int)

    @ColorInt
    val textColor = Themes.getAttrColor(context, R.attr.workspaceTextColor)

    private val density = context.resources.displayMetrics.density

    /** A shadow would make dark texts hard to read. */
    private val isDark = ColorUtils.calculateLuminance(textColor or Color.BLACK) < DARK
    private val usual = Themes.getAttrColor(context, R.attr.workspaceAmbientShadowColor).let { color ->
        if (isDark || Color.alpha(color) == 0) emptyList() else listOf(Layer(SOFT_DP * density, 0f, color), Layer(SHARP_DP * density, SHARP_DP * density, color))
    }
    private val halo = TextHalo.SIZES.map { Layer(it * SOFT_DP * density, 0f, TextHalo.getColor(textColor)) }

    /** The first one is at the bottom. Texts need more of it if the wallpaper has almost the same brightness. */
    fun getLayers(needsHalo: Boolean): List<Layer> = if (needsHalo) halo else usual

    private companion object {
        const val DARK = 0.18
        const val SOFT_DP = 1.5f
        const val SHARP_DP = 0.5f
    }
}
