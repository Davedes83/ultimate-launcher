package app.ultimatelauncher.wallpaper

import android.graphics.RectF
import android.view.View
import android.view.ViewTreeObserver
import androidx.core.view.children
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import app.ultimatelauncher.apps.ItemHost
import app.ultimatelauncher.colors.ColorLook
import app.ultimatelauncher.colors.Readable
import app.ultimatelauncher.glance.GlanceRow
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.icons.SymbolColor
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.util.observeWindow
import com.android.launcher3.BubbleTextView
import com.android.launcher3.CellLayout
import com.android.launcher3.Launcher
import com.android.launcher3.apppairs.AppPairIcon
import com.android.launcher3.folder.FolderIcon

/**
 * All texts and symbols that are right on the wallpaper have the same color: dark on a bright one and light on all
 * others, see [HomeTone]. This helps where the wallpaper has almost the same brightness as they have.
 */
class HomeTexts(private val launcher: Launcher) :
    WallpaperLook.Listener,
    ViewTreeObserver.OnGlobalLayoutListener,
    DefaultLifecycleObserver {

    private val settings = UltimateSettings.get(launcher)
    private val behind = WallpaperBehind(launcher)
    private val bars = BarSymbols(launcher)

    /** The home screen starts again when this changes. */
    private val hasDarkText = ColorLook.of(launcher).hasDarkText
    private val area = RectF()

    fun start() {
        launcher.lifecycle.addObserver(this)
        settings.darkStatusBar.onChange(launcher, bars::update)
        WallpaperLook.get(launcher).addListener(this)
        launcher.dragLayer.observeWindow({ addOnGlobalLayoutListener(this@HomeTexts) }, { removeOnGlobalLayoutListener(this@HomeTexts) })
        bars.update()
    }

    /** The glass may have changed in the settings, and that can need another color. */
    override fun onStart(owner: LifecycleOwner) {
        if (!restartIfNeeded()) bars.update()
    }

    private fun restartIfNeeded(): Boolean {
        if (HomeTone.hasDarkText(launcher) == hasDarkText) return false
        (launcher as? HomeActivity)?.recreate()
        return true
    }

    override fun onDestroy(owner: LifecycleOwner) {
        WallpaperLook.get(launcher).removeListener(this)
    }

    /** Android can tell about a new wallpaper after the home screen has started with it. */
    override fun onWallpaperChanged() {
        if (!restartIfNeeded()) update()
    }

    /** Something may have another place now. This comes before it's drawn there. */
    override fun onGlobalLayout() = update()

    private fun update() {
        bars.update()
        if (!behind.isExact || launcher.workspace.width == 0) return
        launcher.workspace.children.forEach { page -> (page as? CellLayout)?.shortcutsAndWidgets?.children?.forEach(::updateItem) }
        launcher.hotseat?.shortcutsAndWidgets?.children?.forEach(::updateItemInDock)
    }

    // Names

    private fun updateItem(view: View) {
        if (view is GlanceRow) {
            settings.smartspacePosition.value.getTextArea(view.width, view.height, view.layoutDirection == View.LAYOUT_DIRECTION_RTL, area)
            view.setNeedsHalo(!Readable.isClear(hasDarkText, behind.getColor(view, area)))
        } else {
            findName(view)?.let(::updateHalo)
            // The icons in a widget
            ItemHost.find(view)?.mapOverItems { _, icon ->
                findName(icon)?.let(::updateHalo)
                false
            }
        }
    }

    private fun updateHalo(name: BubbleTextView) = name.setNeedsHalo(!Readable.isClear(hasDarkText, findColor(name)))

    private fun findName(view: View): BubbleTextView? = when (view) {
        is BubbleTextView -> view
        is FolderIcon -> view.folderName
        is AppPairIcon -> view.titleTextView
        else -> null
    }

    /** The color of the wallpaper behind the [name]. */
    private fun findColor(name: BubbleTextView): Int {
        // Only the text, because the icon has its own colors. Without a text, the icon can be a symbol
        val top = if (name.text.isNullOrEmpty()) 0 else name.compoundPaddingTop.coerceAtMost(name.height * 2 / 3)
        area.set(0f, top.toFloat(), name.width.toFloat(), name.height.toFloat())
        return behind.getColor(name, area)
    }

    /** The dock can have a color of its own that needs other names. */
    private fun updateItemInDock(view: View) {
        val name = findName(view) ?: return
        val wallpaper = findColor(name)
        val color = SymbolColor.findDockOver(launcher, wallpaper) ?: wallpaper
        val isDark = Readable.fitTone(hasDarkText, color)
        name.setHasDarkText(isDark)
        name.setNeedsHalo(!Readable.isClear(isDark, color))
    }
}
