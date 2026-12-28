package app.ultimatelauncher.icons

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.util.Log
import android.util.Xml
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException

/**
 * An installed app with icons for other apps. All launchers use the same two files in it: appfilter says which icon
 * belongs to which app, and drawable lists all icons to choose from.
 */
class IconPack private constructor(private val resources: Resources, private val packageName: String, val label: String, version: String) {

    /** Changes when the pack is updated. */
    val id = "$packageName@$version"

    private val ids = ConcurrentHashMap<String, Int>()

    private val filter by lazy { AppFilter().also { filter -> read("appfilter", filter::add) } }

    /** What the pack puts around the icons of apps that it doesn't know. */
    val frame: IconFrame? get() = filter.frame

    /** The icon for this app, or null if the pack has none. */
    fun findIcon(app: ComponentName): PackIcon? {
        filter.calendars[app]?.let { return PackIcon(packageName, it, label = it, PackIcon.Type.Calendar) }
        return filter.icons[app]?.let { PackIcon(packageName, it) }
    }

    /** Apps whose icon shows the day. */
    val calendarApps get() = filter.calendars.keys

    /** Apps whose icon shows the time. */
    val clockApps by lazy { filter.icons.filterValues { it in filter.clocks }.keys }

    fun findHands(icon: String): ClockHands? = filter.clocks[icon]

    fun load(icon: String, density: Int): Drawable? {
        val id = findId(icon)
        if (id == Resources.ID_NULL) return null
        return try {
            resources.getDrawableForDensity(id, density, null)
        } catch (e: Resources.NotFoundException) {
            Log.w(TAG, "$packageName has a broken icon: $icon", e)
            null
        }
    }

    @SuppressLint("DiscouragedApi")
    private fun findId(icon: String) = ids.getOrPut(icon) {
        resources.getIdentifier(icon, "drawable", packageName).takeIf { it != Resources.ID_NULL } ?: resources.getIdentifier(icon, "mipmap", packageName)
    }

    /** How large most symbols are, or null if most icons aren't a symbol on a background. */
    private val symbolSize by lazy {
        val icons = filter.icons.values.distinct().sorted()
        val samples = icons.indices.step((icons.size / SAMPLES).coerceAtLeast(1)).take(SAMPLES)
        val sizes = samples.mapNotNull { (load(icons[it], SAMPLE_DENSITY) as? AdaptiveIconDrawable)?.let(SymbolSize::measure) }.sorted()
        if (sizes.size > samples.size / 2) sizes[sizes.size / 2] else null
    }

    val hasSymbols get() = symbolSize != null

    /**
     * How much larger the symbols on the icons have to be to fit to those of other apps. Some packs leave a lot of space
     * around them. All icons of a pack get the same, so they still fit together.
     */
    val symbolScale get() = symbolSize?.let(SymbolSize::findScale) ?: 1f

    /** Finds out which icon the pack's own app means. */
    fun findIcon(resourceName: String): PackIcon? {
        @SuppressLint("DiscouragedApi")
        val id = resources.getIdentifier(resourceName, null, null)
        return if (id == Resources.ID_NULL) null else PackIcon(packageName, resources.getResourceEntryName(id))
    }

    /** All icons to choose from, in the order and with the titles that the pack has for them. */
    fun getSections(): List<Section> {
        val sections = mutableListOf(Section(null, mutableListOf()))
        read("drawable") { tag ->
            when (tag.name) {
                "category" -> tag["title"]?.let { sections += Section(it, mutableListOf()) }
                "item" -> tag["drawable"]?.takeIf { findId(it) != Resources.ID_NULL }?.let { sections.last().add(PackIcon(packageName, it)) }
            }
        }
        // Not all packs have the list
        if (sections.all { it.icons.isEmpty() }) return listOf(Section(null, filter.icons.values.toSortedSet().map { PackIcon(packageName, it) }))
        return sections.filter { it.icons.isNotEmpty() }
    }

    class Section(val title: String?, val icons: List<PackIcon>) {
        internal fun add(icon: PackIcon) {
            (icons as MutableList).add(icon)
        }
    }

    private fun read(file: String, onTag: (XmlPullParser) -> Unit) {
        try {
            @SuppressLint("DiscouragedApi")
            val id = resources.getIdentifier(file, "xml", packageName)
            if (id != Resources.ID_NULL) {
                resources.getXml(id).use { it.forEachTag(onTag) }
            } else {
                resources.assets.open("$file.xml").use { stream ->
                    Xml.newPullParser().apply { setInput(stream, null) }.forEachTag(onTag)
                }
            }
        } catch (e: IOException) {
            Log.w(TAG, "$packageName has no $file", e)
        } catch (e: XmlPullParserException) {
            // Everything before the mistake can still be used
            Log.w(TAG, "$packageName has a mistake in $file", e)
        }
    }

    private class AppFilter {
        val icons = HashMap<ComponentName, String>()
        val calendars = HashMap<ComponentName, String>()
        val clocks = HashMap<String, ClockHands>()
        private val backs = mutableListOf<String>()
        private val masks = mutableListOf<String>()
        private val covers = mutableListOf<String>()
        private var scale = 1f

        val frame get() = if (backs.isEmpty() && masks.isEmpty() && covers.isEmpty()) null else IconFrame(backs, masks, covers, scale)

        fun add(tag: XmlPullParser) {
            when (tag.name) {
                "item" -> icons.addApp(tag, "drawable")

                "calendar" -> calendars.addApp(tag, "prefix")

                "dynamic-clock" -> tag["drawable"]?.let { icon ->
                    fun number(name: String, default: Int) = tag[name]?.toIntOrNull() ?: default
                    clocks[icon] = ClockHands(
                        number("hourLayerIndex", ClockHands.NONE),
                        number("minuteLayerIndex", ClockHands.NONE),
                        number("secondLayerIndex", ClockHands.NONE),
                        number("defaultHour", 0),
                        number("defaultMinute", 0),
                        number("defaultSecond", 0),
                    )
                }

                "iconback" -> backs += tag.getPictures()

                "iconmask" -> masks += tag.getPictures()

                "iconupon" -> covers += tag.getPictures()

                "scale" -> tag["factor"]?.toFloatOrNull()?.takeIf { it > 0 }?.let { scale = it }
            }
        }

        private fun HashMap<ComponentName, String>.addApp(tag: XmlPullParser, attribute: String) {
            val app = tag["component"]?.removeSurrounding("ComponentInfo{", "}")?.let(ComponentName::unflattenFromString) ?: return
            put(app, tag[attribute]?.takeIf { it.isNotEmpty() } ?: return)
        }

        /** They're called img, img1, img2 and so on. */
        private fun XmlPullParser.getPictures() = (0 until attributeCount).filter { getAttributeName(it).startsWith("img") }.map(::getAttributeValue)
    }

    companion object {
        private const val TAG = "IconPack"
        private const val SAMPLES = 15
        private const val SAMPLE_DENSITY = 320

        /** Null if it isn't installed. */
        fun open(context: Context, packageName: String): IconPack? = try {
            val packages = context.packageManager
            val info = packages.getPackageInfo(packageName, 0)
            val app = packages.getApplicationInfo(packageName, 0)
            IconPack(packages.getResourcesForApplication(app), packageName, app.loadLabel(packages).toString(), "${info.lastUpdateTime}")
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }

        internal operator fun XmlPullParser.get(attribute: String): String? = getAttributeValue(null, attribute)

        internal fun XmlPullParser.forEachTag(onTag: (XmlPullParser) -> Unit) {
            while (true) {
                when (next()) {
                    XmlPullParser.END_DOCUMENT -> return
                    XmlPullParser.START_TAG -> onTag(this)
                }
            }
        }
    }
}
