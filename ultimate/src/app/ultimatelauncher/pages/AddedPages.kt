package app.ultimatelauncher.pages

import android.content.Context
import com.android.launcher3.LauncherPrefs

/** The pages that the user added by hand. The launcher doesn't clear them away while they are empty. */
object AddedPages {

    @JvmStatic
    fun contains(context: Context, screenId: Int) = screenId in get(context)

    fun get(context: Context): Set<Int> = LauncherPrefs.get(context).get(LauncherPrefs.ADDED_PAGES)
        .split(',').mapNotNullTo(mutableSetOf()) { it.trim().toIntOrNull() }

    fun set(context: Context, screenIds: Collection<Int>) {
        LauncherPrefs.get(context).putSync(LauncherPrefs.ADDED_PAGES.to(screenIds.joinToString()))
    }
}
