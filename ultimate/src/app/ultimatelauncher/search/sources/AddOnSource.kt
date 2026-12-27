package app.ultimatelauncher.search.sources

import app.ultimatelauncher.addon.AddOns
import app.ultimatelauncher.search.Place
import app.ultimatelauncher.search.ResultAction
import app.ultimatelauncher.search.ResultIcon
import app.ultimatelauncher.search.RowResult
import app.ultimatelauncher.search.SearchRequest
import app.ultimatelauncher.search.SearchSource
import app.ultimatelauncher.search.Section
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** The results of the add-ons that the user turned on. */
class AddOnSource : SearchSource {
    override val isLocal get() = false

    override fun isOn(settings: UltimateSettings) = settings.enabledAddOns.value.isNotEmpty()

    override suspend fun find(request: SearchRequest): List<Section> {
        val addOns = AddOns.getInstance(request.launcher)
        val enabled = addOns.getAll().filter(addOns::isEnabled)
        if (enabled.isEmpty()) return emptyList()
        delay(TYPING_MS)
        val results = coroutineScope {
            enabled.map { async { withTimeoutOrNull(TIMEOUT) { addOns.search(it, request.query) }.orEmpty() } }.awaitAll()
        }.flatten()
        return listOf(Section(Place.ADD_ONS, results.mapIndexed(::createRow), R.string.add_ons_label))
    }

    private fun createRow(index: Int, result: AddOns.Result): RowResult {
        val packageName = result.addOn.packageName
        val key = "$packageName:$index:${result.title}"
        return RowResult(
            key = "add_on:$key",
            title = result.title,
            // Says which app it's from
            subtitle = listOfNotNull(result.addOn.label, result.subtitle).joinToString(" · "),
            icon = result.icon?.let { ResultIcon.Other(it, key) } ?: ResultIcon.Package(packageName),
            action = ResultAction.OpenPending(result.intent),
        )
    }

    private companion object {
        /** Don't ask for each letter while the user is still typing. */
        const val TYPING_MS = 200L
        val TIMEOUT = 4.seconds
    }
}
