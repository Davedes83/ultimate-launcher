package app.ultimatelauncher.drawer

import androidx.annotation.StringRes
import com.android.launcher3.R

/** Where the app drawer has its search while nobody uses it. During a search, the text is always at the top. */
enum class DrawerSearchPlace(@StringRes val label: Int) {
    /** A small bar that floats over the apps. */
    BOTTOM(R.string.drawer_search_bottom),
    TOP(R.string.drawer_search_top),
    HIDDEN(R.string.drawer_search_hidden),
}
