package app.ultimatelauncher.glance

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import app.ultimatelauncher.checkup.StartTimer
import app.ultimatelauncher.glance.cards.AlarmCards
import app.ultimatelauncher.glance.cards.BatteryCards
import app.ultimatelauncher.glance.cards.EventCards
import app.ultimatelauncher.glance.cards.FlashlightCards
import app.ultimatelauncher.glance.cards.Forecasts
import app.ultimatelauncher.glance.cards.GoogleCards
import app.ultimatelauncher.glance.cards.MusicCards
import app.ultimatelauncher.glance.cards.RainCards
import app.ultimatelauncher.glance.cards.TipCards
import app.ultimatelauncher.glance.cards.WeatherNews
import app.ultimatelauncher.settings.UltimateSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** Collects everything that At a Glance shows. It only looks for news while someone can see them. */
class Glance private constructor(context: Context) {
    private val settings = UltimateSettings.get(context)
    private val forecasts = Forecasts(context, settings)

    /** The ones that the user can turn on, in this order. */
    val sources: List<GlanceSource> = listOf(
        GoogleCards(context, settings, forecasts),
        WeatherNews(context, settings, forecasts),
        RainCards(context, settings, forecasts),
        EventCards(context, settings),
        AlarmCards(context, settings),
        MusicCards(context, settings),
        BatteryCards(context, settings),
        FlashlightCards(context, settings),
        TipCards(context, settings, ::needsSetup),
    )

    private val available = sources.filter { it.isAvailable }

    /** Goes up each time that Android allows something else. */
    private val accessChanges = MutableStateFlow(0)

    /** The first card comes first. */
    val news: StateFlow<GlanceNews> = combine(available.map(::listen)) { all ->
        GlanceNews(
            cards = all.flatMap { it.cards }.sortedByDescending { it.rank },
            // There's only room for one, and whoever turns on another weather than Google's wants to see that
            weather = all.mapNotNull { it.weather }.lastOrNull(),
        )
    }.stateIn(MainScope(), SharingStarted.WhileSubscribed(), GlanceNews.NONE)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun listen(source: GlanceSource): Flow<GlanceNews> {
        var last = GlanceNews.NONE
        return combine(source.setting.flow, accessChanges) { isOn, _ -> isOn }.flatMapLatest { isOn ->
            if (!isOn) return@flatMapLatest flowOf(GlanceNews.NONE)
            source.getNews()
                .onStart {
                    // Until there's something new, for example after coming back from an app
                    emit(last)
                    // Some of them take a while, and the icons are more important when the launcher starts
                    StartTimer.waitForHome()
                }
                .catch {
                    // One of them must not take the others with it
                    Log.w(TAG, "No news from ${source.javaClass.simpleName}", it)
                    emit(GlanceNews.NONE)
                }
                .onEach { last = it }
        }
    }

    /** Sources that couldn't find anything before get another chance. */
    fun onAccessChanged() = accessChanges.update { it + 1 }

    private fun needsSetup() = available.any { it.setting.value && !it.hasAccess() }

    companion object {
        private const val TAG = "Glance"

        @SuppressLint("StaticFieldLeak") // It's the context of the app
        private var instance: Glance? = null

        /** Only for the main thread. */
        fun get(context: Context) = instance ?: Glance(context.applicationContext).also { instance = it }
    }
}
