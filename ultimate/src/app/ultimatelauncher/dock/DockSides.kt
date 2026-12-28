package app.ultimatelauncher.dock

import android.graphics.Rect

/** The space beside the icons in the dock. */
object DockSides {

    /**
     * Adds [more] on both sides of the [padding], or takes it away if it's below 0. The first and the last icon always
     * stay on the screen, and the icons never cover each other.
     */
    @JvmStatic
    fun change(padding: Rect, more: Int, width: Int, icons: Int, iconSize: Int) {
        if (more == 0 || icons < 2) return
        // Each icon is in the middle of its cell. With less than nothing at the sides, the outer cells begin outside of the screen
        val least = -(width - icons * iconSize) / 2 / (icons - 1)
        val most = (width - icons * iconSize) / 2
        fun change(side: Int) = if (more < 0) maxOf(minOf(side, least), side + more) else minOf(maxOf(side, most), side + more)
        padding.left = change(padding.left)
        padding.right = change(padding.right)
    }
}
