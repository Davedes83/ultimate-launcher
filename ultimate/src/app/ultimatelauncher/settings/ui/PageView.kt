package app.ultimatelauncher.settings.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Between two rows in a card, where its line shows. */
private val ROW_SPACE = 1.dp

/** A screen with fewer groups doesn't need buttons for them. */
private const val MIN_GROUPS_WITH_BUTTONS = 4

/** A setting to scroll to and light up. Another one with the same [title] does it again. */
class Found(@StringRes val title: Int)

/** Goes to the setting that is in the way of another one. */
internal val LocalShowSetting = staticCompositionLocalOf<(Obstacle) -> Unit> { {} }

/** [found] is the setting that the user searched for. The page scrolls to it and lights it up. */
@Composable
fun PageView(page: Page, found: Found? = null, subtitle: String? = null, symbol: Symbol? = null) {
    val scroll = rememberScrollState()
    val groups = page.groups.filter { it.title != null && it.isVisible?.invoke() ?: true }
    val places = remember(page, scroll) { GroupPlaces(scroll) }
    places.groups = groups
    val header = Header(
        title = text(page.title),
        subtitle = subtitle,
        picture = symbol?.let { { Badge(it) } },
        below = if (groups.size < MIN_GROUPS_WITH_BUTTONS) null else ({ GroupButtons(places) }),
    )
    PageFrame(header, scroll = scroll) {
        Column(Modifier.onPlaced { places.content = it }, Arrangement.spacedBy(GROUP_SPACE)) {
            page.groups.forEach { group -> GroupView(group, found, places) }
        }
    }
}

/** Knows which group is at the top of the screen. */
@Stable
private class GroupPlaces(private val scroll: ScrollState) {
    var groups by mutableStateOf(emptyList<Group>())

    var content: LayoutCoordinates? = null
    val preview = PinnedPlace(scroll)

    private val coordinates = mutableMapOf<Group, LayoutCoordinates>()

    /** Not all groups can scroll up to the top, so the one that the user chose counts. */
    private var chosen by mutableStateOf<Group?>(null)
    private var chosenAt by mutableStateOf(-1)

    val current: Group? by derivedStateOf {
        val now = scroll.value
        chosen?.takeIf { it in groups && (scroll.isScrollInProgress || chosenAt == now) }
            ?: groups.lastOrNull { getOffset(it)?.let { offset -> offset <= now + preview.covered + MARGIN } == true }
            ?: groups.firstOrNull()
    }

    fun onPlaced(group: Group, place: LayoutCoordinates) {
        coordinates[group] = place
    }

    /** Not measured on the screen, because the content only moves there after [scroll] has its new value. */
    private fun getOffset(group: Group): Int? {
        val content = content?.takeIf { it.isAttached } ?: return null
        val place = coordinates[group]?.takeIf { it.isAttached } ?: return null
        return content.localPositionOf(place).y.roundToInt()
    }

    suspend fun scrollTo(group: Group) {
        val offset = getOffset(group)?.let { it - preview.covered } ?: return
        chosen = group
        chosenAt = -1
        scroll.animateScrollTo(offset)
        chosenAt = scroll.value
    }

    private companion object {
        const val MARGIN = 120
    }
}

@Composable
private fun GroupButtons(places: GroupPlaces) {
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val current = places.current
    val index = places.groups.indexOf(current)
    LaunchedEffect(index) { if (index >= 0) list.animateScrollToItem((index - 1).coerceAtLeast(0)) }
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        state = list,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(places.groups) { _, group ->
            GroupButton(text(group.title ?: return@itemsIndexed), group == current) { scope.launch { places.scrollTo(group) } }
        }
    }
}

@Composable
private fun GroupButton(title: String, isCurrent: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val background by animateColorAsState(if (isCurrent) colors.primary else colors.surfaceContainer)
    val color by animateColorAsState(if (isCurrent) colors.onPrimary else colors.onSurfaceVariant)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(background)
            .border(1.dp, colors.onSurface.copy(alpha = 0.07f), shape)
            .selectable(isCurrent, role = Role.Tab, onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(title, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1) }
}

@Composable
private fun GroupView(group: Group, found: Found?, places: GroupPlaces) {
    if (group.isPinned) return PinnedPreview(group, places.preview) { places.content }
    Conditional(group.isVisible, GROUP_SPACE) {
        if (group.isCard) {
            CardGroup(
                modifier = Modifier.onPlaced { places.onPlaced(group, it) },
                title = group.title?.let { text(it) },
                footer = group.footer?.let { text(it) },
            ) { group.items.forEach { ItemView(it, found) } }
        } else {
            group.items.forEach { ItemView(it, found) }
        }
    }
}

@Composable
private fun ItemView(item: Item, found: Found?) {
    Conditional(item.isVisible) {
        if (found != null && item.title == found.title) Highlighted(found, item.content) else item.content()
    }
}

/** Rows in one card with thin lines between them. */
@Composable
fun CardGroup(
    modifier: Modifier = Modifier,
    title: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier) {
        if (title != null) GroupTitle(title)
        Column(
            // The rows have the color of the card, so what is between them shows as a line
            modifier = Modifier.padding(horizontal = 16.dp).card(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)),
            verticalArrangement = Arrangement.spacedBy(ROW_SPACE),
            content = content,
        )
        if (footer != null) GroupFooter(footer)
    }
}

@Composable
fun GroupTitle(text: String) = Row(
    modifier = Modifier.padding(start = 20.dp, end = 24.dp, top = 10.dp, bottom = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Box(Modifier.size(width = 4.dp, height = 16.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
    Text(text, Modifier.semantics { heading() }, MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
}

@Composable
fun GroupFooter(text: String) = Text(
    text = text,
    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 4.dp),
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** Shows the [content] while the [condition] is true. If that's more than one thing, there's some [space] between them. */
@Composable
fun Conditional(condition: Condition?, space: Dp = ROW_SPACE, content: @Composable () -> Unit) {
    if (condition == null) {
        content()
    } else {
        AnimatedVisibility(condition(), enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(verticalArrangement = Arrangement.spacedBy(space)) { content() }
        }
    }
}

/** True for the setting that the user searched for. */
internal val LocalIsFound = staticCompositionLocalOf { false }

/** Scrolls to the content and lights it up twice. */
@Composable
private fun Highlighted(found: Found, content: @Composable () -> Unit) {
    val requester = remember { BringIntoViewRequester() }
    val strength = remember { Animatable(0f) }
    val color = MaterialTheme.colorScheme.primary
    LaunchedEffect(found) {
        delay(350) // until the screen is open
        requester.bringIntoView()
        repeat(2) {
            strength.animateTo(0.3f, tween(300))
            strength.animateTo(0f, tween(500))
        }
    }
    Box(
        Modifier.bringIntoViewRequester(requester).drawWithContent {
            drawContent()
            drawRect(color, alpha = strength.value)
        },
    ) { CompositionLocalProvider(LocalIsFound provides true, content = content) }
}
