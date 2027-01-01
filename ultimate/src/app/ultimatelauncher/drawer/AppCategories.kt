package app.ultimatelauncher.drawer

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.os.Build
import android.os.UserHandle
import androidx.annotation.WorkerThread
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.dagger.ApplicationContext
import com.android.launcher3.dagger.LauncherAppComponent
import com.android.launcher3.dagger.LauncherAppSingleton
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.util.DaggerSingletonObject
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/**
 * Finds out what each app is for: from a list of well-known apps, from what the app says about
 * itself, or from its name. The user can always choose something else. All of this stays on the phone.
 */
@LauncherAppSingleton
class AppCategories @Inject constructor(@ApplicationContext private val context: Context) {

    private class Entry(val category: AppCategory, val installed: Long)

    private val settings = UltimateSettings.get(context)
    private val chosen = settings.appCategories
    private val entries = ConcurrentHashMap<String, Entry>()
    private val rules by lazy {
        context.resources.openRawResource(R.raw.app_categories).bufferedReader().useLines(::CategoryRules)
    }

    /** How much each app is used, to put the most important ones on the tile of a category. */
    @Volatile
    var usage = DrawerSortKeys()
        private set

    /**
     * Called with all apps of the phone before the drawer gets them, so that it never has to show them without
     * their categories first. Does nothing when the drawer doesn't show categories.
     */
    @WorkerThread
    fun prepare(apps: Collection<AppInfo>) {
        // An app that comes back later is a new one
        entries.keys.retainAll(apps.mapNotNullTo(mutableSetOf()) { it.targetPackage })
        if (settings.drawerList.value) return
        val isFirst = entries.isEmpty()
        load(apps)
        if (isFirst) updateUsage()
    }

    /** Returns whether anything changed. */
    @WorkerThread
    fun updateUsage(): Boolean {
        val new = DrawerSortKeys.load(context, DrawerSortOrder.MOST_USED)
        return (new != usage).also { usage = new }
    }

    /** What the user chose, or else what was found. Only after [load]. */
    operator fun get(app: ItemInfo): AppCategory = app.componentKey?.let(::get) ?: AppCategory.OTHER

    operator fun get(app: ComponentKey): AppCategory = chosen[app] ?: getAutomatic(app)

    fun getAutomatic(app: ComponentKey): AppCategory = entries[app.componentName.packageName]?.category ?: AppCategory.OTHER

    fun choose(app: ComponentKey, category: AppCategory) {
        chosen[app] = category.takeIf { it != getAutomatic(app) }
    }

    /** When the user installed it, or 0 for an app that came with the phone. */
    fun getInstallTime(app: ItemInfo): Long = app.targetPackage?.let { entries[it]?.installed } ?: 0

    fun isLoaded(app: ItemInfo) = app.targetPackage?.let(entries::containsKey) ?: true

    /** What has to be known about an app to find its category. */
    class App(val packageName: String, val label: String, val user: UserHandle)

    @WorkerThread
    @JvmName("loadApps")
    fun load(apps: Collection<AppInfo>) = load(apps.mapNotNull { app -> app.targetPackage?.let { App(it, app.title?.toString() ?: "", app.user) } })

    @WorkerThread
    @Synchronized
    fun load(apps: List<App>) {
        val missing = apps.filterNot { entries.containsKey(it.packageName) }.distinctBy { it.packageName }
        if (missing.isEmpty()) return
        val packages = context.packageManager
        // One question for all of them is much faster than one for each
        val installed = if (missing.size > FEW) {
            runCatching { packages.getInstalledPackages(0) }.getOrDefault(emptyList()).associateBy { it.packageName }
        } else {
            emptyMap()
        }
        missing.forEach { app ->
            val name = app.packageName
            val info = installed[name] ?: runCatching { packages.getPackageInfo(name, 0) }.getOrNull()
            val about = info?.applicationInfo ?: findElsewhere(name, app.user)
            entries[name] = Entry(find(name, app.label, about), if (about?.isSystem == false) info?.firstInstallTime ?: 0 else 0)
        }
    }

    /** An app that's only in the work profile. */
    private fun findElsewhere(name: String, user: UserHandle) = runCatching {
        context.getSystemService(LauncherApps::class.java).getApplicationInfo(name, 0, user)
    }.getOrNull()

    private fun find(name: String, label: String, info: ApplicationInfo?): AppCategory {
        val category = info?.category ?: ApplicationInfo.CATEGORY_UNDEFINED
        return rules.findPackage(name)
            ?: fromAndroid(category)
            ?: AppCategory.GAMES.takeIf { info?.isGame == true }
            ?: rules.findWord(name, label)
            ?: AppCategory.WORK.takeIf { category == ApplicationInfo.CATEGORY_PRODUCTIVITY }
            ?: AppCategory.TOOLS.takeIf { info?.isSystem == true || isAccessibility(category) }
            ?: AppCategory.OTHER
    }

    /** What developers call "productivity" can be anything, so that comes after the words. */
    private fun fromAndroid(category: Int) = when (category) {
        ApplicationInfo.CATEGORY_GAME -> AppCategory.GAMES
        ApplicationInfo.CATEGORY_AUDIO -> AppCategory.MUSIC
        ApplicationInfo.CATEGORY_VIDEO -> AppCategory.VIDEO
        ApplicationInfo.CATEGORY_IMAGE -> AppCategory.PHOTOS
        ApplicationInfo.CATEGORY_SOCIAL -> AppCategory.SOCIAL
        ApplicationInfo.CATEGORY_NEWS -> AppCategory.READING
        ApplicationInfo.CATEGORY_MAPS -> AppCategory.TRAVEL
        else -> null
    }

    private fun isAccessibility(category: Int) = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && category == ApplicationInfo.CATEGORY_ACCESSIBILITY

    private val ApplicationInfo.isSystem get() = flags and ApplicationInfo.FLAG_SYSTEM != 0

    @Suppress("DEPRECATION")
    private val ApplicationInfo.isGame get() = flags and ApplicationInfo.FLAG_IS_GAME != 0

    companion object {
        private const val FEW = 5

        @JvmField
        val INSTANCE = DaggerSingletonObject(LauncherAppComponent::getAppCategories)
    }
}
