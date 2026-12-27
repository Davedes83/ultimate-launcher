package app.ultimatelauncher.copying

import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Rect
import android.os.Process
import app.ultimatelauncher.backup.OtherLayout
import app.ultimatelauncher.copying.ScreenItem.Kind
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.pm.UserCache
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Writes what was found into a file like the backups of other launchers, so that it can be restored like them. */
internal class CopyWriter(private val context: Context, private val copy: CopiedScreen) {
    private val grid = ScreenGrid(copy)
    private val rows = mutableListOf<ContentValues>()

    /** Throws an [IOException] if there's nothing to write. */
    fun write(target: File) {
        grid.pages.forEachIndexed { page, items -> items.forEach { add(it, Favorites.CONTAINER_DESKTOP, page, grid.getCell(it)) } }
        grid.dock.forEachIndexed { index, item -> add(item, Favorites.CONTAINER_HOTSEAT, index, Rect(index, 0, index + 1, 1)) }

        if (rows.isEmpty()) throw IOException("Nothing was found")

        val database = File.createTempFile("copy", ".db", context.cacheDir)
        try {
            SQLiteDatabase.openOrCreateDatabase(database, null).use { db ->
                Favorites.addTableToDb(db, UserCache.INSTANCE.get(context).getSerialNumberForUser(Process.myUserHandle()), false)
                rows.forEach { db.insertOrThrow(Favorites.TABLE_NAME, null, it) }
            }
            ZipOutputStream(target.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("launcher.db"))
                database.inputStream().use { it.copyTo(zip) }
                zip.putNextEntry(ZipEntry("settings.xml"))
                zip.write(OtherLayout.formatSettings(copy.launcher, grid.columns, grid.rows, grid.dock.size).toByteArray())
            }
        } finally {
            SQLiteDatabase.deleteDatabase(database)
        }
    }

    private fun add(item: ScreenItem, container: Int, page: Int, cell: Rect) {
        val id = rows.size + 1
        val row = ContentValues().apply {
            put(Favorites._ID, id)
            put(Favorites.CONTAINER, container)
            put(Favorites.SCREEN, page)
            put(Favorites.CELLX, cell.left)
            put(Favorites.CELLY, cell.top)
            put(Favorites.SPANX, cell.width())
            put(Favorites.SPANY, cell.height())
            put(Favorites.RANK, cell.left)
            put(Favorites.TITLE, item.name)
        }
        when (item.kind) {
            Kind.APP -> {
                val app = copy.apps[item]?.let(ComponentName::unflattenFromString) ?: return
                row.put(Favorites.ITEM_TYPE, Favorites.ITEM_TYPE_APPLICATION)
                row.put(Favorites.INTENT, AppInfo.makeLaunchIntent(app).toUri(0))
            }

            Kind.WIDGET -> {
                val density = context.resources.displayMetrics.density
                val widget = InstalledApps.findWidget(context, item.widgetPackage.orEmpty(), item.name, item.bounds.width() / density, item.bounds.height() / density) ?: return
                row.put(Favorites.ITEM_TYPE, Favorites.ITEM_TYPE_APPWIDGET)
                row.put(Favorites.APPWIDGET_PROVIDER, widget.flattenToString())
            }

            Kind.FOLDER -> {
                val content = copy.folders.entries.firstOrNull { it.key.isLike(item) }?.value.orEmpty()
                if (content.isEmpty()) return
                row.put(Favorites.ITEM_TYPE, Favorites.ITEM_TYPE_FOLDER)
                rows += row
                content.forEachIndexed { index, app -> add(app, id, 0, Rect(index, 0, index + 1, 1)) }
                return
            }
        }
        rows += row
    }
}
