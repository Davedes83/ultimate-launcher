package app.ultimatelauncher.recents

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Space
import app.ultimatelauncher.fonts.Fonts
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.quickstep.TaskOverlayFactory
import com.android.quickstep.views.OverviewActionsView

/** The row of buttons under the recent apps, with those the user wants, in their order. */
class RecentsButtons(context: Context, attributes: AttributeSet?) : OverviewActionsView<RecentsButtons.Callbacks>(context, attributes) {
    interface Callbacks : TaskOverlayFactory.OverlayUICallbacks {
        fun share()
        fun openLens()
        fun switchKeep()
    }

    private val settings = UltimateSettings.get(context)
    private val views = mutableMapOf<RecentsButton, Button>()
    private var clearAll: OnClickListener? = null

    override fun onFinishInflate() {
        super.onFinishInflate()
        Fonts.apply(findViewById<Button>(R.id.action_save_app_pair), null)
        for (button in RecentsButton.entries) {
            views[button] = createView(button)
            button.getSetting(settings).onChange(this, ::fill)
        }
        settings.recentActionOrder.onChange(this, ::fill)
        fill()
    }

    /** The one for screenshots comes from the layout, because Android's part of this view needs it. */
    private fun createView(button: RecentsButton): Button {
        val view = if (button == RecentsButton.SCREENSHOT) findViewById(R.id.action_screenshot) else Button(context)
        Fonts.apply(view, null)
        view.show(button.label, button.symbol)
        when (button) {
            RecentsButton.SCREENSHOT -> Unit
            RecentsButton.SHARE -> view.setOnClickListener { mCallbacks?.share() }
            RecentsButton.LENS -> view.setOnClickListener { mCallbacks?.openLens() }
            RecentsButton.KEEP -> view.setOnClickListener { mCallbacks?.switchKeep() }
            RecentsButton.CLEAR_ALL -> view.setOnClickListener { clearAll?.onClick(it) }
        }
        return view
    }

    private fun Button.show(label: Int, symbol: Int) {
        setText(label)
        setCompoundDrawablesRelativeWithIntrinsicBounds(symbol, 0, 0, 0)
    }

    private fun fill() {
        mActionButtons.removeAllViews()
        mActionButtons.addView(createSpace())
        for (button in RecentsButton.list(context, settings.recentActionOrder.value)) {
            if (!button.getSetting(settings).value) continue
            mActionButtons.addView(views[button], LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            mActionButtons.addView(createSpace())
        }
    }

    private fun createSpace(): View = Space(context).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) }

    /** Whether the app in the middle [stays][KeptTasks] when all are cleared. */
    fun showKept(isKept: Boolean) {
        views[RecentsButton.KEEP]?.show(if (isKept) R.string.action_unlock else R.string.action_lock, if (isKept) R.drawable.ic_unlocked_recents else R.drawable.ic_locked_recents)
    }

    override fun setClearAllClickListener(listener: OnClickListener?) {
        clearAll = listener
    }
}
