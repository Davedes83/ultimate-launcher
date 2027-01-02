package app.ultimatelauncher.home

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import androidx.lifecycle.lifecycleScope
import app.ultimatelauncher.HiddenBars
import app.ultimatelauncher.appcare.SpeedBumps
import app.ultimatelauncher.backup.LayoutHistory
import app.ultimatelauncher.backup.ScheduledBackup
import app.ultimatelauncher.checkup.SpeedTest
import app.ultimatelauncher.checkup.StartTimer
import app.ultimatelauncher.closing.AppClosing
import app.ultimatelauncher.closing.OwnOpening
import app.ultimatelauncher.colors.Palettes
import app.ultimatelauncher.drawer.DrawerMenus
import app.ultimatelauncher.drawer.KeyboardSlide
import app.ultimatelauncher.ease.HomeButtons
import app.ultimatelauncher.feed.LeftPage
import app.ultimatelauncher.folder.FolderCards
import app.ultimatelauncher.folder.FolderSorting
import app.ultimatelauncher.fonts.FontLayouts
import app.ultimatelauncher.gestures.ActionIcons
import app.ultimatelauncher.gestures.BottomEdgeSwipe
import app.ultimatelauncher.gestures.Gestures
import app.ultimatelauncher.gestures.HomeSwipes
import app.ultimatelauncher.gestures.MultiFingerTouch
import app.ultimatelauncher.gestures.WallpaperView
import app.ultimatelauncher.glass.GlassWallpaper
import app.ultimatelauncher.modes.LayoutModes
import app.ultimatelauncher.modes.ModeSwitcher
import app.ultimatelauncher.online.Updates
import app.ultimatelauncher.pairs.AppPairs
import app.ultimatelauncher.popup.IconMenu
import app.ultimatelauncher.presets.Welcome
import app.ultimatelauncher.reach.ReachMode
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.sidedock.SideDock
import app.ultimatelauncher.sidedock.SideDockOverlay
import app.ultimatelauncher.suggestions.Suggestions
import app.ultimatelauncher.theme.ThemeMode
import app.ultimatelauncher.themes.DailyTheme
import app.ultimatelauncher.themes.ThemeUpdate
import app.ultimatelauncher.themes.effect.ThemeEffect
import app.ultimatelauncher.themes.ThemeWallpapers
import app.ultimatelauncher.util.AnimationSpeed
import app.ultimatelauncher.util.Restart
import app.ultimatelauncher.util.observeWindow
import app.ultimatelauncher.wallpaper.HomeTexts
import app.ultimatelauncher.wallpaper.RecentWallpapers
import app.ultimatelauncher.wallpaper.SoftWallpaper
import app.ultimatelauncher.wallpaper.WallpaperDim
import app.ultimatelauncher.wallpaper.WallpaperLook
import app.ultimatelauncher.widgets.ExtraWidgetHost
import app.ultimatelauncher.widgets.popup.PopupWidgets
import app.ultimatelauncher.widgets.stack.WidgetStacks
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.BaseActivity
import com.android.launcher3.GestureNavContract
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings.Favorites.ITEM_TYPE_APPLICATION
import com.android.launcher3.LauncherState
import com.android.launcher3.apppairs.AppPairIcon
import com.android.launcher3.folder.FolderIcon
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.model.data.WorkspaceData
import com.android.launcher3.popup.SystemShortcut
import com.android.launcher3.statemanager.StateManager.StateHandler
import com.android.launcher3.statemanager.StateManager.StateListener
import com.android.launcher3.uioverrides.QuickstepLauncher
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.util.Executors
import com.android.launcher3.util.RunnableList
import com.android.launcher3.util.TouchController
import com.android.systemui.plugins.shared.LauncherOverlayManager
import com.android.systemui.shared.system.QuickStepContract
import com.kieronquinn.app.smartspacer.sdk.client.SmartspacerClient
import java.util.stream.Stream
import kotlinx.coroutines.launch

/** The home screen. It connects the parts of this launcher with the ones of Launcher3. */
class HomeActivity : QuickstepLauncher() {
    val gestures by onMain { Gestures(this) }
    val reachMode by onMain { ReachMode(this) }
    val wallpaperView by onMain { WallpaperView(this) }
    val sideDock by onMain { SideDock(this) }
    private val leftPage by onMain { LeftPage(this) }
    private val bottomEdgeSwipe by onMain { BottomEdgeSwipe(this) }
    private val multiFingerTouch by onMain { MultiFingerTouch(this) }
    private val settings by onMain { UltimateSettings.get(this) }

    private val paletteListener = Palettes.Listener(::recreate)
    private val wallpaperListener = WallpaperLook.Listener {
        Executors.THREAD_POOL_EXECUTOR.execute { RecentWallpapers.update(applicationContext) }
    }

    private val lastConfiguration = Configuration()
    private val frameListeners = mutableListOf<ViewTreeObserver.OnDrawListener>()

    /** Whether a gesture opened the search right from the home screen, so Back returns there. */
    var isSearchOpenedFromHome = false

    /** Whether the launcher opens itself, which isn't a tap on Home. */
    private var isRestarting = false

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        ThemeMode.apply(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        StartTimer.onHomeCreated()
        layoutInflater.factory2 = FontLayouts
        super.onCreate(savedInstanceState)
        lastConfiguration.setTo(resources.configuration)

        settings.launcherTheme.onChange(this, ::updateTheme)
        Palettes.get(this).addListener(paletteListener)
        WallpaperLook.get(this).addListener(wallpaperListener)
        wallpaperListener.onWallpaperChanged()
        leftPage.start()
        sideDock.start()
        stateManager.addStateListener(StateChanges())
        settings.statusBarClock.onChange(this) { StatusBarClock.update(this) }

        // The schedule isn't part of a restored backup
        ScheduledBackup.update(this)
        DailyTheme.update(this)
        Updates.update(this)
        settings.checkForUpdates.onChange(this) { Updates.update(this) }
        settings.useInternet.onChange(this) { Updates.update(this) }
        lifecycle.addObserver(ModeSwitcher(this))

        HiddenBars.startIfNeeded(this)
        WallpaperDim.start(this)
        SoftWallpaper.start(this, rootView)
        settings.overrideWindowCornerRadius.observe(this) { QuickStepContract.sHasCustomCornerRadius = it }
        settings.windowCornerRadius.observe(this) { QuickStepContract.sCustomCornerRadius = it.toFloat() }
        HomeTexts(this).start()
        HomeButtons.start(this)
        FolderSorting.start(this)
        ThemeWallpapers.get(this)
        lifecycleScope.launch { ThemeUpdate.run(applicationContext) }
        Welcome.openIfNeeded(this)
        RecentsProvider.warnIfTooOld(this)
        if (settings.alwaysReloadIcons.value) LauncherAppState.getInstance(this).model.reloadIfActive()
    }

    override fun onStart() {
        HomeRestarts.onReturn(this)
        super.onStart()
        SideDockOverlay.isHomeVisible.value = true
        ThemeEffect.start(this)
    }

    override fun onResume() {
        super.onResume()
        WallpaperLook.get(this).refresh()
        GlassWallpaper.refresh(this)
        LayoutHistory.getInstance(this).onReturn()
        ActionIcons.runWaiting(this)
        SpeedTest.runWaiting(this)
        AnimationSpeed.apply(this, settings.animationDuration.value)
        Suggestions.get(this).onReturn()
        FolderSorting.onReturn(this)
        // An app that opened out of the drawer can leave its icons blurred
        afterNextFrame(depthController::clearStuckBlurOnResumeIfHome)
    }

    override fun onStop() {
        super.onStop()
        ownOpening.clear()
        SpeedTest.stop()
        SideDockOverlay.isHomeVisible.value = false
        // Another app or the recent apps cover the home screen now
        bottomEdgeSwipe.reset()
        reachMode.reset(isAnimated = false)
        wallpaperView.hide(isAnimated = false)
        LayoutHistory.getInstance(this).onLeave()
    }

    override fun onDestroy() {
        stopWaitingForFrame()
        super.onDestroy()
        HomeRestarts.onDestroy(this)
        ExtraWidgetHost.forgetViews(this)
        Palettes.get(this).removeListener(paletteListener)
        WallpaperLook.get(this).removeListener(wallpaperListener)
        // Does nothing if it was never used
        SmartspacerClient.close()
    }

    /** Android would start the home screen again for its new colors, also in the middle of a change of the theme. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        val changes = newConfig.diff(lastConfiguration)
        lastConfiguration.setTo(newConfig)
        super.onConfigurationChanged(newConfig)
        if (changes and ActivityInfo.CONFIG_ASSETS_PATHS == 0) return
        Palettes.get(this).refresh()
        // Widgets and some parts of Android need them too, whatever colors the launcher has
        recreate()
    }

    /** Not right away, see [HomeRestarts]. */
    override fun recreate() = HomeRestarts.request(this)

    internal fun recreateNow() = super.recreate()

    private fun afterNextFrame(block: () -> Unit) {
        val listener = object : ViewTreeObserver.OnDrawListener {
            private var isDone = false

            override fun onDraw() {
                if (isDone) return
                isDone = true
                // Android doesn't allow taking it away while it draws
                Executors.MAIN_EXECUTOR.handler.post {
                    if (!frameListeners.remove(this)) return@post
                    dragLayer.viewTreeObserver.removeOnDrawListener(this)
                    block()
                }
            }
        }
        frameListeners += listener
        dragLayer.viewTreeObserver.addOnDrawListener(listener)
    }

    /** The next home screen can get the same window, see [observeWindow]. */
    private fun stopWaitingForFrame() {
        frameListeners.forEach { dragLayer.viewTreeObserver.removeOnDrawListener(it) }
        frameListeners.clear()
    }

    fun updateTheme() {
        if (ThemeMode.isOutdated(this)) mWallpaperThemeManager.recreateToUpdateTheme() else mWallpaperThemeManager.updateTheme()
    }

    private inner class StateChanges : StateListener<LauncherState> {
        override fun onStateTransitionStart(toState: LauncherState) {
            StatusBarClock.update(this@HomeActivity, toState)
            if (toState == LauncherState.ALL_APPS && settings.rememberPosition.value) mAppsView.activeRecyclerView.restoreScrollPosition()
        }

        override fun onStateTransitionComplete(finalState: LauncherState) {
            if (finalState != LauncherState.NORMAL) return
            isSearchOpenedFromHome = false
            allAppsController.setFromTop(false)
            val drawer = mAppsView ?: return
            if (drawer.isSearching) drawer.post { drawer.reset(false, true) }
        }
    }

    override fun collectStateHandlers(out: MutableList<StateHandler<LauncherState>>) {
        super.collectStateHandlers(out)
        out.add(KeyboardSlide(this))
    }

    override fun getDefaultOverlay(): LauncherOverlayManager = leftPage

    fun openLeftPage() = leftPage.openByAction()

    // Touches

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean = multiFingerTouch.onTouchEvent(ev, ::dispatchToHome) || dispatchToHome(ev)

    private fun dispatchToHome(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) SpeedTest.stop()
        val wasTaken = bottomEdgeSwipe.isOwnTouch
        bottomEdgeSwipe.onWindowTouch(ev)
        if (bottomEdgeSwipe.isOwnTouch) {
            if (!wasTaken) MotionEvent.obtain(ev).run {
                action = MotionEvent.ACTION_CANCEL
                super.dispatchTouchEvent(this)
                recycle()
            }
            return true
        }
        return reachMode.onTouchEvent(ev) || wallpaperView.onTouchEvent(ev) || super.dispatchTouchEvent(ev)
    }

    override fun createTouchControllers(): Array<TouchController> = arrayOf<TouchController>(bottomEdgeSwipe, HomeSwipes(this)) + super.createTouchControllers()

    override fun isSwipedFromBottomEdge() = bottomEdgeSwipe.isRecent

    override fun hasBottomEdgeAction() = bottomEdgeSwipe.isRecent && bottomEdgeSwipe.hasAction

    // Home and Back

    override fun onNewIntent(intent: Intent?) {
        isRestarting = intent?.getBooleanExtra(Restart.IS_RESTART, false) == true
        super.onNewIntent(intent)
        isRestarting = false
    }

    override fun handleHomeTap() {
        if (isRestarting) return
        bottomEdgeSwipe.reset()
        if (ownOpening.clear() || reachMode.reset() || wallpaperView.hide()) return
        gestures.onHomePressed()
    }

    override fun handleGestureContract(intent: Intent) {
        if (RecentsProvider.isActive || !settings.enableGnc.value) return
        val closingApp = GestureNavContract.fromIntent(intent) ?: return
        AbstractFloatingView.closeOpenViews(this, false, AbstractFloatingView.TYPE_ICON_SURFACE)
        AppClosing.show(this, closingApp)
    }

    override fun onStateBack() {
        if (reachMode.reset() || wallpaperView.hide()) return
        val search = mAppsView?.searchUiManager
        val isSearching = mAppsView?.isSearching == true || search?.editText?.hasFocus() == true
        if (isSearching && !isSearchOpenedFromHome) {
            search?.resetSearch()
            allAppsController.animateAllAppsToNoScale()
        } else {
            super.onStateBack()
        }
    }

    // Icons

    override fun getAllAppsItemLongClickListener() = View.OnLongClickListener { view ->
        if (view is FolderIcon) DrawerMenus.show(this, view) else super.getAllAppsItemLongClickListener().onLongClick(view)
    }

    override fun getSupportedShortcuts(container: Int): Stream<SystemShortcut.Factory<*>> = IconMenu.arrange(this, super.getSupportedShortcuts(container))

    private val ownOpening = OwnOpening(this)

    override fun startActivitySafely(v: View?, intent: Intent?, item: ItemInfo?): RunnableList? {
        // While the launcher is still coming back to the screen, this only plans another call
        val isOpeningNow = hasBeenResumed()
        if (isOpeningNow && SpeedBumps.intercept(this, item) { startActivitySafely(v?.takeIf { it.isAttachedToWindow }, intent, item) }) {
            return null
        }
        if (!isOpeningNow) return super.startActivitySafely(v, intent, item)
        return ownOpening.play(v, intent, item) {
            val result = super.startActivitySafely(v, intent, item)
            val component = item?.targetComponent
            if (result != null && component != null && item.itemType == ITEM_TYPE_APPLICATION) {
                Suggestions.get(this).onOpened(ComponentKey(component, item.user))
            }
            result
        }
    }

    override fun launchAppPair(appPairIcon: AppPairIcon) {
        // Android lets only the home app of the system open two apps at once
        if (RecentsProvider.isActive) super.launchAppPair(appPairIcon) else AppPairs.launch(this, appPairIcon.info)
    }

    override fun bindCompleteModelAsync(itemIdMap: WorkspaceData, isBindingSync: Boolean) {
        super.bindCompleteModelAsync(itemIdMap, isBindingSync)
        Executors.MAIN_EXECUTOR.execute { afterNextFrame { StartTimer.onHomeReady(this) } }
        if (itemIdMap.none()) return
        val folders = itemIdMap.filterIsInstance<FolderInfo>().map { it.id }.toSet()
        Executors.MAIN_EXECUTOR.execute {
            FolderCards.removeUnused(this, folders)
            val others = LayoutModes.getOtherFolderIds(this)
            settings.forgetFolderSwipes { it !in folders && it !in others }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        PopupWidgets.getInstance(this).host.onActivityResult(requestCode, resultCode)
        WidgetStacks.getInstance(this).host.onActivityResult(requestCode, resultCode)
    }

    companion object {
        /** Null while Android doesn't have the home screen in its memory. */
        val current: HomeActivity? get() = Launcher.ACTIVITY_TRACKER.getCreatedContext()
    }
}

/** Only the main thread uses it, so it doesn't need a lock. */
private fun <T> onMain(create: () -> T) = lazy(LazyThreadSafetyMode.NONE, create)

val Context.launcher: HomeActivity get() = BaseActivity.fromContext(this)

val Context.launcherNullable: HomeActivity?
    get() = try {
        launcher
    } catch (_: IllegalArgumentException) {
        null
    }
