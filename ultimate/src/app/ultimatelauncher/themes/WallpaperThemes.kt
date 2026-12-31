package app.ultimatelauncher.themes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.util.Log
import androidx.annotation.WorkerThread
import app.ultimatelauncher.colors.PaletteStyle
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.themes.Recipe.IconColors
import app.ultimatelauncher.util.decodePicture
import com.androidinternal.graphics.cam.Cam
import java.io.File
import java.io.IOException
import kotlin.math.abs
import kotlin.random.Random

/** Mixes themes that go with a wallpaper that the user already has or likes. */
object WallpaperThemes {
    private const val TAG = "WallpaperThemes"
    private const val QUALITY = 95

    /** Other colors would be too close to one that is already there, in the circle of 360°. */
    private const val MIN_DISTANCE = 25f

    private const val ENOUGH_COLORS = 3

    /** These go with every color. The ones that are there twice come more often. */
    private val STYLES = listOf(PaletteStyle.BALANCED, PaletteStyle.BALANCED, PaletteStyle.TRUE_TO_COLOR, PaletteStyle.VIBRANT, PaletteStyle.CALM)

    /** Between the icons, one sees all of the wallpaper. That's only nice if there isn't much in it. */
    private val FOR_QUIET_PLACES = listOf(SetupIdea.OUTLINES, SetupIdea.BARE)

    /**
     * @param first how many of them the user has already seen. All colors of the wallpaper take turns, and the first ones
     * have the most important colors.
     */
    fun create(s: UltimateSettings, traits: WallpaperTraits, count: Int, first: Int): List<Recipe> {
        val setups = mutableListOf<SetupIdea>()
        repeat(count) {
            // One with a dock, then one without
            val fitting = SetupIdea.entries.filter { it !in setups && it.hasDock != setups.lastOrNull()?.hasDock && (traits.detailAtDock != Detail.MUCH || it !in FOR_QUIET_PLACES) }
            setups += TakeTurns(s.recentSetups).next(fitting) { it.name }
        }
        val colors = findColors(traits)
        return setups.mapIndexed { index, setup ->
            val number = first + index
            val isGray = traits.colors.isEmpty()
            val color = colors[number % colors.size]
            val hue = Cam.fromInt(color).hue
            val recipe = RandomTheme.mix(setup, traits.mood, findGlass(traits.detail), traits.canHaveSymbols, color, hue, s.weatherPlace.value != null)
            val isBlackAndWhite = isGray && number % 2 == 0
            recipe.copy(
                style = if (isBlackAndWhite) PaletteStyle.BLACK_AND_WHITE else STYLES.random(),
                setup = if (isBlackAndWhite) recipe.setup?.copy(lineColor = Color.BLACK, lineColorAtNight = Color.WHITE) else recipe.setup,
                art = s.themeWallpapers.value,
                // Most of them show the colors of the wallpaper in the icons too
                icons = if (recipe.icons == IconColors.OWN && number % 3 != 2) IconColors.THEMED else recipe.icons,
            )
        }
    }

    /** The ones in the picture. If there are only a few, some that go well with the first one come after them. */
    private fun findColors(traits: WallpaperTraits): List<Int> {
        // With gray, everything looks good
        if (traits.colors.isEmpty()) return Random.nextFloat().let { start -> List(4) { Cam.getInt((start + it / 4f) * 360 % 360, 50f, 48f) } }
        val hues = mutableListOf<Float>()
        return traits.colors.map { Cam.fromInt(it) }.let { found ->
            val main = found.first()
            val others = if (found.size < ENOUGH_COLORS) listOf(180f, 40f, -40f) else emptyList()
            found.map { it.hue to it.chroma } + others.map { (main.hue + it + 360) % 360 to main.chroma }
        }.filter { (hue, _) ->
            hues.none { abs((it - hue + 540) % 360 - 180) < MIN_DISTANCE }.also { if (it) hues += hue }
        }.map { (hue, chroma) -> Cam.getInt(hue, chroma.coerceIn(32f, 64f), 48f) }
    }

    /** Liquid glass bends what is behind it, so it needs something to bend. Frosted glass makes it quiet. */
    private fun findGlass(detail: Detail?) = when (detail) {
        Detail.LITTLE -> listOf(GlassKind.LIQUID, GlassKind.CLEAR, GlassKind.GLASS, GlassKind.FROSTED)
        Detail.MUCH -> listOf(GlassKind.FROSTED, GlassKind.FROSTED, GlassKind.LIQUID)
        else -> listOf(GlassKind.LIQUID, GlassKind.LIQUID, GlassKind.FROSTED, GlassKind.GLASS)
    }

    // A picture that isn't the wallpaper yet

    /** Returns the part of the [picture] that fits on the screen, or null if it can't be read. */
    @WorkerThread
    fun prepare(context: Context, picture: Uri): File? = try {
        val (width, height) = context.getScreenSize()
        decodePicture(context, picture, width, height)?.cropTo(width, height)?.let { cropped ->
            val folder = File(context.cacheDir, "theme_pictures")
            folder.mkdirs()
            // Only the last one is needed
            folder.listFiles().orEmpty().forEach { it.delete() }
            // The previews remember the name, so each one needs its own
            File(folder, "${System.currentTimeMillis()}.jpg").also { file -> file.outputStream().use { cropped.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) } }
        }
    } catch (e: IOException) {
        Log.w(TAG, "Can't read the picture", e)
        null
    } catch (e: SecurityException) {
        Log.w(TAG, "Can't read the picture", e)
        null
    }

    /** @param picture from [prepare]. */
    @WorkerThread
    fun getTraits(picture: File): WallpaperTraits? = BitmapFactory.decodeFile(picture.path, BitmapFactory.Options().apply { inSampleSize = 4 })?.let(WallpaperTraits::of)
}
