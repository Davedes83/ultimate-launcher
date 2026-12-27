package app.ultimatelauncher.themes

import androidx.annotation.ColorInt
import androidx.annotation.StringRes
import app.ultimatelauncher.colors.PaletteStyle
import app.ultimatelauncher.folder.FolderIconStyle
import app.ultimatelauncher.folder.OpenFolderStyle
import app.ultimatelauncher.fonts.FlexFont
import app.ultimatelauncher.glance.GlancePosition
import app.ultimatelauncher.glance.GlanceStyle
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.pageeffects.PageEffect
import app.ultimatelauncher.popup.MenuStyle
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.themes.Recipe.IconColors
import com.android.launcher3.R
import com.androidinternal.graphics.cam.Cam
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** What the user can keep while everything else of a random theme changes. */
@Serializable
enum class ThemePart(@param:StringRes val label: Int) {
    COLORS(R.string.theme_part_colors),
    ICONS(R.string.theme_part_icons),
    GLASS(R.string.theme_part_glass),
    FONT(R.string.theme_part_font),
    ;

    /** What this part changes in a [Look]. */
    fun getSettings(s: UltimateSettings): List<Setting<*>> = when (this) {
        COLORS -> with(s) { listOf(themeWallpapers, launcherTheme, pureBlack, accentColor, colorStyle) }

        ICONS -> with(s) {
            listOf(homeIconSizeFactor, customIconShape, iconShape, themedIcons, drawerThemedIcons, forceIconMonochrome, wrapAdaptiveIcons, transparentIconBackground) +
                listOf(shadowBGIcons, coloredBackgroundLightness, showIconLabelsOnHomeScreen, customFolderShape, folderShape, folderIconStyle)
        }

        GLASS -> s.look - (COLORS.getSettings(s) + ICONS.getSettings(s) + FONT.getSettings(s)).toSet()

        FONT -> with(s) { listOf(mainFont, hasSeveralFonts, fontWorkspace, fontHeading, fontHeadingMedium, fontBody, fontBodyMedium) }
    }
}

/** Mixes themes by chance, but only of things that go well with each other. */
object RandomTheme {
    /** Metal and lights in windows look wrong in most other colors. */
    private const val GOLD = 80f

    /** Leaves on the water are green, whatever color the water has. */
    private const val GREEN = 140f

    /** From red to gold, other colors look strange on these fish. */
    private val KOI = 25f..85f

    /** These have many edges, so that one can see how liquid glass bends them. */
    private val FOR_LIQUID_GLASS = listOf(ArtKind.KOI, ArtKind.PRISM, ArtKind.RAIN)
    private val WITH_MUCH_GLASS = listOf(SetupIdea.GLASS_PIECES, SetupIdea.OUTLINES, SetupIdea.SHELF, SetupIdea.PANEL)

    /** On all others, symbols without a background are hard to see in some places. */
    private val FOR_SYMBOLS = listOf(ArtKind.MESH, ArtKind.WAVES, ArtKind.DUNES, ArtKind.MOUNTAINS, ArtKind.AURORA, ArtKind.GALAXY, ArtKind.LIGHTS, ArtKind.RIBBONS, ArtKind.SILK, ArtKind.MARBLE, ArtKind.CONTOURS, ArtKind.SEA, ArtKind.RAIN)

    /** How far the second and the third color are from the first one, in the circle of 360°. */
    private val HARMONIES = listOf(25f to 50f, -30f to 25f, 30f to 180f, 150f to 210f, 120f to 240f, 0f to 40f, 60f to 200f)

    /** What everyone knows still comes most often. */
    private val GLANCE_STYLES = listOf(GlanceStyle.TWO_LINES, GlanceStyle.TWO_LINES, GlanceStyle.CLOCK, GlanceStyle.CLOCK, GlanceStyle.DAY, GlanceStyle.ONE_LINE)

    /** In dp, for a dock like a pill. */
    private const val VERY_ROUND = 64
    private const val LARGE_ICONS = 1.15f
    private const val DARK_LINE = 0xCC1B1D22.toInt()
    private const val LIGHT_LINE = 0xCCFFFFFF.toInt()

    private var lastHue = Random.nextFloat() * 360

    private fun moodOf(art: ArtKind) = when (art) {
        ArtKind.MOSAIC, ArtKind.FACETS, ArtKind.WINDOW, ArtKind.CITY, ArtKind.NEON, ArtKind.CONTOURS, ArtKind.MARBLE -> Mood.SHARP
        ArtKind.FLOWER, ArtKind.LEAVES, ArtKind.KOI, ArtKind.WAVES, ArtKind.LIGHTS, ArtKind.ORBS, ArtKind.RAIN, ArtKind.BALLOONS, ArtKind.PAPER, ArtKind.RIBBONS, ArtKind.SILK -> Mood.SOFT
        ArtKind.MESH, ArtKind.DUNES, ArtKind.MOUNTAINS, ArtKind.AURORA, ArtKind.PLANET, ArtKind.GALAXY, ArtKind.FOREST, ArtKind.SEA, ArtKind.LAKE, ArtKind.PRISM -> Mood.CALM
    }

    /** One with a kind of wallpaper and with a setup that weren't there for a long time. */
    fun create(s: UltimateSettings): Recipe {
        val art = TakeTurns(s.recentArt).next(ArtKind.entries) { it.name }
        val ideas = if (art in FOR_LIQUID_GLASS) WITH_MUCH_GLASS else SetupIdea.entries
        return create(art, TakeTurns(s.recentSetups).next(ideas) { it.name }, s.weatherPlace.value != null)
    }

    private fun create(art: ArtKind, idea: SetupIdea, hasWeather: Boolean, random: Random = Random.Default): Recipe {
        // The next color is never close to the last one
        val hue = (lastHue + 50 + random.nextFloat() * 260) % 360
        lastHue = hue
        val harmony = HARMONIES.random(random)
        val hues = listOf(hue, hue + harmony.first, hue + harmony.second).map { (it + 360) % 360 }
        val kinds = if (art in FOR_LIQUID_GLASS) listOf(GlassKind.LIQUID) else listOf(GlassKind.LIQUID, GlassKind.LIQUID, GlassKind.FROSTED, GlassKind.FROSTED, GlassKind.GLASS, GlassKind.CLEAR)
        val accent = Cam.getInt(if (art == ArtKind.MARBLE) GOLD else hues[random.nextInt(2)], 58f, 48f)
        val style = (listOf(PaletteStyle.BALANCED) + PaletteStyle.entries.filter { it != PaletteStyle.BLACK_AND_WHITE }).random(random)
        return mix(idea, moodOf(art), kinds, art in FOR_SYMBOLS, accent, hues[1], hasWeather, random).copy(art = mixArt(art, hues, random.nextInt(1, 100_000)), style = style)
    }

    /**
     * Everything that goes with a picture, but without the picture itself.
     *
     * @param kinds the glass that looks good on it. The ones that are there twice come more often.
     * @param canHaveSymbols whether icons without a background are easy to see on it.
     * @param lineHue the color of thin lines.
     * @param hasWeather whether At a Glance knows the weather, so that it can be the largest thing there.
     */
    internal fun mix(idea: SetupIdea, mood: Mood, kinds: List<GlassKind>, canHaveSymbols: Boolean, @ColorInt accent: Int, lineHue: Float, hasWeather: Boolean, random: Random = Random.Default): Recipe {
        // Surprises are welcome, but not all the time
        fun <T> fitting(some: List<T>, all: List<T>) = (if (random.nextFloat() < 0.75f) some else all).random(random)
        val kind = when (idea) {
            SetupIdea.TRAY -> GlassKind.COLOR
            SetupIdea.COLORFUL_PIECES, SetupIdea.COLORFUL -> GlassKind.THEME
            else -> kinds.random(random)
        }
        val shape = fitting(mood.shapes, Mood.SHAPES)
        // Square icons and a round dock don't fit together
        val roundness = shape.corners?.radius
        val isSharp = roundness != null && roundness < 0.3f
        val corners = when {
            isSharp -> random.nextInt(0, 14)
            idea == SetupIdea.PANEL && mood.isRound && random.nextFloat() < 0.4f -> VERY_ROUND
            else -> random.nextInt(22, 42)
        }
        val hasNames = idea != SetupIdea.BARE && random.nextFloat() < if (idea == SetupIdea.OUTLINES) 0.3f else 0.7f
        return Recipe(
            art = null,
            accent = accent,
            isBlack = random.nextFloat() < 0.15f,
            same = SameLook(kind, transparency = if (kind.isPlain) 5 * random.nextInt(0, 5) else 5 * random.nextInt(12, 19), corners = corners.toFloat()),
            shape = shape,
            icons = when {
                !canHaveSymbols -> listOf(IconColors.THEMED, IconColors.OWN)
                idea == SetupIdea.OUTLINES -> listOf(IconColors.SYMBOLS, IconColors.SYMBOLS, IconColors.THEMED)
                else -> listOf(IconColors.THEMED, IconColors.THEMED, IconColors.OWN, IconColors.OWN, IconColors.SYMBOLS)
            }.random(random),
            hasNames = hasNames,
            menu = MenuStyle.entries.random(random),
            folder = fitting(mood.folders, FolderIconStyle.entries),
            openFolder = OpenFolderStyle.entries.random(random),
            font = FlexFont(
                weight = listOf(300, 350, 400, 400, 450, 500, 600).random(random),
                width = listOf(80, 90, 100, 100, 110, 125).random(random),
                roundness = if (mood.isRound) listOf(0, 100, 100, 100).random(random) else listOf(0, 0, 100).random(random),
            ),
            iconSize = if (idea == SetupIdea.BARE) LARGE_ICONS else listOf(0.9f, 1f, 1f, 1f, 1.08f).random(random),
            setup = Setup(
                idea = idea,
                roundness = if (isSharp) 0.2f else listOf(0.45f, 1f, 1f).random(random),
                lineColor = if (random.nextBoolean()) Cam.getInt(lineHue, 48f, 34f) else DARK_LINE,
                lineColorAtNight = if (random.nextBoolean()) Cam.getInt(lineHue, 44f, 84f) else LIGHT_LINE,
                folderShape = if (random.nextFloat() < 0.6f) null else mood.shapes.filter { it.corners != null && it != shape }.randomOrNull(random),
                pages = fitting(mood.pages, PageEffect.entries),
                glance = listOf(GlancePosition.START, GlancePosition.START, GlancePosition.START, GlancePosition.CENTER, GlancePosition.CENTER, GlancePosition.END).random(random),
                glanceStyle = (GLANCE_STYLES + if (hasWeather) listOf(GlanceStyle.WEATHER) else emptyList()).random(random),
            ),
        )
    }

    /** Changes everything of the [old] one that isn't in [kept]. */
    fun change(s: UltimateSettings, old: Recipe, kept: Set<ThemePart>): Recipe {
        var new = create(s)
        if (ThemePart.COLORS in kept) new = new.copy(art = old.art, accent = old.accent, isBlack = old.isBlack, style = old.style)
        if (ThemePart.ICONS in kept) new = new.copy(shape = old.shape, icons = old.icons, iconSize = old.iconSize, hasNames = old.hasNames, folder = old.folder)
        if (ThemePart.GLASS in kept) new = new.copy(same = old.same, setup = old.setup, menu = old.menu, openFolder = old.openFolder)
        if (ThemePart.FONT in kept) new = new.copy(font = old.font)
        return new
    }

    /** The same picture for the light and for the dark mode. Only northern lights need the night. */
    private fun mixArt(kind: ArtKind, hues: List<Float>, seed: Int): ArtPair {
        val byDay = if (kind == ArtKind.AURORA) ArtKind.MESH else kind
        return ArtPair(WallpaperArt(byDay, mixColors(byDay, isDark = false, hues), seed), WallpaperArt(kind, mixColors(kind, isDark = true, hues), seed))
    }

    /**
     * From the back to the front, as each kind of picture needs them. Dark texts have to be
     * readable everywhere on the light ones, and light texts on the dark ones.
     */
    private fun mixColors(kind: ArtKind, isDark: Boolean, hues: List<Float>): List<Int> {
        val (_, second, third) = hues
        // The background of a yellow night is blue
        val first = if (isDark && hues[0] in 45f..120f) hues[0] + 180 else hues[0]
        fun color(hue: Float, chroma: Int, lightness: Int): Int {
            val turned = hue % 360
            // Dark yellow looks like mud. With a bit more red it's copper
            val nice = if (lightness < 45 && turned in 50f..115f) 40f else turned
            return Cam.getInt(nice, chroma.toFloat(), lightness.toFloat())
        }
        return when (kind) {
            ArtKind.MESH -> if (isDark) {
                listOf(color(first, 24, 8), color(second, 40, 20), color(third, 58, 38), color(second, 55, 48), color(first, 50, 28))
            } else {
                listOf(color(first, 26, 88), color(second, 34, 84), color(third, 44, 78), color(second, 46, 74), color(first, 40, 82))
            }

            ArtKind.WAVES -> if (isDark) {
                listOf(color(first, 22, 8), color(first, 32, 18), color(second, 46, 34), color(third, 50, 48), color(second, 34, 14))
            } else {
                listOf(color(first, 22, 85), color(first, 28, 79), color(second, 38, 72), color(second, 42, 65), color(third, 40, 57))
            }

            ArtKind.DUNES, ArtKind.MOUNTAINS -> if (isDark) {
                listOf(color(second, 28, 10), color(first, 40, 42), color(first, 34, 30), color(first, 28, 18), color(first, 20, 8))
            } else {
                listOf(color(second, 30, 80), color(first, 20, 94), color(first, 36, 80), color(first, 40, 69), color(first, 36, 57))
            }

            ArtKind.AURORA -> listOf(color(first, 24, 5), color(first, 34, 19), color(second, 70, 82), color(third, 62, 68), color(second, 60, 60))

            ArtKind.ORBS -> if (isDark) {
                listOf(color(first, 26, 9), color(first, 38, 20), color(second, 70, 62), color(third, 64, 66), color(first, 60, 56))
            } else {
                listOf(color(first, 16, 93), color(first, 28, 85), color(second, 54, 73), color(third, 52, 75), color(first, 48, 67))
            }

            ArtKind.PAPER -> if (isDark) {
                listOf(color(first, 18, 14), color(first, 28, 22), color(second, 42, 36), color(third, 56, 58))
            } else {
                listOf(color(third, 38, 58), color(second, 40, 70), color(first, 30, 83), color(first, 14, 95))
            }

            ArtKind.MOSAIC -> if (isDark) {
                listOf(color(first, 16, 12), color(first, 38, 30), color(second, 50, 46), color(third, 56, 64))
            } else {
                listOf(color(first, 12, 93), color(first, 40, 70), color(second, 38, 80), color(third, 44, 60))
            }

            ArtKind.PLANET -> if (isDark) {
                listOf(color(first, 28, 4), color(first, 34, 13), color(second, 46, 31), color(third, 44, 44), color(second, 50, 70))
            } else {
                listOf(color(first, 24, 84), color(second, 16, 90), color(second, 34, 77), color(third, 20, 91), color(first, 42, 60))
            }

            ArtKind.GALAXY -> if (isDark) {
                listOf(color(first, 18, 2), color(first, 26, 6), color(first, 62, 56), color(second, 66, 47), color(third, 26, 91))
            } else {
                listOf(color(first, 14, 91), color(second, 14, 92), color(first, 48, 67), color(second, 44, 68), color(third, 14, 97))
            }

            ArtKind.LIGHTS -> if (isDark) {
                listOf(color(first, 24, 5), color(second, 30, 11), color(first, 60, 72), color(second, 64, 61), color(third, 58, 62))
            } else {
                listOf(color(first, 12, 96), color(second, 20, 91), color(first, 44, 80), color(second, 46, 74), color(third, 34, 80))
            }

            ArtKind.RIBBONS -> if (isDark) {
                listOf(color(first, 24, 4), color(first, 34, 10), color(first, 66, 50), color(second, 66, 51), color(third, 64, 65))
            } else {
                listOf(color(first, 12, 95), color(first, 18, 91), color(first, 54, 64), color(second, 50, 65), color(third, 44, 75))
            }

            ArtKind.MARBLE -> if (isDark) {
                listOf(color(first, 8, 4), color(first, 10, 12), color(first, 28, 16), color(GOLD, 48, 72))
            } else {
                listOf(color(first, 4, 96), color(first, 8, 89), color(first, 12, 83), color(GOLD, 44, 66))
            }

            ArtKind.SILK -> if (isDark) {
                listOf(color(first, 38, 8), color(first, 50, 22), color(first, 52, 40), color(first, 42, 67))
            } else {
                listOf(color(first, 32, 61), color(first, 30, 75), color(first, 20, 87), color(first, 8, 96))
            }

            ArtKind.FACETS -> if (isDark) {
                listOf(color(first, 38, 8), color(first, 48, 24), color(second, 54, 36), color(third, 60, 55), color(third, 54, 75))
            } else {
                listOf(color(first, 20, 90), color(first, 30, 82), color(second, 32, 77), color(third, 34, 80), color(third, 26, 90))
            }

            ArtKind.CONTOURS -> if (isDark) {
                listOf(color(first, 18, 9), color(first, 22, 20), color(first, 36, 53), color(third, 46, 80))
            } else {
                listOf(color(first, 10, 94), color(first, 14, 89), color(first, 28, 64), color(third, 42, 58))
            }

            ArtKind.WINDOW -> if (isDark) {
                listOf(color(first, 6, 4), color(first, 54, 28), color(second, 52, 32), color(third, 56, 50), color(third + 35, 54, 70), color(first + 180, 36, 46))
            } else {
                listOf(color(first, 8, 38), color(first, 38, 79), color(second, 38, 81), color(third, 38, 85), color(third + 35, 30, 93), color(first + 180, 28, 88))
            }

            ArtKind.FLOWER -> if (isDark) {
                listOf(color(first, 24, 6), color(first, 32, 12), color(first, 50, 30), color(second, 58, 43), color(third, 60, 68), color(third + 30, 42, 86))
            } else {
                listOf(color(first, 12, 95), color(first, 16, 91), color(first, 32, 81), color(second, 30, 84), color(third, 28, 89), color(third, 14, 96))
            }

            ArtKind.LEAVES -> if (isDark) {
                listOf(color(first, 16, 6), color(first, 22, 14), color(first, 26, 17), color(first, 38, 33), color(second, 42, 53))
            } else {
                listOf(color(first, 10, 97), color(first, 14, 93), color(first, 24, 86), color(first, 34, 75), color(second, 38, 61))
            }

            ArtKind.FOREST -> if (isDark) {
                listOf(color(second, 24, 7), color(first, 24, 36), color(first, 22, 29), color(first, 18, 18), color(first, 12, 5))
            } else {
                listOf(color(second, 20, 85), color(third, 12, 94), color(first, 16, 80), color(first, 22, 68), color(first, 26, 54))
            }

            ArtKind.NEON -> if (isDark) {
                listOf(color(first, 38, 4), color(first, 54, 23), color(third, 60, 86), color(second, 72, 62), color(first, 36, 6))
            } else {
                listOf(color(first, 24, 87), color(second, 22, 89), color(third, 40, 92), color(second, 48, 70), color(first, 36, 70))
            }

            ArtKind.SEA -> if (isDark) {
                listOf(color(first, 34, 10), color(second, 42, 39), color(third, 50, 77), color(second, 32, 30), color(first, 28, 7))
            } else {
                listOf(color(first, 36, 79), color(third, 16, 93), color(third, 34, 87), color(first, 32, 77), color(first, 38, 62))
            }

            ArtKind.LAKE -> if (isDark) {
                listOf(color(first, 28, 5), color(first, 36, 34), color(first, 28, 30), color(first, 24, 14), color(first, 12, 3))
            } else {
                listOf(color(first, 34, 81), color(third, 14, 95), color(first, 22, 79), color(first, 24, 66), color(second, 24, 53))
            }

            ArtKind.CITY -> if (isDark) {
                listOf(color(first, 34, 6), color(second, 36, 28), color(second, 30, 20), color(first, 20, 6), color(GOLD, 48, 84))
            } else {
                listOf(color(first, 26, 84), color(third, 16, 94), color(second, 16, 83), color(second, 26, 69), color(GOLD, 28, 92))
            }

            ArtKind.BALLOONS -> if (isDark) {
                listOf(color(first, 32, 10), color(second, 34, 38), color(third, 62, 55), color(third + 50, 54, 77), color(first, 36, 47))
            } else {
                listOf(color(first, 32, 82), color(second, 14, 94), color(third, 56, 65), color(third + 50, 50, 80), color(second, 34, 65))
            }

            ArtKind.KOI -> (KOI.start + second.mod(360f) / 360 * (KOI.endInclusive - KOI.start)).let { fish ->
                if (isDark) {
                    listOf(color(first, 28, 14), color(first, 34, 30), color(fish, 70, 57), color(fish, 8, 93), color(GREEN, 34, 38), color(second + 25, 40, 75))
                } else {
                    listOf(color(first, 16, 88), color(first, 9, 96), color(fish, 60, 62), color(fish, 6, 97), color(GREEN, 30, 78), color(second + 25, 30, 85))
                }
            }

            // Colors next to each other and a single one that stands out. All colors at once look like a rainbow
            ArtKind.PRISM -> listOf(first, first + 24, first + 48, first - 24, second.takeIf { abs((it - first + 540) % 360 - 180) > 60 } ?: (first + 180), first + 12).let { bands ->
                if (isDark) listOf(color(first, 28, 5)) + bands.map { color(it, 64, 48) } else listOf(color(first, 4, 99)) + bands.map { color(it, 38, 83) }
            }

            ArtKind.RAIN -> if (isDark) {
                listOf(color(first, 24, 4), color(second, 28, 11), color(first, 62, 68), color(second, 62, 58), color(third, 60, 60))
            } else {
                listOf(color(first, 12, 92), color(second, 14, 93), color(first, 40, 80), color(second, 42, 77), color(third, 36, 80))
            }
        }
    }
}
