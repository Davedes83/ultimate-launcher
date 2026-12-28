package app.ultimatelauncher.popup

import androidx.annotation.StringRes
import com.android.launcher3.R

/** How the rows of a menu are arranged. */
enum class MenuStyle(@param:StringRes val label: Int) {
    /** Several cards with an arrow. */
    CARDS(R.string.menu_style_cards),

    /** Everything on one large card. */
    ONE(R.string.menu_style_one),

    /** Narrow rows with lines between them, and the symbols on the other side. */
    COMPACT(R.string.menu_style_compact),

    /** Several next to each other, with the symbol above the text. */
    TILES(R.string.menu_style_tiles),
}
