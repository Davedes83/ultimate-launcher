package app.ultimatelauncher.themes

import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.widgets.WidgetCorners

/** A theme of somebody else can't make something so large or small that the launcher is of no use, even by mistake. */
internal fun Look.withinLimits(s: UltimateSettings): Look {
    val decimals = mapOf(
        s.homeIconSizeFactor to 0.5f..1.5f,
        s.homeIconLabelSizeFactor to 0.5f..1.5f,
        s.packSymbolSize to 0.6f..1.6f,
        s.coloredBackgroundLightness to 0f..1f,
        s.hotseatBackgroundCornerRadius to 0f..100f,
        s.hotseatQsbCornerRadius to 0f..1f,
        s.hotseatQsbStrokeWidth to 0f..10f,
        s.folderPreviewBackgroundOpacity to 0f..1f,
        s.folderBackgroundOpacity to 0f..1f,
        s.drawerOpacity to 0f..1f,
    )
    val percents = listOf(s.widgetGlass, s.dockGlass, s.dockSearchGlass, s.sideDockGlass, s.folderGlass, s.drawerGlass, s.menuGlass, s.everywhereGlass).map { it.transparency }
    val sides = listOf(s.hotseatBGHorizontalInsetLeft, s.hotseatBGHorizontalInsetRight).associateWith { -50..100 }
    val insets = listOf(s.hotseatBGVerticalInsetTop, s.hotseatBGVerticalInsetBottom)
    val numbers = (percents + insets + s.hotseatBGAlpha + s.hotseatQsbAlpha).associateWith { 0..100 } + sides + (s.widgetCorners to 0..WidgetCorners.MAX)
    fun <T : Comparable<T>> Look.limit(limits: Map<Setting<T>, ClosedRange<T>>) = limits.entries.fold(this) { look, (setting, range) ->
        // One that isn't a number at all is larger than everything
        if (setting !in look || look[setting] in range) look else look.with(setting, if (look[setting] < range.start) range.start else range.endInclusive)
    }
    return limit(decimals).limit(numbers)
}
