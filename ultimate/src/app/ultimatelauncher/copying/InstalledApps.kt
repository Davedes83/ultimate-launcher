package app.ultimatelauncher.copying

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Process
import android.os.UserHandle
import android.util.Log
import androidx.annotation.WorkerThread
import androidx.core.graphics.drawable.toBitmap
import kotlin.math.abs

/** Finds the app of an icon from its name, because that's all that another launcher tells. */
internal class InstalledApps @WorkerThread constructor(context: Context, private val launcher: String) {
    private val user: UserHandle = Process.myUserHandle()
    private val byName: Map<String, List<LauncherActivityInfo>> = context.getSystemService(LauncherApps::class.java)
        .getActivityList(null, user)
        .groupBy { it.label.toString().simple() }

    fun hasName(text: String) = text.simple() in byName

    /** Returns the name without what comes after it, for example how many messages there are, or null if there's no such app. */
    fun findName(text: String): String? {
        if (hasName(text)) return text.trim()
        return text.indices.reversed().asSequence()
            .filter { text[it] in SEPARATORS }
            .map { text.take(it).trim() }
            .firstOrNull(::hasName)
    }

    fun isAmbiguous(name: String) = byName[name.simple()].orEmpty().size > 1

    /**
     * @param picture of the icon on the screen. The app whose icon has the same colors is the right one. Otherwise
     * it's more likely to be from the maker of the launcher.
     */
    fun find(name: String, picture: IconColors?): ComponentName? {
        val apps = byName[name.simple()].orEmpty()
        if (apps.size <= 1) return apps.firstOrNull()?.componentName
        return apps.maxBy { app ->
            val likeness = picture?.compare(IconColors.of(app.getIcon(0).toBitmap(ICON_SIZE, ICON_SIZE))) ?: 0f
            likeness + if (isFromSameMaker(app.componentName.packageName)) 0.1f else 0f
        }.componentName
    }

    private fun isFromSameMaker(app: String): Boolean {
        val makers = MAKERS.firstOrNull { names -> names.any(launcher::startsWith) } ?: return false
        return makers.any(app::startsWith)
    }

    companion object {
        private const val ICON_SIZE = 48
        private const val SEPARATORS = ",،、，.\n:("
        private val MAKERS = listOf(
            listOf("com.sec.", "com.samsung."),
            listOf("com.google.", "com.android."),
            listOf("com.miui.", "com.xiaomi.", "com.mi."),
            listOf("com.oppo.", "com.oplus.", "com.coloros.", "com.heytap.", "net.oneplus.", "com.oneplus."),
            listOf("com.huawei.", "com.hihonor."),
            listOf("com.motorola."),
            listOf("com.vivo.", "com.bbk."),
        )

        /** Finds a widget from its app, its name and its size on the screen in dp. */
        fun findWidget(context: Context, widgetPackage: String, name: String, width: Float, height: Float): ComponentName? {
            val widgets = try {
                AppWidgetManager.getInstance(context).getInstalledProvidersForProfile(Process.myUserHandle()).filter { it.provider.packageName == widgetPackage }
            } catch (e: RuntimeException) {
                Log.w("InstalledApps", "Can't find the widgets of $widgetPackage", e)
                return null
            }
            val density = context.resources.displayMetrics.density
            val withName = widgets.filter { it.loadLabel(context.packageManager).simple() == name.simple() }
            return withName.ifEmpty { widgets }.minByOrNull { abs(it.minWidth / density - width) + abs(it.minHeight / density - height) }?.provider
        }
    }
}

private fun String.simple() = trim().lowercase()

/** How much there is of each color in an icon. */
internal class IconColors private constructor(private val amounts: FloatArray) {

    /** From 0 to 1. */
    fun compare(other: IconColors): Float {
        var same = 0f
        amounts.forEachIndexed { index, amount -> same += minOf(amount, other.amounts[index]) }
        return same
    }

    companion object {
        private const val HUES = 18
        private const val STEP = 2

        /** @param area is the part of the [picture] with the icon. */
        fun of(picture: Bitmap, area: Rect = Rect(0, 0, picture.width, picture.height)): IconColors {
            // Black, gray and white come after the colors
            val amounts = FloatArray(HUES + 3)
            val hsv = FloatArray(3)
            var count = 0
            for (y in area.top.coerceAtLeast(0) until area.bottom.coerceAtMost(picture.height) step STEP) {
                for (x in area.left.coerceAtLeast(0) until area.right.coerceAtMost(picture.width) step STEP) {
                    val color = picture.getPixel(x, y)
                    if (color ushr 24 < 128) continue
                    android.graphics.Color.colorToHSV(color, hsv)
                    val index = when {
                        hsv[2] < 0.2f -> HUES
                        hsv[1] < 0.2f -> if (hsv[2] > 0.8f) HUES + 2 else HUES + 1
                        else -> (hsv[0] / 360 * HUES).toInt().coerceIn(0, HUES - 1)
                    }
                    amounts[index]++
                    count++
                }
            }
            for (index in amounts.indices) amounts[index] /= count.coerceAtLeast(1)
            return IconColors(amounts)
        }
    }
}
