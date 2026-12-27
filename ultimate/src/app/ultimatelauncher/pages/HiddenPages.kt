package app.ultimatelauncher.pages

/**
 * Pages that the user keeps but doesn't want to see.
 *
 * Their icons and widgets stay in the database like all others. Only the number of the page is
 * different: the home screen leaves out every page from [FIRST_ID] on.
 */
object HiddenPages {
    const val FIRST_ID = 1000

    @JvmStatic
    fun isHidden(screenId: Int) = screenId >= FIRST_ID
}
