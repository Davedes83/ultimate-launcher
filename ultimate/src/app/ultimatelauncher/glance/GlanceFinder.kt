package app.ultimatelauncher.glance

import android.view.View
import android.view.ViewGroup
import androidx.core.view.children
import androidx.core.view.descendants
import app.ultimatelauncher.glance.view.GlanceView
import com.android.launcher3.CellLayout
import com.android.launcher3.Utilities

object GlanceFinder {
    /**
     * Returns At a Glance if it's at this place on the [page], in the first row or as a widget. The place is the one in [parent].
     * Its [View.canScrollHorizontally] says if a swipe is for it, or for the home screen.
     */
    @JvmStatic
    fun find(page: CellLayout, parent: View, x: Float, y: Float): View? {
        val container = page.shortcutsAndWidgets ?: return null
        val place = floatArrayOf(x, y)
        Utilities.mapCoordInSelfToDescendant(container, parent, place)
        val touched = container.children.lastOrNull { place[0] >= it.left && place[0] < it.right && place[1] >= it.top && place[1] < it.bottom } ?: return null
        return (sequenceOf(touched) + (touched as? ViewGroup)?.descendants.orEmpty()).firstOrNull { it is GlanceView || it is SmartspacerRow }
    }
}
