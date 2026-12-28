package app.ultimatelauncher.icons

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageItemInfo
import android.content.pm.PackageManager
import android.content.res.Resources
import android.content.res.XmlResourceParser
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.Log
import android.util.Xml
import app.ultimatelauncher.icons.IconPack.Companion.forEachTag
import com.android.launcher3.icons.IconProvider.ThemeData
import java.io.IOException
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException

/** Finds the one-colored pictures that themed icons are made from. */
internal object ThemedLayers {
    private const val TAG = "ThemedLayers"

    /** A list of apps with a picture for each, in the launcher itself or in an app with themed icons. */
    fun findMap(context: Context, packageName: String): Pair<Resources, Int>? {
        val resources = try {
            context.packageManager.getResourcesForApplication(packageName)
        } catch (_: PackageManager.NameNotFoundException) {
            return null
        }

        @SuppressLint("DiscouragedApi")
        val id = resources.getIdentifier("grayscale_icon_map", "xml", packageName)
        return if (id == Resources.ID_NULL) null else resources to id
    }

    fun readMap(context: Context, packageName: String): Map<String, ThemeData> {
        val (resources, id) = findMap(context, packageName) ?: return emptyMap()
        val layers = HashMap<String, ThemeData>()
        try {
            resources.getXml(id).use { file ->
                file.forEachTag {
                    if (file.name != "icon") return@forEachTag
                    val app = file.getAttributeValue(null, "package").orEmpty()
                    val picture = file.getAttributeResourceValue(null, "drawable", Resources.ID_NULL)
                    if (app.isNotEmpty() && picture != Resources.ID_NULL) layers[app] = ThemeData(resources, picture)
                }
            }
        } catch (e: IOException) {
            Log.e(TAG, "Can't read the themed icons of $packageName", e)
        } catch (e: XmlPullParserException) {
            Log.e(TAG, "Can't read the themed icons of $packageName", e)
        }
        return layers
    }

    /** Reads the layer that is in the app's own icon. Before Android 13, the system leaves it out. */
    fun readFromApp(context: Context, info: PackageItemInfo): Drawable? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU || info.icon == Resources.ID_NULL) return null
        return try {
            val resources = context.packageManager.getResourcesForApplication(info.packageName)
            resources.getXml(info.icon).use { it.findLayer(resources) }
        } catch (_: PackageManager.NameNotFoundException) {
            null
        } catch (_: Resources.NotFoundException) {
            // Older icons are pictures
            null
        } catch (e: IOException) {
            Log.w(TAG, "Can't read the icon of ${info.packageName}", e)
            null
        } catch (e: XmlPullParserException) {
            Log.w(TAG, "Can't read the icon of ${info.packageName}", e)
            null
        }
    }

    private fun XmlResourceParser.findLayer(resources: Resources): Drawable? {
        while (next() != XmlPullParser.END_DOCUMENT) {
            if (eventType != XmlPullParser.START_TAG || name != "monochrome") continue
            val picture = getAttributeResourceValue("http://schemas.android.com/apk/res/android", "drawable", Resources.ID_NULL)
            if (picture != Resources.ID_NULL) return resources.getDrawable(picture, null)
            // The picture can also be inside of the tag
            while (next() != XmlPullParser.END_DOCUMENT && eventType != XmlPullParser.END_TAG) {
                if (eventType == XmlPullParser.START_TAG) return Drawable.createFromXmlInner(resources, this, Xml.asAttributeSet(this), null)
            }
            return null
        }
        return null
    }
}
