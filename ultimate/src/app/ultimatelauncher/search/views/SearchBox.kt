package app.ultimatelauncher.search.views

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Rect
import android.text.Selection
import android.text.SpannableString
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.method.TextKeyListener
import android.text.style.ForegroundColorSpan
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.drawer.DrawerSearchPlace
import app.ultimatelauncher.drawer.findDrawerTextColor
import app.ultimatelauncher.home.launcher
import app.ultimatelauncher.search.SearchEngine
import app.ultimatelauncher.search.StartTab
import app.ultimatelauncher.search.SearchMode
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.DeviceProfile
import com.android.launcher3.DeviceProfile.OnDeviceProfileChangeListener
import com.android.launcher3.Insettable
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.allapps.ActivityAllAppsContainerView
import com.android.launcher3.allapps.AllAppsStore
import com.android.launcher3.allapps.BaseAllAppsAdapter.AdapterItem
import com.android.launcher3.allapps.SearchUiManager
import com.android.launcher3.allapps.search.AllAppsSearchBarController
import com.android.launcher3.search.SearchCallback
import com.android.systemui.shared.system.BlurUtils
import kotlin.math.max

/**
 * The search box above the list of apps. When the user opens it, it shows the start page with the
 * apps used last, and then the results while they type. If the user has the search at the bottom of the
 * drawer, or nowhere, the box only comes up for the search.
 */
class SearchBox(context: Context, attrs: AttributeSet?) :
    FrameLayout(context, attrs),
    Insettable,
    OnDeviceProfileChangeListener,
    SearchUiManager,
    SearchCallback<AdapterItem>,
    AllAppsStore.OnUpdateListener {

    private val launcher = context.launcher
    private val settings = UltimateSettings.get(context)
    private val controller = AllAppsSearchBarController()

    private lateinit var pill: View
    private lateinit var field: SearchField
    private lateinit var completion: TextView
    private lateinit var clear: ImageButton

    /** The buttons for voice and for the camera, if the user wants them and the phone has them. */
    private var extraButtons = emptyList<View>()
    private var symbols = emptyList<ImageButton>()

    /** For the text on the background of the drawer, or null if the colors of the theme fit. */
    private val drawerColor = findDrawerTextColor(context)
    private lateinit var fieldColor: ColorStateList
    private lateinit var hintColor: ColorStateList

    private lateinit var panel: ActivityAllAppsContainerView<*>
    private lateinit var engine: SearchEngine

    /** Letters of a hardware keyboard, before the text field has the focus. */
    private val typed = SpannableStringBuilder().also { Selection.setSelection(it, 0) }

    private val hasOwnPlace = settings.drawerSearchPlace.value == DrawerSearchPlace.TOP
    private var isShown = hasOwnPlace

    /** The user opened the search, and not just the list of apps. */
    private var isOpenedByUser = false
    private var isStartShown = false

    /** The user has removed the text, so the start page comes next. */
    private var isTextRemoved = false

    /** What the results on the screen belong to. */
    private var shownQuery: String? = null
    private var bestTitle: String? = null

    /** Distance to the edges while nobody is searching. */
    private var margin = 0
    private var wasActive = false
    private var animator: ValueAnimator? = null
    private var isBackgroundVisible = true

    private val isActive get() = field.hasFocus() || !field.text.isNullOrEmpty()

    val query get() = field.text?.trim()?.toString().orEmpty()

    override fun onFinishInflate() {
        super.onFinishInflate()
        pill = requireViewById(R.id.search_box_background)
        field = requireViewById(R.id.input)
        completion = requireViewById(R.id.completion)
        clear = requireViewById(R.id.search_box_clear)

        pill.backgroundTintList = ColorStateList.valueOf(LauncherColors.searchField(context, isBlurred = BlurUtils.supportsBlursOnWindows()))
        pill.isVisible = settings.appDrawerSearchBarBackground.value
        field.setHint(if (SearchMode.isAppsOnly(settings.searchAlgorithm.value)) R.string.all_apps_search_bar_hint else R.string.all_apps_device_search_hint)

        fieldColor = field.textColors
        hintColor = field.hintTextColors
        setUpButtons()
        setUpField()
        updateMargin()
        updateColors()
        if (!hasOwnPlace) {
            alpha = 0f
            isInvisible = true
        }
    }

    private fun setUpButtons() {
        setOnClickListener { openByUser() }
        clear.setOnClickListener { field.text?.clear() }
        val buttons = SearchButtons(this, launcher) { openByUser() }
        extraButtons = buttons.extras
        symbols = buttons.symbols + clear
    }

    private fun setUpField() {
        @SuppressLint("ClickableViewAccessibility")
        field.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN && !field.hasFocus()) isOpenedByUser = true
            false
        }
        field.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus && isOpenedByUser) {
                isOpenedByUser = false
                if (query.isEmpty()) showStart()
                postShowKeyboard()
            }
            updateLook()
            if (::panel.isInitialized) panel.mSearchRecyclerView.invalidate()
        }
        // This is told about changes before the controller is
        field.doAfterTextChanged {
            isTextRemoved = query.isEmpty() && field.hasFocus() && !field.isResetting
            updateLook()
        }
    }

    fun openByUser() {
        show()
        if (field.hasFocus()) {
            if (query.isEmpty() && (!isStartShown || engine.startTab != StartTab.RECENT)) {
                engine.startTab = StartTab.RECENT
                showStart()
            }
        } else {
            isOpenedByUser = true
            field.requestFocus()
        }
        postShowKeyboard()
    }

    /** The keyboard only comes if the field had the focus for a moment. */
    private fun postShowKeyboard() {
        field.post { if (field.hasFocus()) field.showKeyboard() }
    }

    override fun initializeSearch(appsView: ActivityAllAppsContainerView<*>) {
        panel = appsView
        engine = SearchEngine(launcher) { appsView.appsStore.apps }
        controller.initialize(engine, field, launcher, this)
        // A real key tells about going down and up, and only one of them counts
        field.setOnEditorActionListener { view, action, event -> event?.action == KeyEvent.ACTION_UP || controller.onEditorAction(view, action, event) }
        // Back closes the search at once if it was opened from the home screen, and otherwise it goes back to all apps
        field.setOnBackKeyListener { !launcher.isSearchOpenedFromHome && controller.onBackKey() }
        field.panel = appsView
        if (isAttachedToWindow) appsView.appsStore.addUpdateListener(this)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        launcher.addOnDeviceProfileChangeListener(this)
        if (::panel.isInitialized) panel.appsStore.addUpdateListener(this)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        launcher.removeOnDeviceProfileChangeListener(this)
        if (::panel.isInitialized) panel.appsStore.removeUpdateListener(this)
        isOpenedByUser = false
    }

    // Results

    private fun showStart() {
        if (!::engine.isInitialized) return
        isStartShown = engine.showStart(this)
        // The apps would be behind the box, so there's an empty page in place of them
        if (!isStartShown && !hasOwnPlace) onSearchResult("", ArrayList())
    }

    /** Puts [text] in the box, so the user can change it. */
    fun fill(text: String, showKeyboard: Boolean = true) {
        show()
        field.setText(text)
        field.setSelection(field.length())
        if (!showKeyboard) return
        field.requestFocus()
        postShowKeyboard()
    }

    fun showAll(section: String) = engine.open(section)

    fun select(tab: StartTab) {
        engine.startTab = tab
        showStart()
    }

    /** Runs [action] now, or as soon as the results for the text are there. */
    fun whenShown(action: () -> Unit) = engine.whenShown(action)

    override fun onSearchResult(query: String, items: ArrayList<AdapterItem>?) {
        if (items == null) return
        isStartShown = query.isEmpty()
        val apps = panel.searchResultList
        apps.setSearchResults(items)
        if (query != shownQuery) {
            shownQuery = query
            // Goes to the top, which would be annoying when only some more results have come
            panel.mSearchRecyclerView.onSearchResultsChanged()
        }
        panel.setSearchResults(items)
        bestTitle = items.firstNotNullOfOrNull { item -> (item as? SearchItem)?.takeIf { it.isBest }?.title?.toString() }
        updateCompletion()
    }

    override fun clearSearchResult() {
        typed.clear()
        typed.clearSpans()
        Selection.setSelection(typed, 0)
        bestTitle = null
        if (isTextRemoved) {
            isTextRemoved = false
            showStart()
            if (isStartShown) return
        }
        isStartShown = false
        // The search opens with the first tab again
        engine.startTab = StartTab.RECENT
        shownQuery = null
        if (panel.searchResultList.setSearchResults(null)) panel.mSearchRecyclerView.onSearchResultsChanged()
        panel.onClearSearchResult()
        panel.floatingHeaderView?.setFloatingRowsCollapsed(false)
        hideIfUnused()
    }

    override fun resetSearch() {
        isTextRemoved = false
        controller.reset()
        hideIfUnused()
    }

    override fun refreshResults() {
        if (isStartShown) showStart() else controller.refreshSearchResult()
    }

    override fun onAppsUpdated() = refreshResults()

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        // Another app was used in the meantime
        if (hasWindowFocus && isStartShown) showStart()
    }

    // Typing

    override fun getEditText() = field

    override fun setDirectFocus(directFocus: Boolean) {
        isOpenedByUser = directFocus
        val isFromHome = launcher.isInState(LauncherState.NORMAL)
        if (directFocus) show(animate = !isFromHome) else hideIfUnused()
        if (directFocus && isFromHome) panel.showSearchAtOnce()
    }

    override fun preDispatchKeyEvent(event: KeyEvent) {
        if (controller.isSearchFieldFocused || event.action != KeyEvent.ACTION_DOWN) return
        val char = event.unicodeChar
        if (char <= 0 || Character.isWhitespace(char) || Character.isSpaceChar(char)) return
        // The field gets the letter itself, once it has the focus
        val isText = TextKeyListener.getInstance().onKeyDown(field, typed, event.keyCode, event)
        if (!isText || typed.isEmpty()) return
        show()
        controller.focusSearchField()
    }

    /** Shows the rest of the first result in grey. */
    private fun updateCompletion() {
        val text = field.text?.toString().orEmpty()
        val title = bestTitle.orEmpty()
        val fits = field.hasFocus() &&
            text.isNotEmpty() &&
            title.length > text.length &&
            title.startsWith(text, ignoreCase = true) &&
            // In some languages, letters change with those next to them
            title.all { it.code < 0x300 } &&
            field.paint.measureText(text) < field.width
        completion.isVisible = fits
        if (!fits) return
        completion.typeface = field.typeface
        completion.text = SpannableString(text + title.drop(text.length)).apply {
            setSpan(ForegroundColorSpan(Color.TRANSPARENT), 0, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    // Look

    private fun updateLook() {
        val isEmpty = field.text.isNullOrEmpty()
        clear.isVisible = !isEmpty
        extraButtons.forEach { it.isVisible = isEmpty }
        updateCompletion()
        if (isActive != wasActive) {
            wasActive = isActive
            animateSize()
            updateColors()
        }
        hideIfUnused()
    }

    /** Without its own background, the box is on the one of the drawer. */
    private fun updateColors() {
        val color = drawerColor?.takeIf { isActive || !settings.appDrawerSearchBarBackground.value }
        val hint = color?.let { ColorStateList.valueOf(ColorUtils.setAlphaComponent(it, HINT_OPACITY)) } ?: hintColor
        field.setTextColor(color?.let(ColorStateList::valueOf) ?: fieldColor)
        field.setHintTextColor(hint)
        completion.setTextColor(hint)
        symbols.forEach { if (color != null) it.setColorFilter(color) else it.clearColorFilter() }
    }

    private fun show(animate: Boolean = true) {
        if (isShown) return
        isShown = true
        isVisible = true
        animate().cancel()
        if (animate) animate().alpha(1f).setDuration(FADE_MS).withEndAction(null) else alpha = 1f
    }

    private fun hideIfUnused() {
        if (hasOwnPlace || !isShown || isActive || isStartShown || isOpenedByUser) return
        isShown = false
        animate().cancel()
        // It must be gone before the apps are back at its place
        animate().alpha(0f).setDuration(FADE_MS / 2).withEndAction { isInvisible = true }
    }

    /** While searching, the box is wider and has no background. */
    private fun animateSize() {
        val startPadding = paddingLeft
        val endPadding = if (isActive) margin / 2 else margin
        val startAlpha = pill.alpha
        val endAlpha = if (isActive) 0f else 1f
        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = ANIMATION_MS
            interpolator = FastOutSlowInInterpolator()
            addUpdateListener {
                val padding = (startPadding + (endPadding - startPadding) * it.animatedFraction).toInt()
                updatePadding(left = padding, right = padding)
                pill.alpha = startAlpha + (endAlpha - startAlpha) * it.animatedFraction
            }
            start()
        }
    }

    private fun updateMargin() {
        margin = launcher.deviceProfile.getAllAppsIconStartMargin(context)
        animator?.cancel()
        val padding = if (isActive) margin / 2 else margin
        updatePadding(left = padding, right = padding)
        pill.alpha = if (isActive) 0f else 1f
        extraButtons.forEach { it.isVisible = field.text.isNullOrEmpty() }
    }

    override fun onDeviceProfileChanged(dp: DeviceProfile) = updateMargin()

    override fun setInsets(insets: Rect) = updateLayoutParams<MarginLayoutParams> {
        topMargin = when {
            // The sheet keeps the distance to the top itself, but not to its handle
            launcher.deviceProfile.shouldShowAllAppsOnSheet() -> resources.getDimensionPixelSize(R.dimen.bottom_sheet_handle_area_height)

            else -> max(
                -resources.getDimensionPixelSize(R.dimen.all_apps_search_vertical_offset),
                insets.top - resources.getDimensionPixelSize(R.dimen.qsb_margin_top_adjusting),
            )
        }
    }

    override fun setBackgroundVisibility(visible: Boolean, maxAlpha: Float) {
        isBackgroundVisible = visible
    }

    override fun getBackgroundVisibility() = isBackgroundVisible

    private companion object {
        const val ANIMATION_MS = 300L
        const val FADE_MS = 150L
        const val HINT_OPACITY = 0xB3
    }
}
