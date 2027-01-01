package app.ultimatelauncher.glance

import androidx.annotation.StringRes
import app.ultimatelauncher.settings.Setting
import kotlinx.coroutines.flow.Flow

/** What is there to see at the moment. */
class GlanceNews(val cards: List<GlanceCard> = emptyList(), val weather: GlanceWeather? = null) {
    constructor(card: GlanceCard?) : this(listOfNotNull(card))

    companion object {
        val NONE = GlanceNews()
    }
}

/** What Android has to allow before something can be shown. */
enum class GlanceAccess { NONE, CALENDAR, NOTIFICATIONS, GOOGLE_WIDGET }

/** Finds one kind of news. The user can turn each of them on and off with its [setting]. */
abstract class GlanceSource(
    val setting: Setting<Boolean>,
    @param:StringRes val label: Int,
    @param:StringRes val description: Int,
    val access: GlanceAccess = GlanceAccess.NONE,
) {
    open val isAvailable get() = true

    /** If Android already allows what is needed for it. */
    open fun hasAccess() = true

    /** Whether the user still has to choose a place for it. */
    open val needsPlace get() = false

    /** Only runs while someone looks at At a Glance. It can assume that the user has turned it on. */
    abstract fun getNews(): Flow<GlanceNews>
}
