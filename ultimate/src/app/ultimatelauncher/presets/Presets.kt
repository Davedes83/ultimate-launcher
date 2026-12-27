package app.ultimatelauncher.presets

import android.content.Context
import android.util.Log
import app.ultimatelauncher.backup.Backup
import app.ultimatelauncher.backup.BackupPart
import app.ultimatelauncher.backup.LayoutHistory
import app.ultimatelauncher.backup.Restorer
import app.ultimatelauncher.colors.ColorSource
import app.ultimatelauncher.colors.PaletteStyle
import app.ultimatelauncher.drawer.DrawerSearchPlace
import app.ultimatelauncher.folder.FolderIconStyle
import app.ultimatelauncher.fonts.FlexFont
import app.ultimatelauncher.gestures.SimpleAction
import app.ultimatelauncher.glance.GlancePosition
import app.ultimatelauncher.glance.GlanceStyle
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.grid.HomeGrid
import app.ultimatelauncher.icons.IconShape
import app.ultimatelauncher.pageeffects.PageEffect
import app.ultimatelauncher.popup.MenuStyle
import app.ultimatelauncher.settings.Reload
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.themes.ArtKind
import app.ultimatelauncher.themes.ArtPair
import app.ultimatelauncher.themes.Recipe
import app.ultimatelauncher.themes.Recipe.IconColors
import app.ultimatelauncher.themes.SameLook
import app.ultimatelauncher.themes.SavedThemes
import app.ultimatelauncher.themes.Setup
import app.ultimatelauncher.themes.SetupIdea
import app.ultimatelauncher.themes.ThemeChanger
import app.ultimatelauncher.themes.ThemeResult
import app.ultimatelauncher.themes.WallpaperArt
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.R
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext

/** The [Preset]s of the launcher, and how to use one. */
object Presets {
    private const val TAG = "Presets"

    val all = listOf(
        Preset(
            id = "classic",
            name = R.string.preset_classic,
            description = R.string.preset_classic_description,
            strengths = listOf(R.string.preset_drawer_list, R.string.preset_dock_search, R.string.preset_own_icons),
            grid = HomeGrid(rows = 5, columns = 5, dock = 5),
            recipe = Recipe(
                art = ArtPair(
                    light = art(ArtKind.LAKE, 9, 0xFF8FC3EA, 0xFFFDE9D2, 0xFFA9C2D6, 0xFF6F93AE, 0xFF3F6F78),
                    dark = art(ArtKind.LAKE, 9, 0xFF0A1230, 0xFF4A5C92, 0xFF34466F, 0xFF172440, 0xFF070C18),
                ),
                accent = 0xFF2F6FB5.toInt(),
                same = SameLook(GlassKind.CLEAR, 70, corners = 26f),
                shape = shape("circle"),
                icons = IconColors.OWN,
                font = FlexFont(weight = 420),
                setup = Setup(SetupIdea.PLAIN_PIECES),
            ),
            placement = { s -> s.drawerColumns.setting to 5 },
        ),
        Preset(
            id = "sides",
            name = R.string.preset_sides,
            description = R.string.preset_sides_description,
            strengths = listOf(R.string.preset_drawer_pages, R.string.preset_drawer_pill, R.string.preset_free_dock),
            grid = HomeGrid(rows = 6, columns = 4, dock = 4),
            recipe = Recipe(
                art = ArtPair(
                    light = art(ArtKind.RIBBONS, 6, 0xFFEAF1FF, 0xFFC9DAFF, 0xFF9DBBFA, 0xFFC9B4F6, 0xFFF7C6DD),
                    dark = art(ArtKind.RIBBONS, 6, 0xFF070B1C, 0xFF142458, 0xFF2F55C4, 0xFF6A3FB4, 0xFFB44A86),
                ),
                accent = 0xFF4A74E8.toInt(),
                same = SameLook(GlassKind.FROSTED, 72, corners = 28f),
                shape = shape("sammy"),
                icons = IconColors.OWN,
                menu = MenuStyle.ONE,
                font = FlexFont(weight = 520, width = 100),
                setup = Setup(SetupIdea.GLASS_PIECES, glanceStyle = GlanceStyle.WEATHER),
            ),
            placement = { s ->
                s.hasDockSearch to false
                s.drawerPages to true
                s.drawerAlphabetStrip to false
                s.drawerColumns.setting to 4
                s.showSuggestedAppsInDrawer to false
            },
        ),
        Preset(
            id = "liquid",
            name = R.string.preset_liquid,
            description = R.string.preset_liquid_description,
            strengths = listOf(R.string.preset_drawer_categories, R.string.preset_swipe_search, R.string.preset_glass_dock),
            grid = HomeGrid(rows = 6, columns = 4, dock = 4),
            recipe = Recipe(
                art = ArtPair(
                    light = art(ArtKind.PRISM, 5, 0xFFFFFFFF, 0xFF9CC4F4, 0xFFA7E0E4, 0xFFFFD9BE, 0xFFF3B9CE, 0xFFC9C4F4),
                    dark = art(ArtKind.PRISM, 5, 0xFF050714, 0xFF1D49B4, 0xFF107F9E, 0xFFB9663A, 0xFF9A3568, 0xFF39309A),
                ),
                accent = 0xFF3B7DE8.toInt(),
                same = SameLook(GlassKind.LIQUID, 92, corners = 36f),
                shape = shape("cupertino"),
                icons = IconColors.OWN,
                menu = MenuStyle.ONE,
                folder = FolderIconStyle.GRID_NINE,
                font = FlexFont(weight = 500, width = 98),
                setup = Setup(SetupIdea.PANEL),
            ),
            placement = { s ->
                s.hasDockSearch to false
                s.drawerList to false
                s.categoriesPerRow to 2
                s.drawerSearchPlace to DrawerSearchPlace.TOP
            },
            gestures = { s -> s.swipeDownAction to SimpleAction.SEARCH_APPS },
            lookExtras = { s -> s.showNotificationCount to true },
        ),
        Preset(
            id = "minimal",
            name = R.string.preset_minimal,
            description = R.string.preset_minimal_description,
            strengths = listOf(R.string.preset_no_names, R.string.preset_clock, R.string.preset_double_tap),
            grid = HomeGrid(rows = 5, columns = 4, dock = 4),
            recipe = Recipe(
                art = ArtPair(
                    light = art(ArtKind.DUNES, 3, 0xFFE9E6E1, 0xFFF6F1EA, 0xFFE2DAD0, 0xFFCFC5BA, 0xFFB9AEA3),
                    dark = art(ArtKind.DUNES, 3, 0xFF07080A, 0xFF16181C, 0xFF1C1F24, 0xFF121417, 0xFF08090B),
                ),
                accent = 0xFF7C756C.toInt(),
                isBlack = true,
                same = SameLook(GlassKind.CLEAR, 80, corners = 24f),
                shape = shape("circle"),
                style = PaletteStyle.CALM,
                icons = IconColors.SYMBOLS,
                hasNames = false,
                menu = MenuStyle.COMPACT,
                folder = FolderIconStyle.HERO,
                font = FlexFont(weight = 300, width = 106, roundness = 0),
                setup = Setup(SetupIdea.BARE, glance = GlancePosition.CENTER, glanceStyle = GlanceStyle.CLOCK, pages = PageEffect.FADE),
            ),
            placement = { s ->
                s.hasDockSearch to false
                s.showSuggestedAppsInDrawer to false
                s.smartspaceSize to 1.2f
            },
        ),
        Preset(
            id = "everything",
            name = R.string.preset_everything,
            description = R.string.preset_everything_description,
            strengths = listOf(R.string.preset_two_search, R.string.preset_panel, R.string.preset_multi_finger),
            grid = HomeGrid(rows = 7, columns = 6, dock = 6),
            recipe = Recipe(
                art = ArtPair(
                    light = art(ArtKind.FACETS, 4, 0xFFD5EEF0, 0xFFA5D6DC, 0xFF8FC1E6, 0xFFB9C7F2, 0xFFE6DDF7),
                    dark = art(ArtKind.FACETS, 4, 0xFF04161B, 0xFF0A3A44, 0xFF125B6E, 0xFF1E4A86, 0xFF332F74),
                ),
                accent = 0xFF1C8FA3.toInt(),
                same = SameLook(GlassKind.GLASS, 74, corners = 22f),
                shape = shape("squircle"),
                icons = IconColors.OWN,
                menu = MenuStyle.TILES,
                folder = FolderIconStyle.GRID_NINE,
                font = FlexFont(weight = 480, width = 92),
                iconSize = 0.85f,
                setup = Setup(SetupIdea.PANEL, glanceStyle = GlanceStyle.ONE_LINE, pages = PageEffect.STACK),
            ),
            placement = { s ->
                s.hasTwoSearchParts to true
                s.dockPages to 2
                s.sideDock to true
                s.drawerColumns.setting to 5
                s.drawerIconSizeFactor to 0.9f
            },
            gestures = { s -> s.multiFingerGestures to true },
            lookExtras = { s ->
                s.showNotificationCount to true
                s.homeIconLabelSizeFactor to 0.9f
            },
        ),
        Preset(
            id = "large",
            name = R.string.preset_large,
            description = R.string.preset_large_description,
            strengths = listOf(R.string.preset_big_icons, R.string.preset_locked, R.string.preset_big_clock),
            grid = HomeGrid(rows = 4, columns = 3, dock = 3),
            recipe = Recipe(
                art = ArtPair(
                    light = art(ArtKind.SEA, 3, 0xFF9CCBEF, 0xFFFFF0DC, 0xFFFFE0A8, 0xFF8CC3D6, 0xFF4F93B4),
                    dark = art(ArtKind.SEA, 3, 0xFF0B1536, 0xFF3A3F78, 0xFFE8B878, 0xFF26365F, 0xFF0A1128),
                ),
                accent = 0xFF1F6F9F.toInt(),
                same = SameLook(GlassKind.COLOR, 0, color = own(0xFFFFFFFF, dark = 0xFF16202E), corners = 30f),
                shape = shape("squircle"),
                icons = IconColors.OWN,
                menu = MenuStyle.ONE,
                font = FlexFont(weight = 600, width = 104),
                iconSize = 1.25f,
                setup = Setup(SetupIdea.PANEL, glanceStyle = GlanceStyle.CLOCK),
            ),
            placement = { s ->
                s.drawerColumns.setting to 3
                s.drawerIconSizeFactor to 1.3f
                s.drawerIconLabelSizeFactor to 1.3f
                s.homeIconLabelFolderSizeFactor to 1.2f
                s.categoriesPerRow to 2
                s.smartspaceSize to 1.3f
                s.lockHomeScreen to true
            },
            gestures = { s ->
                // These are easy to do by mistake
                s.doubleTapAction to SimpleAction.NOTHING
                s.pinchInAction to SimpleAction.NOTHING
            },
            lookExtras = { s -> s.homeIconLabelSizeFactor to 1.3f },
        ),
    )

    fun find(id: String) = all.firstOrNull { it.id == id }

    /** A tablet has more room than these grids fill, and a foldable has two screens. */
    val canChangeGrid get() = InvariantDeviceProfile.deviceType == InvariantDeviceProfile.TYPE_PHONE

    /**
     * Sets the launcher up like the [preset]. That's never left half done, new colors make Android start the settings
     * again meanwhile. The apps, folders and widgets stay.
     *
     * @return whether the look has changed too.
     */
    suspend fun use(context: Context, preset: Preset, parts: Set<PresetPart>): ThemeResult = withContext(NonCancellable) {
        val settings = UltimateSettings.get(context)
        LayoutHistory.getInstance(context).saveBefore(LayoutHistory.Reason.PRESET)
        val dockIcons = countDockIcons(context)
        withContext(Dispatchers.Main) {
            preset.changeSettings(settings, if (canChangeGrid) parts else parts - PresetPart.GRID, dockIcons)
            settings.reload(Reload.GRID, Reload.LAUNCHER)
        }
        if (PresetPart.LOOK !in parts) return@withContext ThemeResult.DONE
        ThemeChanger.apply(context, preset.toTheme(context.getString(preset.name), settings), withWallpaper = PresetPart.WALLPAPER in parts)
    }

    private suspend fun countDockIcons(context: Context): Int = withContext(MODEL_EXECUTOR.asCoroutineDispatcher()) {
        val controller = LauncherAppState.getInstance(context).model.modelDbController
        // A widget moves to the home screen if there's no room for it
        val icons = "${Favorites.CONTAINER} = ${Favorites.CONTAINER_HOTSEAT} AND ${Favorites.ITEM_TYPE} != ${Favorites.ITEM_TYPE_APPWIDGET}"
        controller.query(arrayOf(Favorites._ID), icons, null, null).use { it.count }
    }

    // The way back

    /** The home screen before the last preset. Null if there's none, or if it's too long ago. */
    suspend fun findBefore(context: Context): LayoutHistory.Version? = withContext(Dispatchers.IO) {
        LayoutHistory.getInstance(context).list().firstOrNull { it.reason == LayoutHistory.Reason.PRESET }
    }

    /**
     * Prepares everything for the way back to this [version]. The launcher has to start again after that.
     *
     * @return false if that isn't possible.
     */
    suspend fun goBack(context: Context, version: LayoutHistory.Version): Boolean = withContext(NonCancellable) {
        try {
            // Only that knows the wallpaper
            val themes = SavedThemes.get(context)
            if (themes.isLastThemeInUse()) ThemeChanger.undo(context)
            Restorer.prepare(context.applicationContext, Backup.open(context, version.source), setOf(BackupPart.HOME), keepsMissingApps = true)
            true
        } catch (e: IOException) {
            Log.e(TAG, "Can't go back", e)
            false
        }
    }

    private fun art(kind: ArtKind, seed: Int, vararg colors: Long) = WallpaperArt(kind, colors.map { it.toInt() }, seed)

    private fun own(color: Long, dark: Long) = ColorSource.Own(color.toInt(), dark.toInt())

    private fun shape(key: String) = IconShape.all.first { it.key == key }
}
