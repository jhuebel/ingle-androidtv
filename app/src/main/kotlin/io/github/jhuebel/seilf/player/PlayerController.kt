package io.github.jhuebel.seilf.player

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import io.github.jhuebel.seilf.data.*
import io.github.jhuebel.seilf.ui.describe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class PlayState { Idle, Loading, Playing, Paused, Error, Finished }

/** What the player screen shows about the book that is loaded. */
class Loaded(val itemId: String, val title: String, val author: String, val series: String, val coverUrl: String, val chapters: List<Chapter>, val badges: String)

/**
 * Plays one book at a time and keeps the server's session for it: opens the session, streams the
 * audio with ExoPlayer, sends progress every 15 s of listening and closes the session at the end.
 * Times are whole-book seconds. All of it runs on the main thread.
 */
class PlayerController(
    private val context: Context,
    private val client: AbsClient,
    private val api: LibraryApi,
    private val scope: CoroutineScope,
) {
    var state by mutableStateOf(PlayState.Idle); private set
    var book by mutableStateOf<Loaded?>(null); private set
    var time by mutableDoubleStateOf(0.0); private set
    var duration by mutableDoubleStateOf(0.0); private set
    var speed by mutableDoubleStateOf(1.0); private set
    /** 0 off, -1 end of chapter, otherwise minutes. */
    var sleepMode by mutableIntStateOf(0); private set
    var sleepLeft by mutableIntStateOf(0); private set
    var error by mutableStateOf(""); private set
    /** The book after this one in its series, once this one has finished. */
    var next by mutableStateOf<Book?>(null); private set

    val chapterTitle: String
        get() = book?.chapters?.let { c -> PlayMath.chapterIndex(c, time).takeIf { it >= 0 }?.let { c[it].title } }.orEmpty()
    val active get() = state == PlayState.Loading || state == PlayState.Playing || state == PlayState.Paused

    private var exo: ExoPlayer? = null
    private var session: PlaySession? = null
    private var generation = 0
    private var ticker: Job? = null
    private var itemId = ""
    private var speedItem = ""
    private var settled = false
    private var wantPaused = false
    private var pausedAt = 0L
    private var listened = 0.0
    private var sinceSync = 0
    private var retries = 0
    private var transcode = false
    private var sleepAt = 0.0

    // ---- what the screens ask for

    /** Start a book. [resumeAt] is null for where the server left off. */
    fun start(id: String, resumeAt: Double?) {
        retries = 0; transcode = false
        begin(id, resumeAt)
    }

    fun toggle() {
        val p = exo ?: return
        when {
            state == PlayState.Paused -> {
                wantPaused = false
                val back = PlayMath.rewindAfterPause((System.currentTimeMillis() - pausedAt) / 1000.0)
                p.playWhenReady = true
                if (back > 0) seekTo(time - back)
                refreshState()
            }
            state == PlayState.Playing || state == PlayState.Loading -> {
                wantPaused = true; p.playWhenReady = false; pausedAt = System.currentTimeMillis()
                refreshState()
                sync()   // nothing syncs while paused, so send the exact place now
            }
        }
    }

    fun pause() { if (state == PlayState.Playing) toggle() }

    fun skip(seconds: Double) = seekTo(time + seconds)

    fun nextChapter() { book?.let { b -> PlayMath.nextChapterStart(b.chapters, time)?.let { seekTo(it) } } }
    fun previousChapter() { book?.let { b -> if (b.chapters.isNotEmpty()) seekTo(PlayMath.previousChapterStart(b.chapters, time)) } }

    fun seekTo(target: Double) {
        val p = exo ?: return
        val s = session ?: return
        val t = target.coerceIn(0.0, (duration - 1).coerceAtLeast(0.0))
        val place = PlayMath.locate(s.audioTracks, t)
        if (place.index == p.currentMediaItemIndex) p.seekTo((place.offset * 1000).toLong()) else p.seekTo(place.index, (place.offset * 1000).toLong())
        // a jump always resumes
        wantPaused = false; p.playWhenReady = true
        time = t
        if (sleepMode < 0) sleepAt = PlayMath.chapterEnd(book?.chapters.orEmpty(), t, duration)
        refreshState()
    }

    fun useSpeed(value: Double) { speed = value; exo?.setPlaybackSpeed(value.toFloat()) }

    fun setSleep(mode: Int) {
        sleepMode = mode; sleepLeft = if (mode > 0) mode * 60 else 0
        if (mode < 0) sleepAt = PlayMath.chapterEnd(book?.chapters.orEmpty(), time, duration)
    }

    /** Send where we are now, for when the app goes out of view. */
    fun syncNow() = sync()

    /** Stop and tell the server where the book got to. The returned job finishes when it has been told. */
    fun stop(): Job {
        val s = session; val t = time; val l = listened; val ok = settled
        discard()
        return if (s == null) Job().also { it.complete() } else scope.launch(NonCancellable) {
            runCatching { api.closeSession(s.id, if (ok) t else null, l, s.duration) }
        }
    }

    /** Stop without telling the server, for when the user it belongs to is going away. */
    fun discard() {
        generation++
        ticker?.cancel(); ticker = null
        release()
        session = null; book = null; state = PlayState.Idle; error = ""; next = null
        time = 0.0; duration = 0.0; settled = false; wantPaused = false; listened = 0.0; sinceSync = 0
        sleepMode = 0; sleepLeft = 0; itemId = ""
    }

    /** Try again after an error, from where it stopped. */
    fun retry() { if (itemId.isNotEmpty()) start(itemId, time) }

    suspend fun bookmarks(): List<Bookmark> = api.bookmarks(itemId)
    /** A bookmark at [at] (now by default), named [title] or, when that is blank, by the time. */
    suspend fun addBookmark(title: String = "", at: Double = time): Bookmark {
        val t = at
        val b = Bookmark(itemId, title.trim().ifEmpty { "Bookmark at " + Books.formatTime(t) }, t)
        api.addBookmark(itemId, t, b.title)
        return b
    }
    suspend fun deleteBookmark(b: Bookmark) = api.deleteBookmark(itemId, b.time)

    // ---- the session

    private fun begin(id: String, resumeAt: Double?) {
        val gen = ++generation
        val old = session
        val oldTime = time; val oldListened = listened; val oldSettled = settled
        release(); ticker?.cancel(); ticker = null
        session = null
        if (id != speedItem) { speed = 1.0; sleepMode = 0; sleepLeft = 0 }   // a different book starts at normal speed
        speedItem = id; itemId = id
        state = PlayState.Loading; error = ""; next = null; settled = false; wantPaused = false; listened = 0.0; sinceSync = 0
        if (resumeAt != null) time = resumeAt
        scope.launch {
            if (old != null) runCatching { api.closeSession(old.id, if (oldSettled) oldTime else null, oldListened, old.duration) }
            try {
                val s = api.startSession(id, transcode)
                if (gen != generation) { runCatching { api.closeSession(s.id, null, 0.0, s.duration) }; return@launch }
                session = s
                duration = s.duration
                val at = resumeAt ?: s.currentTime.takeIf { it < s.duration - 2 } ?: 0.0
                val series = s.mediaMetadata.series.firstOrNull { it.name.isNotEmpty() }
                book = Loaded(
                    id, s.displayTitle, s.displayAuthor,
                    series?.let { it.name + (it.sequence?.takeIf { n -> n.isNotEmpty() }?.let { n -> ", Book $n" } ?: "") }.orEmpty(),
                    Books.coverUrl(api.baseUrl, id, 600), s.chapters.sortedBy { it.start }, "",
                )
                load(s, at)
            } catch (e: ApiError) {
                if (gen == generation) fail(describe(e))
            }
        }
    }

    private fun load(s: PlaySession, at: Double) {
        if (s.audioTracks.isEmpty()) { fail("This book has no audio."); return }
        release()
        val source = ResolvingDataSource.Factory(DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)) { spec ->
            // the access token is read fresh for every request, because it is renewed from time to time
            spec.withAdditionalHeaders(mapOf("Authorization" to "Bearer ${client.token()}"))
        }
        val p = ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(source))
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        p.setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(), true)
        p.addListener(listener)
        val items = s.audioTracks.map { t ->
            MediaItem.Builder().setUri(api.baseUrl + t.contentUrl)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(book?.title).setArtist(book?.author)
                    .apply { book?.coverUrl?.takeIf { it.isNotEmpty() }?.let { setArtworkUri(android.net.Uri.parse(it)) } }.build())
                .apply { if (t.contentUrl.contains(".m3u8")) setMimeType(MimeTypes.APPLICATION_M3U8) }.build()
        }
        val place = PlayMath.locate(s.audioTracks, at)
        p.setMediaItems(items, place.index, (place.offset * 1000).toLong())
        p.setPlaybackSpeed(speed.toFloat())
        p.prepare()
        p.playWhenReady = true
        exo = p
        openSession(p)
        time = at
        book = book?.let { Loaded(it.itemId, it.title, it.author, it.series, it.coverUrl, it.chapters, badgesOf(s.audioTracks.firstOrNull())) }
        if (sleepMode < 0) sleepAt = PlayMath.chapterEnd(book?.chapters.orEmpty(), at, s.duration)
        refreshState()
        ticker?.cancel()
        ticker = scope.launch { while (true) { delay(1000); tick() } }
    }

    private fun badgesOf(t: AudioTrack?): String {
        if (t == null) return ""
        val parts = ArrayList<String>()
        t.codec?.takeIf { it.isNotEmpty() }?.let { parts += it.uppercase() }
        t.bitRate?.takeIf { it > 0 }?.let { parts += "${(it + 500) / 1000} kbps" }
        when (t.channelLayout) { "stereo" -> parts += "Stereo"; "mono" -> parts += "Mono"; null, "" -> t.channels?.takeIf { it > 0 }?.let { parts += "$it channels" }; else -> parts += t.channelLayout }
        return parts.joinToString("  -  ")
    }

    private var mediaSession: MediaSession? = null

    /** Shows the player to the system (media keys, notification) and starts the service that keeps it alive. */
    private fun openSession(p: ExoPlayer) {
        mediaSession = MediaSession.Builder(context, p).setId("ingle").build()
        PlaybackHub.session = mediaSession
        runCatching { context.startService(android.content.Intent(context, PlaybackService::class.java)) }
    }

    private fun release() {
        mediaSession?.release(); mediaSession = null; PlaybackHub.session = null
        runCatching { context.stopService(android.content.Intent(context, PlaybackService::class.java)) }
        exo?.let { it.removeListener(listener); it.release() }; exo = null
    }

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) settled = true
            if (playbackState == Player.STATE_ENDED) onEnded()
            refreshState()
        }
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) { refreshState() }
        override fun onPlayerError(e: PlaybackException) { recover() }
    }

    private fun refreshState() {
        val p = exo ?: return
        if (state == PlayState.Finished || state == PlayState.Error) return
        state = when {
            wantPaused -> PlayState.Paused
            p.playbackState == Player.STATE_READY && p.playWhenReady -> PlayState.Playing
            p.playbackState == Player.STATE_READY -> PlayState.Paused
            else -> PlayState.Loading
        }
    }

    private fun tick() {
        val p = exo ?: return
        val s = session ?: return
        refreshState()
        if (settled && s.audioTracks.isNotEmpty()) {
            val track = s.audioTracks.getOrNull(p.currentMediaItemIndex) ?: return
            time = (track.startOffset + p.currentPosition / 1000.0).coerceIn(0.0, s.duration)
        }
        if (state != PlayState.Playing) return
        retries = 0
        listened += 1.0
        if (sleepMode > 0) { sleepLeft -= 1; if (sleepLeft <= 0) sleepNow() }
        else if (sleepMode < 0 && time >= sleepAt - speed) sleepNow()
        if (++sinceSync >= 15) sync()
    }

    private fun sleepNow() {
        sleepMode = 0; sleepLeft = 0
        wantPaused = true; exo?.playWhenReady = false; pausedAt = System.currentTimeMillis()
        refreshState()
        sync()
    }

    private fun sync() {
        val s = session ?: return
        if (!settled) return
        val amount = listened; listened = 0.0; sinceSync = 0
        val t = time; val gen = generation
        scope.launch {
            try { api.sync(s.id, t, amount, s.duration) }
            catch (e: ApiError) {
                if (gen != generation) return@launch
                listened += amount
                // the server forgot the session (it restarted, say): open a new one where we are
                if (e is ApiError.Http && e.status == 404) begin(itemId, t)
            }
        }
    }

    private fun onEnded() {
        val s = session ?: return
        val l = listened
        ticker?.cancel(); ticker = null
        release()
        session = null
        time = s.duration; state = PlayState.Finished; listened = 0.0
        val id = itemId; val gen = generation
        scope.launch {
            runCatching { api.closeSession(s.id, s.duration, l, s.duration) }
            // offer the next book in its series
            val ref = s.mediaMetadata.series.firstOrNull { it.id.isNotEmpty() } ?: return@launch
            runCatching { Books.nextInSeries(api.seriesBooks(s.libraryId, ref.id), id) }.getOrNull()?.let { if (gen == generation) next = it }
        }
    }

    /** First try again with a new session, then ask the server to transcode, then give up. */
    private fun recover() {
        retries++
        if (retries > 2) { fail("This book could not be played."); return }
        if (retries == 2) transcode = true
        begin(itemId, time)
    }

    private fun fail(text: String) {
        ticker?.cancel(); ticker = null
        release()
        error = text; state = PlayState.Error
    }
}
