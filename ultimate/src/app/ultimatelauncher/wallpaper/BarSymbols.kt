package app.ultimatelauncher.wallpaper

import android.graphics.Color
import android.graphics.RectF
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import app.ultimatelauncher.colors.ColorLook
import app.ultimatelauncher.colors.Readable
import app.ultimatelauncher.icons.SymbolColor
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherState
import com.android.launcher3.util.SystemUiController.FLAG_DARK_NAV
import com.android.launcher3.util.SystemUiController.FLAG_DARK_STATUS
import com.android.launcher3.util.SystemUiController.FLAG_LIGHT_NAV
import com.android.launcher3.util.SystemUiController.FLAG_LIGHT_STATUS
import com.android.launcher3.util.SystemUiController.UI_STATE_BASE_WINDOW

/**
 * The clock and the symbols of Android at the top of the screen, and what it shows at the bottom. They look like the texts
 * on the home screen, see [HomeTone], but only where that can be seen: Android draws them, so nothing can be around them
 * that helps.
 */
class BarSymbols(private val launcher: Launcher) {
    private val settings = UltimateSettings.get(launcher)
    private val look = ColorLook.of(launcher)
    private val behind = WallpaperBehind(launcher)

    /** Call this after each change of the wallpaper, and when the size of the screen is known. */
    fun update() {
        val isStatusDark = isStatusDark()
        val isNavigationDark = areDark(look.hasDarkText, findBehindNavigation())
        launcher.rootView.sysUiScrim.setHasTopShadow(!isStatusDark)
        launcher.systemUiController?.updateUiState(UI_STATE_BASE_WINDOW, getStatusFlag(isStatusDark) or getNavigationFlag(isNavigationDark))
    }

    /** What is right while the app drawer is open. Held upright, it ends below the clock and only darkens what is there. */
    fun findFlagsInDrawer(): Int {
        fun areDarkOn(colors: List<Int>) = Readable.fitSymbols(!look.isDark, colors.ifEmpty { listOf(SymbolColor.findWallpaper(launcher)) }.map { SymbolColor.findDrawerOver(launcher, it) })
        val status = if (launcher.deviceProfile.shouldShowAllAppsOnSheet()) {
            findStatusFlagUnder(LauncherState.ALL_APPS.getWorkspaceScrimColor(launcher).backgroundColor)
        } else {
            getStatusFlag(areDarkOn(findBehindStatusBar()))
        }
        return status or getNavigationFlag(areDarkOn(findBehindNavigation()))
    }

    /** While something with this color lies on the home screen. */
    fun findStatusFlagUnder(@ColorInt cover: Int) = getStatusFlag(isStatusDark(cover))

    private fun isStatusDark(@ColorInt cover: Int = Color.TRANSPARENT) = areDark(look.hasDarkText || settings.darkStatusBar.value, findBehindStatusBar(), cover)

    /** @param colors is empty if the launcher can't see the wallpaper. Then only what Android says about it can speak against dark ones. */
    private fun areDark(areWanted: Boolean, colors: List<Int>, @ColorInt cover: Int = Color.TRANSPARENT): Boolean {
        fun fits(areDark: Boolean, all: List<Int>) = Readable.fitSymbols(areDark, all.map { ColorUtils.compositeColors(cover, it) })
        return if (colors.isEmpty()) areWanted && fits(true, listOf(SymbolColor.findWallpaper(launcher))) else fits(areWanted, colors)
    }

    private fun findBehindStatusBar() = findColors(0f, launcher.deviceProfile.insets.top.toFloat())

    private fun findBehindNavigation() = launcher.rootView.height.toFloat().let { findColors(it - launcher.deviceProfile.insets.bottom, it) }

    /** The wallpaper between these heights. It can be bright on one side and dark on the other. */
    private fun findColors(top: Float, bottom: Float): List<Int> {
        val width = launcher.rootView.width.toFloat()
        if (width == 0f || bottom <= top) return emptyList()
        return PARTS.mapNotNull { (left, right) -> behind.getColorOnScreen(RectF(left * width, top, right * width, bottom)) }
    }

    private fun getStatusFlag(isDark: Boolean) = if (isDark) FLAG_LIGHT_STATUS else FLAG_DARK_STATUS

    private fun getNavigationFlag(isDark: Boolean) = if (isDark) FLAG_LIGHT_NAV else FLAG_DARK_NAV

    private companion object {
        /** The clock is on the left and the battery on the right. Most phones have a camera in the middle. */
        val PARTS = listOf(0f to 0.2f, 0.2f to 0.4f, 0.6f to 0.8f, 0.8f to 1f)
    }
}
