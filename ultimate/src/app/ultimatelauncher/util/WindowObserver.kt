package app.ultimatelauncher.util

import android.view.View
import android.view.ViewTreeObserver

/**
 * Listens to the window with [add] when this view gets into it, and stops with [remove] when it leaves.
 *
 * Android gives the window of a screen that starts again to the new one, together with everything that listens to it. A
 * listener that stays there keeps the whole old screen in memory, and goes on working for it.
 */
fun View.observeWindow(add: ViewTreeObserver.() -> Unit, remove: ViewTreeObserver.() -> Unit) {
    val listener = object : View.OnAttachStateChangeListener {
        private var observer: ViewTreeObserver? = null

        override fun onViewAttachedToWindow(v: View) {
            observer = v.viewTreeObserver.apply(add)
        }

        override fun onViewDetachedFromWindow(v: View) {
            observer?.takeIf { it.isAlive }?.remove()
            observer = null
        }
    }
    addOnAttachStateChangeListener(listener)
    if (isAttachedToWindow) listener.onViewAttachedToWindow(this)
}
