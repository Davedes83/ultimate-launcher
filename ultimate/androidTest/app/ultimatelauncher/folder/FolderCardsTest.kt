package app.ultimatelauncher.folder

import android.os.Process
import androidx.test.platform.app.InstrumentationRegistry
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.widgets.stack.StackRotation
import app.ultimatelauncher.widgets.stack.WidgetStacks
import com.android.launcher3.util.ComponentKey
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderCardsTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val settings = UltimateSettings.get(context)
    private val stacks = WidgetStacks.forFolders(context)

    /** No app has these. */
    private val first = "a.b/a.b.First#0"
    private val second = "a.b/a.b.Second#0"

    private fun stack(folder: Int) = FolderCards.getStackId(folder)

    @After
    fun forget() = listOf(FOLDER, OTHER).forEach { stacks.remove(stack(it)) }

    @Test
    fun numbersAreNeverTheSame() {
        val ids = (1..50).map(::stack)
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.all(FolderCards::isFolder))
    }

    @Test
    fun theWidgetOfOlderVersionsStays() {
        val widget = ComponentKey(requireNotNull(android.content.ComponentName.unflattenFromString("a.b/.Widget")), Process.myUserHandle())
        settings.folderWidgets[FOLDER] = widget
        assertEquals(FolderCard(listOf(widget.toString())), FolderCards.get(context, FOLDER))
        FolderCards.setSize(context, stack(FOLDER), 3, 2)
        assertEquals(FolderCard(listOf(widget.toString()), columns = 3, rows = 2), FolderCards.get(context, FOLDER))
        assertNull(settings.folderWidgets[FOLDER])
    }

    @Test
    fun aFolderWithoutWidgetsIsForgotten() {
        stacks.update(stack(FOLDER)) { it.copy(missing = listOf(first, second), rotation = StackRotation.TIMER) }
        assertEquals(FolderCard(listOf(first, second), "TIMER"), FolderCards.get(context, FOLDER))
        stacks.remove(stack(FOLDER))
        assertNull(FolderCards.get(context, FOLDER))
        assertFalse(FOLDER in settings.folderCards.value)
    }

    @Test
    fun onlyTheFirstOfTwoPlacesStays() {
        settings.folderCards.set(settings.folderCards.value + (FOLDER to listOf(FolderCard(listOf(first)), FolderCard(listOf(second)))))
        assertEquals(FolderCard(listOf(first)), FolderCards.get(context, FOLDER))
    }

    @Test
    fun aRestoredFolderFillsItsStack() {
        settings.folderCards.set(settings.folderCards.value + (FOLDER to listOf(FolderCard(listOf(first, second, first), "ON_RETURN"))))
        // There's nothing to show, because these apps don't exist
        assertNull(FolderCards.prepare(context, FOLDER))
        val contents = stacks[stack(FOLDER)].value
        assertEquals(listOf(first, second, first), contents.missing)
        assertEquals(StackRotation.ON_RETURN, contents.rotation)
    }

    @Test
    fun deletedFoldersAreForgotten() {
        listOf(FOLDER, OTHER).forEach { folder -> stacks.update(stack(folder)) { it.copy(missing = listOf(first)) } }
        FolderCards.removeUnused(context, settings.folderCards.value.keys - FOLDER)
        assertNull(FolderCards.get(context, FOLDER))
        assertNotNull(FolderCards.get(context, OTHER))
    }

    companion object {
        private const val FOLDER = 90_001
        private const val OTHER = 90_002
    }
}
