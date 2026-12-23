package com.application.bibleapp.audio

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.application.bibleapp.R
import com.application.bibleapp.data.local.BibleDatabaseManager
import com.application.bibleapp.data.model.BibleBooks
import com.application.bibleapp.data.model.ChapterAudio
import com.application.bibleapp.data.model.ChapterAudioItem
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/** How far the back and forward buttons skip. */
const val CHAPTER_AUDIO_SKIP_MS = 15_000L

/**
 * Plays a chapter's recording (#367), and keeps playing with the screen off or the app in the
 * background. Media3's session gives the notification, lock-screen and headphone controls for
 * free; the reader talks to it through [ChapterAudioViewModel][com.application.bibleapp.viewmodel.ChapterAudioViewModel].
 *
 * The queue always holds the chapter after the one playing, so the next one starts on its own
 * and the notification's Next button works. Streaming only: nothing is saved on the phone.
 */
@OptIn(UnstableApi::class)
class ChapterAudioService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    /** Book names in each version's own language, read once per version (#540). */
    private val bookNames = ConcurrentHashMap<String, Map<Int, String>>()
    private val bookNamesExecutor = MoreExecutors.listeningDecorator(Executors.newSingleThreadExecutor())

    override fun onCreate() {
        super.onCreate()
        // The app's own status-bar icon rather than Media3's generic play button.
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().apply {
                setSmallIcon(R.drawable.ic_notification_daily_verse)
            }
        )
        val player = ExoPlayer.Builder(this)
            // An ESV chapter's address is our server's; the resolver swaps in Crossway's (#422).
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(ResolvingDataSource.Factory(DefaultDataSource.Factory(this), EsvAudioResolver()))
            )
            // Speech, so another app's sound pauses it (audio focus) rather than mixing in, and
            // unplugging headphones pauses it instead of playing out loud.
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true)
            // Keeps the CPU and Wi-Fi awake while it streams with the screen off.
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setSeekBackIncrementMs(CHAPTER_AUDIO_SKIP_MS)
            .setSeekForwardIncrementMs(CHAPTER_AUDIO_SKIP_MS)
            .build()
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = queueNextChapter(player)
        })

        val openApp = packageManager.getLaunchIntentForPackage(packageName)?.let { launch ->
            PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        mediaSession = MediaSession.Builder(this, player)
            .setCallback(object : MediaSession.Callback {
                // A controller's items arrive without their address (Media3 strips it between
                // processes), so each is rebuilt here from its id, which also refuses any that
                // isn't one of our chapters. The version's book names come from the database,
                // off the main thread, so the notification says "Salmos 23" for RV1909 (#540).
                override fun onAddMediaItems(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    mediaItems: MutableList<MediaItem>
                ): ListenableFuture<MutableList<MediaItem>> = bookNamesExecutor.submit<MutableList<MediaItem>> {
                    mediaItems.mapNotNull { mediaItem ->
                        ChapterAudio.parseMediaId(mediaItem.mediaId)?.let { chapterMediaItem(it, bookNamesFor(it.versionId)) }
                    }.toMutableList()
                }
            })
            .apply { openApp?.let(::setSessionActivity) }
            .build()
    }

    /** Adds the chapter after the current one when nothing follows it yet. */
    private fun queueNextChapter(player: Player) {
        if (player.currentMediaItemIndex != player.mediaItemCount - 1) return
        val current = ChapterAudio.parseMediaId(player.currentMediaItem?.mediaId) ?: return
        // A chapter the recording doesn't read as the app shows it (Luther 1912, #537) isn't
        // queued, so the player stops before it instead of reading the wrong verses; the reader's
        // player says why ([ChapterAudioState.unrecordedNext]).
        val next = ChapterAudio.playableNext(current) ?: return
        // The current item came through onAddMediaItems, so its version's names are cached.
        player.addMediaItem(chapterMediaItem(next, bookNames[next.versionId].orEmpty()))
    }

    private fun bookNamesFor(versionId: String): Map<Int, String> =
        bookNames.getOrPut(versionId) { BibleDatabaseManager.getBookNames(this, versionId) }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    /** Swiping the app away stops the service unless it's playing, as music apps do. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        bookNamesExecutor.shutdown()
        super.onDestroy()
    }
}

/**
 * [item] as the player's media item, titled with the book's name in [bookNames] (the version's
 * own, as the reader shows it: #540). The reader's controller sends it without names; the
 * service rebuilds it with them in onAddMediaItems.
 */
fun chapterMediaItem(item: ChapterAudioItem, bookNames: Map<Int, String> = emptyMap()): MediaItem =
    MediaItem.Builder()
        .setMediaId(item.mediaId)
        .apply { ChapterAudio.url(item)?.let { setUri(it.toUri()) } }
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(chapterAudioTitle(item, bookNames))
                .setArtist(item.narrator.displayName)
                .setAlbumTitle(item.versionId)
                .setMediaType(MediaMetadata.MEDIA_TYPE_AUDIO_BOOK_CHAPTER)
                .build()
        )
        .build()

/** "Salmos 23": the version's own book name, or the English one when [bookNames] has none
 *  (KJV, which keeps no names, or a version downloaded before names were saved). */
fun chapterAudioTitle(item: ChapterAudioItem, bookNames: Map<Int, String>): String {
    val bookName = bookNames[item.bookId] ?: BibleBooks.getBookById(item.bookId)?.name.orEmpty()
    return "$bookName ${item.chapter}"
}
