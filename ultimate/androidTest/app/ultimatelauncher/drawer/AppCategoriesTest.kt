package app.ultimatelauncher.drawer

import android.content.ComponentName
import android.os.Process
import androidx.test.platform.app.InstrumentationRegistry
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.util.ComponentKey
import org.junit.Assert.assertEquals
import org.junit.Test

class AppCategoriesTest {
    /** Otherwise a game that was installed again would still have the time of its first installation. */
    @Test
    fun aRemovedAppIsForgotten() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val categories = AppCategories.INSTANCE.get(context)
        val name = "com.example.chess.game"
        val key = ComponentKey(ComponentName(name, "$name.Main"), Process.myUserHandle())
        categories.load(listOf(AppCategories.App(name, "Chess game", Process.myUserHandle())))
        val found = categories.getAutomatic(key)
        categories.prepare(emptyList<AppInfo>())
        assertEquals(AppCategory.GAMES, found)
        assertEquals(AppCategory.OTHER, categories.getAutomatic(key))
    }
}
