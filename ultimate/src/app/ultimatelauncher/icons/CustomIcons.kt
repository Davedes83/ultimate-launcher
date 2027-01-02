package app.ultimatelauncher.icons

import android.content.Context
import android.os.UserHandle
import app.ultimatelauncher.data.LauncherDatabase
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.LauncherAppState
import com.android.launcher3.dagger.ApplicationContext
import com.android.launcher3.dagger.LauncherAppComponent
import com.android.launcher3.dagger.LauncherAppSingleton
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.util.DaggerSingletonObject
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

/** The icons that the user chose for single apps. They come before the ones of the icon pack. */
@LauncherAppSingleton
class CustomIcons @Inject constructor(@ApplicationContext private val context: Context) {

    private val dao = LauncherDatabase.get(context).customIconDao()

    /** Icons are saved as soon as they're made, so this has to be there before the first one. */
    private val icons by lazy {
        MutableStateFlow(runBlocking(Dispatchers.IO) { dao.getAll() }.associate { it.app to it.icon })
    }

    val count: Flow<Int> get() = icons.map { it.size }

    operator fun get(app: ComponentKey): PackIcon? = icons.value[app]

    fun getAll(): Map<ComponentKey, PackIcon> = icons.value

    /** This changes when the user chooses another icon for one of the activities of an app. */
    fun getState(packageName: String, user: UserHandle) = icons.value.filterKeys { it.componentName.packageName == packageName && it.user == user }
        .map { (app, icon) -> "${app.componentName.className}:${icon.pack}/${icon.name}/${icon.type}" }
        .sorted()
        .joinToString(";")

    /** The icon packs that they're from. */
    fun getPacks(packageName: String, user: UserHandle) = icons.value.filterKeys { it.componentName.packageName == packageName && it.user == user }.values.map { it.pack }.distinct()

    /** Null goes back to the icon that the app would have. */
    suspend fun set(app: ComponentKey, icon: PackIcon?) = withContext(Dispatchers.IO) {
        if (icon != null) dao.set(CustomIcon(app, icon)) else dao.remove(app)
        icons.update { if (icon != null) it + (app to icon) else it - app }
        refresh(app)
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        val apps = icons.value.keys
        dao.removeAll()
        icons.value = emptyMap()
        apps.forEach(::refresh)
    }

    fun deleteUnusedPictures() = OwnPictures.deleteUnused(context, icons.value.values + UltimateSettings.get(context).sideDockIcons.value.values)

    private fun refresh(app: ComponentKey) {
        deleteUnusedPictures()
        LauncherAppState.getInstance(context).model.onAppIconChanged(app.componentName.packageName, app.user)
    }

    companion object {
        @JvmField
        val INSTANCE = DaggerSingletonObject(LauncherAppComponent::getCustomIcons)
    }
}
