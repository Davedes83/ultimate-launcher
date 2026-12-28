package app.ultimatelauncher.glance.cards

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.getSystemService
import app.ultimatelauncher.glance.GlanceAccess
import app.ultimatelauncher.glance.GlanceButton
import app.ultimatelauncher.glance.GlanceCard
import app.ultimatelauncher.glance.GlanceNews
import app.ultimatelauncher.glance.GlanceRank
import app.ultimatelauncher.glance.GlanceSource
import app.ultimatelauncher.glance.GlanceSymbol
import app.ultimatelauncher.glance.GlanceTap
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.pages.NotificationAccess
import com.android.launcher3.R
import com.android.launcher3.notification.NotificationListener
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.transformLatest

/** The song that is playing, with buttons for it. */
class MusicCards(private val context: Context, settings: UltimateSettings) : GlanceSource(settings.smartspaceNowPlaying, R.string.smartspace_now_playing, R.string.smartspace_now_playing_description, GlanceAccess.NOTIFICATIONS) {

    /** Android only shows players to apps that may see notifications. */
    override fun hasAccess() = NotificationAccess.isAllowed(context)

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getNews(): Flow<GlanceNews> {
        val players = context.getSystemService<MediaSessionManager>()
        if (players == null || !hasAccess()) return flowOf(GlanceNews.NONE)
        return watch(players).transformLatest { player ->
            if (player != null && !player.isPlaying) {
                // The user may want to go on listening
                val left = PAUSED_MS - (SystemClock.elapsedRealtime() - (player.playbackState?.lastPositionUpdateTime ?: 0))
                if (left > 0) {
                    emit(GlanceNews(createCard(player)))
                    delay(left)
                }
                emit(GlanceNews.NONE)
            } else {
                emit(GlanceNews(player?.let(::createCard)))
            }
        }
    }

    /** The player that the user hears, or the last one if nothing is playing. It comes again with every change of it. */
    private fun watch(players: MediaSessionManager): Flow<MediaController?> = callbackFlow {
        val listener = ComponentName(context, NotificationListener::class.java)
        val handler = Handler(Looper.getMainLooper())
        var watched = emptyList<MediaController>()
        val callback = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) = update()

            override fun onMetadataChanged(metadata: MediaMetadata?) = update()

            fun update() {
                trySend(watched.firstOrNull { it.isPlaying } ?: watched.filter { it.isPaused }.maxByOrNull { it.playbackState?.lastPositionUpdateTime ?: 0 })
            }
        }
        fun watchAll(controllers: List<MediaController>) {
            watched.forEach { it.unregisterCallback(callback) }
            watched = controllers
            watched.forEach { it.registerCallback(callback, handler) }
            callback.update()
        }
        val onChange = MediaSessionManager.OnActiveSessionsChangedListener { watchAll(it.orEmpty()) }
        players.addOnActiveSessionsChangedListener(onChange, listener, handler)
        watchAll(players.getActiveSessions(listener))
        awaitClose {
            players.removeOnActiveSessionsChangedListener(onChange)
            watched.forEach { it.unregisterCallback(callback) }
        }
    }

    private val MediaController.isPlaying get() = playbackState?.state.let { it == PlaybackState.STATE_PLAYING || it == PlaybackState.STATE_BUFFERING }
    private val MediaController.isPaused get() = playbackState?.state == PlaybackState.STATE_PAUSED

    private fun createCard(player: MediaController): GlanceCard? {
        val song = player.metadata ?: return null
        val title = song.find(MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: return null
        val artist = song.find(MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
        return GlanceCard(
            id = "music",
            rank = GlanceRank.MUSIC,
            title = title,
            text = artist ?: getAppName(player.packageName),
            symbol = GlanceSymbol(Icon.createWithResource(context, R.drawable.ic_music_note)),
            tap = player.sessionActivity?.let(GlanceTap::send) ?: context.packageManager.getLaunchIntentForPackage(player.packageName)?.let(GlanceTap::open),
            buttons = createButtons(player),
        )
    }

    private fun MediaMetadata.find(vararg keys: String) = keys.firstNotNullOfOrNull { key -> getText(key)?.toString()?.takeIf { it.isNotBlank() } }

    private fun getAppName(app: String) = with(context.packageManager) {
        runCatching { getApplicationInfo(app, 0).loadLabel(this).toString() }.getOrDefault("")
    }

    /** Some players can't go back or on, for example a radio. */
    private fun createButtons(player: MediaController): List<GlanceButton> {
        val controls = player.transportControls
        val actions = player.playbackState?.actions ?: 0
        fun button(icon: Int, label: Int, press: () -> Unit) = GlanceButton(GlanceSymbol(Icon.createWithResource(context, icon)), context.getString(label)) { press() }
        return listOfNotNull(
            if (actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L) button(R.drawable.glance_previous, R.string.glance_music_previous, controls::skipToPrevious) else null,
            if (player.isPlaying) button(R.drawable.glance_pause, R.string.glance_music_pause, controls::pause) else button(R.drawable.glance_play, R.string.glance_music_play, controls::play),
            if (actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L) button(R.drawable.glance_next, R.string.glance_music_next, controls::skipToNext) else null,
        )
    }

    private companion object {
        /** How long a song is shown after it was paused. */
        const val PAUSED_MS = 2 * 60_000L
    }
}
