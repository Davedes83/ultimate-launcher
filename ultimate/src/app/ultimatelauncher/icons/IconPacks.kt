package app.ultimatelauncher.icons

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.dagger.ApplicationContext
import com.android.launcher3.dagger.LauncherAppComponent
import com.android.launcher3.dagger.LauncherAppSingleton
import com.android.launcher3.icons.ClockDrawableWrapper
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.util.DaggerSingletonObject
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/** The icon packs on the phone. Each is only read once, until it's updated. */
@LauncherAppSingleton
class IconPacks @Inject constructor(@ApplicationContext private val context: Context) {

    private val packs = ConcurrentHashMap<String, IconPack>()

    /** Null if it isn't installed. */
    operator fun get(packageName: String): IconPack? {
        if (packageName.isEmpty()) return null
        return packs[packageName] ?: IconPack.open(context, packageName)?.also { packs[packageName] = it }
    }

    /** Has to be called after an app was installed, updated or removed. */
    fun forget(packageName: String) {
        packs.remove(packageName)
    }

    /** The picture of an icon. */
    fun load(icon: PackIcon, density: Int): Drawable? {
        when (icon.pack) {
            PackIcon.APPS -> return loadFromApp(icon.name, density)
            PackIcon.PICTURES -> return OwnPictures.load(context, icon.name)
        }
        val pack = get(icon.pack) ?: return null
        val name = if (icon.type == PackIcon.Type.Calendar) "${icon.name}${CalendarIcons.today}" else icon.name
        val picture = pack.load(name, density) ?: return null
        val hands = pack.findHands(name)
        if (hands != null) {
            ClockDrawableWrapper.forHands(hands, picture)?.let { return it }
            if (picture is LayerDrawable) ClockDrawableWrapper.showTime(hands, picture.mutate() as LayerDrawable)
        }
        return keep(picture).withSymbols(getSymbolScale(pack))
    }

    private fun getSymbolScale(pack: IconPack) = pack.symbolScale * UltimateSettings.get(context).packSymbolSize.value

    private fun Drawable.withSymbols(scale: Float): Drawable {
        if (scale == 1f || this !is ShapedIcon) return this
        val symbol = foreground ?: return this
        // Pictures fill the whole icon, and no symbol may be cut off
        val size = SymbolSize.measure(this) ?: return this
        val fitting = SymbolSize.limit(scale, size)
        return ShapedIcon(background, InsetDrawable(symbol, (1 - fitting) / 2), themedLayer)
    }

    /** A saved icon of the pack is only used as long as this stays the same. */
    fun getState(packageName: String): String? = get(packageName)?.let { "${it.id}*${getSymbolScale(it)}" }

    private fun loadFromApp(name: String, density: Int): Drawable? {
        val app = ComponentKey.fromString(name) ?: return null
        return try {
            context.getSystemService(LauncherApps::class.java).resolveActivity(Intent().setComponent(app.componentName), app.user)?.getIcon(density)?.let(ShapedIcon::of)
        } catch (_: RuntimeException) {
            // The user can be locked, or was just removed
            null
        }
    }

    /** The app's own icon with the pack's frame around it, or null if the pack has none. */
    fun putInFrame(pack: IconPack, icon: Drawable, app: String, density: Int): Drawable? {
        val frame = pack.frame ?: return null
        return keep(BitmapDrawable(context.resources, frame.putAround(ShapedIcon.of(icon), app) { pack.load(it, density) }))
    }

    /** Adaptive icons still get the shape that the user chose. Others look the way the pack wants. */
    private fun keep(picture: Drawable): Drawable = ShapedIcon.of(picture).let { if (it is ShapedIcon) it else FlatIcon(it, keepsShape = true) }

    class Installed(val packageName: String, val label: String, val icon: Drawable)

    /** All apps that say they're an icon pack, for one launcher or another. */
    fun findInstalled(): List<Installed> = find(PACK_INTENTS)

    /** The ones with pictures for themed icons. */
    fun findThemed(): List<Installed> = find(listOf(Intent(context.getString(R.string.icon_packs_intent_name)))).filter { getThemedMapId(it.packageName) != Resources.ID_NULL }

    private fun getThemedMapId(packageName: String) = ThemedLayers.findMap(context, packageName)?.second ?: Resources.ID_NULL

    private fun find(intents: List<Intent>): List<Installed> {
        val packages = context.packageManager
        return intents.flatMap { packages.queryIntentActivities(it, PackageManager.GET_META_DATA) }
            .distinctBy { it.activityInfo.packageName }
            .map { with(it.activityInfo.applicationInfo) { Installed(packageName, loadLabel(packages).toString(), ShapedIcon.of(loadIcon(packages))) } }
            .sortedBy { it.label.lowercase() }
    }

    companion object {
        @JvmField
        val INSTANCE = DaggerSingletonObject(LauncherAppComponent::getIconPacks)

        /** Packs name the launchers that they were made for. Almost all of them name one of these. */
        private val PACK_INTENTS = listOf(
            Intent("com.novalauncher.THEME"),
            Intent("org.adw.launcher.icons.ACTION_PICK_ICON"),
            Intent("com.dlto.atom.launcher.THEME"),
            Intent(Intent.ACTION_MAIN).addCategory("com.anddoes.launcher.THEME"),
        )
    }
}
