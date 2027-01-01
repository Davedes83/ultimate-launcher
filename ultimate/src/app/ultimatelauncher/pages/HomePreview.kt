package app.ultimatelauncher.pages

import android.annotation.SuppressLint
import android.content.Context
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.LauncherAppState
import com.android.launcher3.R
import com.android.launcher3.preview.LauncherPreviewRenderer
import com.android.launcher3.util.Executors.MAIN_EXECUTOR
import com.android.launcher3.util.RunnableList
import com.android.launcher3.util.Themes
import com.google.android.material.progressindicator.CircularProgressIndicator
import kotlin.math.min

/**
 * The main page of the home screen as it would be with a [profile], made as large as there's room for it.
 *
 * @param hasExampleGlance shows fixed texts in At a Glance.
 * @param app is needed if [context] isn't one that belongs to a screen.
 */
@SuppressLint("ViewConstructor")
class HomePreview(
    context: Context,
    private val profile: InvariantDeviceProfile,
    hasExampleGlance: Boolean = false,
    app: Context = context.applicationContext,
) : FrameLayout(context) {
    private val onReady = RunnableList()
    private val renderer: LauncherPreviewRenderer
    private var page: View? = null
    private var isOver = false

    init {
        val waiting = CircularProgressIndicator(context).apply {
            val theme = ContextThemeWrapper(context, Themes.getActivityThemeRes(context))
            isIndeterminate = true
            setIndicatorColor(Themes.getAttrColor(theme, R.attr.workspaceTextColor))
            // Usually there's nothing to wait for
            alpha = 0f
            animate().alpha(1f).setStartDelay(150).setDuration(300)
        }
        addView(waiting, LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))
        renderer = LauncherPreviewRenderer(
            context,
            LauncherPreviewRenderer.MAIN_PAGE,
            null,
            LauncherAppState.getInstance(app).model,
            Themes.getActivityThemeRes(context),
            profile,
            if (hasExampleGlance) R.layout.glance_placeholder else 0,
        )
        renderer.initialRender.thenAcceptAsync({ if (!isOver) show(it) }, MAIN_EXECUTOR)
    }

    /** Also if the page couldn't be loaded. */
    fun doWhenReady(block: Runnable) = onReady.add(block)

    fun close() {
        isOver = true
        removeAllViews()
        // It only does this itself if it was in a window. Until then, it gets all changes of the home screen
        renderer.onViewDestroyed()
    }

    private fun show(view: View?) {
        removeAllViews()
        page = view
        if (view != null) {
            view.pivotX = if (layoutDirection == LAYOUT_DIRECTION_RTL) view.measuredWidth.toFloat() else 0f
            view.pivotY = 0f
            addView(view, LayoutParams(view.measuredWidth, view.measuredHeight))
            fit(view)
        }
        onReady.executeAllAndDestroy()
    }

    override fun onMeasure(width: Int, height: Int) {
        super.onMeasure(width, height)
        page?.let(::fit)
    }

    private fun fit(view: View) {
        if (view.measuredWidth == 0 || view.measuredHeight == 0) return
        val scale = min(measuredWidth.toFloat() / view.measuredWidth, measuredHeight.toFloat() / view.measuredHeight)
        view.scaleX = scale
        view.scaleY = scale
    }
}
