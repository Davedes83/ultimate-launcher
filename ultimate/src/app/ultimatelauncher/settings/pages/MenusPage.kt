package app.ultimatelauncher.settings.pages

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import app.ultimatelauncher.folder.PictureChoice
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.popup.MenuStyle
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.GroupBuilder
import app.ultimatelauncher.settings.ui.SliderUnit
import app.ultimatelauncher.settings.ui.and
import app.ultimatelauncher.settings.ui.needs
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R

/** The menus that open when the user holds something on the home screen. */
internal fun menusPage(s: UltimateSettings) = page(R.string.menus_label) {
    group(R.string.menus_arrangement, R.string.menus_arrangement_description) {
        style(s.iconMenuStyle, R.string.menu_of_icons)
        style(s.homeMenuStyle, R.string.menu_of_home)
        switch(s.iconMenuSymbols, R.string.icon_menu_symbols, R.string.icon_menu_symbols_description)
    }
    group(R.string.widgets_background) {
        glass(s, s.menuGlass, hasTransparency = false)
        switch(s.hasMenuTransparency, R.string.menu_own_transparency, R.string.menu_own_transparency_description, obstacle = notSolid(s))
        slider(s.menuTransparency, R.string.glass_transparency, 0..90, 5, SliderUnit.PERCENT, R.string.menu_transparency_description, obstacle = notSolid(s) and needs(R.string.menu_own_transparency) { s.hasMenuTransparency.asState().value })
        wallpaperAccess { s.menuGlass.kind.asState().value.needsWallpaper }
        color(s.menuColor, R.string.menu_color, R.string.menu_color_description, isVisible = { !s.sameLook.asState().value && s.menuGlass.kind.asState().value == GlassKind.NONE })
    }
    group(R.string.menus_contents) {
        link(Route.IconMenu, R.string.menu_of_apps, R.string.menu_of_apps_description)
        link(Route.HomeMenu, R.string.menu_of_home, R.string.edit_menu_items_description)
    }
}

private fun GroupBuilder.style(setting: Setting<MenuStyle>, @StringRes title: Int) = custom(title, R.string.menus_arrangement_description) {
    val chosen by setting.asState()
    PictureChoice(text(title), MenuStyle.entries, chosen, setting::set, { text(it.label) }) { style, colors -> drawMenu(style, colors) }
}

private fun DrawScope.drawMenu(style: MenuStyle, colors: List<Color>) {
    val unit = size.width / 28
    val (card, symbol, line) = Triple(colors[0], colors[1], colors[1].copy(alpha = 0.35f))
    fun box(color: Color, x: Float, y: Float, width: Float, height: Float, corner: Float) = drawRoundRect(color, Offset(x * unit, y * unit), Size(width * unit, height * unit), CornerRadius(corner * unit))
    fun row(y: Float, isSymbolLast: Boolean = false) {
        drawCircle(symbol, 1.5f * unit, Offset((if (isSymbolLast) 22 else 6) * unit, y * unit))
        box(line, if (isSymbolLast) 5f else 9.5f, y - 0.7f, 12f, 1.4f, 0.7f)
    }
    when (style) {
        MenuStyle.CARDS -> {
            box(card, 1f, 1f, 26f, 8f, 3f)
            box(card, 1f, 10f, 26f, 15f, 3f)
            listOf(5f, 14.5f, 20.5f).forEach { row(it) }
        }

        MenuStyle.ONE -> {
            box(card, 1f, 2f, 26f, 24f, 5f)
            listOf(7f, 14f, 21f).forEach { row(it) }
        }

        MenuStyle.COMPACT -> {
            box(card, 1f, 2f, 26f, 24f, 3.5f)
            listOf(5f, 11f, 17f, 23f).forEach { row(it, isSymbolLast = true) }
            listOf(8f, 14f, 20f).forEach { box(line, 1f, it - 0.2f, 26f, 0.4f, 0f) }
        }

        MenuStyle.TILES -> {
            box(card, 1f, 2f, 26f, 24f, 5f)
            repeat(6) {
                val x = 3f + it % 3 * 7.6f
                val y = 4.2f + it / 3 * 10.2f
                box(line.copy(alpha = 0.2f), x, y, 6.8f, 9.2f, 2f)
                drawCircle(symbol, 1.5f * unit, Offset((x + 3.4f) * unit, (y + 3.4f) * unit))
                box(line, x + 1.4f, y + 6.4f, 4f, 1.2f, 0.6f)
            }
        }
    }
}
