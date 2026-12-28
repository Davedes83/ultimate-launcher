package app.ultimatelauncher.sheets

import android.annotation.SuppressLint
import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.theme.UltimateTheme
import app.ultimatelauncher.theme.isThemeDark
import app.ultimatelauncher.wallpaper.BarSymbols
import com.android.launcher3.Launcher
import com.android.launcher3.util.SystemUiController
import com.android.launcher3.views.AbstractSlideInView
import com.android.launcher3.views.BaseDragLayer
import kotlin.math.roundToInt

/** Slides in from the bottom of the home screen. Dragging it down or a tap next to it closes it. */
@SuppressLint("ViewConstructor")
class HomeSheet private constructor(private val launcher: Launcher, content: @Composable HomeSheet.() -> Unit) : AbstractSlideInView<Launcher>(launcher, null, 0) {
    private val scroll = ScrollState(0)
    private val handleHeight = (HANDLE_HEIGHT.value * resources.displayMetrics.density).roundToInt()

    init {
        layoutParams = BaseDragLayer.LayoutParams(MATCH_PARENT, MATCH_PARENT).apply { ignoreInsets = true }
        gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        mContent = ComposeView(launcher).apply { setContent { UltimateTheme { Frame { content() } } } }
        addView(mContent, LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
    }

    fun close() = close(true)

    private fun open() {
        attachToContainer()
        mIsOpen = true
        setUpDefaultOpenAnimation().start()
    }

    @Composable
    private fun Frame(content: @Composable ColumnScope.() -> Unit) {
        val isDark = isThemeDark()
        LaunchedEffect(isDark) { colorBars(isDark) }
        // Something of the home screen stays visible, so that one sees where one is
        val mostHeight = with(LocalDensity.current) { launcher.deviceProfile.run { deviceProperties.availableHeightPx * MOST_OF_SCREEN + insets.bottom }.toDp() }
        Surface(Modifier.widthIn(max = 640.dp).fillMaxWidth(), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
            Column(Modifier.heightIn(max = mostHeight).windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))) {
                Box(Modifier.fillMaxWidth().padding(vertical = (HANDLE_HEIGHT - 4.dp) / 2), Alignment.Center) {
                    Box(Modifier.size(width = 36.dp, height = 4.dp).background(MaterialTheme.colorScheme.outlineVariant, CircleShape))
                }
                Column(Modifier.verticalScroll(scroll).padding(bottom = 16.dp), content = content)
            }
        }
    }

    /** The sheet covers the bar at the bottom of the screen, and what is above it gets darker. */
    private fun colorBars(isDark: Boolean) {
        val navigation = if (isDark) SystemUiController.FLAG_DARK_NAV else SystemUiController.FLAG_LIGHT_NAV
        launcher.systemUiController?.updateUiState(SystemUiController.UI_STATE_WIDGET_BOTTOM_SHEET, navigation or BarSymbols(launcher).findStatusFlagUnder(getScrimColor(launcher)))
    }

    override fun getScrimColor(context: Context) = LauncherColors.sheetScrim(context)

    override fun isOfType(type: Int) = type and TYPE_COMPOSE_VIEW != 0

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        // The height is only known now, and it can change
        setTranslationShift(mTranslationShift)
    }

    /** What is further down can only be dragged back with the content, not with the whole sheet. */
    override fun onControllerInterceptTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            val isOnHandle = event.y < height - mContent.height + handleHeight
            mNoIntercept = scroll.value > 0 && isEventOverContent(event) && !isOnHandle
        }
        return super.onControllerInterceptTouchEvent(event)
    }

    override fun handleClose(animate: Boolean) {
        // Otherwise the search bar of the app drawer gets the focus
        clearFocus()
        launcher.hideKeyboard()
        handleClose(animate, CLOSE_DURATION_MS)
    }

    override fun onCloseComplete() {
        super.onCloseComplete()
        launcher.systemUiController?.updateUiState(SystemUiController.UI_STATE_WIDGET_BOTTOM_SHEET, 0)
    }

    companion object {
        private const val CLOSE_DURATION_MS = 200L
        private const val MOST_OF_SCREEN = 0.92f
        private val HANDLE_HEIGHT = 28.dp

        fun show(launcher: Launcher, content: @Composable HomeSheet.() -> Unit) {
            closeAllOpenViews(launcher)
            HomeSheet(launcher, content).open()
        }
    }
}
