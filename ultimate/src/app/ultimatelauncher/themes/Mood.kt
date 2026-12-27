package app.ultimatelauncher.themes

import app.ultimatelauncher.folder.FolderIconStyle
import app.ultimatelauncher.icons.IconShape
import app.ultimatelauncher.pageeffects.PageEffect

/** What the lines of a picture are like. Icons, folders and effects of the same kind go with it. */
enum class Mood(private val shapeNames: List<String>, val folders: List<FolderIconStyle>, val pages: List<PageEffect>, val isRound: Boolean) {
    /** Straight lines and corners. */
    SHARP(
        listOf("square", "sharpSquare", "roundedSquare", "hexagon", "roundedhexagon", "cylinder", "leaf"),
        listOf(FolderIconStyle.GRID, FolderIconStyle.GRID_NINE, FolderIconStyle.DIAMOND),
        listOf(PageEffect.CUBE, PageEffect.FLIP, PageEffect.ACCORDION, PageEffect.TILT),
        isRound = false,
    ),

    /** Curves. */
    SOFT(
        listOf("circle", "flower", "cloudy", "pebble", "egg", "complexclover", "foursidedcookie", "sevensidedcookie", "teardrop"),
        listOf(FolderIconStyle.HERO, FolderIconStyle.HONEYCOMB, FolderIconStyle.FAN),
        listOf(PageEffect.WHEEL, PageEffect.ZOOM, PageEffect.STACK),
        isRound = true,
    ),

    /** A quiet view that shouldn't be covered. */
    CALM(
        listOf("circle", "squircle", "sammy", "cupertino", "arch", "roundedSquare", "teardrop"),
        listOf(FolderIconStyle.STACK, FolderIconStyle.HERO, FolderIconStyle.GRID_NINE, FolderIconStyle.GRID),
        listOf(PageEffect.SLIDE, PageEffect.FADE, PageEffect.ZOOM, PageEffect.STACK),
        isRound = true,
    ),
    ;

    val shapes by lazy { SHAPES.filter { it.key in shapeNames } }

    companion object {
        /** Without the ones that are more of a joke. */
        val SHAPES = IconShape.all.filterNot { it.key in listOf("heart", "meow", "vessel", "diamond", "octagon", "stretched") }
    }
}
