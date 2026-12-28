package app.ultimatelauncher.presets

import androidx.annotation.StringRes
import app.ultimatelauncher.grid.HomeGrid
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.themes.HomePlan
import app.ultimatelauncher.themes.Look
import app.ultimatelauncher.themes.Recipe
import app.ultimatelauncher.themes.Theme

/** What a [Preset] can change. The user decides about each of them. */
enum class PresetPart {
    /** The columns and rows of the home screen. */
    GRID,
    GESTURES,

    /** Colors, glass, icons and texts. */
    LOOK,
    WALLPAPER,
}

/**
 * A whole launcher to start with: what is where, how the app drawer works and what the gestures do. A theme only
 * changes how that looks.
 *
 * @property strengths what makes it special, in a few words each.
 * @property placement the dock, the search and the app drawer.
 * @property gestures only the ones that aren't as usual.
 * @property lookExtras what belongs to the look, but not to a [recipe].
 */
class Preset(
    val id: String,
    @param:StringRes val name: Int,
    @param:StringRes val description: Int,
    val strengths: List<Int>,
    val grid: HomeGrid,
    private val recipe: Recipe,
    private val placement: Look.Builder.(UltimateSettings) -> Unit,
    private val gestures: Look.Builder.(UltimateSettings) -> Unit = {},
    private val lookExtras: Look.Builder.(UltimateSettings) -> Unit = {},
) {
    fun toTheme(name: String, s: UltimateSettings): Theme {
        val extras = Look.build { lookExtras(s) }
        val theme = recipe.toTheme(id, name, s)
        return theme.copy(look = theme.look.withOnes(extras, s.look.filter { it in extras }))
    }

    /** For the picture of it. */
    fun getPlan(s: UltimateSettings): HomePlan {
        val places = Look.build { placement(s) }
        return HomePlan(grid.columns, grid.dock, places[s.hasDockSearch], places[s.hasTwoSearchParts], places[s.smartspaceSize])
    }

    /** Changes the settings for the chosen [parts]. The look isn't one of them, see [toTheme]. */
    internal fun changeSettings(s: UltimateSettings, parts: Set<PresetPart>, dockIcons: Int) {
        Look.build { placement(s) }.restore(getPlaces(s))
        if (PresetPart.GESTURES in parts) Look.build { gestures(s) }.restore(getGestures(s))
        // The menus go with the rest of the look
        if (PresetPart.LOOK in parts) s.hasMenuTransparency.reset()
        if (PresetPart.GRID in parts) {
            s.workspaceColumns.set(grid.columns)
            s.workspaceRows.set(grid.rows)
            // Whatever has no place in it goes to the home screen
            s.hotseatColumns.set(maxOf(grid.dock, minOf(dockIcons, grid.columns + 1)))
        }
    }

    companion object {
        /** What a preset puts back to normal if it doesn't change it. */
        private fun getPlaces(s: UltimateSettings): List<Setting<*>> = with(s) {
            listOf(
                isHotseatEnabled, hotseatRows, dockPages, hasDockSearch, hasTwoSearchParts, sideDock, enableSmartspace, smartspaceSize, lockHomeScreen,
                drawerList, drawerPages, drawerColumns.setting, drawerIconSizeFactor, showIconLabelsInDrawer, drawerIconLabelSizeFactor, drawerAlphabetStrip, drawerSearchPlace, categoriesPerRow,
                showSuggestedAppsInDrawer, homeIconLabelFolderSizeFactor,
            )
        }

        private fun getGestures(s: UltimateSettings): List<Setting<*>> = with(s) {
            listOf(swipeUpAction, bottomEdgeAction, swipeDownAction, doubleTapAction, twoFingerSwipeUpAction, twoFingerSwipeDownAction, pinchInAction, pinchOutAction, multiFingerGestures)
        }
    }
}
