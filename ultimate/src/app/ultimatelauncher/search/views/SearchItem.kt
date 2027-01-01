package app.ultimatelauncher.search.views

import app.ultimatelauncher.search.AppResult
import app.ultimatelauncher.search.FooterResult
import app.ultimatelauncher.search.HeaderResult
import app.ultimatelauncher.search.MessageResult
import app.ultimatelauncher.search.Result
import app.ultimatelauncher.search.RowResult
import app.ultimatelauncher.search.ShortcutResult
import app.ultimatelauncher.search.TabsResult
import com.android.launcher3.allapps.BaseAllAppsAdapter
import com.android.launcher3.allapps.BaseAllAppsAdapter.AdapterItem
import java.util.Objects

/** One entry in the list of results. Rows below each other look like one card. */
class SearchItem(
    val result: Result,
    val isFirstInGroup: Boolean,
    val isLastInGroup: Boolean,
    /** Enter opens this one. */
    val isBest: Boolean,
    /** It's in the first row, and has no heading above it. */
    val isAtTop: Boolean = false,
) : AdapterItem(getType(result)) {

    val title: CharSequence?
        get() = when (result) {
            is AppResult -> result.app.title
            is ShortcutResult -> result.shortcut.shortLabel
            is RowResult -> result.title
            else -> null
        }

    override fun isSameAs(other: AdapterItem) = other is SearchItem && other.result.key == result.key

    override fun isContentSame(other: AdapterItem) = this == other

    override fun equals(other: Any?) = other is SearchItem &&
        other.result == result &&
        other.isFirstInGroup == isFirstInGroup &&
        other.isLastInGroup == isLastInGroup &&
        other.isBest == isBest &&
        other.isAtTop == isAtTop

    override fun hashCode() = Objects.hash(result, isFirstInGroup, isLastInGroup, isBest, isAtTop)

    companion object {
        /** The list of apps counts everything with this bit as an icon, with several of them next to each other. */
        const val TYPE_APP = (1 shl 11) or BaseAllAppsAdapter.VIEW_TYPE_ICON
        const val TYPE_SHORTCUT = 1 shl 12
        const val TYPE_ROW = 1 shl 13
        const val TYPE_HEADER = 1 shl 14
        const val TYPE_FOOTER = 1 shl 15
        const val TYPE_MESSAGE = 1 shl 16
        const val TYPE_TABS = 1 shl 17

        private fun getType(result: Result) = when (result) {
            is AppResult -> TYPE_APP
            is ShortcutResult -> TYPE_SHORTCUT
            is RowResult -> TYPE_ROW
            is HeaderResult -> TYPE_HEADER
            is FooterResult -> TYPE_FOOTER
            is MessageResult -> TYPE_MESSAGE
            is TabsResult -> TYPE_TABS
        }
    }
}
