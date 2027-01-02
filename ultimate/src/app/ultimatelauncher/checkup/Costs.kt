package app.ultimatelauncher.checkup

import android.app.WallpaperManager
import android.content.Context
import androidx.annotation.StringRes
import app.ultimatelauncher.gestures.PhoneService
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.glass.GlassSettings
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.util.AnimationSpeed
import app.ultimatelauncher.video.VideoWallpaper
import com.android.launcher3.R
import com.android.launcher3.widget.LauncherAppWidgetHostView

/** Something that is on and needs more energy, memory or time than the rest. The [id] is saved with the results of tests. */
enum class Cost(val id: String, @param:StringRes val title: Int, @param:StringRes val description: Int, val route: Route?) {
    VIDEO("video", R.string.cost_video, R.string.cost_video_description, Route.VideoWallpaper),
    LIVE_WALLPAPER("live_wallpaper", R.string.cost_live_wallpaper, R.string.cost_live_wallpaper_description, null),
    LIQUID_GLASS("liquid_glass", R.string.cost_liquid_glass, R.string.cost_liquid_glass_description, Route.Glass),
    WIDGETS("widgets", R.string.cost_widgets, R.string.cost_widgets_description, Route.Widgets),
    PANEL("panel", R.string.cost_panel, R.string.cost_panel_description, Route.DynamicPanel),
    SLOW_ANIMATIONS("slow_animations", R.string.cost_slow_animations, R.string.cost_slow_animations_description, Route.Animations),
}

object Costs {
    /** With more of them, starting takes noticeably longer. */
    private const val MANY_WIDGETS = 8

    /** What is on now. The most expensive ones come first. */
    fun find(context: Context): List<Cost> {
        val s = UltimateSettings.get(context)
        return buildList {
            if (VideoWallpaper.isInUse(context)) {
                add(Cost.VIDEO)
            } else if (WallpaperManager.getInstance(context).wallpaperInfo != null) {
                add(Cost.LIVE_WALLPAPER)
            }
            if (usesLiquidGlass(s)) add(Cost.LIQUID_GLASS)
            if (countWidgets() >= MANY_WIDGETS) add(Cost.WIDGETS)
            if (s.sideDock.value && s.sideDockEverywhere.value && PhoneService.running != null) add(Cost.PANEL)
            if (s.animationDuration.value > AnimationSpeed.DEFAULT_DURATION) add(Cost.SLOW_ANIMATIONS)
        }
    }

    private fun usesLiquidGlass(s: UltimateSettings): Boolean {
        if (s.solidBackgrounds.value) return false
        val places: List<GlassSettings> = listOf(s.widgetGlass, s.folderGlass, s.drawerGlass, s.menuGlass)
        return places.any { it.kind.value == GlassKind.LIQUID } || s.hotseatBG.value && s.dockStyle.value.glass == GlassKind.LIQUID
    }

    private fun countWidgets(): Int {
        var count = 0
        HomeActivity.current?.workspace?.mapOverItems { _, view ->
            if (view is LauncherAppWidgetHostView) count++
            false
        }
        return count
    }
}
