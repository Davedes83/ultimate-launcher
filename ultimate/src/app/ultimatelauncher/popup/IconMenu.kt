package app.ultimatelauncher.popup

import android.content.Context
import android.content.Intent
import android.os.Process
import android.view.View
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import app.ultimatelauncher.apps.AppStore
import app.ultimatelauncher.bigitems.BigItemSheet
import app.ultimatelauncher.drawer.DrawerGroupSheet
import app.ultimatelauncher.gestures.OpenApp
import app.ultimatelauncher.home.launcherNullable
import app.ultimatelauncher.lock.AppLock
import app.ultimatelauncher.pairs.AppPairs
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.sheets.AppSheet
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.R
import com.android.launcher3.SecondaryDropTarget
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.popup.SystemShortcut
import com.android.launcher3.popup.SystemShortcut.Factory
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.views.Snackbar
import java.util.stream.Stream

/** A row in the menu of an icon. */
private class Row(launcher: Launcher, @DrawableRes symbol: Int, @StringRes label: Int, item: ItemInfo, icon: View, private val onTap: (View) -> Unit) : SystemShortcut<Launcher>(symbol, label, launcher, item, icon) {
    override fun onClick(row: View) = onTap(row)
}

/** The icon that is held, and what the entries of its menu have to know about it. */
private class HeldIcon(val launcher: Launcher, val item: ItemInfo, val icon: View) {
    val settings = UltimateSettings.get(launcher)
    val name get() = item.title?.toString().orEmpty()

    /** Null for shortcuts and folders. */
    val app: ComponentKey? = item.takeIf { it.itemType == Favorites.ITEM_TYPE_APPLICATION }?.targetComponent?.let { ComponentKey(it, item.user) }
    val isOnHome get() = item.container == Favorites.CONTAINER_DESKTOP || item.container == Favorites.CONTAINER_HOTSEAT || item.container > 0

    /** Null while it is being installed. */
    fun findAppInfo(): AppInfo? = item as? AppInfo ?: app?.let(launcher.appsView.appsStore::getApp)

    fun closeMenu() = AbstractFloatingView.closeAllOpenViews(launcher)

    fun say(@StringRes text: Int, undo: () -> Unit) = Snackbar.show(launcher, launcher.getString(text, name), R.string.undo, {}, undo)
}

/**
 * What the menu of an icon can contain.
 *
 * @property isChange is not possible while the home screen is locked.
 */
enum class IconMenuEntry(
    override val id: String,
    @param:StringRes override val label: Int,
    @param:StringRes override val summary: Int,
    @param:DrawableRes override val symbol: Int,
    override val isInitial: Boolean = true,
    private val isChange: Boolean = true,
) : MenuEntry {
    INFO("info", R.string.app_info_drop_target_label, R.string.icon_menu_info_description, SystemShortcut.AppInfo.getDrawableId(), isChange = false),
    EDIT("edit", R.string.action_customize, R.string.icon_menu_edit_description, R.drawable.ic_edit),
    WIDGETS("widgets", R.string.widget_button_text, R.string.icon_menu_widgets_description, SystemShortcut.Widgets.getDrawableId()),
    SIZE("size", R.string.item_size, R.string.item_size_menu_description, R.drawable.ic_item_size),
    PAIR("pair", R.string.app_pair_create, R.string.app_pair_menu_description, R.drawable.ic_app_pair),
    GROUP("group", R.string.icon_menu_group, R.string.icon_menu_group_description, R.drawable.ic_category, isChange = false),
    REMOVE("remove", R.string.remove_drop_target_label, R.string.icon_menu_remove_description, R.drawable.ic_remove_no_shadow),
    UNINSTALL("uninstall", R.string.uninstall_drop_target_label, R.string.icon_menu_uninstall_description, R.drawable.ic_uninstall_no_shadow),
    STORE("store", R.string.open_in_store_drop_target_label, R.string.icon_menu_store_description, R.drawable.ic_open_in_store, isChange = false),
    NEVER_SUGGEST("never_suggest", R.string.dismiss_prediction_label, R.string.icon_menu_never_suggest_description, R.drawable.ic_block_no_shadow),
    CHANGE_ICON("icon", R.string.icon_menu_change_icon, R.string.icon_menu_change_icon_description, R.drawable.ic_shapes, isInitial = false),
    HIDE("hide", R.string.icon_menu_hide, R.string.icon_menu_hide_description, R.drawable.ic_visibility_off, isInitial = false),
    LOCK("lock", R.string.app_lock_app, R.string.app_lock_app_description, R.drawable.ic_lock, isInitial = false),
    PANEL("panel", R.string.icon_menu_panel, R.string.icon_menu_panel_description, R.drawable.ic_dock, isInitial = false),
    SHARE("share", R.string.icon_menu_share, R.string.icon_menu_share_description, R.drawable.ic_share, isInitial = false, isChange = false),
    ;

    /** Returns null if this icon has no use for it. */
    fun createRow(launcher: Launcher, item: ItemInfo, icon: View): SystemShortcut<*>? {
        if (isChange && UltimateSettings.get(launcher).lockHomeScreen.value) return null
        val held = HeldIcon(launcher, item, icon)
        return when (this) {
            INFO -> SystemShortcut.APP_INFO.getShortcut(launcher, item, icon)
            WIDGETS -> SystemShortcut.WIDGETS.getShortcut(launcher, item, icon)
            NEVER_SUGGEST -> SystemShortcut.DONT_SUGGEST_APP.getShortcut(launcher, item, icon)
            REMOVE -> if (held.isOnHome) SystemShortcut.REMOVE.getShortcut(launcher, item, icon) else null
            EDIT -> held.findAppInfo()?.let { app -> held.row { AppSheet.show(launcher, app, item, icon) } }
            SIZE -> if (BigItemSheet.isAvailableFor(item, icon)) held.row { BigItemSheet.show(launcher, icon) } else null
            PAIR -> held.createPairRow()
            GROUP -> held.createGroupRow()
            UNINSTALL -> held.createUninstallRow()
            STORE -> held.createStoreRow()
            CHANGE_ICON -> held.app?.let { app -> held.row { launcher.startActivity(SettingsActivity.createIntent(launcher, Route.ChooseIcon(app.toString()))) } }
            HIDE -> held.createHideRow()
            LOCK -> held.createLockRow()
            PANEL -> held.createPanelRow()
            SHARE -> held.createShareRow()
        }
    }

    private fun HeldIcon.row(@DrawableRes symbol: Int = this@IconMenuEntry.symbol, @StringRes label: Int = this@IconMenuEntry.label, onTap: (View) -> Unit) = Row(launcher, symbol, label, item, icon) {
        closeMenu()
        onTap(it)
    }

    private fun HeldIcon.createPairRow() = app?.takeIf { AppPairs.isPossibleFor(it) }?.let { row { _ -> AppPairs.create(launcher, it) } }

    private fun HeldIcon.createGroupRow(): SystemShortcut<*>? {
        if (item !is AppInfo || item.container != Favorites.CONTAINER_ALL_APPS || item.user != Process.myUserHandle()) return null
        val hasFolders = settings.drawerList.value
        return row(if (hasFolders) R.drawable.ic_folder else symbol, if (hasFolders) R.string.drawer_folder else R.string.category_label) { DrawerGroupSheet.show(launcher, item) }
    }

    private fun HeldIcon.createUninstallRow() = SecondaryDropTarget.getUninstallTarget(launcher, item)?.let { target ->
        row { SecondaryDropTarget.performUninstall(launcher, target, item) }
    }

    private fun HeldIcon.createStoreRow() = findStore()?.let { (store, name) -> row { launcher.startActivitySafely(it, store.createIntent(launcher, name), item) } }

    private fun HeldIcon.createShareRow() = findStore()?.let { (store, packageName) ->
        row {
            val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "$name\n${store.createLink(packageName)}")
            launcher.startActivity(Intent.createChooser(intent, null))
        }
    }

    private fun HeldIcon.findStore() = app?.componentName?.packageName?.let { name -> AppStore.of(launcher, name)?.to(name) }

    private fun HeldIcon.createHideRow(): SystemShortcut<*>? {
        val key = app?.toString() ?: return null
        val hidden = settings.hiddenApps
        if (key in hidden.value) return null
        return row {
            hidden.set(hidden.value + key)
            say(R.string.icon_menu_hidden) { hidden.set(hidden.value - key) }
        }
    }

    private fun HeldIcon.createLockRow(): SystemShortcut<*>? {
        val key = app?.toString() ?: return null
        if (!AppLock.isPossible(launcher)) return null
        val locked = settings.lockedApps
        if (key !in locked.value) {
            return row {
                locked.set(locked.value + key)
                say(R.string.icon_menu_locked) { locked.set(locked.value - key) }
            }
        }
        return row(R.drawable.ic_lock_open, R.string.icon_menu_unlock) {
            AppLock.authenticate(launcher, launcher.getString(R.string.icon_menu_unlock)) { locked.set(locked.value - key) }
        }
    }

    private fun HeldIcon.createPanelRow(): SystemShortcut<*>? {
        val opening = OpenApp(app ?: return null, name)
        val items = settings.sideDockItems
        if (!settings.sideDock.value || items.value.any { it is OpenApp && it.app == opening.app }) return null
        return row {
            items.set(items.value + opening)
            say(R.string.icon_menu_in_panel) { items.set(items.value - opening) }
        }
    }
}

/** The menu that opens when the user holds an icon. */
object IconMenu {
    val contents = MenuContents(IconMenuEntry.entries)

    /** Entries of Android that the user can arrange, or that this menu has itself. */
    private val replaced = setOf<Factory<*>>(SystemShortcut.APP_INFO, SystemShortcut.WIDGETS, SystemShortcut.REMOVE, SystemShortcut.DONT_SUGGEST_APP, SystemShortcut.UNINSTALL_APP)

    private const val MOST_IN_ROW = 6

    /** Puts the entries that the user has chosen before the others that Android has for special apps. */
    fun arrange(launcher: Launcher, android: Stream<Factory<*>>): Stream<Factory<*>> {
        val chosen = UltimateSettings.get(launcher).iconMenu.value.filter { it.isOn }.map { part ->
            Factory<Launcher> { home, item, icon ->
                @Suppress("UNCHECKED_CAST")
                part.entry.createRow(home, item, icon) as SystemShortcut<Launcher>?
            }
        }
        return Stream.concat(chosen.stream(), android.filter { it !in replaced })
    }

    /** The widgets of an app are sometimes only known when the menu is open already. */
    @JvmStatic
    fun createWidgetsRow(launcher: Launcher, item: ItemInfo, icon: View): SystemShortcut<*>? {
        val isOn = UltimateSettings.get(launcher).iconMenu.value.any { it.entry == IconMenuEntry.WIDGETS && it.isOn }
        return if (isOn) IconMenuEntry.WIDGETS.createRow(launcher, item, icon) else null
    }

    /** Whether all entries are symbols without names, not only when there are too many of them. The taskbar has its own menus. */
    @JvmStatic
    fun hasOnlySymbols(context: Context) = context.launcherNullable != null && UltimateSettings.get(context).iconMenuSymbols.value

    /** Symbols without names, so many next to each other that the menu isn't wider than the screen. */
    @JvmStatic
    fun splitIntoRows(symbols: List<SystemShortcut<*>>): List<List<SystemShortcut<*>>> {
        if (symbols.isEmpty()) return emptyList()
        val rows = (symbols.size + MOST_IN_ROW - 1) / MOST_IN_ROW
        return symbols.chunked((symbols.size + rows - 1) / rows)
    }
}
