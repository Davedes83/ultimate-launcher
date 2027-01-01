package app.ultimatelauncher.settings.pages

import android.view.ContextThemeWrapper
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.ultimatelauncher.dock.search.DockSearchBar
import app.ultimatelauncher.dock.search.SearchBarStyle
import app.ultimatelauncher.dock.search.SearchTarget
import app.ultimatelauncher.dock.search.dockGlassKind
import app.ultimatelauncher.dock.search.getName
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.ChoiceRow
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.GroupBuilder
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.SliderUnit
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.and
import app.ultimatelauncher.settings.ui.hideFromReaders
import app.ultimatelauncher.settings.ui.needs
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.rememberWallpaper
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R
import com.android.launcher3.util.Themes
import com.google.accompanist.drawablepainter.rememberDrawablePainter

internal fun dockSearchPage(s: UltimateSettings) = page(R.string.search_dock_label) {
    val hasDock: Condition = { s.isHotseatEnabled.asState().value }
    val isShown: Condition = { hasDock() && s.hasDockSearch.asState().value }
    val isSplit: Condition = { s.hasTwoSearchParts.asState().value }
    group(isVisible = { !hasDock() }) {
        action(R.string.show_hotseat_title, R.string.enable_dock_to_access_qsb_settings) { s.isHotseatEnabled.set(true) }
    }
    preview(isVisible = isShown) { SearchBarPreview() }
    group(isVisible = hasDock) {
        switch(s.hasDockSearch, R.string.search_bar_show, R.string.search_bar_show_description)
        switch(s.hasTwoSearchParts, R.string.search_two_parts, R.string.search_two_parts_description, obstacle = needs(R.string.search_bar_show) { s.hasDockSearch.asState().value })
    }
    group(isVisible = isShown) {
        link(Route.DockSearchPart(), R.string.search_part_opens, R.string.search_part_opens_description, isVisible = { !isSplit() }) { nameOf(s.firstSearchTarget) }
        link(Route.DockSearchPart(), R.string.search_part_left, R.string.search_part_left_description, isVisible = isSplit) { nameOf(s.firstSearchTarget) }
        link(Route.DockSearchPart(isSecond = true), R.string.search_part_right, R.string.search_part_right_description, isVisible = isSplit) { nameOf(s.secondSearchTarget) }
        slider(s.firstSearchShare, R.string.search_part_share, 30..70, 2, SliderUnit.PERCENT, R.string.search_part_share_description, isSplit)
        action(R.string.search_part_swap, R.string.search_part_swap_description, isVisible = isSplit) {
            val first = s.firstSearchTarget.value
            s.firstSearchTarget.set(s.secondSearchTarget.value)
            s.secondSearchTarget.set(first)
            s.firstSearchShare.set(100 - s.firstSearchShare.value)
        }
    }
    group(R.string.style, isVisible = isShown) {
        custom(R.string.dock_style) {
            val askForAccess = rememberAccessQuestion()
            ChoiceRow(text(R.string.dock_style), s.dockSearchStyle.asState().value, SearchBarStyle.entries.map { Option(it) { text(it.label) } }, {
                it.glass?.let { new -> s.dockSearchGlass.fitTransparency(s.dockSearchStyle.value.glass, new) }
                s.dockSearchStyle.set(it)
                askForAccess(if (it == SearchBarStyle.DOCK) s.dockGlassKind else it.glass)
            }, summary = text(R.string.dock_search_style_description))
        }
        glassTint(s, s.dockSearchGlass) { s.dockSearchStyle.asState().value.glass != null }
        wallpaperAccess { searchBarGlass(s)?.needsWallpaper == true }
        switch(s.showSearchNames, R.string.search_part_names, R.string.search_part_names_description, obstacle = needs(R.string.search_two_parts, isMet = isSplit))
        switch(s.themedHotseatQsb, R.string.apply_accent_color_label, R.string.apply_accent_color_description)
        slider(s.hotseatQsbCornerRadius, R.string.corner_radius_label, 0f..1f, 0.05f, summary = R.string.corner_radius_description)
        slider(s.hotseatQsbAlpha, R.string.qsb_hotseat_background_transparency, 0..100, 5, SliderUnit.PERCENT, R.string.background_opacity_description, obstacle = needs(R.string.dock_style) { searchBarGlass(s) == null } and notSolid(s))
        slider(s.hotseatQsbStrokeWidth, R.string.qsb_hotseat_stroke_width, 0f..10f, 1f, SliderUnit.NONE, R.string.qsb_hotseat_stroke_width_description)
        color(s.strokeColorStyle, R.string.qsb_hotseat_stroke_color, R.string.search_outline_color_description, obstacle = needs(R.string.qsb_hotseat_stroke_width) { s.hotseatQsbStrokeWidth.asState().value > 0f })
    }
}

/** The glass that the search bar has now, or null if it has one color. */
@Composable
private fun searchBarGlass(s: UltimateSettings): GlassKind? {
    val style = s.dockSearchStyle.asState().value
    val dockGlass = s.dockStyle.asState().value.glass?.takeIf { s.hotseatBG.asState().value }
    return if (style == SearchBarStyle.DOCK) dockGlass else style.glass
}

/** Lets the dock keep its glass without the search bar. */
internal fun GroupBuilder.searchBarGlassSwitch(s: UltimateSettings, isVisible: Condition) = custom(R.string.search_bar_glass, isVisible = isVisible) {
    val style = s.dockSearchStyle.asState().value
    SwitchRow(
        title = text(R.string.search_bar_glass),
        isOn = style != SearchBarStyle.COLOR,
        onChange = { s.dockSearchStyle.set(if (it) SearchBarStyle.DOCK else SearchBarStyle.COLOR) },
        summary = text(style.label),
    )
}

@Composable
private fun nameOf(target: Setting<SearchTarget>) = target.asState().value.getName(LocalContext.current)

/** The search bar itself. It follows all settings, but it doesn't open anything here. */
@Composable
internal fun SearchBarPreview() {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .height(112.dp)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .hideFromReaders(),
        contentAlignment = Alignment.Center,
    ) {
        Image(rememberDrawablePainter(rememberWallpaper()), null, Modifier.matchParentSize(), Alignment.BottomCenter, ContentScale.Crop)
        AndroidView(
            factory = { DockSearchBar(ContextThemeWrapper(context, Themes.getActivityThemeRes(context))).hideFromReaders() },
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(dimensionResource(R.dimen.qsb_widget_height) - 12.dp),
        )
    }
}
