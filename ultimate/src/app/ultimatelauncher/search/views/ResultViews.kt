package app.ultimatelauncher.search.views

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.LayoutRes
import androidx.core.view.allViews
import androidx.core.view.isVisible
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.drawer.findDrawerTextColor
import app.ultimatelauncher.fonts.Fonts
import app.ultimatelauncher.fonts.TextRole
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.search.AppResult
import app.ultimatelauncher.search.FooterResult
import app.ultimatelauncher.search.HeaderResult
import app.ultimatelauncher.search.MessageResult
import app.ultimatelauncher.search.ResultAction
import app.ultimatelauncher.search.RowResult
import app.ultimatelauncher.search.ShortcutResult
import app.ultimatelauncher.search.StartTab
import app.ultimatelauncher.search.TabsResult
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import com.android.launcher3.BubbleTextView
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings
import com.android.launcher3.R
import com.android.launcher3.allapps.BaseAllAppsAdapter
import com.android.launcher3.model.data.WorkspaceItemInfo
import com.android.launcher3.touch.ItemLongClickListener
import com.android.launcher3.util.Executors

/** What the views need from the search. */
interface ResultHost {
    val launcher: HomeActivity
    val icons: ResultIcons

    fun run(view: View, action: ResultAction)

    /** Opens an app or a shortcut. */
    fun open(view: View)

    fun showAll(section: String)

    fun select(tab: StartTab)
}

/** A view for one kind of result. */
abstract class ResultViewHolder(view: View, protected val host: ResultHost) : BaseAllAppsAdapter.ViewHolder(view) {
    var item: SearchItem? = null
        private set

    fun bind(item: SearchItem) {
        this.item = item
        show(item)
    }

    protected abstract fun show(item: SearchItem)

    /** Opens the result, like a tap. */
    open fun open() {
        itemView.performClick()
    }

    protected fun setFont(view: TextView, role: TextRole) = Fonts.apply(view, role)

    /** Without a card, everything is on the background of the drawer. */
    protected fun fitDrawer() {
        val color = ColorStateList.valueOf(findDrawerTextColor(itemView.context) ?: return)
        itemView.allViews.forEach {
            when (it) {
                is TextView -> {
                    it.setTextColor(color)
                    it.compoundDrawableTintList = color
                }

                is ImageView -> it.imageTintList = color
            }
        }
    }

    /** The touch effect has the corners of the card. */
    protected fun setTouchEffect(item: SearchItem) {
        val shape = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadii = ResultDecoration.getCorners(itemView.resources, item)
        }
        val gap = itemView.resources.getDimensionPixelSize(R.dimen.search_card_gap)
        itemView.background = RippleDrawable(itemView.context.getColorStateList(R.color.search_ripple), null, InsetDrawable(shape, 0, gap, 0, gap))
    }

    companion object {
        fun create(inflater: LayoutInflater, parent: ViewGroup?, type: Int, host: ResultHost): ResultViewHolder {
            fun inflate(@LayoutRes id: Int) = inflater.inflate(id, parent, false)
            return when (type) {
                SearchItem.TYPE_APP -> AppHolder(inflate(R.layout.all_apps_icon) as BubbleTextView, host)
                SearchItem.TYPE_SHORTCUT -> ShortcutHolder(inflate(R.layout.search_shortcut), host)
                SearchItem.TYPE_ROW -> RowHolder(inflate(R.layout.search_row), host)
                SearchItem.TYPE_HEADER -> HeaderHolder(inflate(R.layout.search_header), host)
                SearchItem.TYPE_FOOTER -> FooterHolder(inflate(R.layout.search_footer), host)
                SearchItem.TYPE_MESSAGE -> MessageHolder(inflate(R.layout.search_message), host)
                SearchItem.TYPE_TABS -> TabsHolder(inflate(R.layout.search_tabs), host)
                else -> error("Unknown type $type")
            }
        }
    }
}

private class AppHolder(private val icon: BubbleTextView, host: ResultHost) : ResultViewHolder(icon, host) {
    init {
        icon.setLongPressTimeoutFactor(1f)
        icon.onFocusChangeListener = host.launcher.focusHandler
        icon.setOnClickListener(host::open)
        icon.setOnLongClickListener(ItemLongClickListener.INSTANCE_ALL_APPS)
        icon.layoutParams.height = host.launcher.deviceProfile.allAppsProfile.cellHeightPx
    }

    override fun show(item: SearchItem) {
        icon.reset()
        icon.setForceHideDot(true)
        icon.applyFromApplicationInfo((item.result as AppResult).app)
    }
}

private class ShortcutHolder(view: View, host: ResultHost) : ResultViewHolder(view, host) {
    private val icon: BubbleTextView = view.requireViewById(R.id.icon)
    private val title: TextView = view.requireViewById(R.id.title)

    init {
        icon.setTextVisibility(false)
        icon.setForceHideDot(true)
        setFont(title, TextRole.HEADING)
        view.setOnClickListener { host.open(icon) }
        // The icon is what moves to the home screen
        view.setOnLongClickListener { ItemLongClickListener.INSTANCE_ALL_APPS.onLongClick(icon) }
    }

    override fun show(item: SearchItem) {
        val shortcut = (item.result as ShortcutResult).shortcut
        val info = WorkspaceItemInfo(shortcut, host.launcher).apply { container = LauncherSettings.Favorites.CONTAINER_ALL_APPS }
        title.text = info.title
        setTouchEffect(item)
        icon.reset()
        icon.applyFromWorkspaceItem(info)
        Executors.MODEL_EXECUTOR.execute {
            LauncherAppState.getInstance(host.launcher).iconCache.getShortcutIcon(info, shortcut)
            Executors.MAIN_EXECUTOR.execute { if (this.item === item) icon.applyFromWorkspaceItem(info) }
        }
    }
}

private class RowHolder(view: View, host: ResultHost) : ResultViewHolder(view, host) {
    private val icon: ImageView = view.requireViewById(R.id.icon)
    private val title: TextView = view.requireViewById(R.id.title)
    private val subtitle: TextView = view.requireViewById(R.id.subtitle)
    private val buttons = listOf(R.id.button_1, R.id.button_2, R.id.button_3).map { view.requireViewById<ImageButton>(it) }

    init {
        setFont(title, TextRole.HEADING)
        setFont(subtitle, TextRole.BODY)
    }

    override fun show(item: SearchItem) {
        val row = item.result as RowResult
        title.text = row.title
        subtitle.text = row.subtitle
        subtitle.isVisible = !row.subtitle.isNullOrEmpty()
        host.icons.show(icon, row.icon)
        itemView.setOnClickListener { host.run(it, row.action) }
        buttons.forEachIndexed { i, view ->
            val button = row.buttons.getOrNull(i)
            view.isVisible = button != null
            if (button == null) return@forEachIndexed
            host.icons.show(view, button.icon, isButton = true)
            view.contentDescription = button.label
            view.tooltipText = button.label
            view.setOnClickListener { host.run(it, button.action) }
        }
        setTouchEffect(item)
    }
}

private class HeaderHolder(view: View, host: ResultHost) : ResultViewHolder(view, host) {
    private val title: TextView = view.requireViewById(R.id.title)
    private val showAll: TextView = view.requireViewById(R.id.show_all)

    init {
        setFont(title, TextRole.HEADING)
        setFont(showAll, TextRole.BODY)
        val color = findDrawerTextColor(view.context) ?: LauncherColors.accent(view.context)
        title.setTextColor(color)
        showAll.setTextColor(color)
    }

    override fun show(item: SearchItem) {
        val header = item.result as HeaderResult
        title.text = header.title
        showAll.isVisible = header.hiddenCount > 0
        showAll.text = showAll.context.getString(R.string.search_show_all, header.hiddenCount)
        showAll.setOnClickListener { host.showAll(header.section) }
    }

    override fun open() = Unit
}

private class TabsHolder(view: View, host: ResultHost) : ResultViewHolder(view, host) {
    private val tabs = StartTab.entries.zip(listOf(R.id.tab_recent, R.id.tab_most_used, R.id.tab_new).map { view.requireViewById<TextView>(it) })

    init {
        val color = findDrawerTextColor(view.context) ?: LauncherColors.accent(view.context)
        tabs.forEach { (tab, name) ->
            setFont(name, TextRole.HEADING)
            name.setText(tab.label)
            name.setTextColor(color)
            name.backgroundTintList = ColorStateList.valueOf(color)
            name.setOnClickListener { if (!it.isSelected) host.select(tab) }
        }
    }

    override fun show(item: SearchItem) {
        val selected = (item.result as TabsResult).selected
        tabs.forEach { (tab, name) ->
            name.isSelected = tab == selected
            name.alpha = if (name.isSelected) 1f else UNSELECTED_ALPHA
        }
    }

    override fun open() = Unit

    private companion object {
        const val UNSELECTED_ALPHA = 0.75f
    }
}

private class FooterHolder(view: View, host: ResultHost) : ResultViewHolder(view, host) {
    private val allApps: TextView = view.requireViewById(R.id.show_all_apps)

    init {
        setFont(allApps, TextRole.BODY_MEDIUM)
        fitDrawer()
        allApps.setOnClickListener {
            host.launcher.isSearchOpenedFromHome = false
            host.launcher.appsView.searchUiManager.resetSearch()
        }
        view.requireViewById<View>(R.id.search_settings).setOnClickListener {
            host.run(it, ResultAction.Open(SettingsActivity.createIntent(it.context, Route.Search())))
        }
    }

    override fun show(item: SearchItem) {
        allApps.isVisible = (item.result as FooterResult).showsAllAppsButton
    }

    override fun open() = Unit
}

private class MessageHolder(view: View, host: ResultHost) : ResultViewHolder(view, host) {
    private val title: TextView = view.requireViewById(R.id.title)
    private val text: TextView = view.requireViewById(R.id.subtitle)

    init {
        setFont(title, TextRole.HEADING)
        setFont(text, TextRole.BODY)
        fitDrawer()
    }

    override fun show(item: SearchItem) {
        val message = item.result as MessageResult
        title.text = message.title
        text.text = message.text
        text.isVisible = message.text != null
    }

    override fun open() = Unit
}
