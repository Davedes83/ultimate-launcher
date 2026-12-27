package app.ultimatelauncher.backup

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.os.Process
import android.os.UserHandle
import android.util.Log
import androidx.core.database.getStringOrNull
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.model.data.LauncherAppWidgetInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import com.android.launcher3.pm.UserCache
import com.android.launcher3.shortcuts.ShortcutKey
import com.android.launcher3.shortcuts.ShortcutRequest
import com.android.launcher3.util.ApplicationInfoWrapper
import java.io.File
import java.io.IOException
import java.net.URISyntaxException

/**
 * What is in a layout.
 *
 * @property missingApps are the names of the ones that aren't on this phone.
 */
data class LayoutSummary(val pages: Int, val apps: Int, val folders: Int, val widgets: Int, val missingApps: List<String>)

/**
 * Makes a saved layout fit to this phone, before the launcher opens it. The layout can come from another phone, or
 * from a time when other apps and widgets were on this one.
 *
 * @param keepsMissingApps leaves a gray icon for each app that isn't on this phone, which offers to install it.
 */
internal class LayoutPreparer(private val context: Context, private val keepsMissingApps: Boolean) {

    private val launcherApps = context.getSystemService(LauncherApps::class.java)

    /** The profiles of this phone, by the number that layouts have for them. */
    private val users: Map<Long, UserHandle> = UserCache.INSTANCE.get(context).let { cache ->
        cache.userProfiles.associateBy { cache.getSerialNumberForUser(it) }
    }
    private val ownSerial = users.entries.first { it.value == Process.myUserHandle() }.key

    private val installed = mutableMapOf<Pair<String, UserHandle>, Boolean>()
    private val usedShortcuts = mutableMapOf<Pair<String, UserHandle>, MutableSet<String>>()

    /** The numbers of widgets that are still on this phone, with their settings. */
    val keptWidgets = mutableSetOf<Int>()

    /** Counts what is in the layout, without a change. */
    fun summarize(file: File): LayoutSummary = LayoutFile.open(file).use { db ->
        val mainSerial = findMainSerial(db, Favorites.TABLE_NAME)
        val counts = mutableMapOf<Int, Int>()
        val pages = mutableSetOf<Int>()
        val missing = mutableMapOf<String, String>()
        db.forEachItem(Favorites.TABLE_NAME) { item ->
            counts.merge(item.type, 1, Int::plus)
            if (item.container == Favorites.CONTAINER_DESKTOP) pages += item.screen
            val user = findUser(item.profile, mainSerial) ?: Process.myUserHandle()
            if (item.app != null && !isInstalled(item.app, user)) {
                // Only an icon has the name of the app, a shortcut has one of its own
                val name = item.title?.takeIf { item.type == Favorites.ITEM_TYPE_APPLICATION && it.isNotBlank() }
                if (name != null) missing[item.app] = name else missing.putIfAbsent(item.app, item.app)
            }
        }
        fun count(vararg types: Int) = types.sumOf { counts[it] ?: 0 }
        LayoutSummary(
            pages = pages.size,
            apps = count(Favorites.ITEM_TYPE_APPLICATION, Favorites.ITEM_TYPE_SHORTCUT, Favorites.ITEM_TYPE_DEEP_SHORTCUT),
            folders = count(Favorites.ITEM_TYPE_FOLDER),
            widgets = count(Favorites.ITEM_TYPE_APPWIDGET, Favorites.ITEM_TYPE_CUSTOM_APPWIDGET),
            missingApps = missing.values.sortedWith(String.CASE_INSENSITIVE_ORDER),
        )
    }

    /** Changes the layout in a [file], or the ones of all modes in it. Returns false if it has none. */
    fun prepare(file: File): Boolean {
        val hasLayout = LayoutFile.changeAll(file, ::prepare)
        pinShortcuts()
        return hasLayout
    }

    private fun prepare(db: SQLiteDatabase, table: String) {
        val mainSerial = findMainSerial(db, table)
        db.forEachItem(table) { item ->
            val user = findUser(item.profile, mainSerial)
            val change = if (user == null) null else prepare(item, user)
            if (change == null) {
                db.delete(table, "${Favorites._ID} = ${item.id}", null)
            } else {
                change.put(Favorites.PROFILE_ID, users.entries.first { it.value == user }.key)
                db.update(table, change, "${Favorites._ID} = ${item.id}", null)
            }
        }
    }

    /** Returns what has to change, or null if the item can't be on this phone. */
    private fun prepare(item: Item, user: UserHandle): ContentValues? {
        val isMissing = item.app != null && !isInstalled(item.app, user)
        if (isMissing && !keepsMissingApps) return null
        val state = when {
            item.type == Favorites.ITEM_TYPE_APPWIDGET -> getWidgetState(item, isMissing)
            isMissing -> WorkspaceItemInfo.FLAG_RESTORED_ICON or WorkspaceItemInfo.FLAG_RESTORE_STARTED
            else -> 0
        }
        if (item.shortcut != null && item.app != null && !isMissing) usedShortcuts.getOrPut(item.app to user) { mutableSetOf() } += item.shortcut
        return ContentValues().apply {
            put(Favorites.RESTORED, state)
            // The app has it, see SavedIcons
            if (item.type == Favorites.ITEM_TYPE_APPLICATION && !isMissing) putNull(Favorites.ICON)
        }
    }

    private fun getWidgetState(item: Item, isMissing: Boolean): Int {
        // The launcher's own ones have a fixed number
        if (item.widgetId <= LauncherAppWidgetInfo.CUSTOM_WIDGET_ID) return LauncherAppWidgetInfo.RESTORE_COMPLETED
        if (SavedWidgets.isAdded(context, item.widgetId, item.provider.orEmpty())) {
            keptWidgets += item.widgetId
            return LauncherAppWidgetInfo.RESTORE_COMPLETED
        }
        val state = LauncherAppWidgetInfo.FLAG_ID_NOT_VALID or LauncherAppWidgetInfo.FLAG_PROVIDER_NOT_READY or LauncherAppWidgetInfo.FLAG_UI_NOT_READY
        return if (isMissing) state or LauncherAppWidgetInfo.FLAG_RESTORE_STARTED else state
    }

    // Users and apps

    /** The user that the launcher belonged to is the default in the table. */
    private fun findMainSerial(db: SQLiteDatabase, table: String): Long = db.rawQuery("PRAGMA table_info($table)", null).use { cursor ->
        while (cursor.moveToNext()) {
            if (cursor.getString(cursor.getColumnIndexOrThrow("name")) != Favorites.PROFILE_ID) continue
            return cursor.getStringOrNull(cursor.getColumnIndexOrThrow("dflt_value"))?.toLongOrNull() ?: ownSerial
        }
        throw IOException("$table isn't a layout")
    }

    /** Returns null for a profile that isn't on this phone, for example one for work. */
    private fun findUser(serial: Long, mainSerial: Long): UserHandle? = if (serial == mainSerial) Process.myUserHandle() else users[serial]

    /** An app that Android has archived counts, because it comes back with a tap. */
    private fun isInstalled(app: String, user: UserHandle) = installed.getOrPut(app to user) { ApplicationInfoWrapper(context, app, user).getInfo() != null }

    /** Android only shows the shortcuts of apps, for example one contact, to a launcher that has pinned them. */
    private fun pinShortcuts() = usedShortcuts.forEach { (key, ids) ->
        val (app, user) = key
        try {
            val pinned = ShortcutRequest(context, user).forPackage(app).query(ShortcutRequest.PINNED).map { it.id }
            if (!pinned.containsAll(ids)) launcherApps.pinShortcuts(app, (pinned + ids).distinct(), user)
        } catch (e: SecurityException) {
            Log.w(TAG, "Can't pin the shortcuts of $app", e)
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Can't pin the shortcuts of $app", e)
        }
    }

    // Reading the table

    private class Item(
        val id: Int,
        val type: Int,
        val container: Int,
        val screen: Int,
        val profile: Long,
        val widgetId: Int,
        val provider: String?,
        /** The package that this belongs to, or null if it doesn't need one. */
        val app: String?,
        val shortcut: String?,
        val title: String?,
    )

    private inline fun SQLiteDatabase.forEachItem(table: String, action: (Item) -> Unit) {
        val items = query(table, COLUMNS, null, null, null, null, null).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.readItem()) }
        }
        items.forEach(action)
    }

    private fun Cursor.readItem(): Item {
        val type = getInt(1)
        val provider = getStringOrNull(6)
        val intent = getStringOrNull(7)?.let(::parseIntent)
        val app = when (type) {
            Favorites.ITEM_TYPE_APPLICATION, Favorites.ITEM_TYPE_DEEP_SHORTCUT -> intent?.component?.packageName ?: intent?.`package`
            Favorites.ITEM_TYPE_APPWIDGET -> provider?.substringBefore('/')
            else -> null
        }
        val shortcut = if (type == Favorites.ITEM_TYPE_DEEP_SHORTCUT) intent?.getStringExtra(ShortcutKey.EXTRA_SHORTCUT_ID) else null
        return Item(getInt(0), type, getInt(2), getInt(3), getLong(4), getInt(5), provider, app, shortcut, getStringOrNull(8))
    }

    private fun parseIntent(text: String): Intent? = try {
        Intent.parseUri(text, 0)
    } catch (_: URISyntaxException) {
        null
    }

    private companion object {
        const val TAG = "LayoutPreparer"
        val COLUMNS = arrayOf(
            Favorites._ID,
            Favorites.ITEM_TYPE,
            Favorites.CONTAINER,
            Favorites.SCREEN,
            Favorites.PROFILE_ID,
            Favorites.APPWIDGET_ID,
            Favorites.APPWIDGET_PROVIDER,
            Favorites.INTENT,
            Favorites.TITLE,
        )
    }
}
