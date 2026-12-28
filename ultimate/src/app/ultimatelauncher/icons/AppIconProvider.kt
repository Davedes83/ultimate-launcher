package app.ultimatelauncher.icons

import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.ComponentInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageItemInfo
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.UserHandle
import app.ultimatelauncher.settings.Reload
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.dagger.ApplicationContext
import com.android.launcher3.dagger.LauncherAppSingleton
import com.android.launcher3.graphics.ThemeManager
import com.android.launcher3.icons.ClockDrawableWrapper
import com.android.launcher3.icons.LauncherIconProvider
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.util.SafeCloseable
import javax.inject.Inject

/**
 * Decides which icon an app gets: the one that the user chose for it, the one of the icon pack, its own one with the
 * frame of the icon pack, or just its own one.
 */
@LauncherAppSingleton
class AppIconProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    themeManager: ThemeManager,
    private val packs: IconPacks,
    private val customIcons: CustomIcons,
) : LauncherIconProvider(context, themeManager) {

    private val settings = UltimateSettings.get(context)
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val calendars = CalendarIcons(context)

    private val isThemed get() = mThemeManager.isIconThemeEnabled

    /** All icons are made one-colored, also the ones that aren't meant for it. */
    private val isForced get() = settings.forceIconMonochrome.value

    override fun getIcon(info: PackageItemInfo, appInfo: ApplicationInfo, iconDpi: Int): Drawable {
        val user = UserHandle.getUserHandleForUid(appInfo.uid)
        val app = findActivity(info, appInfo, user)
        val own by lazy { getOwnIcon(info, appInfo, iconDpi) }
        app?.let { customIcons[ComponentKey(it, user)] }?.let { chosen ->
            val icon = packs.load(chosen, iconDpi) ?: return@let
            // A photo would only be a blot
            return if (isThemed && isForced && chosen.pack != PackIcon.PICTURES) icon.withForcedTheme(own, iconDpi) else icon.asChosen()
        }

        val pack = packs[settings.iconPackPackage.value] ?: return own
        val icon = app?.let(pack::findIcon)?.let { packs.load(it, iconDpi) }
            ?: (if (app != null && settings.useIconPackFrame.value) packs.putInFrame(pack, own, appInfo.packageName, iconDpi) else null)
            ?: return own
        return if (isThemed) icon.withTheme(own, iconDpi) else icon
    }

    /** Icons are only known for activities, but notifications and settings ask for the icon of the whole app. */
    private fun findActivity(info: PackageItemInfo, appInfo: ApplicationInfo, user: UserHandle): ComponentName? {
        if (info is ComponentInfo && !info.name.isNullOrEmpty()) return ComponentName(info.packageName ?: appInfo.packageName, info.name)
        return getActivities(appInfo.packageName, user).firstOrNull()?.componentName
    }

    private fun getActivities(packageName: String, user: UserHandle): List<LauncherActivityInfo> = try {
        launcherApps.getActivityList(packageName, user)
    } catch (_: RuntimeException) {
        // The user can be locked, or was just removed
        emptyList()
    }

    // Themed icons

    private class ThemedPictures(val source: String, val pictures: Map<String, ThemeData>)

    @Volatile
    private var themedPictures = ThemedPictures("", emptyMap())

    /** Pictures for apps that don't have a themed icon, from the launcher and the pack for themed icons. */
    private fun getThemedPicture(packageName: String): ThemeData? {
        val pack = settings.themedIconPackPackage.value
        val source = packs[pack]?.id ?: "none"
        val pictures = themedPictures.takeIf { it.source == source } ?: synchronized(this) {
            themedPictures.takeIf { it.source == source }
                ?: ThemedPictures(source, ThemedLayers.readMap(context, context.packageName) + ThemedLayers.readMap(context, pack)).also { themedPictures = it }
        }
        return pictures.pictures[packageName]
    }

    /** Google's code asks for it if an icon has no themed layer. */
    override fun getThemeDataForPackage(packageName: String?): ThemeData? = if (isThemed && !isForced && packageName != null) getThemedPicture(packageName) else null

    /** The icon that comes with the app, with a themed layer if there is one. */
    private fun getOwnIcon(info: PackageItemInfo, appInfo: ApplicationInfo, density: Int): Drawable {
        val icon = super.getIcon(info, appInfo, density)
        // The day is in the picture, so another one would be wrong
        calendars.getToday(info, appInfo, density, icon)?.let { return it }
        if (!isThemed) return icon
        if (icon is ClockDrawableWrapper) {
            if (icon.monochrome == null) icon.setThemedPicture(getStillClock())
            return icon
        }
        if (isForced) return icon
        if (info.packageName == mCalendar?.packageName) return icon
        val layer = ShapedIcon.getThemedLayer(icon) ?: ThemedLayers.readFromApp(context, info)
        val picture = if (layer == null || settings.prioritizeThemedIconSource.value) getThemedPicture(info.packageName)?.loadPaddedDrawable() else null
        return if (picture == null && layer === ShapedIcon.getThemedLayer(icon)) icon else icon.withLayer(picture ?: layer)
    }

    /** Uses the themed version of the app's own icon for one that has none, because it's from an icon pack. */
    private fun Drawable.withTheme(own: Drawable, density: Int): Drawable {
        if (this is ClockDrawableWrapper) {
            val clock = own as? ClockDrawableWrapper ?: mClock?.let { ClockDrawableWrapper.forPackage(context, it.packageName, density) }
            if (clock?.monochrome != null) {
                setThemedClock(clock)
            } else if (monochrome == null) {
                setThemedPicture(getStillClock())
            }
            return this
        }
        if (isForced) return withLayer(null, own)
        return ShapedIcon.getThemedLayer(own)?.let { withLayer(it) } ?: this
    }

    /** The user chose this icon for one app. It gets one color like all the others, if it has a background that can be left out. */
    private fun Drawable.withForcedTheme(own: Drawable, density: Int): Drawable = if (this is AdaptiveIconDrawable && this !is ClockDrawableWrapper) this else withTheme(own, density)

    private fun Drawable.withLayer(layer: Drawable?, source: Drawable? = null): Drawable = when (this) {
        is AdaptiveIconDrawable -> ShapedIcon(background, foreground, layer, source)
        is FlatIcon -> FlatIcon(drawable ?: this, keepsShape, layer, source)
        else -> FlatIcon(this, keepsShape = false, layer, source)
    }

    /** Without its themed version. The user wants to see exactly this icon. */
    private fun Drawable.asChosen(): Drawable = when (this) {
        is ClockDrawableWrapper -> apply { setThemedClock(null) }
        is AdaptiveIconDrawable -> ShapedIcon(background, foreground, isChosen = true)
        else -> this
    }

    private fun getStillClock(): Drawable = requireNotNull(ThemeData(context.resources, R.drawable.themed_icon_static_clock).loadPaddedDrawable())

    // Saved icons

    /** An icon that was saved is only used as long as this stays the same. */
    override fun getStateForApp(info: ApplicationInfo?): String {
        val state = mutableListOf<String?>(super.getStateForApp(info))
        val pack = packs[settings.iconPackPackage.value]
        state += packs.getState(settings.iconPackPackage.value)
        if (pack?.frame != null) state += "${settings.useIconPackFrame.value}"
        if (isThemed) state += listOf(packs[settings.themedIconPackPackage.value]?.id, "${settings.prioritizeThemedIconSource.value}")
        if (info != null) {
            val user = UserHandle.getUserHandleForUid(info.uid)
            state += customIcons.getState(info.packageName, user)
            state += customIcons.getPacks(info.packageName, user).map(packs::getState)
            if (info.packageName in getCalendarApps()) state += "${CalendarIcons.today}"
        }
        return state.joinToString("|") { it.orEmpty() }
    }

    /** Apps that have another icon each day. */
    internal fun getCalendarApps(): Set<String> = calendars.apps +
        packs[settings.iconPackPackage.value]?.calendarApps.orEmpty().map { it.packageName } +
        customIcons.getAll().filterValues { it.type == PackIcon.Type.Calendar }.keys.map { it.componentName.packageName }

    /** Apps with a clock that Google's code can't turn, so the icon has to be made again each minute. */
    internal fun getFlatClocks(user: UserHandle): Set<String> {
        val pack = packs[settings.iconPackPackage.value] ?: return emptySet()
        val density = context.resources.configuration.densityDpi
        return pack.clockApps
            .filter { app -> getActivities(app.packageName, user).any { it.componentName == app } && pack.findIcon(app)?.let { packs.load(it, density) } is FlatIcon }
            .map { it.packageName }
            .toSet()
    }

    internal fun isInstalled(packageName: String, user: UserHandle) = getActivities(packageName, user).isNotEmpty()

    internal fun getPackState() = packs.getState(settings.iconPackPackage.value)

    override fun registerIconChangeListener(listener: IconChangeListener, handler: Handler): SafeCloseable {
        val google = super.registerIconChangeListener(listener, handler)
        val ours = IconUpdates(context, handler, this, listener)
        return SafeCloseable {
            google.close()
            ours.close()
        }
    }

    /** An app was installed, updated or removed. If it has icons for others, they all have to be made again. */
    internal fun onPackageChanged(packageName: String) {
        packs.forget(packageName)
        calendars.forgetApps()
        val isUsed = packageName == settings.iconPackPackage.value ||
            (isThemed && packageName == settings.themedIconPackPackage.value) ||
            customIcons.getAll().values.any { it.pack == packageName }
        if (isUsed) settings.reload(Reload.ICONS)
    }
}
