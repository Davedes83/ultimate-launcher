package app.ultimatelauncher.feed

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.view.ContextThemeWrapper
import android.view.View
import androidx.compose.ui.graphics.toArgb
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.colors.Palettes
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.pageeffects.ScreenEffect
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.theme.toColorScheme
import com.android.launcher3.InsettableFrameLayout
import com.android.launcher3.Utilities
import com.android.launcher3.util.Executors.MAIN_EXECUTOR
import com.android.launcher3.util.Executors.UI_HELPER_EXECUTOR

/**
 * Follows the finger next to the home screen until the app called [name] opens on top of it. It has the color and the icon
 * of the app, like the screen that Android shows while an app starts.
 *
 * The app can't come in like that itself: only launchers that came with the phone can choose how the window of another app
 * moves.
 */
@SuppressLint("ViewConstructor")
internal class StartingPage(private val launcher: HomeActivity, val name: String) : View(launcher) {
    private class Look(val color: Int, val icon: Drawable?)

    private val effect = ScreenEffect(this)
    private val isRtl = Utilities.isRtl(resources)
    private val paint = Paint().apply { color = LauncherColors.background(launcher) }
    private var icon: Drawable? = null

    init {
        visibility = INVISIBLE
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        UI_HELPER_EXECUTOR.execute {
            val look = findLook()
            MAIN_EXECUTOR.execute {
                paint.color = look.color
                icon = look.icon
                invalidate()
            }
        }
    }

    fun show() {
        // The page on the right is on top, like on the home screen
        val root = launcher.rootView
        val params = InsettableFrameLayout.LayoutParams(InsettableFrameLayout.LayoutParams.MATCH_PARENT, InsettableFrameLayout.LayoutParams.MATCH_PARENT)
        root.addView(this, if (isRtl) root.childCount else 0, params.apply { ignoreInsets = true })
    }

    fun remove() = launcher.rootView.removeView(this)

    /** @param progress from 0 for one screen away to 1 for the whole screen. */
    fun moveTo(progress: Float) {
        effect.moveTo(if (isRtl) 1 - progress else progress - 1)
        alpha = effect.alpha
        visibility = if (progress > 0f) VISIBLE else INVISIBLE
    }

    override fun onDraw(canvas: Canvas) {
        effect.apply(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        val icon = icon ?: return
        val half = (ICON_DP * resources.displayMetrics.density / 2).toInt()
        icon.setBounds(width / 2 - half, height / 2 - half, width / 2 + half, height / 2 + half)
        icon.draw(canvas)
    }

    private fun findLook(): Look {
        if (name == LeftPages.INFO) return Look(findInfoPageColor(), null)
        // The app doesn't know about a dark mode that's only for the launcher
        val context = launcher.applicationContext
        val color = try {
            findWindowColor(context)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        } catch (_: Resources.NotFoundException) {
            null
        }
        val icon = try {
            context.packageManager.getApplicationIcon(name)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
        return Look(color ?: LauncherColors.background(launcher), icon)
    }

    private fun findInfoPageColor() = Palettes.get(launcher).current
        .toColorScheme(Utilities.isDarkTheme(launcher), UltimateSettings.get(launcher).pureBlack.value).surface.toArgb()

    private fun findWindowColor(context: Context): Int? {
        val activity = LeftPages.getOpenIntent(context, name)?.component ?: return null
        val theme = context.packageManager.getActivityInfo(activity, 0).themeResource
        val attributes = ContextThemeWrapper(context.createPackageContext(name, 0), theme).obtainStyledAttributes(WINDOW_COLORS)
        return try {
            WINDOW_COLORS.indices.reversed().firstNotNullOfOrNull { (attributes.getDrawable(it) as? ColorDrawable)?.color?.takeIf { color -> Color.alpha(color) == 255 } }
        } finally {
            attributes.recycle()
        }
    }

    private companion object {
        const val ICON_DP = 96

        /** Sorted by their numbers, because Android doesn't find them otherwise. The last one counts first. */
        @SuppressLint("InlinedApi")
        val WINDOW_COLORS = intArrayOf(android.R.attr.windowBackground, android.R.attr.windowSplashScreenBackground)
    }
}
