package app.ultimatelauncher.search.views

import android.content.Context
import android.util.AttributeSet
import com.android.launcher3.R
import com.android.launcher3.allapps.SearchRecyclerView

/** The list of results. It keeps some more distance to the edges than the list of apps. */
class ResultList(context: Context, attrs: AttributeSet?) : SearchRecyclerView(context, attrs) {

    override fun setPadding(left: Int, top: Int, right: Int, bottom: Int) {
        val extra = resources.getDimensionPixelSize(R.dimen.search_list_padding)
        super.setPadding(left + extra, top, right + extra, bottom)
    }
}
