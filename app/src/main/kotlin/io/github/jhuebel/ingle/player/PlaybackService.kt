package io.github.jhuebel.ingle.player

import android.content.Intent
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/** Where the player's media session is kept, for the service to find. */
object PlaybackHub {
    @Volatile var session: MediaSession? = null
}

/**
 * Keeps the app, and so the audio, alive while a book plays and the app is not on screen, and
 * gives the system its media controls (the remote's media keys, the notification on a phone).
 * The player itself belongs to [PlayerController]; this only lends its session to the system.
 */
class PlaybackService : MediaSessionService() {
    override fun onCreate() {
        super.onCreate()
        PlaybackHub.session?.let { addSession(it) }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = PlaybackHub.session

    /** Leaving the app from the recent apps list stops the book, as stopping it by hand does. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        PlaybackHub.session?.player?.pause()
        stopSelf()
    }
}
