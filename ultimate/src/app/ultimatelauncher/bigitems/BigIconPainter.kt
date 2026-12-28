package app.ultimatelauncher.bigitems

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.util.Log
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.icons.SymbolColor
import com.android.launcher3.DeviceProfile
import com.android.launcher3.LauncherAppState
import com.android.launcher3.Utilities
import com.android.launcher3.graphics.ThemeManager
import com.android.launcher3.icons.BitmapInfo
import com.android.launcher3.icons.BitmapRenderer
import com.android.launcher3.icons.CacheableShortcutInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import com.android.launcher3.popup.PopupPopulator
import com.android.launcher3.shortcuts.ShortcutRequest
import com.android.launcher3.util.ApplicationInfoWrapper
import kotlin.math.max

/** Paints the card of a big icon away from the main thread. */
class BigIconPainter(
    private val context: Context,
    private val profile: DeviceProfile,
    private val info: WorkspaceItemInfo,
    /** Where the card is inside the drawable. */
    private val body: RectF,
    private val isThemed: Boolean,
    private val wantsShortcuts: Boolean,
    private val isLive: Boolean,
) {
    fun paint(): BigIconCard.Art {
        val shortcuts = if (wantsShortcuts) loadShortcuts() else emptyList()
        val layout = CardLayout.create(body, shortcuts.size, Utilities.isRtl(context.resources))
        val drawable = if (isLive) null else loadIcon()
        val hasLogo = drawable != null && !BigIconCard.isLive(drawable)

        val card = Path().apply {
            val radius = BigItems.getCornerRadius(profile, body.width(), body.height())
            addRoundRect(body, radius, radius, Path.Direction.CW)
        }
        val bitmap = BitmapRenderer.createHardwareBitmap(body.width().toInt(), body.height().toInt()) { canvas ->
            canvas.translate(-body.left, -body.top)
            canvas.save()
            canvas.clipPath(card)
            when {
                drawable is AdaptiveIconDrawable -> drawAdaptive(canvas, drawable, layout.logo, hasLogo)

                drawable != null -> {
                    canvas.drawColor(getBackgroundColor(info.bitmap.color))
                    val size = layout.logo.width() * BigIconCard.LIVE_LOGO_SIZE
                    draw(canvas, drawable, layout.logo, size)
                }

                else -> canvas.drawColor(LauncherColors.folderIcon(context))
            }
            canvas.restore()
            shortcuts.zip(layout.shortcuts).forEach { (shortcut, slot) ->
                val icon = shortcut.newIcon(context, BitmapInfo.FLAG_NO_BADGE or themeFlag())
                SymbolColor.fit(icon, context, getBackgroundColor(info.bitmap.color))
                draw(canvas, icon, slot, slot.width())
            }
        }
        return BigIconCard.Art(bitmap, layout, shortcuts.take(layout.shortcuts.size), hasLogo)
    }

    private fun themeFlag() = if (isThemed) BitmapInfo.FLAG_THEMED else 0

    private fun loadIcon(): Drawable? = try {
        val icon = Utilities.loadFullDrawableWithoutTheme(context, info, 0, 0, arrayOfNulls(1))
        val themes = ThemeManager.INSTANCE.get(context).themeController
        if (icon is AdaptiveIconDrawable && isThemed && themes != null) {
            val themed = themes.createThemedAdaptiveIcon(context, icon, info.bitmap)
            if (themed != null && themed != icon) SymbolColor.fitLayers(themed, context, getBackgroundColor(info.bitmap.color))
            themed ?: icon
        } else {
            icon ?: info.newIcon(context, BitmapInfo.FLAG_NO_BADGE or themeFlag()).also { SymbolColor.fit(it, context, getBackgroundColor(info.bitmap.color)) }
        }
    } catch (e: Exception) {
        Log.w(TAG, "Can't load the icon of ${info.targetPackage}", e)
        null
    }

    private fun drawAdaptive(canvas: Canvas, icon: AdaptiveIconDrawable, logo: RectF, hasLogo: Boolean) {
        val background = icon.background
        val foreground = icon.foreground
        if (foreground != null && hasLogo && fillsItsLayer(foreground)) {
            // The foreground is a whole picture: a card in its color with the picture on it.
            canvas.drawColor(getBackgroundColor(info.bitmap.color))
            val size = logo.width() * BigIconCard.LIVE_LOGO_SIZE
            val radius = size * 0.24f
            val area = RectF(logo.centerX() - size / 2, logo.centerY() - size / 2, logo.centerX() + size / 2, logo.centerY() + size / 2)
            canvas.clipPath(Path().apply { addRoundRect(area, radius, radius, Path.Direction.CW) })
            background?.let { draw(canvas, it, logo, size * LAYER_SCALE) }
            draw(canvas, foreground, logo, size * LAYER_SCALE)
            return
        }
        if (background == null || background is ColorDrawable && Color.alpha(background.color) == 0) {
            canvas.drawColor(getBackgroundColor(info.bitmap.color))
        }
        background?.let { draw(canvas, it, body, max(body.width(), body.height()) * LAYER_SCALE) }
        if (hasLogo) foreground?.let { draw(canvas, it, logo, logo.width() * LAYER_SCALE) }
    }

    private fun draw(canvas: Canvas, drawable: Drawable, area: RectF, size: Float) {
        val bounds = Rect()
        RectF(area.centerX() - size / 2, area.centerY() - size / 2, area.centerX() + size / 2, area.centerY() + size / 2)
            .round(bounds)
        drawable.bounds = bounds
        drawable.draw(canvas)
    }

    /** Whether this layer is opaque up to its edges, so it can't be used as a logo on its own. */
    private fun fillsItsLayer(drawable: Drawable): Boolean {
        val size = 36
        val bitmap: Bitmap = createBitmap(size, size)
        try {
            drawable.setBounds(0, 0, size, size)
            drawable.draw(Canvas(bitmap))
        } catch (_: IllegalArgumentException) {
            // It holds a hardware bitmap.
            return false
        }
        val edge = size / 6
        val points = listOf(edge to edge, size - edge - 1 to edge, edge to size - edge - 1, size - edge - 1 to size - edge - 1)
        return points.all { (x, y) -> Color.alpha(bitmap[x, y]) > 200 }
    }

    private fun getBackgroundColor(color: Int): Int {
        val opaque = ColorUtils.setAlphaComponent(color, 255)
        return ColorUtils.blendARGB(opaque, Color.WHITE, 0.55f)
    }

    private fun loadShortcuts(): List<WorkspaceItemInfo> = try {
        val activity = info.targetComponent
        if (activity == null || !info.isAppItem()) {
            emptyList()
        } else {
            val wrapper = ApplicationInfoWrapper(context, activity.packageName, info.user)
            val found = ShortcutRequest(context, info.user).withContainer(activity).query(ShortcutRequest.PUBLISHED)
            val cache = LauncherAppState.getInstance(context).iconCache
            PopupPopulator.sortAndFilterShortcuts(found).take(MAX_SHORTCUTS).map { shortcut ->
                WorkspaceItemInfo(shortcut, context).also {
                    cache.getShortcutIcon(it, CacheableShortcutInfo(shortcut, wrapper))
                }
            }
        }
    } catch (e: Exception) {
        Log.w(TAG, "Can't load the shortcuts of ${info.targetPackage}", e)
        emptyList()
    }

    private fun WorkspaceItemInfo.isAppItem() = itemType == com.android.launcher3.LauncherSettings.Favorites.ITEM_TYPE_APPLICATION

    companion object {
        private const val TAG = "BigIconPainter"
        private const val MAX_SHORTCUTS = 3

        /** The layers of an adaptive icon are larger than the part that is shown. */
        private const val LAYER_SCALE = 1.5f
    }
}
