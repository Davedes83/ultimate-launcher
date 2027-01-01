package app.ultimatelauncher.search

import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.graphics.drawable.Icon
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import app.ultimatelauncher.home.HomeActivity
import com.android.launcher3.model.data.AppInfo
import java.util.Objects

/** Something that the search shows. Two results with the same [key] are the same thing. */
sealed interface Result {
    val key: String
}

/** An app, shown as its icon. */
data class AppResult(val app: AppInfo) : Result {
    override val key get() = "app:${app.toComponentKey()}"

    // An app that was updated is another object, and then its icon may be another one too
    override fun equals(other: Any?) = other is AppResult && other.app === app

    override fun hashCode() = System.identityHashCode(app)
}

/** A shortcut of an app, for example "New message". It can be dragged to the home screen. */
data class ShortcutResult(val shortcut: ShortcutInfo) : Result {
    override val key get() = "shortcut:${shortcut.`package`}:${shortcut.id}:${shortcut.userHandle.hashCode()}"
}

/** A line with an icon and a text. */
data class RowResult(
    override val key: String,
    val title: String,
    val action: ResultAction,
    val icon: ResultIcon,
    val subtitle: String? = null,
    val buttons: List<RowButton> = emptyList(),
) : Result

data class RowButton(val icon: ResultIcon, val label: String, val action: ResultAction)

/** The name of the results below it. */
data class HeaderResult(val section: String, val title: String, val hiddenCount: Int) : Result {
    override val key get() = "header:$section"
}

/** The names of the tabs, above the apps of the [selected] one. */
data class TabsResult(val selected: StartTab) : Result {
    override val key get() = "tabs"
}

/** The buttons at the end. */
data class FooterResult(val showsAllAppsButton: Boolean) : Result {
    override val key get() = "footer"
}

/** Says that there is nothing to show. */
data class MessageResult(val title: String, val text: String? = null) : Result {
    override val key get() = "message"
}

/** What happens after a tap. */
sealed interface ResultAction {
    class Open(val intent: Intent) : ResultAction {
        private val address = intent.toUri(Intent.URI_INTENT_SCHEME)

        override fun equals(other: Any?) = other is Open && other.address == address

        override fun hashCode() = address.hashCode()
    }

    data class OpenPending(val intent: PendingIntent) : ResultAction

    data class Copy(val text: String) : ResultAction

    /** Puts [text] in the search box, to change it or to search again. */
    data class Fill(val text: String) : ResultAction

    /** Something that the launcher does itself. The [id] tells it from others. */
    class Run(private val id: String, val leavesSearch: Boolean = true, val block: suspend (HomeActivity) -> Unit) : ResultAction {
        override fun equals(other: Any?) = other is Run && other.id == id

        override fun hashCode() = id.hashCode()
    }
}

sealed interface ResultIcon {
    /** A symbol in a circle. */
    data class Symbol(@DrawableRes val id: Int) : ResultIcon

    /** A picture with its own colors. */
    data class Drawing(@DrawableRes val id: Int) : ResultIcon

    /** A photo or video, or the symbol if it has no picture. */
    data class Thumbnail(val uri: Uri, @DrawableRes val symbol: Int) : ResultIcon

    /** The photo of a person, or the first letter of the [name]. */
    data class Person(val name: String, val photo: Uri?) : ResultIcon

    /** The icon of an app. */
    data class Package(val packageName: String) : ResultIcon

    /** An icon from another app. */
    class Other(val icon: Icon, private val id: String) : ResultIcon {
        override fun equals(other: Any?) = other is Other && other.id == id

        override fun hashCode() = Objects.hash(id)
    }
}

/**
 * Results that belong together. The search shows the first [shown] of them, and the others after a tap
 * on the title. Without a [title] all of them are shown.
 */
class Section(val place: Place, val results: List<Result>, @StringRes val title: Int? = null, val shown: Int = Int.MAX_VALUE)

/**
 * Where the results are shown, from top to bottom. What comes from the internet is below what is on
 * the phone, so nothing moves away under the finger. Enter only opens what [isMeant] with the query.
 */
enum class Place(val isMeant: Boolean = true) {
    /** Words such as "timer 10" say what the user wants. */
    COMMANDS,
    APPS,

    /** The query may be a command, but also the start of something else. */
    POSSIBLE_COMMANDS,
    ANSWERS,
    CONTACTS,
    SETTINGS,
    FILES(isMeant = false),
    WEB,
    ADD_ONS(isMeant = false),
    ELSEWHERE,
}
