package app.ultimatelauncher.folder

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import androidx.core.graphics.withTranslation
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.Utilities
import com.android.launcher3.folder.FolderIcon
import com.android.launcher3.folder.PreviewItemDrawingParams
import com.android.launcher3.graphics.ThemeManager
import com.android.launcher3.model.data.FolderInfo

/** A tiny folder on the icon of the folder around it. */
class InnerFolderPicture(icon: FolderIcon, folder: FolderInfo) : Drawable() {
    private val apps = FolderSorting.sort(icon.context, folder).take(4).mapNotNull { app ->
        PreviewItemDrawingParams(0f, 0f, 0f).also { icon.previewItemManager.setDrawable(it, app) }.drawable
    }
    private val isRtl = Utilities.isRtl(icon.resources)
    private val shape = ThemeManager.INSTANCE.get(icon.context).folderShape
    private val plate = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        val glass = UltimateSettings.get(icon.context).folderGlass.getLook(icon.context)
        color = when {
            glass == null -> InnerFolders.getPlateColor(LauncherColors.folderIcon(icon.context))
            glass.isDark -> InnerFolders.getPlateColor(android.graphics.Color.BLACK)
            else -> InnerFolders.getPlateColor(android.graphics.Color.WHITE)
        }
    }

    override fun draw(canvas: Canvas) {
        val size = bounds.width().toFloat()
        val margin = size * MARGIN
        shape.drawShape(canvas, bounds.left + margin, bounds.top + margin, size / 2 - margin, plate)
        val appSize = size * APP_SIZE
        apps.forEachIndexed { index, app ->
            val column = if (isRtl) 1 - index % 2 else index % 2
            val x = bounds.left + size / 2 + (column - 0.5f) * size * DISTANCE - appSize / 2
            val y = bounds.top + size / 2 + (index / 2 - 0.5f) * size * DISTANCE - appSize / 2
            // Some of them always have their usual size, whatever their bounds are
            canvas.withTranslation(x, y) {
                val scale = appSize / app.bounds.width().coerceAtLeast(1)
                scale(scale, scale)
                translate(-app.bounds.left.toFloat(), -app.bounds.top.toFloat())
                app.draw(this)
            }
        }
    }

    override fun getIntrinsicWidth() = bounds.width()

    override fun getIntrinsicHeight() = bounds.height()

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    private companion object {
        /** Everything in relation to the size of the icon. */
        const val MARGIN = 0.04f
        const val APP_SIZE = 0.34f
        const val DISTANCE = 0.38f
    }
}
