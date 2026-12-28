package app.ultimatelauncher.search.views

import android.content.Context
import android.util.AttributeSet
import androidx.core.graphics.ColorUtils
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.drawer.findDrawerTextColor
import app.ultimatelauncher.util.TextCursor
import com.android.launcher3.ExtendedEditText
import com.android.launcher3.allapps.ActivityAllAppsContainerView

/** Where the user types what to search for. */
class SearchField(context: Context, attrs: AttributeSet?) : ExtendedEditText(context, attrs) {

    var panel: ActivityAllAppsContainerView<*>? = null

    /** True while the launcher removes the text, and not the user. */
    var isResetting = false
        private set

    init {
        val color = findDrawerTextColor(context) ?: LauncherColors.accent(context)
        TextCursor.setColor(this, color)
        highlightColor = ColorUtils.setAlphaComponent(color, 0x52)
    }

    override fun reset() {
        isResetting = true
        try {
            super.reset()
        } finally {
            isResetting = false
        }
    }

    override fun hideKeyboard() {
        super.hideKeyboard()
        // Without this the focus would come back here, because this is the first view that can have it
        val panel = panel ?: return
        (panel.activeRecyclerView ?: panel).requestFocus()
    }
}
