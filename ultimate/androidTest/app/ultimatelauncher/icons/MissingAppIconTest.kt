package app.ultimatelauncher.icons

import android.content.Intent
import android.os.Process
import app.ultimatelauncher.GONE_APP
import app.ultimatelauncher.SETTINGS_APP
import app.ultimatelauncher.context
import com.android.launcher3.LauncherAppState
import com.android.launcher3.icons.cache.CacheLookupFlag.Companion.DEFAULT_LOOKUP_FLAG
import com.android.launcher3.model.data.WorkspaceItemInfo
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** A restored app that isn't on this phone was an empty circle without a name until 0.25.0. */
class MissingAppIconTest {
    private val icons = LauncherAppState.getInstance(context).iconCache

    private fun createItem(app: android.content.ComponentName) = WorkspaceItemInfo().apply {
        user = Process.myUserHandle()
        intent = Intent(Intent.ACTION_MAIN).setComponent(app)
        title = "Name from the backup"
        status = WorkspaceItemInfo.FLAG_RESTORED_ICON or WorkspaceItemInfo.FLAG_RESTORE_STARTED
    }

    private fun WorkspaceItemInfo.load(isThemed: Boolean) = apply { MODEL_EXECUTOR.submit { icons.getTitleAndIcon(this, DEFAULT_LOOKUP_FLAG.withThemeIcon(isThemed)) }.get() }

    @Test
    fun itKeepsItsNameAndHasAPicture() {
        val item = createItem(GONE_APP).load(isThemed = false)
        assertEquals("Name from the backup", item.title)
        assertFalse(item.bitmap.isLowRes)
        assertTrue(item.newIcon(context, 0).isDisabled)
        // A themed icon doesn't exist either, so it stays the same one
        val picture = item.bitmap
        item.load(isThemed = true)
        assertEquals("Name from the backup", item.title)
        assertSame(picture, item.bitmap)
    }

    @Test
    fun anInstalledAppHasItsOwnName() {
        val item = createItem(SETTINGS_APP).load(isThemed = false)
        assertEquals("Settings", item.title)
        assertFalse(item.bitmap.isLowRes)
    }
}
