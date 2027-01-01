package app.ultimatelauncher.settings.pages

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.ChoiceRow
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.RadioRow
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.needs
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R

/** Where the icons have the colors of the wallpaper. */
internal enum class ThemedIcons(@StringRes val label: Int, val onHomeScreen: Boolean, val inDrawer: Boolean) {
    OFF(R.string.themed_icons_off_label, onHomeScreen = false, inDrawer = false),
    HOME(R.string.themed_icons_home_label, onHomeScreen = true, inDrawer = false),
    EVERYWHERE(R.string.themed_icons_home_and_drawer_label, onHomeScreen = true, inDrawer = true),
}

@Composable
internal fun themedIcons(s: UltimateSettings): ThemedIcons {
    val onHomeScreen by s.themedIcons.asState()
    val inDrawer by s.drawerThemedIcons.asState()
    return ThemedIcons.entries.firstOrNull { it.onHomeScreen == onHomeScreen && it.inDrawer == inDrawer } ?: ThemedIcons.OFF
}

internal fun themedIconsPage(s: UltimateSettings) = page(R.string.themed_icon_title) {
    val areOn: Condition = { themedIcons(s) != ThemedIcons.OFF }
    group(footer = R.string.themed_icons_description) {
        ThemedIcons.entries.forEach { option ->
            custom(option.label) {
                RadioRow(
                    title = text(option.label),
                    isChosen = themedIcons(s) == option,
                    onChoose = {
                        s.themedIcons.set(option.onHomeScreen)
                        s.drawerThemedIcons.set(option.inDrawer)
                    },
                )
            }
        }
    }
    group(R.string.themed_icons_group, isVisible = areOn) {
        // The pack has nothing to add if all icons are made from the normal ones
        val usesPack = needs(R.string.enforce_themed_icons_title) { !s.forceIconMonochrome.asState().value }
        custom(R.string.themed_icons_source_title, obstacle = usesPack) { ThemedIconPack(s) }
        choice(
            s.prioritizeThemedIconSource,
            R.string.what_to_apply_first,
            listOf(Option(false) { text(R.string.themed_icons_system) }, Option(true) { text(R.string.themed_icons_source_title) }),
            R.string.what_to_apply_first_description,
            obstacle = usesPack,
        )
        switch(s.forceIconMonochrome, R.string.enforce_themed_icons_title, R.string.enforce_themed_icons_description)
        switch(s.transparentIconBackground, R.string.transparent_background_icons_label, R.string.transparent_background_icons_description)
    }
}

@Composable
private fun ThemedIconPack(s: UltimateSettings) {
    val title = text(R.string.themed_icons_source_title)
    val packs = rememberIconPacks { findThemed() }.orEmpty()
    val chosen by s.themedIconPackPackage.asState()
    if (packs.isEmpty()) {
        SettingRow(title, summary = text(R.string.no_themed_icons_pack), isEnabled = false)
        return
    }
    ChoiceRow(
        title = title,
        value = chosen,
        options = listOf(Option("") { text(R.string.themed_icons_off_label) }) + packs.map { pack -> Option(pack.packageName) { pack.label } },
        onChoose = s.themedIconPackPackage::set,
        end = packs.firstOrNull { it.packageName == chosen }?.let { { PackPicture(it) } },
    )
}
