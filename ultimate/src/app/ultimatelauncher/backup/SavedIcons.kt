package app.ultimatelauncher.backup

import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import androidx.annotation.WorkerThread
import androidx.core.graphics.scale
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.icons.cache.CacheLookupFlag.Companion.DEFAULT_LOOKUP_FLAG
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.pm.UserCache
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URISyntaxException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * The launcher gets the icons of apps from the apps. A backup needs small pictures of them, so that the launcher can
 * show on another phone which app was in a place, until the user has installed it there.
 */
internal object SavedIcons {
    private const val SIZE = 144
    private const val QUALITY = 85

    /** Adds the pictures to the copies of the [layouts]. */
    suspend fun addTo(context: Context, layouts: List<File>) = withContext(Dispatchers.IO) {
        val apps = mutableSetOf<App>()
        layouts.forEach { file ->
            LayoutFile.open(file).use { db -> with(LayoutFile) { db.findTables() }.forEach { apps += findApps(db, it).values } }
        }
        // Like all icons, they only are for the thread of the model. The home screen waits for it, so it doesn't do more
        val icons = withContext(MODEL_EXECUTOR.asCoroutineDispatcher()) { apps.associateWith { loadIcon(context, it) } }
        val pictures = icons.mapValues { (_, icon) -> icon?.let(::write) }
        layouts.forEach { file ->
            LayoutFile.changeAll(file) { db, table ->
                findApps(db, table).forEach { (id, app) ->
                    val picture = pictures[app] ?: return@forEach
                    db.update(table, ContentValues().apply { put(Favorites.ICON, picture) }, "${Favorites._ID} = $id", null)
                }
            }
        }
    }

    /** @property profile is the number of the one that the app belongs to. */
    private data class App(val name: ComponentName, val profile: Long)

    /** The apps that have no picture yet, by the number of the item. */
    private fun findApps(db: SQLiteDatabase, table: String): Map<Int, App> {
        val columns = arrayOf(Favorites._ID, Favorites.INTENT, Favorites.PROFILE_ID)
        val where = "${Favorites.ITEM_TYPE} = ${Favorites.ITEM_TYPE_APPLICATION} AND ${Favorites.ICON} IS NULL AND ${Favorites.INTENT} IS NOT NULL"
        return db.query(table, columns, where, null, null, null, null).use { cursor ->
            buildMap {
                while (cursor.moveToNext()) {
                    val name = parseName(cursor.getString(1)) ?: continue
                    put(cursor.getInt(0), App(name, cursor.getLong(2)))
                }
            }
        }
    }

    private fun parseName(intent: String): ComponentName? = try {
        Intent.parseUri(intent, 0).component
    } catch (_: URISyntaxException) {
        null
    }

    @WorkerThread
    private fun loadIcon(context: Context, app: App): Bitmap? {
        val user = UserCache.INSTANCE.get(context).getUserForSerialNumber(app.profile) ?: return null
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(app.name)
        val activity = try {
            context.getSystemService(LauncherApps::class.java).resolveActivity(intent, user)
        } catch (_: SecurityException) {
            // The profile was just removed
            null
        }
        val info = AppInfo(context, activity ?: return null, user)
        LauncherAppState.getInstance(context).iconCache.getTitleAndIcon(info, DEFAULT_LOOKUP_FLAG)
        return info.bitmap.icon
    }

    private fun write(icon: Bitmap): ByteArray? {
        // The ones that are in the memory of the graphics can't be changed
        val copy = icon.copy(Bitmap.Config.ARGB_8888, false) ?: return null
        val picture = if (copy.width > SIZE) copy.scale(SIZE, SIZE) else copy
        return ByteArrayOutputStream().use {
            @Suppress("DEPRECATION") // The new ones need Android 11
            picture.compress(Bitmap.CompressFormat.WEBP, QUALITY, it)
            it.toByteArray()
        }
    }
}
