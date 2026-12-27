package app.ultimatelauncher.search

/** The values of the setting for what the search finds. */
object SearchMode {
    const val APPS_ONLY = "appSearch"
    const val EVERYTHING = "localSearch"

    fun isAppsOnly(value: String) = value == APPS_ONLY
}
