package app.ultimatelauncher.wallpaper

import android.annotation.SuppressLint
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.annotation.WorkerThread
import androidx.core.content.edit
import app.ultimatelauncher.colors.averageColor
import app.ultimatelauncher.findApp
import com.android.launcher3.Utilities
import com.android.launcher3.util.Executors.MAIN_EXECUTOR
import com.android.launcher3.util.Executors.UI_HELPER_EXECUTOR
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * The main colors of the wallpaper, and whether dark text is easy to read on it.
 *
 * Android tells this to every app, but Samsung phones only have an own method for the colors. There, the
 * launcher looks at the picture itself if it may.
 */
class WallpaperLook private constructor(private val context: Context) {

    fun interface Listener {
        /** There's a new wallpaper. Its colors can still be the same. */
        fun onWallpaperChanged()
    }

    /** Another number when the wallpaper could look different from before. Its id can be new before its picture is. */
    val version: StateFlow<Int> get() = versions
    private val versions = MutableStateFlow(0)

    private val manager = WallpaperManager.getInstance(context)
    private val listeners = CopyOnWriteArrayList<Listener>()

    /** The look of the last time, so that the launcher starts with the right colors and doesn't have to wait for them. */
    private val file = context.getSharedPreferences("wallpaper", Context.MODE_PRIVATE)

    @Volatile
    private var state = State.load(file) ?: read(canUsePicture = false).also { it.save(file) }

    /** The most important one is the first. It's empty if the phone doesn't tell them. */
    val colors: List<Int> get() = state.colors

    /** Whether the phone has told the launcher anything about the colors. A gray wallpaper has no [colors], but these are known. */
    val areColorsKnown get() = with(state) { colors.isNotEmpty() || mainColors.isNotEmpty() }

    /** What covers the most of the wallpaper. This can also be gray, black or white. */
    val mainColors: List<Int> get() = state.mainColors

    /** Null if the launcher can't read the wallpaper. */
    val averageColor: Int? get() = state.averageColor

    /** Null if the launcher can't read the wallpaper. */
    val map: WallpaperMap? get() = state.map

    /** What Android says, which is only true for very bright ones. The home screen uses [HomeTone]. */
    val needsDarkText get() = state.needsDarkText

    val isDark get() = state.isDark

    /** The same as [WallpaperPicture.canRead], but without a question to Android, which may need long while it changes the wallpaper. */
    @Volatile
    var canRead = WallpaperPicture.canRead(context)
        private set

    private val lookAgain = Runnable { update(isNew = false) }

    init {
        listen()
        UI_HELPER_EXECUTOR.execute { update(isNew = false) }
    }

    fun addListener(listener: Listener) {
        listeners += listener
    }

    fun removeListener(listener: Listener) {
        listeners -= listener
    }

    /**
     * Call this when the user comes back, maybe from the settings of Android with another wallpaper or with
     * the access to it. Not every phone tells the launcher about a new wallpaper.
     */
    fun refresh() = UI_HELPER_EXECUTOR.execute {
        val last = state
        val isNew = readId() != last.id
        canRead = WallpaperPicture.canRead(context)
        if (isNew || !areColorsKnown || last.isIncomplete && canRead) update(isNew)
    }

    /** The launcher has set the wallpaper, and its picture is ready now. */
    fun onPictureReady() = UI_HELPER_EXECUTOR.execute {
        update(isNew = false)
        versions.update { it + 1 }
    }

    @SuppressLint("NewApi") // It's checked
    private fun listen() {
        if (!Utilities.ATLEAST_O_MR1) return
        manager.addOnColorsChangedListener(
            { _, which -> if (which and WallpaperManager.FLAG_SYSTEM != 0) UI_HELPER_EXECUTOR.execute { update(isNew = true) } },
            Handler(Looper.getMainLooper()),
        )
    }

    /** Samsung phones may have a new wallpaper before they know its colors, and don't tell when they do. */
    @WorkerThread
    private fun lookAgainSoon() {
        if (!Utilities.ATLEAST_O_MR1 || manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) != null) return
        val handler = UI_HELPER_EXECUTOR.handler
        handler.removeCallbacks(lookAgain)
        LOOK_AGAIN_AFTER.forEach { handler.postDelayed(lookAgain, it) }
    }

    @WorkerThread
    private fun update(isNew: Boolean) {
        if (isNew) lookAgainSoon()
        canRead = WallpaperPicture.canRead(context)
        val new = read(canUsePicture = true)
        if (new != state) {
            state = new
            new.save(file)
        } else if (!isNew) {
            return
        }
        versions.update { it + 1 }
        MAIN_EXECUTOR.execute { listeners.forEach(Listener::onWallpaperChanged) }
    }

    // Finding the look

    private fun readId() = manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)

    /** @param canUsePicture is only right on another thread, because reading the picture takes a while. */
    private fun read(canUsePicture: Boolean): State {
        val id = readId()
        if (!Utilities.ATLEAST_O_MR1) return State(id)
        val picture = if (canUsePicture) WallpaperPicture.load(context, PICTURE_WIDTH) else null
        val fromAndroid = manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        val look = if (fromAndroid != null) fromAndroid.toState(id) else readSamsungLook(id, picture)
        val average = picture?.averageColor ?: return look.copy(isIncomplete = !canUsePicture || !WallpaperPicture.canRead(context))
        return look.copy(averageColor = average, map = WallpaperMap.of(picture, PICTURE_WIDTH))
    }

    @RequiresApi(27)
    private fun readSamsungLook(id: Int, picture: Bitmap?): State {
        val samsungColors = readSamsungColors()
        val ownState = picture?.let(WallpaperColors::fromBitmap)?.toState(id)
        return State(
            id,
            colors = SeedColors.merge(samsungColors, ownState?.colors.orEmpty()),
            mainColors = ownState?.mainColors ?: samsungColors.take(2),
            needsDarkText = ownState?.needsDarkText == true,
            isDark = ownState?.isDark == true,
        )
    }

    @RequiresApi(27)
    private fun WallpaperColors.toState(id: Int): State {
        val hints = if (Utilities.ATLEAST_S) colorHints else 0
        return State(
            id,
            SeedColors.find(this),
            listOfNotNull(primaryColor, secondaryColor).map { it.toArgb() },
            needsDarkText = hints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0,
            isDark = hints and WallpaperColors.HINT_SUPPORTS_DARK_THEME != 0,
        )
    }

    private fun readSamsungColors(): List<Int> = try {
        val colors = WallpaperManager::class.java.getMethod("getSeedColors", Int::class.javaPrimitiveType).invoke(manager, WallpaperManager.FLAG_SYSTEM)
        (colors as? IntArray)?.filter { it != 0 }?.map { it or Color.BLACK }.orEmpty()
    } catch (e: ReflectiveOperationException) {
        Log.d(TAG, "This isn't a Samsung phone", e)
        emptyList()
    }

    /** @property isIncomplete is true if the launcher could find out more with the access to the wallpaper. */
    private data class State(
        val id: Int,
        val colors: List<Int> = emptyList(),
        val mainColors: List<Int> = emptyList(),
        val needsDarkText: Boolean = false,
        val isDark: Boolean = false,
        val averageColor: Int? = null,
        val map: WallpaperMap? = null,
        val isIncomplete: Boolean = false,
    ) {
        fun save(file: SharedPreferences) = file.edit {
            putInt("id", id)
            putString("colors", format(colors))
            putString("main_colors", format(mainColors))
            putString("average_color", format(listOfNotNull(averageColor)))
            putString("map", map?.toText())
            putBoolean("needs_dark_text", needsDarkText)
            putBoolean("is_dark", isDark)
            putBoolean("is_incomplete", isIncomplete)
        }

        companion object {
            private fun format(colors: List<Int>) = colors.joinToString(",") { "#%08x".format(it) }

            private fun parse(text: String) = text.split(",").mapNotNull { runCatching { Color.parseColor(it) }.getOrNull() }

            fun load(file: SharedPreferences): State? {
                val colors = file.getString("colors", null) ?: return null
                return State(
                    file.getInt("id", 0),
                    parse(colors),
                    parse(file.getString("main_colors", null).orEmpty()),
                    file.getBoolean("needs_dark_text", false),
                    file.getBoolean("is_dark", false),
                    parse(file.getString("average_color", null).orEmpty()).firstOrNull(),
                    file.getString("map", null)?.let(WallpaperMap::parse),
                    file.getBoolean("is_incomplete", false),
                )
            }
        }
    }

    companion object {
        private const val TAG = "WallpaperLook"

        /** Enough to find the main colors. */
        private const val PICTURE_WIDTH = 112

        /** In milliseconds after a new wallpaper. */
        private val LOOK_AGAIN_AFTER = listOf(2_000L, 8_000L, 25_000L)

        @SuppressLint("StaticFieldLeak") // It's the context of the app
        @Volatile
        private var instance: WallpaperLook? = null

        @JvmStatic
        fun get(context: Context): WallpaperLook = instance ?: synchronized(this) {
            instance ?: WallpaperLook(context.findApp()).also { instance = it }
        }
    }
}
