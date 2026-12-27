package app.ultimatelauncher.grid

import kotlin.math.roundToInt

/** A phone that is held sideways. */
object Sideways {
    val DRAWER_COLUMNS = 4..14

    /** A phone is about twice as wide sideways, but more space between the apps makes them easier to find. */
    private const val DRAWER_WIDTH = 1.6f

    /** How many apps are next to each other in the drawer until the user chooses it. */
    fun findDrawerColumns(upright: Int) = (upright * DRAWER_WIDTH).roundToInt().coerceIn(DRAWER_COLUMNS)
}
