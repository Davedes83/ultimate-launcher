package app.ultimatelauncher.folder

import androidx.annotation.StringRes
import com.android.launcher3.R
import kotlin.math.cos
import kotlin.math.sin

/** How the apps are arranged on the icon of a folder. */
enum class FolderIconStyle(@StringRes val label: Int) {
    /** The usual four apps, drawn and animated by the folder icon itself. */
    GRID(R.string.folder_style_grid),
    GRID_NINE(R.string.folder_style_grid_nine),
    HERO(R.string.folder_style_hero),
    HONEYCOMB(R.string.folder_style_honeycomb),
    DIAMOND(R.string.folder_style_diamond),
    STACK(R.string.folder_style_stack),
    FAN(R.string.folder_style_fan),
    ;

    /** A place for an app: center and size relative to the icon of the folder. The first is on top. */
    class Slot(val x: Float, val y: Float, val size: Float, val rotation: Float = 0f)

    fun getSlots(count: Int): List<Slot> = when (this) {
        GRID -> emptyList()

        GRID_NINE -> List(count.coerceAtMost(9)) {
            Slot(0.5f + (it % 3 - 1) * 0.255f, 0.5f + (it / 3 - 1) * 0.255f, 0.22f)
        }

        HERO -> listOf(Slot(0.5f, 0.5f, 0.46f)) + ring((count - 1).coerceIn(0, 6), 0.365f, 0.19f)

        HONEYCOMB -> when (count) {
            1 -> listOf(Slot(0.5f, 0.5f, 0.42f))
            2 -> ring(2, 0.18f, 0.34f, start = 180)
            3 -> ring(3, 0.195f, 0.32f)
            4 -> listOf(-0.75f to -0.433f, 0.25f to -0.433f, -0.25f to 0.433f, 0.75f to 0.433f).map { (x, y) -> Slot(0.5f + x * 0.31f, 0.5f + y * 0.31f, 0.29f) }
            else -> listOf(Slot(0.5f, 0.5f, 0.27f)) + ring((count - 1).coerceAtMost(6), 0.285f, 0.27f)
        }

        DIAMOND -> when (count) {
            1 -> listOf(Slot(0.5f, 0.5f, 0.42f))
            else -> ring(count.coerceAtMost(4), 0.265f, 0.31f)
        }

        STACK -> List(count.coerceAtMost(3)) {
            Slot(0.5f, 0.57f - it * 0.13f, 0.52f - it * 0.09f)
        }

        FAN -> when (count) {
            1 -> listOf(Slot(0.5f, 0.5f, 0.44f))
            2 -> listOf(Slot(0.41f, 0.52f, 0.4f, -10f), Slot(0.6f, 0.52f, 0.4f, 10f))
            else -> listOf(Slot(0.5f, 0.47f, 0.42f), Slot(0.31f, 0.54f, 0.36f, -16f), Slot(0.69f, 0.54f, 0.36f, 16f))
        }
    }.take(count)

    /** Places around the center, starting at the top or at another angle. */
    private fun ring(count: Int, radius: Float, size: Float, start: Int = -90): List<Slot> = List(count) {
        val angle = Math.toRadians(start + it * 360.0 / count)
        Slot(0.5f + radius * cos(angle).toFloat(), 0.5f + radius * sin(angle).toFloat(), size)
    }

    companion object {
        fun fromString(name: String) = entries.firstOrNull { it.name == name } ?: GRID
    }
}
