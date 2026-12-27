package app.ultimatelauncher.themes

import android.content.Context
import androidx.annotation.StringRes
import app.ultimatelauncher.colors.ColorSource
import app.ultimatelauncher.colors.PaletteStyle
import app.ultimatelauncher.folder.FolderIconStyle
import app.ultimatelauncher.folder.OpenFolderStyle
import app.ultimatelauncher.fonts.FlexFont
import app.ultimatelauncher.glance.GlanceStyle
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.icons.IconShape
import app.ultimatelauncher.popup.MenuStyle
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.themes.Recipe.IconColors
import com.android.launcher3.R

/** Themes that come with the launcher. */
object ReadyThemes {
    private const val STANDARD = "standard"

    private class Ready(val id: String, @param:StringRes val name: Int, val recipe: Recipe)

    /** The first ones are what people see before they ask for more. */
    private val all = listOf(
        // Made to show liquid glass
        Ready(
            "koi",
            R.string.theme_koi,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.KOI, 3, 0xFFBFE6E4, 0xFFE3F5F0, 0xFFF26B3A, 0xFFFFF4E6, 0xFF9CCB9A, 0xFFF7B6CC),
                    dark = art(ArtKind.KOI, 3, 0xFF052A33, 0xFF0D5257, 0xFFF0592B, 0xFFFBEBD8, 0xFF2C6B4C, 0xFFE98BB0),
                ),
                accent = 0xFFE8663A.toInt(),
                same = SameLook(GlassKind.LIQUID, 92, corners = 38f),
                shape = shape("circle"),
                glance = GlanceStyle.CLOCK,
                menu = MenuStyle.ONE,
                folder = FolderIconStyle.HERO,
                openFolder = OpenFolderStyle.CIRCLE,
                font = FlexFont(weight = 460, width = 104),
            ),
        ),
        Ready(
            "prism",
            R.string.theme_prism,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.PRISM, 2, 0xFFFFFFFF, 0xFFA3C0F0, 0xFF97D8E8, 0xFFCDEBF1, 0xFFB3BDEE, 0xFFEDDCBC, 0xFFC6D8F3),
                    dark = art(ArtKind.PRISM, 2, 0xFF040817, 0xFF1B3FB8, 0xFF0F86C9, 0xFF1BA9B4, 0xFF3C2FA8, 0xFFC9743A, 0xFF16367F),
                ),
                accent = 0xFF2F7FE0.toInt(),
                same = SameLook(GlassKind.LIQUID, 94, corners = 32f),
                shape = shape("squircle"),
                style = PaletteStyle.VIBRANT,
                icons = IconColors.SYMBOLS,
                menu = MenuStyle.TILES,
                font = FlexFont(weight = 580, width = 112),
            ),
        ),
        Ready(
            "rain",
            R.string.theme_rain,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.RAIN, 4, 0xFFDDE6F5, 0xFFF6E3E4, 0xFFFFC59A, 0xFF9CC4FF, 0xFFF7A3C0),
                    dark = art(ArtKind.RAIN, 4, 0xFF070B1C, 0xFF1A1430, 0xFFFFB255, 0xFF3FA0FF, 0xFFFF4F87),
                ),
                accent = 0xFF4C86E8.toInt(),
                same = SameLook(GlassKind.LIQUID, 95, corners = 40f),
                shape = shape("squircle"),
                icons = IconColors.OWN,
                menu = MenuStyle.COMPACT,
                folder = FolderIconStyle.GRID_NINE,
                font = FlexFont(weight = 420, width = 100),
            ),
        ),
        Ready(
            "saturn",
            R.string.theme_saturn,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.PLANET, 6, 0xFFBFD3F5, 0xFFF3D9E8, 0xFFE9A8CF, 0xFFFFE3C9, 0xFF8E8AD8),
                    dark = art(ArtKind.PLANET, 6, 0xFF05061A, 0xFF1B1140, 0xFF5B2A86, 0xFF1F6FA8, 0xFFE8A35C),
                ),
                accent = 0xFF8E7BE0.toInt(),
                same = SameLook(GlassKind.LIQUID, 88, corners = 34f),
                shape = shape("circle"),
                glance = GlanceStyle.DAY,
                style = PaletteStyle.EXPRESSIVE,
                menu = MenuStyle.ONE,
                folder = FolderIconStyle.HERO,
                font = FlexFont(weight = 480, width = 115),
            ),
        ),
        Ready(
            "neon",
            R.string.theme_neon,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.NEON, 4, 0xFFBFD9FF, 0xFFFFD3EA, 0xFFFFE79A, 0xFFFF7FB8, 0xFFB9A2F0),
                    dark = art(ArtKind.NEON, 4, 0xFF0B0524, 0xFF5B1A7A, 0xFFFFD25E, 0xFFFF3D9A, 0xFF12062E),
                ),
                accent = 0xFFFF3D9A.toInt(),
                same = SameLook(GlassKind.LIQUID, 85, corners = 24f),
                shape = shape("squircle"),
                glance = GlanceStyle.CLOCK,
                style = PaletteStyle.VIBRANT,
                icons = IconColors.SYMBOLS,
                menu = MenuStyle.COMPACT,
                font = FlexFont(weight = 600, width = 125, roundness = 0),
            ),
        ),
        Ready(
            "marble",
            R.string.theme_marble,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.MARBLE, 3, 0xFFF7F4EF, 0xFFE4DED6, 0xFFCFD4D3, 0xFFC99A4B),
                    dark = art(ArtKind.MARBLE, 3, 0xFF0C0E12, 0xFF1B2027, 0xFF0B2B2C, 0xFFD9A94E),
                ),
                accent = 0xFFC99A4B.toInt(),
                same = SameLook(GlassKind.FROSTED, 75, corners = 20f),
                shape = shape("roundedSquare"),
                glance = GlanceStyle.DAY,
                style = PaletteStyle.TRUE_TO_COLOR,
                icons = IconColors.SYMBOLS,
                hasNames = false,
                font = FlexFont(weight = 300, width = 118, roundness = 0),
            ),
        ),
        Ready(
            "lotus",
            R.string.theme_lotus,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.FLOWER, 7, 0xFFFDEDEB, 0xFFF9DDE4, 0xFFF7B7C5, 0xFFF9C8B8, 0xFFFBDDB0, 0xFFFFF3CF),
                    dark = art(ArtKind.FLOWER, 7, 0xFF0B1026, 0xFF1A1B45, 0xFF2B3F8F, 0xFF8A3FA8, 0xFFFF7FA0, 0xFFFFD08A),
                ),
                accent = 0xFFE8698F.toInt(),
                same = SameLook(GlassKind.GLASS, 78, corners = 40f),
                shape = shape("complexclover"),
                style = PaletteStyle.VIBRANT,
                menu = MenuStyle.TILES,
                folder = FolderIconStyle.HONEYCOMB,
                openFolder = OpenFolderStyle.CIRCLE,
                font = FlexFont(weight = 450, width = 108),
            ),
        ),
        Ready(
            "galaxy",
            R.string.theme_galaxy,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.GALAXY, 5, 0xFFDCE6FA, 0xFFF0E4F7, 0xFF7FA6F0, 0xFFD28FD8, 0xFFFFF6E3),
                    dark = art(ArtKind.GALAXY, 5, 0xFF03040F, 0xFF0B0A24, 0xFF4F7DFF, 0xFFB03FD0, 0xFFFFE2B8),
                ),
                accent = 0xFF4F7DFF.toInt(),
                same = SameLook(GlassKind.CLEAR, 80, corners = 36f),
                shape = shape("circle"),
                glance = GlanceStyle.CLOCK,
                icons = IconColors.OWN,
                menu = MenuStyle.ONE,
                folder = FolderIconStyle.FAN,
                font = FlexFont(weight = 340, width = 110),
            ),
        ),
        Ready(
            "sunset",
            R.string.theme_sunset,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.SEA, 8, 0xFF93C6EE, 0xFFFFE3C2, 0xFFFFC78A, 0xFF8FC6DA, 0xFF569FBE),
                    dark = art(ArtKind.SEA, 8, 0xFF10143A, 0xFF8A3F6B, 0xFFFFA35E, 0xFF5B3A66, 0xFF0C1230),
                ),
                accent = 0xFFE07B45.toInt(),
                same = SameLook(GlassKind.LIQUID, 86, corners = 30f),
                shape = shape("cupertino"),
                icons = IconColors.OWN,
                menu = MenuStyle.ONE,
                font = FlexFont(weight = 420),
            ),
        ),
        Ready(
            "forest",
            R.string.theme_forest,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.FOREST, 2, 0xFFC6DCE2, 0xFFF4EBDD, 0xFFB5CBC9, 0xFF8BACA7, 0xFF5B817B),
                    dark = art(ArtKind.FOREST, 2, 0xFF0A1626, 0xFF3C5870, 0xFF2C4759, 0xFF1A2F3B, 0xFF08131A),
                ),
                accent = 0xFF4E7A74.toInt(),
                same = SameLook(GlassKind.CLEAR, 75, corners = 22f),
                shape = shape("roundedhexagon"),
                style = PaletteStyle.CALM,
                icons = IconColors.SYMBOLS,
                hasNames = false,
                font = FlexFont(weight = 330, roundness = 0),
            ),
        ),
        Ready(
            "skyline",
            R.string.theme_skyline,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.CITY, 9, 0xFFB2D0EE, 0xFFFFE6D2, 0xFFCFCDE0, 0xFFA0A7C8, 0xFFFFE7AE),
                    dark = art(ArtKind.CITY, 9, 0xFF090D26, 0xFF44356F, 0xFF2D2B5A, 0xFF0D1026, 0xFFFFC76B),
                ),
                accent = 0xFF6C63B5.toInt(),
                same = SameLook(GlassKind.FROSTED, 78, corners = 12f),
                shape = shape("square"),
                glance = GlanceStyle.ONE_LINE,
                menu = MenuStyle.COMPACT,
                folder = FolderIconStyle.GRID_NINE,
                font = FlexFont(weight = 520, width = 84, roundness = 0),
            ),
        ),
        Ready(
            "silk",
            R.string.theme_silk,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.SILK, 12, 0xFFB9877E, 0xFFDDB0A4, 0xFFF1D3C8, 0xFFFFF3EC),
                    dark = art(ArtKind.SILK, 12, 0xFF22060F, 0xFF5E1530, 0xFF9E3350, 0xFFE58D9C),
                ),
                accent = 0xFFB5475F.toInt(),
                same = SameLook(GlassKind.FROSTED, 80, corners = 38f),
                shape = shape("pebble"),
                glance = GlanceStyle.CLOCK,
                menu = MenuStyle.ONE,
                folder = FolderIconStyle.STACK,
                font = FlexFont(weight = 350, width = 96),
            ),
        ),
        Ready(
            "jungle",
            R.string.theme_jungle,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.LEAVES, 3, 0xFFF3F7EA, 0xFFE3F0DC, 0xFFB9DBB0, 0xFF88C69B, 0xFF58A486),
                    dark = art(ArtKind.LEAVES, 3, 0xFF061613, 0xFF0C2A24, 0xFF0B2F28, 0xFF14594A, 0xFF2E8B63),
                ),
                accent = 0xFF2E8B63.toInt(),
                same = SameLook(GlassKind.GLASS, 72, corners = 26f),
                shape = shape("leaf"),
                folder = FolderIconStyle.DIAMOND,
                openFolder = OpenFolderStyle.ARC,
                font = FlexFont(weight = 480, width = 100),
            ),
        ),
        Ready(
            "lake",
            R.string.theme_lake,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.LAKE, 6, 0xFF9FCDEE, 0xFFFBEBD8, 0xFFB0C5D8, 0xFF829FB6, 0xFF557F80),
                    dark = art(ArtKind.LAKE, 6, 0xFF070D24, 0xFF37507F, 0xFF33476F, 0xFF16233F, 0xFF060B17),
                ),
                accent = 0xFF3E6A9A.toInt(),
                same = SameLook(GlassKind.CLEAR, 72, corners = 28f),
                shape = shape("sammy"),
                style = PaletteStyle.CALM,
                icons = IconColors.OWN,
                menu = MenuStyle.ONE,
                font = FlexFont(weight = 380, width = 104),
            ),
        ),
        Ready(
            "balloons",
            R.string.theme_balloons,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.BALLOONS, 5, 0xFF8CC6EC, 0xFFFFE9D0, 0xFFE8584F, 0xFFF7B54A, 0xFF5FA9B8),
                    dark = art(ArtKind.BALLOONS, 5, 0xFF11183F, 0xFF6A4B7E, 0xFFE0564F, 0xFFF2B04A, 0xFF2B7A8C),
                ),
                accent = 0xFFE8584F.toInt(),
                same = SameLook(GlassKind.FROSTED, 82, corners = 34f),
                shape = shape("egg"),
                style = PaletteStyle.VIBRANT,
                menu = MenuStyle.TILES,
                folder = FolderIconStyle.HERO,
                font = FlexFont(weight = 560, width = 112),
            ),
        ),
        Ready(
            "window",
            R.string.theme_window,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.WINDOW, 4, 0xFF565662, 0xFF9CC8F2, 0xFFF0B2D0, 0xFFF9C4A4, 0xFFFBE5A4, 0xFFA9E2D7),
                    dark = art(ArtKind.WINDOW, 4, 0xFF0A0A10, 0xFF1D3F8F, 0xFF7A1F5C, 0xFFC7512E, 0xFFE0A63A, 0xFF1C7A74),
                ),
                accent = 0xFFC7512E.toInt(),
                same = SameLook(GlassKind.GLASS, 65, corners = 16f),
                shape = shape("hexagon"),
                style = PaletteStyle.TRUE_TO_COLOR,
                folder = FolderIconStyle.HONEYCOMB,
                font = FlexFont(weight = 600, width = 90, roundness = 0),
            ),
        ),
        Ready(
            "crystal",
            R.string.theme_crystal,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.FACETS, 10, 0xFFCDE7F5, 0xFFA9D1F0, 0xFFC6B5EE, 0xFFF6B4C8, 0xFFFFDDB3),
                    dark = art(ArtKind.FACETS, 10, 0xFF0B1033, 0xFF27307A, 0xFF7A3B9C, 0xFFE0567A, 0xFFFFA35C),
                ),
                accent = 0xFF7A4FC9.toInt(),
                same = SameLook(GlassKind.LIQUID, 82, corners = 18f),
                shape = shape("foursidedcookie"),
                style = PaletteStyle.EXPRESSIVE,
                menu = MenuStyle.COMPACT,
                folder = FolderIconStyle.DIAMOND,
                font = FlexFont(weight = 500, width = 100),
            ),
        ),
        Ready(
            "aurora",
            R.string.theme_aurora,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.MESH, 3, 0xFFDFF7EE, 0xFFD3E9FF, 0xFF9FE8CF, 0xFFA9D4FF, 0xFFD9C4FF),
                    dark = art(ArtKind.AURORA, 3, 0xFF050B1F, 0xFF10314F, 0xFF3BF5B0, 0xFF55B8FF, 0xFFA66BFF),
                ),
                accent = 0xFF2FC79A.toInt(),
                same = SameLook(GlassKind.LIQUID, 85, corners = 32f),
                shape = shape("squircle"),
                glance = GlanceStyle.DAY,
                icons = IconColors.OWN,
                menu = MenuStyle.ONE,
                font = FlexFont(weight = 420, width = 104),
            ),
        ),
        Ready(
            "dunes",
            R.string.theme_dunes,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.DUNES, 5, 0xFF9BCEE1, 0xFFFCE4C4, 0xFFF0B684, 0xFFDC9468, 0xFFBE7359),
                    dark = art(ArtKind.DUNES, 5, 0xFF16204A, 0xFF6A5A8C, 0xFF9A6470, 0xFF5E3D58, 0xFF2A2140),
                ),
                accent = 0xFFBF5F35.toInt(),
                same = SameLook(GlassKind.FROSTED, 80, corners = 28f),
                shape = shape("pebble"),
                menu = MenuStyle.ONE,
                font = FlexFont(weight = 450, width = 108),
            ),
        ),
        Ready(
            "midnight",
            R.string.theme_midnight,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.MESH, 8, 0xFFFFFFFF, 0xFFF4F5FA, 0xFFE3E8F6, 0xFFFFFFFF, 0xFFE9E4F7),
                    dark = art(ArtKind.MESH, 8, 0xFF000000, 0xFF000000, 0xFF0B1430, 0xFF000000, 0xFF161038),
                ),
                accent = 0xFF6D7CFF.toInt(),
                isBlack = true,
                same = SameLook(GlassKind.COLOR, 10, corners = 26f),
                shape = shape("circle"),
                glance = GlanceStyle.CLOCK,
                style = PaletteStyle.CALM,
                icons = IconColors.SYMBOLS,
                hasNames = false,
                menu = MenuStyle.COMPACT,
                font = FlexFont(weight = 350, roundness = 0),
            ),
        ),
        Ready(
            "paper",
            R.string.theme_paper,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.PAPER, 11, 0xFF6E94B8, 0xFF9ABAD2, 0xFFF3B39E, 0xFFF7DCC7, 0xFFFCF5EA),
                    dark = art(ArtKind.PAPER, 11, 0xFF0E1726, 0xFF253F5A, 0xFF7D5450, 0xFFA87C66, 0xFFC09A7E),
                ),
                accent = 0xFF33587C.toInt(),
                same = SameLook(GlassKind.COLOR, 0, color = own(0xFFFBF3E7, dark = 0xFF1C2A3A), corners = 14f),
                shape = shape("square"),
                glance = GlanceStyle.DAY,
                folder = FolderIconStyle.STACK,
                font = FlexFont(weight = 480, width = 92, roundness = 0),
            ),
        ),
        Ready(
            "candy",
            R.string.theme_candy,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.MESH, 2, 0xFFFFC2DD, 0xFFD5C5FF, 0xFFFF9EC1, 0xFFFFD29B, 0xFFA8C8FF),
                    dark = art(ArtKind.MESH, 2, 0xFF4A163F, 0xFF332060, 0xFFA8387A, 0xFF6A469F, 0xFF36589E),
                ),
                accent = 0xFFDB4C8C.toInt(),
                same = SameLook(GlassKind.GLASS, 75, corners = 40f),
                shape = shape("flower"),
                style = PaletteStyle.VIBRANT,
                menu = MenuStyle.TILES,
                folder = FolderIconStyle.HONEYCOMB,
                openFolder = OpenFolderStyle.CIRCLE,
                font = FlexFont(weight = 550, width = 110),
            ),
        ),
        Ready(
            "peaks",
            R.string.theme_peaks,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.MOUNTAINS, 7, 0xFFBFD4E3, 0xFFF7F1EC, 0xFFC9D6DF, 0xFF9DB5C2, 0xFF708C9A),
                    dark = art(ArtKind.MOUNTAINS, 7, 0xFF223446, 0xFF71828F, 0xFF556673, 0xFF2E404B, 0xFF10191F),
                ),
                accent = 0xFF44707F.toInt(),
                same = SameLook(GlassKind.CLEAR, 70, corners = 20f),
                shape = shape("roundedSquare"),
                glance = GlanceStyle.DAY,
                style = PaletteStyle.CALM,
                font = FlexFont(weight = 330, width = 112, roundness = 0),
            ),
        ),
        Ready(
            "mosaic",
            R.string.theme_mosaic,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.MOSAIC, 21, 0xFFF6EBDC, 0xFFEF7B57, 0xFFF7B93E, 0xFF6573AE, 0xFF7FB0CE),
                    dark = art(ArtKind.MOSAIC, 21, 0xFF1B1D2A, 0xFFC94E2C, 0xFFCF8F22, 0xFF34417A, 0xFF4A7A99),
                ),
                accent = 0xFF29335C.toInt(),
                same = SameLook(GlassKind.COLOR, 0, corners = 0f),
                shape = shape("sharpSquare"),
                style = PaletteStyle.TRUE_TO_COLOR,
                menu = MenuStyle.TILES,
                folder = FolderIconStyle.GRID_NINE,
                font = FlexFont(weight = 650, width = 84, roundness = 0),
            ),
        ),
        Ready(
            "orbit",
            R.string.theme_orbit,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.ORBS, 4, 0xFFF3EEFF, 0xFFDFD3FF, 0xFFFF8FB0, 0xFFA38CFF, 0xFF6ADDEA),
                    dark = art(ArtKind.ORBS, 4, 0xFF120A2B, 0xFF2B1258, 0xFFFF5C8A, 0xFF7B5CFF, 0xFF23D5E8),
                ),
                accent = 0xFF9A6BFF.toInt(),
                same = SameLook(GlassKind.LIQUID, 80, corners = 36f),
                shape = shape("circle"),
                style = PaletteStyle.EXPRESSIVE,
                menu = MenuStyle.COMPACT,
                folder = FolderIconStyle.HERO,
                openFolder = OpenFolderStyle.CIRCLE,
                font = FlexFont(weight = 500, width = 125),
            ),
        ),
        Ready(
            "ocean",
            R.string.theme_ocean,
            Recipe(
                art = ArtPair(
                    light = art(ArtKind.WAVES, 9, 0xFFABDDEA, 0xFF8FCFE1, 0xFF69B8D3, 0xFF4BA0C6, 0xFF3F8CB8),
                    dark = art(ArtKind.WAVES, 9, 0xFF0E2C3E, 0xFF16455C, 0xFF1D6786, 0xFF12466A, 0xFF071E33),
                ),
                accent = 0xFF17719B.toInt(),
                same = SameLook(GlassKind.FROSTED, 85, corners = 30f),
                shape = shape("cupertino"),
                icons = IconColors.OWN,
                menu = MenuStyle.ONE,
                font = FlexFont(weight = 400),
            ),
        ),
    )

    /** The one with this main color, which is another one in each theme. */
    internal fun find(accent: ColorSource): Recipe? = all.map { it.recipe }.firstOrNull { ColorSource.Own(it.accent) == accent }

    /** The last one is how the launcher looks after the installation. */
    fun get(context: Context): List<Theme> {
        val s = UltimateSettings.get(context)
        return all.map { it.recipe.toTheme(it.id, context.getString(it.name), s) } +
            Theme(STANDARD, context.getString(R.string.theme_standard), Look.NONE.with(s.hasSeveralFonts, false))
    }

    /** Whether it's the look after the installation. */
    fun isStandard(theme: Theme) = theme.id == STANDARD

    private fun art(kind: ArtKind, seed: Int, vararg colors: Long) = WallpaperArt(kind, colors.map { it.toInt() }, seed)

    private fun own(color: Long, dark: Long) = ColorSource.Own(color.toInt(), dark.toInt())

    private fun shape(key: String) = IconShape.all.first { it.key == key }
}
