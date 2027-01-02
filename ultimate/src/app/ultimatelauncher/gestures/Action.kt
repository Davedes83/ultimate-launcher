package app.ultimatelauncher.gestures

import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.core.net.toUri
import app.ultimatelauncher.apps.openApp
import app.ultimatelauncher.apps.openShortcut
import app.ultimatelauncher.folder.openFolder
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.widgets.popup.PopupWidgets
import app.ultimatelauncher.widgets.popup.WidgetPopupView
import com.android.launcher3.R
import com.android.launcher3.util.ComponentKey
import kotlinx.serialization.Serializable

/** Something that a gesture can do. */
@Serializable(ActionSerializer::class)
sealed interface Action {
    @get:DrawableRes
    val icon: Int

    /** What it does, for example "Open Maps". */
    fun getLabel(context: Context): String

    /** The text below its icon on the home screen, for example "Maps". */
    fun getName(context: Context): String = getLabel(context)

    /** @param source the icon that was swiped, if there is one. */
    suspend fun run(launcher: HomeActivity, source: View? = null)
}

data class OpenApp(val app: ComponentKey, val name: String) : Action {
    override val icon get() = R.drawable.ic_open_app
    override fun getLabel(context: Context) = context.getString(R.string.action_open_app_named, name)
    override fun getName(context: Context) = name
    override suspend fun run(launcher: HomeActivity, source: View?) = launcher.openApp(app, source)
}

/** Something in the menu of an app, for example "New chat". */
data class OpenShortcut(val app: ComponentKey, val appName: String, val id: String, val name: String) : Action {
    override val icon get() = R.drawable.ic_open_app
    override fun getLabel(context: Context) = context.getString(R.string.action_shortcut_named, appName, name)
    override fun getName(context: Context) = name
    override suspend fun run(launcher: HomeActivity, source: View?) = launcher.openShortcut(app, id, source)
}

/**
 * Opens a folder on the home screen, in the dock or in the app drawer.
 *
 * @property name what the user called it, or empty.
 */
data class OpenFolder(val id: Int, val name: String, val isInDrawer: Boolean = false) : Action {
    override val icon get() = R.drawable.ic_folder
    override fun getLabel(context: Context) = if (name.isEmpty()) context.getString(R.string.action_folder) else context.getString(R.string.action_open_app_named, name)
    override fun getName(context: Context) = name.ifEmpty { context.getString(R.string.unnamed_folder) }
    override suspend fun run(launcher: HomeActivity, source: View?) = launcher.openFolder(this)

    /**
     * The folder that this one stands for, or null if it's gone. The home screens of other modes and of other launchers
     * have their own numbers, so a folder with the same name is fine too. After it got another name, the number is left.
     */
    fun <T> findIn(folders: List<T>, getId: (T) -> Int, getName: (T) -> String): T? {
        val sameName = folders.filter { name.isNotEmpty() && getName(it) == name }
        return sameName.firstOrNull { getId(it) == id } ?: sameName.firstOrNull() ?: folders.firstOrNull { getId(it) == id }
    }
}

/** A folder that is only in the dynamic panel and opens there. */
data class PanelFolder(val id: Int, val name: String, val apps: List<OpenApp>) : Action {
    override val icon get() = R.drawable.ic_folder
    override fun getLabel(context: Context) = getName(context)
    override fun getName(context: Context) = name.ifEmpty { context.getString(R.string.unnamed_folder) }

    /** The panel shows what's in it. Nothing else can have one. */
    override suspend fun run(launcher: HomeActivity, source: View?) = Unit
}

data class OpenWebsite(val address: String) : Action {
    override val icon get() = R.drawable.ic_website
    override fun getLabel(context: Context) = context.getString(R.string.action_open_app_named, getName(context))
    override fun getName(context: Context) = address.substringAfter("://").removePrefix("www.").trimEnd('/')
    override suspend fun run(launcher: HomeActivity, source: View?) = launcher.startActivity(Intent(Intent.ACTION_VIEW, address.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    companion object {
        private val SCHEME = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:.+")

        /** Links into apps, such as "spotify:", work too. Null if it's no address at all. */
        fun parse(text: String): OpenWebsite? {
            val address = text.trim()
            return when {
                address.isEmpty() || address.any { it.isWhitespace() } -> null
                "://" in address || SCHEME.matches(address) && "." !in address.substringBefore(':') -> OpenWebsite(address)
                "." in address.trim('.') -> OpenWebsite("https://$address")
                else -> null
            }
        }
    }
}

/** Shows a widget on top of the home screen. The first time it's also added, which Android may ask the user about. */
data class ShowWidget(val widget: ComponentKey, val name: String) : Action {
    override val icon get() = R.drawable.ic_widget
    override fun getLabel(context: Context) = context.getString(R.string.action_widget_named, name)
    override fun getName(context: Context) = name

    override suspend fun run(launcher: HomeActivity, source: View?) {
        val widgets = PopupWidgets.getInstance(launcher)
        val info = widgets.host.findProvider(widget)
        if (info == null) {
            Toast.makeText(launcher, R.string.show_widget_not_found, Toast.LENGTH_SHORT).show()
            return
        }
        val id = widgets.getWidgetId(widget) ?: widgets.addWidget(launcher, widget, info) ?: return
        WidgetPopupView.show(launcher, id, info, source?.takeIf { it.isAttachedToWindow })
    }
}
