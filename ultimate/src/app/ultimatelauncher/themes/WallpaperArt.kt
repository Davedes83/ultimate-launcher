package app.ultimatelauncher.themes

import android.graphics.Bitmap
import android.graphics.Color
import androidx.annotation.WorkerThread
import androidx.core.graphics.ColorUtils
import app.ultimatelauncher.themes.art.ArtTools
import app.ultimatelauncher.themes.art.paintAurora
import app.ultimatelauncher.themes.art.paintBalloons
import app.ultimatelauncher.themes.art.paintCity
import app.ultimatelauncher.themes.art.paintContours
import app.ultimatelauncher.themes.art.paintDunes
import app.ultimatelauncher.themes.art.paintFacets
import app.ultimatelauncher.themes.art.paintFlower
import app.ultimatelauncher.themes.art.paintForest
import app.ultimatelauncher.themes.art.paintGalaxy
import app.ultimatelauncher.themes.art.paintKoi
import app.ultimatelauncher.themes.art.paintLake
import app.ultimatelauncher.themes.art.paintLeaves
import app.ultimatelauncher.themes.art.paintLights
import app.ultimatelauncher.themes.art.paintMarble
import app.ultimatelauncher.themes.art.paintMesh
import app.ultimatelauncher.themes.art.paintMosaic
import app.ultimatelauncher.themes.art.paintMountains
import app.ultimatelauncher.themes.art.paintNeon
import app.ultimatelauncher.themes.art.paintOrbs
import app.ultimatelauncher.themes.art.paintPaper
import app.ultimatelauncher.themes.art.paintPlanet
import app.ultimatelauncher.themes.art.paintPrism
import app.ultimatelauncher.themes.art.paintRain
import app.ultimatelauncher.themes.art.paintRibbons
import app.ultimatelauncher.themes.art.paintSea
import app.ultimatelauncher.themes.art.paintSilk
import app.ultimatelauncher.themes.art.paintWaves
import app.ultimatelauncher.themes.art.paintWindow
import kotlin.random.Random
import kotlinx.serialization.Serializable

/**
 * A wallpaper that the launcher draws itself, so it fits every screen and needs hardly any space in a file.
 *
 * @property colors from the back to the front. Each [kind] needs some of them.
 * @property seed another one makes another picture with the same colors.
 */
@Serializable
data class WallpaperArt(val kind: ArtKind, val colors: List<Int>, val seed: Int = 1) {

    val isValid get() = colors.size in kind.least..8

    /** This one, and the same picture with colors for the other mode. */
    fun toPair(): ArtPair {
        val isDark = colors.map { ColorUtils.calculateLuminance(it or Color.BLACK) }.average() < 0.25
        return if (isDark) ArtPair(light = inOtherMode(isDark = false), dark = this) else ArtPair(light = this, dark = inOtherMode(isDark = true))
    }

    private fun inOtherMode(isDark: Boolean) = copy(
        colors = colors.map { color ->
            val lab = DoubleArray(3)
            ColorUtils.colorToLAB(color or Color.BLACK, lab)
            val lightness = if (isDark) 5 + lab[0] * 0.4 else 100 - (100 - lab[0]) * 0.35
            ColorUtils.LABToColor(lightness, lab[1] * 0.8, lab[2] * 0.8)
        },
    )

    /** The same picture looks the same in each size. */
    @WorkerThread
    fun paint(width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        ArtTools(bitmap, colors.map { it or Color.BLACK }, Random(seed)).apply(kind.paint).addGrain()
        return bitmap
    }
}

/**
 * The names are in files that people share, so they have to stay the same.
 *
 * @property least how many colors the picture needs.
 */
enum class ArtKind(internal val least: Int, internal val paint: ArtTools.() -> Unit) {
    MESH(3, ArtTools::paintMesh),
    WAVES(3, ArtTools::paintWaves),
    DUNES(3, ArtTools::paintDunes),
    MOUNTAINS(3, ArtTools::paintMountains),
    AURORA(3, ArtTools::paintAurora),
    ORBS(3, ArtTools::paintOrbs),
    PAPER(3, ArtTools::paintPaper),
    MOSAIC(3, ArtTools::paintMosaic),
    PLANET(5, ArtTools::paintPlanet),
    GALAXY(5, ArtTools::paintGalaxy),
    LIGHTS(3, ArtTools::paintLights),
    RIBBONS(4, ArtTools::paintRibbons),
    MARBLE(4, ArtTools::paintMarble),
    SILK(3, ArtTools::paintSilk),
    FACETS(3, ArtTools::paintFacets),
    CONTOURS(4, ArtTools::paintContours),
    WINDOW(3, ArtTools::paintWindow),
    FLOWER(4, ArtTools::paintFlower),
    LEAVES(4, ArtTools::paintLeaves),
    FOREST(4, ArtTools::paintForest),
    NEON(5, ArtTools::paintNeon),
    SEA(5, ArtTools::paintSea),
    LAKE(5, ArtTools::paintLake),
    CITY(5, ArtTools::paintCity),
    BALLOONS(5, ArtTools::paintBalloons),
    KOI(5, ArtTools::paintKoi),
    PRISM(4, ArtTools::paintPrism),
    RAIN(3, ArtTools::paintRain),
}
