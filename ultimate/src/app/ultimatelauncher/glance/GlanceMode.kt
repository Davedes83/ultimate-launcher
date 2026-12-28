package app.ultimatelauncher.glance

import android.content.Context
import android.os.Build
import androidx.annotation.LayoutRes
import androidx.annotation.StringRes
import app.ultimatelauncher.dock.search.GoogleSearch
import com.android.launcher3.R

/**
 * What fills the first row of the home screen.
 *
 * @property key how it's saved.
 * @property app null if it's always there.
 */
enum class GlanceMode(val key: String, @param:StringRes val label: Int, @param:LayoutRes val layout: Int, private val app: String? = null) {
    OWN("lawnchair", R.string.glance_mode_own, R.layout.glance_row),

    /** The widget of the Google app. */
    GOOGLE("google", R.string.smartspace_mode_google, R.layout.glance_google, GoogleSearch.PACKAGE),
    GOOGLE_SEARCH("google_search", R.string.smartspace_mode_google_search, R.layout.search_container_workspace, GoogleSearch.PACKAGE),
    SMARTSPACER("smartspacer", R.string.glance_mode_smartspacer, R.layout.glance_smartspacer, SMARTSPACER_PACKAGE),
    ;

    fun isAvailable(context: Context): Boolean {
        val app = app ?: return true
        // Smartspacer needs Android 10
        if (this == SMARTSPACER && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return runCatching { context.packageManager.getApplicationInfo(app, 0).enabled }.getOrDefault(false)
    }

    companion object {
        fun parse(key: String) = entries.firstOrNull { it.key == key }
    }
}

const val SMARTSPACER_PACKAGE = "com.kieronquinn.app.smartspacer"
