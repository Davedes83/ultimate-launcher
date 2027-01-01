package app.ultimatelauncher.search.views

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.provider.AlarmClock
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import app.ultimatelauncher.home.launcher
import app.ultimatelauncher.search.AppResult
import app.ultimatelauncher.search.RecentSearches
import app.ultimatelauncher.search.ResultAction
import app.ultimatelauncher.search.RowResult
import app.ultimatelauncher.search.StartTab
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.allapps.BaseAllAppsAdapter
import com.android.launcher3.allapps.search.DefaultSearchAdapterProvider
import com.android.launcher3.anim.AnimatorListeners
import com.android.launcher3.touch.ItemClickHandler
import com.android.launcher3.views.ActivityContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Creates the views for the results, and does what they are for after a tap. */
class ResultAdapterProvider(private val panel: SearchPanel) :
    DefaultSearchAdapterProvider(ActivityContext.lookupContext(panel.context)),
    ResultHost {

    override val launcher = panel.context.launcher
    override val icons by lazy { ResultIcons(launcher, launcher.lifecycleScope) }

    private val settings = UltimateSettings.get(launcher)
    private val decoration by lazy { ResultDecoration(panel) }
    private val box get() = panel.searchUiManager as SearchBox
    private val items get() = panel.mSearchRecyclerView.mApps.adapterItems

    override fun isViewSupported(viewType: Int) = viewType in TYPES

    override fun getItemsPerRow(viewType: Int, appsPerRow: Int) = if (viewType == SearchItem.TYPE_APP) super.getItemsPerRow(viewType, appsPerRow) else 1

    override fun onCreateViewHolder(inflater: LayoutInflater, parent: ViewGroup?, viewType: Int) = ResultViewHolder.create(inflater, parent, viewType, this)

    override fun onBindView(holder: BaseAllAppsAdapter.ViewHolder, position: Int) {
        (holder as ResultViewHolder).bind(items[position] as SearchItem)
    }

    override fun getDecorator() = decoration

    override fun getHighlightedItem(): View? = findBest()?.let { panel.mSearchRecyclerView.findViewHolderForAdapterPosition(it)?.itemView }

    /** Enter was pressed. It opens what belongs to the text, even if the results take a moment more. */
    override fun launchHighlightedItem(): Boolean {
        box.whenShown(::openBest)
        return true
    }

    private fun findBest() = items.indexOfFirst { it is SearchItem && it.isBest }.takeIf { it >= 0 }

    private fun openBest() {
        val position = findBest() ?: return
        val holder = panel.mSearchRecyclerView.findViewHolderForAdapterPosition(position) as? ResultViewHolder
        if (holder != null && holder.item === items[position]) {
            holder.open()
            return
        }
        // Its view isn't there yet
        when (val result = (items[position] as SearchItem).result) {
            is AppResult -> {
                rememberSearch()
                launcher.startActivitySafely(null, result.app.intent, result.app)
            }

            is RowResult -> run(box, result.action)

            else -> Unit
        }
    }

    override fun open(view: View) {
        rememberSearch()
        ItemClickHandler.INSTANCE.onClick(view)
    }

    override fun run(view: View, action: ResultAction) {
        when (action) {
            is ResultAction.Open -> {
                rememberSearch()
                launcher.startActivitySafely(view, Intent(action.intent), null)
                // Nothing opens for a timer, so leaving the search shows that it's done
                if (action.intent.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, false)) launcher.stateManager.goToState(LauncherState.NORMAL)
            }

            is ResultAction.OpenPending -> {
                rememberSearch()
                launcher.sendPendingIntentWithAnimation(view, action.intent, null)
            }

            is ResultAction.Copy -> copy(action.text)

            is ResultAction.Fill -> box.fill(action.text)

            is ResultAction.Run -> {
                val start = { launcher.lifecycleScope.launch { action.block(launcher) } }
                if (action.leavesSearch) {
                    rememberSearch()
                    launcher.stateManager.goToState(LauncherState.NORMAL, true, AnimatorListeners.forEndCallback(Runnable { start() }))
                } else {
                    start()
                }
            }
        }
    }

    override fun showAll(section: String) = box.showAll(section)

    override fun select(tab: StartTab) = box.select(tab)

    private fun copy(text: String) {
        launcher.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, text))
        // Newer versions of Android show it themselves
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) Toast.makeText(launcher, R.string.calculator_search_result_copied_toast, Toast.LENGTH_SHORT).show()
    }

    private fun rememberSearch() {
        val query = box.query
        if (query.isEmpty() || !settings.searchResultRecentSuggestion.value) return
        launcher.lifecycleScope.launch(Dispatchers.IO) { RecentSearches.getInstance(launcher).add(query) }
    }

    private companion object {
        val TYPES = setOf(
            SearchItem.TYPE_APP,
            SearchItem.TYPE_SHORTCUT,
            SearchItem.TYPE_ROW,
            SearchItem.TYPE_HEADER,
            SearchItem.TYPE_FOOTER,
            SearchItem.TYPE_MESSAGE,
            SearchItem.TYPE_TABS,
        )
    }
}
