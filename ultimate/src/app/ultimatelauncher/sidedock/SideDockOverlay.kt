package app.ultimatelauncher.sidedock

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.graphics.Point
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.widget.FrameLayout
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.core.content.ContextCompat
import app.ultimatelauncher.apps.tryInApp
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.util.SafeCloseable
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * The dynamic panel in front of other apps. Android only lets a [service] for accessibility stay there without another
 * permission. It doesn't see what is on the screen.
 */
class SideDockOverlay(private val service: AccessibilityService) : SideDockHandle.Owner {

    private val s = UltimateSettings.get(service)
    private val windows = service.getSystemService(WindowManager::class.java)
    private val scope = MainScope()
    private val keyguard = service.getSystemService(KeyguardManager::class.java)
    private val isUnlocked = MutableStateFlow(!keyguard.isKeyguardLocked)
    private var unlockCheck: Job? = null
    private val listeners = mutableListOf<SafeCloseable>()

    private var handle: SideDockHandle? = null
    private var dock: DockWindow? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            unlockCheck?.cancel()
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> isUnlocked.value = false

                // The lock screen is still going away then, and Android calls the phone locked until that's done
                Intent.ACTION_USER_PRESENT -> isUnlocked.value = true

                // With a fingerprint, this can come after the other one
                Intent.ACTION_SCREEN_ON -> unlockCheck = scope.launch { waitForUnlock() }
            }
        }
    }

    private suspend fun waitForUnlock() {
        while (!isUnlocked.value) {
            if (keyguard.isKeyguardLocked) delay(UNLOCK_CHECK) else isUnlocked.value = true
        }
    }

    fun start() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(service, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        scope.launch {
            // The home screen has its own one. Nothing may open an app in front of the lock screen
            combine(s.sideDock.flow, s.sideDockEverywhere.flow, isHomeVisible, isUnlocked) { isOn, isEverywhere, isHome, isUnlocked ->
                isOn && isEverywhere && !isHome && isUnlocked
            }.distinctUntilChanged().collectLatest { if (it) keepHandle() else removeAll() }
        }
        if (!isUnlocked.value) unlockCheck = scope.launch { waitForUnlock() }
        listOf(s.sideDockEdge, s.sideDockPlace, s.sideDockHandleLength).forEach { listeners += it.onChange { moveHandle(s.sideDockEdge.value, s.sideDockPlace.value) } }
        listOf(s.sideDockHandle, s.sideDockHandleTransparency).forEach { listeners += it.onChange { handle?.invalidate() } }
    }

    fun stop() {
        scope.cancel()
        listeners.forEach(SafeCloseable::close)
        service.unregisterReceiver(screenReceiver)
        removeAll()
    }

    /** The screen was turned, or it has another size. */
    fun onScreenChanged() {
        dock?.remove()
        moveHandle(s.sideDockEdge.value, s.sideDockPlace.value)
    }

    // The strip at the edge

    /** Tries again if Android doesn't allow it at first. */
    private suspend fun keepHandle() {
        repeat(5) {
            addHandle()
            if (handle != null) return
            delay(1000)
        }
    }

    private fun addHandle() {
        if (handle != null) return
        val view = SideDockHandle(service, this)
        if (add(view, createHandleParams(s.sideDockEdge.value, s.sideDockPlace.value))) handle = view
        scope.launch { SideDockItem.loadAll(service) }
    }

    private fun removeAll() {
        dock?.remove()
        handle?.let(windows::removeViewImmediate)
        handle = null
    }

    override fun moveHandle(edge: SideDockEdge, place: Float) {
        val handle = handle ?: return
        handle.edge = edge
        windows.updateViewLayout(handle, createHandleParams(edge, place))
    }

    override fun findPlace(y: Float) = y / findScreenHeight()

    @SuppressLint("RtlHardcoded") // It's a side of the screen, not of a text
    private fun createHandleParams(edge: SideDockEdge, place: Float) = createParams(SideDockHandle.widthOf(service), SideDockHandle.heightOf(service)).apply {
        flags = flags or LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCH_MODAL
        gravity = Gravity.TOP or if (edge == SideDockEdge.LEFT) Gravity.LEFT else Gravity.RIGHT
        y = (place * findScreenHeight() - height / 2f).roundToInt()
    }

    private fun createParams(width: Int, height: Int) = LayoutParams(
        width,
        height,
        LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_LAYOUT_NO_LIMITS or LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply {
        title = service.getString(R.string.side_dock_label)
        if (Utilities.ATLEAST_R) {
            fitInsetsTypes = 0
            layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Utilities.ATLEAST_P) {
            layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun findScreenHeight(): Int {
        if (Utilities.ATLEAST_R) return windows.maximumWindowMetrics.bounds.height()
        @Suppress("DEPRECATION")
        return Point().also(windows.defaultDisplay::getRealSize).y
    }

    /** Android refuses it for a moment while it stops the service. */
    private fun add(view: View, params: LayoutParams): Boolean = try {
        windows.addView(view, params)
        true
    } catch (e: WindowManager.BadTokenException) {
        Log.w("SideDockOverlay", "Can't show the dock", e)
        false
    }

    // The dock

    override fun prepare(): SideDockPanel? {
        dock?.remove()
        val window = DockWindow()
        if (!add(window, createParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))) return null
        dock = window
        handle?.run { animate().alpha(0f).duration = SideDockHandle.FADE }
        return window.panel
    }

    private inner class DockWindow :
        FrameLayout(service),
        SideDockPanel.Owner {

        val panel = SideDockPanel(context, SideDockLook(context, isOnWallpaper = false), this)
        private var backCallback: OnBackInvokedCallback? = null

        init {
            addView(panel)
        }

        fun remove() {
            if (dock !== this) return
            dock = null
            handle?.animate()?.alpha(1f)
            windows.removeViewImmediate(this)
        }

        override fun onHidden() = remove()

        override fun open(item: SideDockItem, icon: View) {
            panel.hide()
            scope.launch { item.action.tryInApp(service) }
        }

        override fun openSettings() {
            panel.hide()
            service.startActivity(SideDock.createSettingsIntent(service).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        // Back and everything that opens another window close the dock

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            panel.requestFocus()
            if (!Utilities.ATLEAST_T) return
            val callback = OnBackInvokedCallback { panel.goBack() }
            backCallback = callback
            findOnBackInvokedDispatcher()?.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
        }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            if (Utilities.ATLEAST_T) backCallback?.let { findOnBackInvokedDispatcher()?.unregisterOnBackInvokedCallback(it) }
        }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
            if (event.action == KeyEvent.ACTION_UP) panel.goBack()
            return true
        }

        override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
            super.onWindowFocusChanged(hasWindowFocus)
            if (!hasWindowFocus) panel.hide()
        }
    }

    companion object {
        private const val UNLOCK_CHECK = 1000L

        /** Whether the home screen is there, or something that belongs to it. */
        val isHomeVisible = MutableStateFlow(false)
    }
}
