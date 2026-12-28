package app.ultimatelauncher.colors

import android.app.WallpaperColors
import android.content.Context
import android.util.SparseIntArray
import android.widget.RemoteViews
import androidx.annotation.Keep
import androidx.annotation.RequiresApi
import com.android.launcher3.widget.LocalColorExtractor

/** Gives widgets the colors of the launcher instead of those of the phone. Google's code makes one for each widget. */
@RequiresApi(31)
@Keep // Its name is in the resources
class WidgetColors(context: Context) : LocalColorExtractor() {
    private val palettes = Palettes.get(context)
    private val paletteListener = Palettes.Listener(::update)
    private var listener: Listener? = null

    override fun setListener(listener: Listener?) {
        this.listener = listener
        palettes.removeListener(paletteListener)
        if (listener == null) return
        palettes.addListener(paletteListener)
        update()
    }

    private fun update() {
        listener?.onColorsChanged(palettes.current.toResources())
    }

    override fun generateColorsOverride(colors: WallpaperColors?): SparseIntArray = palettes.current.toResources()

    override fun applyColorsOverride(base: Context, colors: WallpaperColors?) = applyColorsOverride(base, generateColorsOverride(colors))

    override fun applyColorsOverride(base: Context, override: SparseIntArray) {
        RemoteViews.ColorResources.create(base, override)?.apply(base)
    }
}
