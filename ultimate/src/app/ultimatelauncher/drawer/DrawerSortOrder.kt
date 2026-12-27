package app.ultimatelauncher.drawer

import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import app.ultimatelauncher.settings.ui.Option
import com.android.launcher3.R

enum class DrawerSortOrder(
    @StringRes val labelResId: Int,
    /** Whether apps that start with the same letter stay together, as the letter scroller needs. */
    val isByName: Boolean = false,
) {
    NAME(R.string.drawer_sort_name, isByName = true),
    NAME_REVERSED(R.string.drawer_sort_name_reversed, isByName = true),
    MOST_USED(R.string.drawer_sort_most_used),
    LAST_INSTALLED(R.string.drawer_sort_last_installed),
    LAST_UPDATED(R.string.drawer_sort_last_updated),
    ;

    companion object {
        fun fromString(string: String) = entries.firstOrNull { it.name == string } ?: NAME

        val options: List<Option<DrawerSortOrder>> get() = entries.map {
            Option(it) { stringResource(it.labelResId) }
        }
    }
}
