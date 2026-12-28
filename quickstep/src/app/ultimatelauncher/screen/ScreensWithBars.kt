package app.ultimatelauncher.screen

import android.content.res.Configuration
import android.graphics.Rect
import android.view.IDisplayWindowListener
import android.view.IWindowManager
import androidx.annotation.Keep
import com.android.app.displaylib.DisplayRepository
import com.android.app.displaylib.DisplaysWithDecorationsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn

/**
 * The numbers of all screens where Android shows its bars. The class of Android for this doesn't know everything that
 * Android 17 tells it, which would crash the launcher, for example when the user records the screen.
 */
class ScreensWithBars(windows: IWindowManager, scope: CoroutineScope, screens: DisplayRepository) : DisplaysWithDecorationsRepository {
    private val first = screens.displayIds.value.filter(windows::shouldShowSystemDecors).toSet()

    private val changes = callbackFlow {
        val listener = Listener(this)
        windows.registerDisplayWindowListener(listener)
        awaitClose { windows.unregisterDisplayWindowListener(listener) }
    }

    override val displayIdsWithSystemDecorations: StateFlow<Set<Int>> = merge(changes, screens.displayRemovalEvent.map { Change(it, hasBars = false) })
        .runningFold(first) { all, change -> if (change.hasBars) all + change.screen else all - change.screen }
        .stateIn(scope, SharingStarted.WhileSubscribed(), first)

    private class Change(val screen: Int, val hasBars: Boolean)

    private class Listener(private val changes: SendChannel<Change>) : IDisplayWindowListener.Stub() {
        override fun onDisplayAddSystemDecorations(displayId: Int) {
            changes.trySend(Change(displayId, hasBars = true))
        }

        override fun onDisplayRemoveSystemDecorations(displayId: Int) {
            changes.trySend(Change(displayId, hasBars = false))
        }

        override fun onDesktopModeEligibleChanged(displayId: Int) = Unit

        override fun onDisplayAdded(displayId: Int) = Unit

        override fun onDisplayConfigurationChanged(displayId: Int, configuration: Configuration?) = Unit

        override fun onDisplayRemoved(displayId: Int) = Unit

        override fun onFixedRotationStarted(displayId: Int, rotation: Int) = Unit

        override fun onFixedRotationFinished(displayId: Int) = Unit

        override fun onKeepClearAreasChanged(displayId: Int, restricted: MutableList<Rect>?, unrestricted: MutableList<Rect>?) = Unit

        /** New in Android 17, so it can't override anything yet. */
        @Keep
        fun onDisplayAnimationsDisabledChanged(displayId: Int, disabled: Boolean) = Unit
    }
}
