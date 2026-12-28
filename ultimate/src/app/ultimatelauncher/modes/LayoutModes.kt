package app.ultimatelauncher.modes

import android.app.WallpaperManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.UserHandle
import android.util.Log
import androidx.core.content.edit
import app.ultimatelauncher.drawer.AllOnHome
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.modes.ModesDatabase.Companion.readItems
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.util.LenientJson
import app.ultimatelauncher.video.VideoWallpaper
import app.ultimatelauncher.wallpaper.OwnWallpaper
import app.ultimatelauncher.wallpaper.WallpaperPicture
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.R
import com.android.launcher3.model.ModelDbController
import com.android.launcher3.pm.UserCache
import com.android.launcher3.shortcuts.ShortcutKey
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import com.android.launcher3.util.SandboxContext
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Switching has to finish even if the screen that started it closes. */
val ModesScope = MainScope()

/**
 * Several home screens to switch between, for example for work and for the weekend.
 *
 * The launcher itself only knows the layout in use. The others are in a [ModesDatabase], and
 * switching swaps the two. The rest of the launcher must not clean up what the others use, so it
 * asks the functions in the companion object first.
 */
class LayoutModes private constructor(private val context: Context) {

    private val prefs = LauncherPrefs.getPrefs(context)
    private val mutableState = MutableStateFlow(readState())
    val state = mutableState.asStateFlow()

    /** The launcher changes its database on this thread, so nothing else can change it in between. */
    private val modelDispatcher = MODEL_EXECUTOR.asCoroutineDispatcher()
    private val mutex = Mutex()

    @Volatile
    private var unusedItems: UnusedModeItems? = null

    private val preferences get() = UltimateSettings.get(context)
    private val controller get() = LauncherAppState.getInstance(context).model.modelDbController

    private fun readState(): ModesState {
        val saved = prefs.getString(PREF_KEY, null)?.let {
            runCatching { LenientJson.decodeFromString<ModesState>(it) }.getOrNull()
        }
        if (saved?.current != null) return saved
        val first = LayoutMode(FIRST_MODE_ID, context.getString(R.string.mode_first_name))
        return ModesState(modes = listOf(first), currentId = first.id)
    }

    @Synchronized
    private fun update(change: (ModesState) -> ModesState) {
        val new = change(state.value)
        // It has to match the database, so it can't be written later
        prefs.edit(commit = true) { putString(PREF_KEY, LenientJson.encodeToString(new)) }
        mutableState.value = new
    }

    /** Changes the name or the triggers of a mode. */
    suspend fun edit(modeId: Int, change: (LayoutMode) -> LayoutMode) = withContext(Dispatchers.IO) {
        update { state -> state.copy(modes = state.modes.map { if (it.id == modeId) change(it) else it }) }
    }

    suspend fun reorder(modeIds: List<Int>) = withContext(Dispatchers.IO) {
        update { state -> state.copy(modes = state.modes.sortedBy { modeIds.indexOf(it.id) }) }
    }

    /** Adds a mode with a copy of the home screen in use, or with only the dock. */
    suspend fun create(name: String, isCopy: Boolean): Int = mutex.withLock {
        withContext(modelDispatcher) {
            val id = state.value.modes.maxOf { it.id } + 1
            val items = controller.readAll()
            openDatabase().use { it.save(id, if (isCopy) items else items.onlyDock()) }
            unusedItems = null
            update { it.copy(modes = it.modes + if (isCopy) LayoutMode(id, name).withCurrentPages() else LayoutMode(id, name)) }
            id
        }
    }

    suspend fun delete(modeId: Int) {
        if (state.value.modes.size < 2) return
        if (state.value.currentId == modeId) switchTo(state.value.modes.first { it.id != modeId }.id)
        mutex.withLock {
            withContext(modelDispatcher) {
                update { state -> state.copy(modes = state.modes.filter { it.id != modeId }) }
                openDatabase().use { database -> listOf(modeId, NORMAL + modeId, ALL_ON_HOME + modeId).forEach(database::delete) }
                getWallpaperFile(modeId).delete()
                unusedItems = null
            }
        }
    }

    suspend fun switchTo(modeId: Int) {
        change(modeId)
        AllOnHome(context).onModeChanged()
    }

    private suspend fun change(modeId: Int) = mutex.withLock {
        val oldId = state.value.currentId
        val hadWallpaper = state.value.current?.hasWallpaper == true
        val mode = state.value.modes.firstOrNull { it.id == modeId } ?: return@withLock
        if (modeId == oldId) return@withLock
        withContext(modelDispatcher) {
            val oldItems = controller.readAll()
            openDatabase().use { database ->
                database.save(oldId, oldItems)
                // Nothing is saved for it after an old backup was restored
                val newItems = database.load(modeId) ?: oldItems
                createFitter().fit(newItems)
                controller.replaceFavorites(newItems)
            }
            update { state ->
                state.copy(modes = state.modes.map { if (it.id == oldId) it.withCurrentPages() else it }, currentId = modeId)
            }
            LauncherPrefs.get(context).putSync(LauncherPrefs.WORKSPACE_SCREEN_ORDER.to(mode.pageOrder))
            unusedItems = null
        }
        withContext(Dispatchers.Main) {
            HomeActivity.current?.workspace?.setDefaultPage(mode.homePage) ?: preferences.defaultHomePage.set(mode.homePage)
            LauncherAppState.getInstance(context).model.forceReload()
        }
        withContext(Dispatchers.IO) { changeWallpaper(mode, hadWallpaper) }
    }

    // Each mode has a second layout for when there's no app drawer

    /**
     * Keeps the layout in use, and puts the one without an app drawer in its place. The first time
     * that's the same one.
     *
     * @param isOn whether there was no app drawer before, so this may have been done for this mode
     * @return whether another layout is loading now
     */
    suspend fun showAllOnHome(isOn: Boolean) = mutex.withLock {
        val isChanged = withContext(modelDispatcher) {
            openDatabase().use { database ->
                val id = state.value.currentId
                if (isOn && NORMAL + id in database.getModeIds()) return@withContext false
                database.save(NORMAL + id, controller.readAll())
                unusedItems = null
                val items = database.load(ALL_ON_HOME + id) ?: return@withContext false
                createFitter().fit(items)
                controller.replaceFavorites(items)
            }
            unusedItems = null
            true
        }
        if (isChanged) reload()
        isChanged
    }

    /** Brings back the layouts from before [showAllOnHome] in all modes. */
    suspend fun showNormal() = mutex.withLock {
        withContext(modelDispatcher) {
            openDatabase().use { database ->
                val currentId = state.value.currentId
                val oldFile = context.getDatabasePath("bk_" + LauncherAppState.getIDP(context).dbFile)
                (database.load(NORMAL + currentId) ?: readOldFile(oldFile))?.let { items ->
                    database.save(ALL_ON_HOME + currentId, controller.readAll())
                    createFitter().fit(items)
                    controller.replaceFavorites(items)
                    database.delete(NORMAL + currentId)
                    oldFile.delete()
                }
                state.value.modes.map { it.id }.filter { it != currentId }.forEach { id ->
                    val items = database.load(NORMAL + id) ?: return@forEach
                    database.load(id)?.let { database.save(ALL_ON_HOME + id, it) }
                    database.save(id, items)
                    database.delete(NORMAL + id)
                }
            }
            unusedItems = null
        }
        reload()
    }

    /** Until version 0.10 the normal layout was in a file. */
    private fun readOldFile(file: File): List<ContentValues>? {
        if (!file.exists()) return null
        return SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { database ->
            database.query(Favorites.TABLE_NAME, null, null, null, null, null, Favorites._ID).use { it.readItems() }
        }
    }

    private suspend fun reload() = withContext(Dispatchers.Main) { LauncherAppState.getInstance(context).model.forceReload() }

    private fun LayoutMode.withCurrentPages() = copy(
        pageOrder = LauncherPrefs.get(context).get(LauncherPrefs.WORKSPACE_SCREEN_ORDER),
        homePage = preferences.defaultHomePage.value,
    )

    /**
     * Follows the mode whose triggers fit now.
     *
     * @param modeId 0 if no mode fits. Then the mode from before comes back.
     */
    suspend fun onTriggered(modeId: Int) {
        val old = state.value
        if (modeId == old.triggeredId) return
        withContext(Dispatchers.IO) {
            update {
                val returnId = if (it.triggeredId == 0) it.currentId else it.returnId
                it.copy(triggeredId = modeId, returnId = returnId)
            }
        }
        // Another mode was chosen by hand in the meantime, so that one stays
        if (modeId == 0 && old.currentId != old.triggeredId) return
        switchTo(if (modeId != 0) modeId else old.returnId)
    }

    private fun createFitter(): LayoutFitter {
        val idp = LauncherAppState.getIDP(context)
        val hasSmartspace = preferences.enableSmartspace.value
        return LayoutFitter(idp.numColumns, idp.numRows, if (hasSmartspace) idp.numSearchContainerColumns else 0)
    }

    private fun ModelDbController.readAll(): List<ContentValues> = query(null, null, null, Favorites._ID).use { it.readItems() }

    /** Keeps the dock, with what is inside of its folders. */
    private fun List<ContentValues>.onlyDock(): List<ContentValues> {
        val dock = filter { it.getAsInteger(Favorites.CONTAINER) == Favorites.CONTAINER_HOTSEAT }
        val ids = dock.map { it.getAsInteger(Favorites._ID) }.toSet()
        return dock + filter { it.getAsInteger(Favorites.CONTAINER) in ids }
    }

    private fun openDatabase() = ModesDatabase(context, UserCache.INSTANCE.get(context).getSerialNumberForUser(android.os.Process.myUserHandle()))

    private fun getUnusedItems(): UnusedModeItems = unusedItems ?: synchronized(this) {
        unusedItems ?: loadUnusedItems().also { unusedItems = it }
    }

    private fun loadUnusedItems(): UnusedModeItems {
        if (!context.getDatabasePath(ModesDatabase.FILE_NAME).exists()) return UnusedModeItems(emptyList())
        return openDatabase().use { database ->
            // The launcher's own database has a newer one of the mode in use
            UnusedModeItems((database.getModeIds() - state.value.currentId).flatMap { database.load(it).orEmpty() })
        }
    }

    // Wallpapers

    fun getWallpaperFile(modeId: Int) = File(File(context.filesDir, "modes"), "wallpaper_$modeId")

    /** @return false if the picture couldn't be read. */
    suspend fun setWallpaper(modeId: Int, picture: Uri?): Boolean {
        val isDone = withContext(Dispatchers.IO) {
            val file = getWallpaperFile(modeId)
            if (picture == null) {
                file.delete()
                return@withContext true
            }
            try {
                file.parentFile?.mkdirs()
                val input = context.contentResolver.openInputStream(picture) ?: return@withContext false
                input.use { file.outputStream().use(it::copyTo) }
                true
            } catch (e: IOException) {
                Log.e(TAG, "Couldn't copy the wallpaper", e)
                false
            }
        }
        if (!isDone) return false
        val hadWallpaper = state.value.current?.hasWallpaper == true
        edit(modeId) { it.copy(hasWallpaper = picture != null) }
        val current = state.value.current
        if (current?.id == modeId) withContext(Dispatchers.IO) { changeWallpaper(current, hadWallpaper) }
        return true
    }

    /** Android only shows the wallpaper to apps that can use all files. */
    val canReadWallpaper get() = WallpaperPicture.canRead(context)

    /** The wallpaper of the modes without an own picture. It's empty for the one that came with the phone. */
    private val usualWallpaperFile get() = getWallpaperFile(0)

    private fun changeWallpaper(mode: LayoutMode, hadWallpaper: Boolean) {
        try {
            if (mode.hasWallpaper) {
                if (!hadWallpaper) saveUsualWallpaper()
                showWallpaper(getWallpaperFile(mode.id))
            } else if (hadWallpaper) {
                showWallpaper(usualWallpaperFile)
            }
        } catch (e: IOException) {
            Log.e(TAG, "Couldn't change the wallpaper", e)
        } catch (e: RuntimeException) {
            // Some work policies don't allow it
            Log.e(TAG, "Couldn't change the wallpaper", e)
        }
    }

    private fun saveUsualWallpaper() {
        val file = usualWallpaperFile
        // An older one would be wrong
        file.delete()
        // Only the system can bring back a live wallpaper. A still picture is the closest for the own video
        if (VideoWallpaper.isInUse(context)) VideoWallpaper.copyFrame(context, file)
        if (!WallpaperPicture.canCopy(context)) return
        try {
            val wallpaper = WallpaperPicture.open(context)
            file.outputStream().use { output -> wallpaper?.use { it.copyTo(output) } }
        } catch (e: IOException) {
            Log.e(TAG, "Couldn't save the wallpaper", e)
            file.delete()
        } catch (e: RuntimeException) {
            Log.e(TAG, "Couldn't save the wallpaper", e)
            file.delete()
        }
    }

    private fun showWallpaper(file: File) {
        if (!file.exists()) return
        val manager = WallpaperManager.getInstance(context)
        if (file.length() == 0L) {
            manager.clear(WallpaperManager.FLAG_SYSTEM)
        } else {
            OwnWallpaper.set(context) { output -> file.inputStream().use { it.copyTo(output) } }
        }
    }

    companion object {
        private const val TAG = "LayoutModes"
        private const val PREF_KEY = "pref_layoutModes"
        private const val FIRST_MODE_ID = 1

        /** Added to the id of a mode for its other layouts. */
        private const val NORMAL = 10_000
        private const val ALL_ON_HOME = 20_000

        @Volatile
        private var instance: LayoutModes? = null

        @JvmStatic
        fun getInstance(context: Context): LayoutModes = instance ?: synchronized(this) {
            instance ?: LayoutModes(context.applicationContext).also { instance = it }
        }

        /** Previews have their own layout, without modes. */
        private fun getUnusedItems(context: Context): UnusedModeItems? {
            if (context is SandboxContext || context.applicationContext is SandboxContext) return null
            return getInstance(context).getUnusedItems()
        }

        /** Whether a mode that isn't in use has the widget. Then the system still has to keep it. */
        @JvmStatic
        fun isWidgetInOtherMode(context: Context, widgetId: Int) = widgetId in getOtherWidgetIds(context)

        @JvmStatic
        fun getOtherWidgetIds(context: Context): Set<Int> = getUnusedItems(context)?.widgetIds.orEmpty()

        fun getOtherFolderIds(context: Context): Set<Int> = getUnusedItems(context)?.folderIds.orEmpty()

        /** The ids of items have to be different in all modes, because settings of folders use them. */
        @JvmStatic
        fun getMaxItemId(context: Context): Int = getUnusedItems(context)?.maxItemId ?: 0

        @JvmStatic
        fun getOtherShortcuts(context: Context, user: UserHandle): List<ShortcutKey> {
            val shortcuts = getUnusedItems(context)?.shortcuts.orEmpty()
            if (shortcuts.isEmpty()) return emptyList()
            return shortcuts[UserCache.INSTANCE.get(context).getSerialNumberForUser(user)].orEmpty()
                .filter { it.`package` != null && it.hasExtra(ShortcutKey.EXTRA_SHORTCUT_ID) }
                .map { intent: Intent -> ShortcutKey.fromIntent(intent, user) }
        }
    }
}
