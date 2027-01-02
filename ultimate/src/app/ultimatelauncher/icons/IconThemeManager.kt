package app.ultimatelauncher.icons

import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import app.ultimatelauncher.colors.Palettes
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.concurrent.annotations.Ui
import com.android.launcher3.dagger.ApplicationContext
import com.android.launcher3.dagger.LauncherAppSingleton
import com.android.launcher3.graphics.ShapeDelegate
import com.android.launcher3.graphics.ThemeManager
import com.android.launcher3.icons.mono.MonoIconThemeController
import com.android.launcher3.icons.mono.ThemedIconDrawable
import com.android.launcher3.shapes.IconShapeModel.Companion.DEFAULT_ICON_RADIUS
import com.android.launcher3.util.DaggerSingletonTracker
import com.android.launcher3.util.DisplayController
import com.android.launcher3.util.LooperExecutor
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/** Tells Google's code how the user wants icons and folders to look, and when that changes. */
@LauncherAppSingleton
class IconThemeManager @Inject constructor(
    @ApplicationContext private val context: Context,
    @Ui private val uiExecutor: LooperExecutor,
    prefs: LauncherPrefs,
    private val controllerFactory: IconControllerFactory,
    lifecycle: DaggerSingletonTracker,
) : ThemeManager(context, uiExecutor, prefs, controllerFactory, lifecycle) {

    private val settings = UltimateSettings.get(context)

    /** With each of these, all icons look different. */
    private val style = with(settings) { listOf(wrapAdaptiveIcons, coloredBackgroundLightness, shadowBGIcons, transparentIconBackground, forceIconMonochrome) }

    private val delegates = ConcurrentHashMap<IconShape, ShapeDelegate>()

    init {
        // This also sets the style, which has to be done before the first icon is made
        iconState

        val watched = with(settings) { style + listOf(iconShape, folderShape, launcherTheme, darkIcons) }
        val watching = watched.map { it.onChange { update() } }
        val palettes = Palettes.get(context)
        val paletteListener = Palettes.Listener(::update)
        palettes.addListener(paletteListener)
        val display = DisplayController.INSTANCE.get(context)
        val displayListener = DisplayController.DisplayInfoChangeListener { _, _, flags ->
            if (flags and DisplayController.CHANGE_NIGHT_MODE != 0) update()
        }
        display.addChangeListener(displayListener)
        // The display knows about dark mode a moment earlier than the app
        val configuration = object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) = update()

            @Deprecated("Android doesn't call it anymore")
            override fun onLowMemory() = Unit
        }
        context.registerComponentCallbacks(configuration)

        lifecycle.addCloseable {
            watching.forEach { it.close() }
            palettes.removeListener(paletteListener)
            display.removeChangeListener(displayListener)
            context.unregisterComponentCallbacks(configuration)
        }
    }

    private fun update() = uiExecutor.execute { verifyIconState() }

    /** For another shape of the folders, no icon has to be drawn again. That would take several seconds with many apps. */
    override fun onStateChanged(oldState: IconState, newState: IconState) {
        if (newState.copy(folderShape = oldState.folderShape) == oldState) {
            LauncherAppState.getInstance(context).model.rebindCallbacks()
        } else {
            super.onStateChanged(oldState, newState)
        }
    }

    override fun parseIconState(oldState: IconState?): IconState {
        val icons = settings.iconShape.value.now()
        val folders = settings.folderShape.value.now()
        applyStyle(icons)

        // This also covers changes that Google's code makes
        val themeController = controllerFactory.createThemeController()?.let { if (settings.forceIconMonochrome.value) ALL_THEMED else THEMED }
        val colors = if (themeController != null) ThemedIconDrawable.getColors(context).joinToString() else ""
        return IconState(
            // Saved icons are only used as long as this stays the same
            iconMask = (style.map { it.value } + icons.outline + colors + if (IconStyle.isDark) DarkIcon.VERSION else false).joinToString(":"),
            folderRadius = 1f,
            themeController = themeController,
            iconShape = icons.getDelegate(),
            folderShape = folders.getDelegate(),
            shapeRadius = DEFAULT_ICON_RADIUS,
        )
    }

    /** The phone can get another shape while the launcher runs. */
    private fun IconShape.now() = if (isFromPhone) IconShape.ofPhone(context) else this

    /** Making one takes a while. There are only two at a time. */
    private fun IconShape.getDelegate() = delegates.getOrPut(this) {
        if (delegates.size > 4) delegates.clear()
        toDelegate()
    }

    private fun applyStyle(shape: IconShape) {
        IconStyle.mask = shape.getPath()
        IconStyle.isReshapingFlatIcons = settings.wrapAdaptiveIcons.value
        IconStyle.backgroundLightness = settings.coloredBackgroundLightness.value
        IconStyle.hasShadow = settings.shadowBGIcons.value
        IconStyle.isDark = settings.darkIcons.value.areDark(context)
        IconStyle.isThemedBackgroundClear = settings.transparentIconBackground.value
    }

    private companion object {
        // They have to be the same objects each time, or it would look like a change
        val THEMED = MonoIconThemeController()
        val ALL_THEMED = MonoIconThemeController(shouldForceThemeIcon = true)
    }
}
