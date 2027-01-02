package app.ultimatelauncher.folder

import android.content.Context
import app.ultimatelauncher.modes.LayoutModes
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.widgets.stack.StackContents
import app.ultimatelauncher.widgets.stack.StackRotation
import app.ultimatelauncher.widgets.stack.WidgetStacks
import kotlinx.serialization.Serializable

/**
 * What is shown with an open folder. With more than one in [widgets], it's a stack.
 *
 * @property widgets see [com.android.launcher3.util.ComponentKey]. The numbers that Android gives them are in
 * [WidgetStacks], because they're others on each phone.
 * @property columns how large it is in cells of the home screen. With 0, it has its usual size.
 */
@Serializable
data class FolderCard(
    val widgets: List<String> = emptyList(),
    val rotation: String = StackRotation.OFF.name,
    val columns: Int = 0,
    val rows: Int = 0,
)

/** Remembers the widgets of folders by the id of the folder. The first tests of version 1.2.0 had two of them, that's why the settings have lists. */
object FolderCards {
    /** Folders use numbers that Android never gives to a widget. */
    fun getStackId(folderId: Int) = -(folderId * 2 + 1)

    fun isFolder(stackId: Int) = stackId < 0

    private fun getFolderId(stackId: Int) = (-stackId - 1) / 2

    /** Null if the folder has no widget. */
    fun get(context: Context, folderId: Int): FolderCard? {
        val s = UltimateSettings.get(context)
        // Until version 1.1.6, a folder couldn't have a stack
        return s.folderCards.value[folderId]?.find { it.widgets.isNotEmpty() } ?: s.folderWidgets[folderId]?.let { FolderCard(listOf(it.toString())) }
    }

    fun getOfStack(context: Context, stackId: Int): FolderCard = get(context, getFolderId(stackId)) ?: FolderCard()

    private fun change(context: Context, stackId: Int, change: (FolderCard) -> FolderCard) {
        val s = UltimateSettings.get(context)
        val folderId = getFolderId(stackId)
        val card = change(getOfStack(context, stackId))
        s.folderCards.set(if (card.widgets.isEmpty()) s.folderCards.value - folderId else s.folderCards.value + (folderId to listOf(card)))
        if (s.folderWidgets[folderId] != null) s.folderWidgets[folderId] = null
    }

    /** With 0, it has its usual size again. */
    fun setSize(context: Context, stackId: Int, columns: Int, rows: Int) = change(context, stackId) { it.copy(columns = columns, rows = rows) }

    /** Call this after each change of the stack. */
    internal fun save(context: Context, stackId: Int, names: List<String>, contents: StackContents) = change(context, stackId) {
        if (names.isEmpty()) FolderCard() else it.copy(widgets = names, rotation = contents.rotation.name)
    }

    /**
     * Gets the widgets ready to be shown, also after a backup was restored.
     *
     * @return the id of the stack, or null if there's nothing in it.
     */
    fun prepare(context: Context, folderId: Int): Int? {
        val card = get(context, folderId) ?: return null
        val stacks = WidgetStacks.forFolders(context)
        return getStackId(folderId).also { stacks.fit(it, card) }.takeIf(stacks::canShow)
    }

    /** Forgets the widgets of deleted folders, because a new folder can get the same id. */
    fun removeUnused(context: Context, folderIds: Set<Int>) {
        val s = UltimateSettings.get(context)
        val unused = s.folderCards.value.keys + s.folderWidgets.value.keys - folderIds
        if (unused.isEmpty()) return
        val stacks = WidgetStacks.forFolders(context)
        (unused - LayoutModes.getOtherFolderIds(context)).forEach { stacks.remove(getStackId(it)) }
    }
}
