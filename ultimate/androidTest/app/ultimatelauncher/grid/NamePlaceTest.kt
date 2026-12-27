package app.ultimatelauncher.grid

import android.view.ContextThemeWrapper
import android.view.View
import android.widget.FrameLayout
import androidx.test.platform.app.InstrumentationRegistry
import app.ultimatelauncher.context
import com.android.launcher3.BubbleTextView
import com.android.launcher3.DeviceProfile
import com.android.launcher3.LauncherAppState
import com.android.launcher3.R
import com.android.launcher3.util.BaseContext
import com.android.launcher3.views.BaseDragLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The names of large folders were outside of their folder in 0.25.0. */
class NamePlaceTest {
    @Test
    fun theNameIsRightBelowTheFolder() = InstrumentationRegistry.getInstrumentation().runOnMainSync {
        val profile = LauncherAppState.getIDP(context).getDeviceProfile(context)
        val name = BubbleTextView(ContextThemeWrapper(Screen(profile), R.style.HomeScreenElementTheme))
        val folder = FrameLayout(context).apply { addView(name, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)) }
        // At the normal size, larger, sideways and back
        for ((place, top) in listOf(NamePlace.BELOW to 150, NamePlace.BELOW to 400, NamePlace.BESIDE to 150, NamePlace.BELOW to 150)) {
            NamePlace.move(name, place, profile, top)
            folder.measure(View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY))
            folder.layout(0, 0, 300, 600)
            assertEquals("$place", if (place == NamePlace.BELOW) top else 0, name.top)
            assertTrue("$place", name.bottom <= 600)
        }
    }
}

/** What an icon needs around it. */
private class Screen(private val profile: DeviceProfile) : BaseContext(context, R.style.AppTheme) {
    override fun getDeviceProfile() = profile

    override fun getDragLayer(): BaseDragLayer<*>? = null
}
