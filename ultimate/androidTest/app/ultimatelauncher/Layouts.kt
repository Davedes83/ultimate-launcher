package app.ultimatelauncher

import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.os.Process
import androidx.test.platform.app.InstrumentationRegistry
import app.ultimatelauncher.modes.ModesDatabase
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.model.ModelDbController
import com.android.launcher3.pm.UserCache
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import java.io.File
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking

// What the tests have in common: small home screens, in a file or in the launcher itself

internal val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext

internal val ownSerial: Long get() = UserCache.INSTANCE.get(context).getSerialNumberForUser(Process.myUserHandle())

/** Every phone has this one. */
internal val SETTINGS_APP = ComponentName("com.android.settings", "com.android.settings.Settings")

/** No phone has this one. */
internal val GONE_APP = ComponentName("org.example.gone", "org.example.gone.Main")

internal const val PAGE = Favorites.CONTAINER_DESKTOP
internal const val DOCK = Favorites.CONTAINER_HOTSEAT

/** One row in the table of a home screen. */
internal fun item(id: Int, type: Int, container: Int = PAGE, screen: Int = 0, x: Int = 0, y: Int = 0, width: Int = 1, height: Int = 1, title: String? = null, change: ContentValues.() -> Unit = {}) = ContentValues().apply {
    put(Favorites._ID, id)
    put(Favorites.ITEM_TYPE, type)
    put(Favorites.CONTAINER, container)
    put(Favorites.SCREEN, screen)
    put(Favorites.CELLX, x)
    put(Favorites.CELLY, y)
    put(Favorites.SPANX, width)
    put(Favorites.SPANY, height)
    put(Favorites.TITLE, title)
    put(Favorites.PROFILE_ID, ownSerial)
    change()
}

internal fun app(id: Int, name: ComponentName, container: Int = PAGE, screen: Int = 0, x: Int = 0, y: Int = 0, title: String = "App $id", rank: Int = 0, change: ContentValues.() -> Unit = {}) = item(id, Favorites.ITEM_TYPE_APPLICATION, container, screen, x, y, title = title) {
    put(Favorites.INTENT, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(name).toUri(0))
    put(Favorites.RANK, rank)
    change()
}

internal fun folder(id: Int, title: String, container: Int = PAGE, screen: Int = 0, x: Int = 0, y: Int = 0, width: Int = 1, height: Int = 1) = item(id, Favorites.ITEM_TYPE_FOLDER, container, screen, x, y, width, height, title)

internal fun widget(id: Int, provider: String, number: Int, x: Int = 0, y: Int = 0, width: Int = 2, height: Int = 2) = item(id, Favorites.ITEM_TYPE_APPWIDGET, x = x, y = y, width = width, height = height) {
    put(Favorites.APPWIDGET_PROVIDER, provider)
    put(Favorites.APPWIDGET_ID, number)
}

/** A home screen with something of everything that doesn't need a permission. */
internal val smallLayout
    get() = listOf(
        app(1, SETTINGS_APP, x = 0, y = 2, title = "Settings"),
        folder(2, "Tools", x = 1, y = 2),
        app(3, SETTINGS_APP, container = 2, title = "First in the folder"),
        app(4, SETTINGS_APP, container = 2, title = "Second in the folder", rank = 1),
        folder(5, "Wide", screen = 1, x = 0, y = 1, width = 2),
        app(6, SETTINGS_APP, container = 5, title = "First in the wide one"),
        app(7, SETTINGS_APP, container = 5, title = "Second in the wide one", rank = 1),
        app(8, SETTINGS_APP, container = DOCK, screen = 0, x = 0, title = "In the dock"),
        app(9, SETTINGS_APP, container = DOCK, screen = 2, x = 2, title = "Also in the dock"),
    )

/** Makes a database with [items] as Android's launcher has them, in one or more tables. */
internal fun createLayoutFile(file: File, vararg tables: Pair<String, List<ContentValues>>, serial: Long = ownSerial): File {
    file.parentFile?.mkdirs()
    file.delete()
    SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
        tables.forEach { (name, items) ->
            Favorites.addTableToDb(db, serial, false, name)
            items.forEach { db.insertOrThrow(name, null, it) }
        }
    }
    return file
}

internal fun readLayoutFile(file: File, table: String = Favorites.TABLE_NAME): List<ContentValues> = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
    db.query(table, null, null, null, null, null, Favorites._ID).use { with(ModesDatabase.Companion) { it.readItems() } }
}

internal fun List<ContentValues>.byId(id: Int) = firstOrNull { it.getAsInteger(Favorites._ID) == id }

private val ZERO_IF_NOT_SET = listOf(Favorites.RANK, Favorites.RESTORED, Favorites.OPTIONS)

/** Everything that the user can see or that the launcher needs, in a form that shows the difference if a test fails. */
internal fun List<ContentValues>.describe() = joinToString("\n") { row ->
    listOf(
        Favorites._ID, Favorites.ITEM_TYPE, Favorites.CONTAINER, Favorites.SCREEN, Favorites.CELLX, Favorites.CELLY, Favorites.SPANX, Favorites.SPANY,
        Favorites.RANK, Favorites.TITLE, Favorites.INTENT, Favorites.PROFILE_ID, Favorites.RESTORED, Favorites.OPTIONS,
    ).joinToString(" | ") { "${row.get(it) ?: if (it in ZERO_IF_NOT_SET) 0 else "-"}" }
}

// The home screen of the launcher itself

internal fun <T> onModel(block: ModelDbController.() -> T): T = runBlocking(MODEL_EXECUTOR.asCoroutineDispatcher()) { LauncherAppState.getInstance(context).model.modelDbController.block() }

internal var homeScreen: List<ContentValues>
    get() = onModel { query(null, null, null, Favorites._ID).use { with(ModesDatabase.Companion) { it.readItems() } } }
    set(items) = onModel { replaceFavorites(items) }

/** An empty folder in the storage of the app, which is there again after a restart. */
internal fun emptyFolder(name: String) = File(context.filesDir, "test/$name").apply {
    deleteRecursively()
    mkdirs()
}
