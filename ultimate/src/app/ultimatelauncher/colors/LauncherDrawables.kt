package app.ultimatelauncher.colors

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.ColorUtils
import com.android.launcher3.R

/** Backgrounds from the resources in the colors of the launcher. */
object LauncherDrawables {

    // Home screen

    /** The pencil on a widget that has settings. */
    @JvmStatic
    fun editWidgetButton(context: Context): Drawable = context.load(R.drawable.widget_reconfigure_button_frame).apply {
        val (circle, pencil) = (this as LayerDrawable).let { it.getDrawable(0) to it.getDrawable(1) }
        circle.setTint(LauncherColors.button(context))
        pencil.setTint(LauncherColors.textOnButton(context))
    }

    @JvmStatic
    fun page(context: Context) = context.load(R.drawable.bg_celllayout, LauncherColors.accent(context))

    /** Remove, uninstall and so on at the top while something is dragged. */
    @JvmStatic
    fun dropTarget(context: Context) = context.load(R.drawable.drop_target_background, LauncherColors.onWallpaper(context))

    @JvmStatic
    fun folder(context: Context) = context.loadShape(R.drawable.round_rect_folder, LauncherColors.folder(context))

    /** The message at the bottom, for example after something was removed. */
    @JvmStatic
    fun message(context: Context) = context.loadShape(R.drawable.round_rect_primary, LauncherColors.background(context))

    @JvmStatic
    fun singleMenuRow(context: Context) = context.loadShape(R.drawable.single_item_primary, LauncherColors.menu(context))

    @JvmStatic
    fun middleMenuRow(context: Context) = context.loadShape(R.drawable.middle_item_primary, LauncherColors.menu(context))

    // List of widgets

    @JvmStatic
    fun widgetSheet(context: Context) = context.loadShape(R.drawable.bg_widgets_full_sheet, LauncherColors.background(context))

    /** The sheet with the widgets of one app. */
    @JvmStatic
    fun smallWidgetSheet(context: Context) = context.loadShape(R.drawable.bg_rounded_corner_bottom_sheet, LauncherColors.surface(context))

    @JvmStatic
    fun widgetSearch(context: Context) = context.loadShape(R.drawable.bg_widgets_searchbox, LauncherColors.surface(context))

    /** Behind the text of our own widgets if they have no glass. */
    fun ownWidget(context: Context, @DrawableRes shape: Int) = context.load(shape, LauncherColors.plain(context, ColorLook.of(context).isDark))

    /** Behind widgets that are shown together: suggested ones, and those of one app. */
    @JvmStatic
    fun widgetCard(context: Context) = context.loadShape(R.drawable.widgets_surface_background, LauncherColors.listRow(context))

    @JvmStatic
    fun widgetHeader(context: Context) = context.loadSelectable(R.drawable.bg_widgets_header, LauncherColors.listRow(context))

    @JvmStatic
    fun widgetRow(context: Context) = context.loadSelectable(R.drawable.bg_widgets_content, LauncherColors.listRow(context))

    @JvmStatic
    fun addWidgetButton(context: Context) = context.load(R.drawable.widget_cell_add_button_background, LauncherColors.button(context))

    // App drawer and work apps

    /** On glass, the other tab gets darker behind light [glassText] and brighter behind dark one. */
    @JvmStatic
    fun drawerTab(context: Context, @ColorInt glassText: Int?): Drawable {
        val unselected = when {
            glassText == null -> LauncherColors.surface(context)
            ColorUtils.calculateLuminance(glassText) > 0.5 -> Color.BLACK
            else -> Color.WHITE
        }
        return context.loadSelectable(R.drawable.all_apps_tabs_background, LauncherColors.selectedTab(context), unselected)
    }

    @JvmStatic
    @JvmOverloads
    fun workCard(context: Context, @ColorInt color: Int = LauncherColors.card(context)) = context.loadShape(R.drawable.work_card, color)

    @JvmStatic
    fun pauseWorkButton(context: Context) = context.loadButton(R.drawable.work_mode_fab_background)

    @JvmStatic
    fun workScheduleButton(context: Context) = context.loadButton(R.drawable.work_scheduler_background)

    // Helpers

    private fun Context.load(@DrawableRes id: Int): Drawable = checkNotNull(AppCompatResources.getDrawable(this, id)).mutate()

    private fun Context.load(@DrawableRes id: Int, @ColorInt tint: Int) = load(id).apply { setTint(tint) }

    private fun Context.loadShape(@DrawableRes id: Int, @ColorInt color: Int) = (load(id) as GradientDrawable).apply { setColor(color) }

    private fun Context.loadButton(@DrawableRes id: Int): Drawable = load(id).apply {
        ((this as? RippleDrawable)?.getDrawable(0) as? GradientDrawable)?.setColor(LauncherColors.button(this@loadButton))
    }

    private fun Context.loadSelectable(
        @DrawableRes id: Int,
        @ColorInt selected: Int,
        @ColorInt unselected: Int = LauncherColors.surface(this),
    ) = StateListDrawable().apply {
        setEnterFadeDuration(FADE_MILLIS)
        addState(intArrayOf(android.R.attr.state_selected), load(id, selected))
        addState(intArrayOf(), load(id, unselected))
    }

    private const val FADE_MILLIS = 100
}
