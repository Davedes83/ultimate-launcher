package app.ultimatelauncher.search.views

import android.content.Context
import android.util.AttributeSet
import com.android.launcher3.allapps.LauncherAllAppsContainerView
import com.android.launcher3.allapps.search.AllAppsSearchUiDelegate

/** The list of all apps, with the results of the search in the same place. */
class SearchPanel(context: Context, attrs: AttributeSet?) : LauncherAllAppsContainerView(context, attrs) {

    override fun createSearchUiDelegate() = object : AllAppsSearchUiDelegate(this) {
        override fun createMainAdapterProvider() = ResultAdapterProvider(this@SearchPanel)
    }
}
