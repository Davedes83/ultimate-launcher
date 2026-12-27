package app.ultimatelauncher.addon

/**
 * How Ultimate Launcher talks to add-ons. See ultimate/ADDONS.md for a description with an example.
 *
 * An add-on is an app with an exported content provider for [ACTION_ADD_ON]. The launcher uses only
 * `ContentProvider.call()`, always on a background thread.
 */
object AddOnContract {
    const val ACTION_ADD_ON = "app.ultimatelauncher.action.ADD_ON"

    /** Goes up if a change would break older add-ons. */
    const val VERSION = 1

    /** Returns [KEY_VERSION], [KEY_CAPABILITIES] and, if the add-on has settings, [KEY_SETTINGS]. */
    const val METHOD_DESCRIBE = "describe"

    /** Gets what the user typed as the argument. Returns [KEY_RESULTS] with [RESULT_TITLE] and so on. */
    const val METHOD_SEARCH = "search"

    /** An int. */
    const val KEY_VERSION = "version"

    /** A list of the methods that the add-on knows. */
    const val KEY_CAPABILITIES = "capabilities"

    /** A PendingIntent. */
    const val KEY_SETTINGS = "settings"

    /** A list of bundles. */
    const val KEY_RESULTS = "results"
    const val RESULT_TITLE = "title"
    const val RESULT_SUBTITLE = "subtitle"

    /** An android.graphics.drawable.Icon. */
    const val RESULT_ICON = "icon"

    /** A PendingIntent, so the add-on can't open anything with the launcher's permissions. */
    const val RESULT_INTENT = "intent"
}
