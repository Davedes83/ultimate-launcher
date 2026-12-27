package app.ultimatelauncher.dock

import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.view.View
import androidx.core.graphics.ColorUtils
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.ease.SolidBackgrounds
import app.ultimatelauncher.icons.SymbolColor
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.Hotseat
import com.android.launcher3.views.ActivityContext

/** Gives the [dock] the background that the user chose. A change shows right away. */
class DockLook(
    private val dock: Hotseat,
    private val activity: ActivityContext,
    private val pages: View,
    private val searchBar: View,
) {
    private val s = UltimateSettings.get(dock.context)
    private val update = Runnable { update() }

    init {
        update()
        listOf(
            s.hotseatBG, s.dockStyle, s.dockShadow, s.dockPictureVersion, s.dockGlass.tone, s.dockGlass.transparency, s.hotseatBackgroundColor, s.hotseatBackgroundCornerRadius, s.hotseatBGAlpha,
            s.hotseatBGHorizontalInsetLeft, s.hotseatBGHorizontalInsetRight, s.hotseatBGVerticalInsetTop, s.hotseatBGVerticalInsetBottom,
        ).forEach { setting ->
            setting.onChange(dock) {
                // Once is enough if several of them change together
                dock.removeCallbacks(update)
                dock.post(update)
            }
        }
    }

    private fun update() {
        (dock.background as? DockBackground)?.release()
        dock.background = when {
            !s.hotseatBG.value -> null
            s.dockStyle.value == DockStyle.COLOR -> createPlain()
            else -> DockBackground(dock, activity, pages, searchBar, s.dockStyle.value)
        }
        SymbolColor.update(dock)
    }

    private fun createPlain(): Drawable {
        val color = LauncherColors.dock(dock.context)
        val shape = GradientDrawable().apply {
            setColor(ColorUtils.setAlphaComponent(color, (SolidBackgrounds.findOpacity(dock.context, s.hotseatBGAlpha.value / 100f) * 255).toInt()))
            cornerRadius = s.hotseatBackgroundCornerRadius.value * dock.resources.displayMetrics.density
        }
        return Margins(shape)
    }

    /** The margins only make the background smaller. The icons stay where they are. */
    private inner class Margins(shape: Drawable) :
        InsetDrawable(
            shape,
            s.hotseatBGHorizontalInsetLeft.value,
            s.hotseatBGVerticalInsetTop.value,
            s.hotseatBGHorizontalInsetRight.value,
            s.hotseatBGVerticalInsetBottom.value,
        ) {
        override fun getPadding(padding: Rect): Boolean {
            padding.setEmpty()
            return false
        }
    }
}
