package app.ultimatelauncher.pages

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.theme.UltimateTheme
import com.android.app.animation.Interpolators
import com.android.launcher3.CellLayout
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.statemanager.StateManager.StateListener
import com.android.launcher3.util.OnboardingPrefs
import com.android.launcher3.util.Themes
import com.android.launcher3.views.ArrowTipView
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * The pages as a row of small pictures at the bottom of the screen, while the home screen is being arranged. A tap opens
 * a page, dragging one moves it, and the house under it makes it the main page.
 */
class PageStrip(context: Context, attributes: AttributeSet?) :
    AbstractComposeView(context, attributes),
    StateListener<LauncherState> {
    /** Phones with a wide screen show several pages next to each other. They have one picture together. */
    private data class Pages(val id: Int, val contents: List<ViewGroup>)

    private val launcher = Launcher.getLauncher(context)
    private val workspace get() = launcher.workspace
    private val all = mutableStateListOf<Pages>()
    private var home by mutableIntStateOf(-1)
    private var open by mutableIntStateOf(-1)
    private var ratio = 1f
    private var textColor by mutableStateOf(Color.White)

    /** The pictures are drawn again when it changes. */
    private var version by mutableIntStateOf(0)

    private var tip: ArrowTipView? = null
    private val onLayout = OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> onChange() }

    // Icons and widgets that were just put down first move to their place
    private val redraw = Runnable { version++ }
    private val tipRunnable = Runnable { showTip() }

    // The launcher starts faster without it
    override val shouldCreateCompositionOnAttachedToWindow = false

    override fun onStateTransitionStart(state: LauncherState) {
        if (state == LauncherState.EDIT_MODE) {
            show(state.getTransitionDuration(launcher, true).toLong())
        } else if (visibility == VISIBLE) {
            hide(LauncherState.EDIT_MODE.getTransitionDuration(launcher, false).toLong())
        }
    }

    override fun onStateTransitionComplete(state: LauncherState) {
        if (state == LauncherState.EDIT_MODE && !OnboardingPrefs.EDIT_MODE_PAGE_STRIP_TIP_SEEN.get(launcher)) postDelayed(tipRunnable, 150)
    }

    private fun show(duration: Long) {
        textColor = Color(Themes.getAttrColor(context, R.attr.workspaceTextColor))
        readPages()
        findOpenPage()
        if (visibility != VISIBLE) {
            workspace.addOnLayoutChangeListener(onLayout)
            workspace.setOnPagesMoved(::findOpenPage)
            visibility = VISIBLE
            alpha = 0f
            translationY = layoutParams.height.toFloat()
        }
        animate().alpha(1f).translationY(0f).setDuration(duration).setInterpolator(Interpolators.DECELERATE_2).withEndAction(null)
    }

    private fun hide(duration: Long) {
        hideTip()
        workspace.removeOnLayoutChangeListener(onLayout)
        workspace.setOnPagesMoved(null)
        animate().alpha(0f).translationY(height.toFloat()).setDuration(duration).setInterpolator(Interpolators.ACCELERATE).withEndAction { visibility = GONE }
    }

    private fun showTip() {
        if (visibility != VISIBLE || width == 0) return
        LauncherPrefs.get(launcher).put(OnboardingPrefs.EDIT_MODE_PAGE_STRIP_TIP_SEEN, true)
        val place = IntArray(2).also(::getLocationOnScreen)
        tip = ArrowTipView(launcher, false).showAtLocation(resources.getString(R.string.page_strip_tip), place[0] + width / 2, place[1])
    }

    private fun hideTip() {
        removeCallbacks(tipRunnable)
        tip?.close(true)
        tip = null
    }

    private fun onChange() {
        readPages()
        removeCallbacks(redraw)
        postDelayed(redraw, 400)
    }

    private fun readPages() {
        val area = (workspace.getChildAt(0) as? CellLayout)?.shortcutsAndWidgets ?: return
        ratio = area.width.coerceAtLeast(1).toFloat() / area.height.coerceAtLeast(1)
        val starts = workspace.reorderablePageGroupStarts
        val now = List(starts.size()) { number ->
            val first = starts[number]
            val contents = (first until (first + workspace.panelCount).coerceAtMost(workspace.childCount)).map { (workspace.getChildAt(it) as CellLayout).shortcutsAndWidgets }
            Pages(workspace.getScreenIdForPageIndex(first), contents)
        }
        if (now != all.toList()) {
            all.clear()
            all += now
        }
        home = workspace.defaultPageGroupIndex
        version++
    }

    private fun findOpenPage() {
        val starts = workspace.reorderablePageGroupStarts
        val page = workspace.nextPage
        open = (0 until starts.size()).lastOrNull { starts[it] <= page && page < starts[it] + workspace.panelCount } ?: -1
    }

    private fun move(from: Int, to: Int): Boolean {
        val isPossible = to in all.indices && workspace.moveReorderablePageGroup(from, to)
        if (isPossible) onChange()
        findOpenPage()
        return isPossible
    }

    @Composable
    override fun Content() = UltimateTheme {
        val haptics = LocalHapticFeedback.current
        val list = rememberLazyListState()
        val reorder = rememberReorderableLazyListState(list) { from, to ->
            if (move(from.index, to.index)) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
        LaunchedEffect(open) { if (open >= 0) list.animateScrollToItem((open - 1).coerceAtLeast(0)) }
        LazyRow(
            state = list,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(all, key = { _, pages -> pages.id }) { index, pages ->
                ReorderableItem(reorder, pages.id) { isDragging ->
                    val handle = Modifier.longPressDraggableHandle(
                        onDragStarted = {
                            hideTip()
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                    )
                    PageCard(index, pages, isDragging, handle)
                }
            }
        }
    }

    @Composable
    private fun PageCard(index: Int, pages: Pages, isDragging: Boolean, modifier: Modifier = Modifier) {
        val scale by animateFloatAsState(if (isDragging) 1.06f else 1f, label = "scale")
        val border by animateColorAsState(if (index == open) textColor else Color.Transparent, label = "border")
        val label = stringResource(if (index == home) R.string.pages_number_home else R.string.pages_number, index + 1)
        val moveBack = stringResource(R.string.pages_move_back)
        val moveForward = stringResource(R.string.pages_move_forward)
        // What is on the page has to stand out from the card, and it was made for the wallpaper
        val background = if (textColor.luminance() > 0.5f) Color.Black.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.5f)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CARD)
                .background(background)
                .border(2.dp, border, CARD)
                .clickable { workspace.snapToPage(workspace.reorderablePageGroupStarts[index]) }
                .widthIn(min = 52.dp)
                .semantics {
                    contentDescription = label
                    customActions = listOfNotNull(
                        CustomAccessibilityAction(moveBack) { move(index, index - 1) }.takeIf { index > 0 },
                        CustomAccessibilityAction(moveForward) { move(index, index + 1) }.takeIf { index < all.lastIndex },
                    )
                },
        ) {
            val width = (PICTURE_HEIGHT - PICTURE_PADDING * 2) * ratio + PICTURE_PADDING * 2
            Row { pages.contents.forEach { PagePicture(it, ratio, Modifier.width(width).height(PICTURE_HEIGHT), version = { version }) } }
            Box(Modifier.width((width * pages.contents.size).coerceAtLeast(52.dp)).height(32.dp).clickable { makeHome(index) }, Alignment.Center) {
                val color by animateColorAsState(textColor.copy(alpha = if (index == home) 1f else 0.45f), label = "house")
                Icon(Icons.Rounded.Home, stringResource(if (index == home) R.string.pages_is_home else R.string.pages_make_home), Modifier.size(20.dp), color)
            }
        }
    }

    private fun makeHome(index: Int) {
        hideTip()
        workspace.setDefaultPageForReorderableGroup(index)
        home = index
    }

    companion object {
        private val CARD = RoundedCornerShape(16.dp)
        private val PICTURE_HEIGHT = 80.dp

        /** Shows the strip whenever the home screen is being arranged. */
        @JvmStatic
        fun connect(launcher: Launcher) {
            launcher.findViewById<View>(R.id.edit_mode_page_strip)?.let { launcher.stateManager.addStateListener(it as PageStrip) }
        }
    }
}
