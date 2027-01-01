package app.ultimatelauncher.search

import android.util.Log
import androidx.lifecycle.lifecycleScope
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.search.commands.CommandSource
import app.ultimatelauncher.search.sources.ActionSource
import app.ultimatelauncher.search.sources.AddOnSource
import app.ultimatelauncher.search.sources.AnswerSource
import app.ultimatelauncher.search.sources.AppSource
import app.ultimatelauncher.search.sources.ContactSource
import app.ultimatelauncher.search.sources.ElsewhereSource
import app.ultimatelauncher.search.sources.FileSource
import app.ultimatelauncher.search.sources.OnlineAnswerSource
import app.ultimatelauncher.search.sources.SettingsSource
import app.ultimatelauncher.search.sources.WebSource
import app.ultimatelauncher.search.views.SearchItem
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.allapps.BaseAllAppsAdapter.AdapterItem
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.search.SearchAlgorithm
import com.android.launcher3.search.SearchCallback
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Asks all [SearchSource]s at the same time and puts their results in one list. What is on the phone
 * is shown together, and what comes from the internet is added when it's there.
 */
class SearchEngine(private val launcher: HomeActivity, private val getApps: () -> Array<AppInfo>) : SearchAlgorithm<AdapterItem> {

    private val settings = UltimateSettings.get(launcher)
    private val scope = launcher.lifecycleScope
    private var job: Job? = null

    private val appSource = AppSource()
    private val sources = listOf(
        appSource,
        CommandSource(),
        ActionSource(),
        AnswerSource(),
        ContactSource(),
        SettingsSource(launcher),
        FileSource(),
        ElsewhereSource(),
        OnlineAnswerSource(),
        AddOnSource(),
        WebSource(),
    )
    private val sourcesForAppsOnly = listOf(appSource, ElsewhereSource())

    // These are only used on the main thread
    private var lastQuery = ""
    private var found = mapOf<SearchSource, List<Section>>()
    private val opened = mutableSetOf<Place>()
    private var show: () -> Unit = {}

    /** What [showStart] shows. */
    var startTab = StartTab.RECENT

    /** The list still belongs to the last query. */
    private var isWaiting = false
    private var afterShown: (() -> Unit)? = null

    override fun doSearch(query: String, callback: SearchCallback<AdapterItem>) {
        job?.cancel()
        if (query != lastQuery) {
            opened.clear()
            afterShown = null
        }
        lastQuery = query
        isWaiting = true
        val isAppsOnly = SearchMode.isAppsOnly(settings.searchAlgorithm.value)
        val used = (if (isAppsOnly) sourcesForAppsOnly else sources).filter { it.isOn(settings) }
        found = found.filterKeys { it.keepsOldResults && it in used }
        show = { callback.onSearchResult(query, ArrayList(createResults(query))) }
        val request = SearchRequest(launcher, query, getApps().asList())
        job = scope.launch {
            val changes = Channel<Unit>(Channel.CONFLATED)
            val searches = used.map { source ->
                source to launch {
                    val sections = findSafely(source, request)
                    found = found + (source to sections)
                    changes.trySend(Unit)
                }
            }
            withTimeoutOrNull(LOCAL_WAIT_MS) { searches.filter { it.first.isLocal }.map { it.second }.joinAll() }
            changes.tryReceive()
            show()
            isWaiting = false
            afterShown?.let { action ->
                afterShown = null
                action()
            }
            launch {
                searches.map { it.second }.joinAll()
                changes.close()
            }
            for (change in changes) {
                show()
                // Several may be ready soon after each other
                delay(TOGETHER_MS)
            }
        }
    }

    private suspend fun findSafely(source: SearchSource, request: SearchRequest): List<Section> = try {
        withContext(Dispatchers.IO) { source.find(request) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Contacts and files belong to other apps, and those can fail in many ways
        Log.w(TAG, "${source.javaClass.simpleName} failed", e)
        emptyList()
    }

    private fun createResults(query: String): List<AdapterItem> {
        var best: Result? = null
        val results = buildList {
            sources.flatMap { found[it].orEmpty() }.groupBy { it.place }.toSortedMap().forEach { (place, sections) ->
                val all = sections.flatMap { it.results }.distinctBy { it.key }
                if (all.isEmpty()) return@forEach
                val title = sections.firstNotNullOfOrNull { it.title }
                val shown = if (place in opened || title == null) all else sections.flatMap { it.results.take(it.shown) }.distinctBy { it.key }
                if (title != null) add(HeaderResult(place.name, launcher.getString(title), all.size - shown.size))
                addAll(shown)
                if (best == null && place.isMeant) best = shown.first()
            }
            if (isEmpty()) add(MessageResult(launcher.getString(R.string.search_nothing_found, query)))
            add(FooterResult(showsAllAppsButton = false))
        }
        return createItems(results, best)
    }

    /** Shows all results of a section that has more than fit. */
    fun open(section: String) {
        opened += Place.valueOf(section)
        show()
    }

    /** Runs [action] when the results of the last query are there. */
    fun whenShown(action: () -> Unit) {
        if (isWaiting) afterShown = action else action()
    }

    /** Shows what comes before anything is typed. Returns false if the user has turned all of it off. */
    fun showStart(callback: SearchCallback<AdapterItem>): Boolean {
        cancel(true)
        lastQuery = ""
        found = emptyMap()
        val start = StartPage(launcher, startTab)
        if (!start.isOn) return false
        val apps = getApps().asList()
        job = scope.launch {
            val results = withContext(Dispatchers.IO) { start.load(apps) }
            callback.onSearchResult("", ArrayList(createItems(results)))
        }
        return true
    }

    private fun createItems(results: List<Result>, best: Result? = null): List<AdapterItem> {
        val columns = launcher.deviceProfile.numShownAllAppsColumns
        return results.mapIndexed { i, result ->
            SearchItem(
                result = result,
                isFirstInGroup = !isInCard(result) || !isInCard(results.getOrNull(i - 1)),
                isLastInGroup = !isInCard(result) || !isInCard(results.getOrNull(i + 1)),
                isBest = result === best,
                isAtTop = if (i == 0) result !is HeaderResult else i < columns && results.take(i + 1).all { it is AppResult },
            )
        }
    }

    private fun isInCard(result: Result?) = result is RowResult || result is ShortcutResult

    override fun cancel(interruptActiveRequests: Boolean) {
        job?.cancel()
        isWaiting = false
        // The keyboard may send the same text again after Enter, and then Enter still counts
        if (interruptActiveRequests) afterShown = null
    }

    override fun destroy() = cancel(true)

    private companion object {
        const val TAG = "SearchEngine"

        /** Long enough for what is on the phone, but too short to notice. */
        const val LOCAL_WAIT_MS = 80L
        const val TOGETHER_MS = 60L
    }
}
