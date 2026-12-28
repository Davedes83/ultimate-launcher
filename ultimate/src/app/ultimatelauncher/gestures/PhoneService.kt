package app.ultimatelauncher.gestures

import android.accessibilityservice.AccessibilityService
import android.content.res.Configuration
import android.view.accessibility.AccessibilityEvent
import app.ultimatelauncher.sidedock.SideDockOverlay

/**
 * Does things that Android only lets an accessibility service do, for example taking a screenshot or showing the dynamic
 * panel in other apps. It doesn't get to know what happens on the screen.
 */
open class PhoneService : AccessibilityService() {
    private var panel: SideDockOverlay? = null

    override fun onServiceConnected() {
        running = this
        panel?.stop()
        panel = SideDockOverlay(this).also { it.start() }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        panel?.onScreenChanged()
    }

    override fun onDestroy() {
        if (running === this) running = null
        panel?.stop()
        panel = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) = Unit

    override fun onInterrupt() = Unit

    companion object {
        /** Null until the user allows it in the settings of Android. */
        internal var running: PhoneService? = null
            private set
    }
}
