package app.ultimatelauncher.dock.search

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Process
import android.view.View
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.annotation.WorkerThread
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import app.ultimatelauncher.colors.ColorLook
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.colors.Palettes
import app.ultimatelauncher.ease.SolidBackgrounds
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.glass.GlassLayer
import app.ultimatelauncher.glass.GlassLook
import app.ultimatelauncher.icons.SymbolColor
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.LauncherAppState
import com.android.launcher3.R
import com.android.launcher3.icons.cache.CacheLookupFlag.Companion.DEFAULT_LOOKUP_FLAG
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.util.Themes

/** What the search bar in the dock is made of. */
enum class SearchBarStyle(@StringRes val label: Int, val glass: GlassKind? = null) {
    /** Changes with the glass of the dock. It has one color while the dock isn't made of glass. */
    DOCK(R.string.search_bar_like_dock),
    COLOR(R.string.dock_style_color),
    THEME(R.string.dock_style_theme, GlassKind.THEME),
    GLASS(R.string.dock_style_glass, GlassKind.GLASS),
    CLEAR(R.string.glass_clear, GlassKind.CLEAR),
    FROSTED(R.string.glass_frosted, GlassKind.FROSTED),
    LIQUID(R.string.glass_liquid, GlassKind.LIQUID),
}

/** What the dock is made of, or null if that's no glass. */
val UltimateSettings.dockGlassKind get() = dockStyle.value.glass?.takeIf { hotseatBG.value }

/** The colors and shapes of the search bar as the user set them. */
class SearchBarLook(private val context: Context) {
    private val s = UltimateSettings.get(context)
    private val isLikeDock = s.dockSearchStyle.value == SearchBarStyle.DOCK
    private val glass = if (isLikeDock) {
        s.dockGlassKind?.let { s.dockGlass.getLook(context, it) }
    } else {
        s.dockSearchStyle.value.glass?.let { s.dockSearchGlass.getLook(context, it) }
    }
    private val hasThemeColors = s.themedHotseatQsb.value

    val textColor = when {
        glass != null -> SymbolColor.findTextColor(context, glass)
        ColorUtils.calculateLuminance(getFillColor()) > 0.4 -> 0xFF1F1F1F.toInt()
        else -> 0xFFE8E8E8.toInt()
    }

    private val isOnDark = ColorUtils.calculateLuminance(textColor) > 0.5

    private fun getFillColor() = if (hasThemeColors) Themes.getColorBackgroundFloating(context) else Themes.getAttrColor(context, R.attr.qsbFillColor)

    fun createBackground(view: View, height: Int): Drawable {
        val radius = height / 2f * s.hotseatQsbCornerRadius.value
        val opacity = SolidBackgrounds.findOpacity(context, s.hotseatQsbAlpha.value / 100f)
        val shape = GradientDrawable().apply {
            cornerRadius = radius
            setColor(
                when {
                    glass == null -> ColorUtils.setAlphaComponent(getFillColor(), (opacity * 255).toInt())

                    // Otherwise only its edge would show on the same glass
                    isLikeDock -> ColorUtils.setAlphaComponent(textColor, LIKE_DOCK_ALPHA)

                    else -> Color.TRANSPARENT
                },
            )
            val outline = s.hotseatQsbStrokeWidth.value.toInt()
            if (outline > 0) setStroke(outline, s.strokeColorStyle.value.let { Palettes.get(context).current.blackOrWhiteFor(it, isOnDark) ?: it.getColor(context) })
        }
        val content = if (glass != null) LayerDrawable(arrayOf(Glass(view, glass, radius), shape)) else shape
        val mask = GradientDrawable().apply {
            cornerRadius = radius
            setColor(Color.WHITE)
        }
        return RippleDrawable(ColorStateList.valueOf(ColorUtils.setAlphaComponent(textColor, 40)), content, mask)
    }

    /** Stops what [createBackground] started. */
    fun release(background: Drawable?) {
        val content = (background as? RippleDrawable)?.takeIf { it.numberOfLayers > 0 }?.getDrawable(0)
        ((content as? LayerDrawable)?.getDrawable(0) as? Glass)?.release()
    }

    /** The logo of a search with the colors of the launcher, if the user wants that. */
    fun loadLogo(app: SearchApp): Drawable? {
        val logo = (if (hasThemeColors) app.plainLogo else app.logo) ?: return null
        val isTinted = hasThemeColors || app == SearchApp.LAUNCHER
        // Glass can have almost the same color as some parts of the logo
        val isPlain = glass != null && isTinted && (app == SearchApp.LAUNCHER || LauncherColors.searchSymbols(context, isOnDark).any { !SymbolColor.isVisible(context, it, glass) })
        return loadIcon(context, logo, isTinted, textColor.takeIf { isPlain }, isOnDark)
    }

    fun loadVoiceIcon(app: SearchApp) = loadButton(if (app.isGoogle) R.drawable.ic_mic_color else R.drawable.ic_mic_flat, hasThemeColors || !app.isGoogle)

    fun loadLensIcon() = loadButton(R.drawable.ic_lens_color, hasThemeColors)

    private fun loadButton(@DrawableRes icon: Int, isTinted: Boolean) = loadIcon(context, icon, isTinted, textColor.takeIf { glass != null }, isOnDark)

    private class Glass(view: View, look: GlassLook, private val radius: Float) : Drawable() {
        private val layer = GlassLayer(view, look, onChange = ::invalidateSelf)
        private val area = RectF()

        fun release() = layer.release()

        override fun draw(canvas: Canvas) {
            area.set(bounds)
            layer.draw(canvas, area, radius)
        }

        override fun setAlpha(alpha: Int) = Unit

        override fun setColorFilter(colorFilter: ColorFilter?) = Unit

        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    companion object {
        private const val LIKE_DOCK_ALPHA = 24

        /**
         * Loads the logo of a search or one of its buttons.
         *
         * @param isTinted if it gets the colors of the launcher.
         * @param color a single color for everything.
         * @param isOnDark whether something dark is behind it.
         */
        fun loadIcon(context: Context, @DrawableRes icon: Int, isTinted: Boolean, color: Int? = null, isOnDark: Boolean = ColorLook.of(context).isDark): Drawable {
            val drawable = ResourcesCompat.getDrawable(context.resources, icon, context.theme)!!.mutate()
            if (color != null) {
                drawable.setTint(color)
            } else if (isTinted && drawable is LayerDrawable) {
                val parts = listOf(R.id.qsbIconTintPrimary, R.id.qsbIconTintSecondary, R.id.qsbIconTintTertiary, R.id.qsbIconTintQuaternary)
                val colors = parts.zip(LauncherColors.searchSymbols(context, isOnDark)).toMap()
                repeat(drawable.numberOfLayers) { index ->
                    colors[drawable.getId(index)]?.let(drawable.getDrawable(index)::setTint)
                }
            } else if (isTinted) {
                drawable.setTint(LauncherColors.accent(context))
            }
            return drawable
        }

        /** The icon of the app that belongs to [target]. Only for the thread of the model, like all icons. */
        @WorkerThread
        fun loadAppIcon(context: Context, target: SearchTarget): Drawable? {
            val packageName = target.packageName ?: return null
            val key = target.key
            return try {
                val activities = context.getSystemService(LauncherApps::class.java).getActivityList(packageName, key?.user ?: Process.myUserHandle())
                val activity = activities.firstOrNull { it.componentName == key?.componentName }
                    // For a widget. The Google app also has an icon for its voice search
                    ?: activities.firstOrNull { "${it.label}" == "${it.applicationInfo.loadLabel(context.packageManager)}" }
                    ?: activities.firstOrNull()
                if (activity == null) {
                    context.packageManager.getApplicationIcon(packageName)
                } else {
                    val app = AppInfo(context, activity, activity.user)
                    LauncherAppState.getInstance(context).iconCache.getTitleAndIcon(app, DEFAULT_LOOKUP_FLAG)
                    app.newIcon(context)
                }
            } catch (_: PackageManager.NameNotFoundException) {
                null
            } catch (_: SecurityException) {
                // The work apps may be turned off
                null
            }
        }
    }
}
