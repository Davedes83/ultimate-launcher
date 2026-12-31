package app.ultimatelauncher.settings.ui

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import app.ultimatelauncher.settings.LocalIsWide
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.Route
import com.android.launcher3.R

/** A tablet or an unfolded phone is wider than what is easy to read. */
private val MAX_WIDTH = 640.dp

/** In dp. */
internal const val LOW = 480

internal val GROUP_SPACE = 14.dp

/** What is above the content of a screen. The [picture] shows which part of the launcher it's about. */
class Header(
    val title: String,
    val subtitle: String? = null,
    val picture: (@Composable () -> Unit)? = null,
    /** For example buttons that go to a part of the screen. */
    val below: (@Composable () -> Unit)? = null,
)

/** The frame of all screens in the settings: the title, a back button, and the content. */
@Composable
fun PageFrame(
    title: String,
    modifier: Modifier = Modifier,
    hasBackButton: Boolean = canGoBack(),
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(GROUP_SPACE),
    isScrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) = PageFrame(Header(title), modifier, hasBackButton, actions, bottomBar, verticalArrangement, if (isScrollable) rememberScrollState() else null) { content() }

/** Without [scroll], the content is as high as the screen. */
@Composable
fun PageFrame(
    header: Header,
    modifier: Modifier = Modifier,
    hasBackButton: Boolean = canGoBack(),
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(GROUP_SPACE),
    scroll: ScrollState? = rememberScrollState(),
    content: @Composable ColumnScope.(PaddingValues) -> Unit,
) = ListPageFrame(header, modifier, hasBackButton, actions, bottomBar) { padding ->
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (scroll != null) Modifier.verticalScroll(scroll) else Modifier)
            .padding(padding)
            .padding(bottom = 24.dp),
        verticalArrangement = verticalArrangement,
    ) { content(padding) }
}

/** For content that scrolls by itself, for example a long list. It has to use the padding that it gets. */
@Composable
fun ListPageFrame(
    title: String,
    modifier: Modifier = Modifier,
    hasBackButton: Boolean = canGoBack(),
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) = ListPageFrame(Header(title), modifier, hasBackButton, actions, bottomBar, content)

@Composable
fun ListPageFrame(
    header: Header,
    modifier: Modifier = Modifier,
    hasBackButton: Boolean = canGoBack(),
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) = Scaffold(
    modifier = modifier,
    topBar = { HeaderView(header, hasBackButton, actions) },
    // The page scrolls behind it
    bottomBar = {
        Box(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            Alignment.TopCenter,
        ) { Box(Modifier.widthIn(max = MAX_WIDTH)) { bottomBar() } }
    },
    // Beside the camera there's no room for the content, like for the title
    contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
) { padding ->
    val direction = LocalLayoutDirection.current
    Box(
        Modifier.fillMaxSize().padding(start = padding.calculateStartPadding(direction), end = padding.calculateEndPadding(direction)).imePadding(),
        Alignment.TopCenter,
    ) {
        Box(Modifier.widthIn(max = MAX_WIDTH)) { content(PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding())) }
    }
}

@Composable
private fun HeaderView(header: Header, hasBackButton: Boolean, actions: @Composable RowScope.() -> Unit) {
    // A phone that is held sideways has less height, and the title stays while the page scrolls
    val isLow = LocalConfiguration.current.screenHeightDp < LOW
    val background = MaterialTheme.colorScheme.background
    val top = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f).compositeOver(background)
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(top, background)))
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
            Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = MAX_WIDTH)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (isLow) 56.dp else 76.dp)
                        .padding(start = 16.dp, end = 12.dp, top = if (isLow) 6.dp else 12.dp, bottom = if (isLow) 4.dp else 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hasBackButton) BackButton()
                    header.picture?.invoke()
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = header.title,
                            modifier = Modifier.semantics { heading() },
                            style = if (header.subtitle == null) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (header.subtitle != null && !isLow) {
                            Text(
                                text = header.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (hasLargeText()) 4 else 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, content = actions)
                }
                header.below?.invoke()
            }
        }
        // What scrolls behind the title fades out
        Box(Modifier.fillMaxWidth().height(12.dp).background(Brush.verticalGradient(listOf(background, background.copy(alpha = 0f)))))
    }
}

/** On a tablet the list of all sections is next to the open screen. */
@Composable
private fun canGoBack(): Boolean = !LocalIsWide.current || LocalNavigation.current.previousBackStackEntry?.destination?.hasRoute<Route.Start>() == false

@Composable
fun BackButton() {
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(role = Role.Button) { back?.onBackPressed() },
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, text(R.string.settings_back), Modifier.size(22.dp), MaterialTheme.colorScheme.onSurface) }
}

/** The symbol of a part of the launcher, on its own color. */
@Composable
fun Badge(symbol: Symbol, modifier: Modifier = Modifier) {
    val (from, to) = symbol.colors()
    Box(
        modifier.size(44.dp).clip(MaterialTheme.shapes.large).background(Brush.linearGradient(listOf(from, to))),
        Alignment.Center,
    ) { Icon(symbol.icon, null, Modifier.size(24.dp), if (from == Color.White) Color.Black else Color.White) }
}
