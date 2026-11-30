package io.github.lakelight.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.IBinder
import io.github.lakelight.MainActivity
import io.github.lakelight.R

private const val CHANNEL = "clips"
private const val NOTIFICATION = 1
private const val TOGGLE = "io.github.lakelight.TOGGLE"
private const val STOP = "io.github.lakelight.STOP"

/**
 * Shows the playing clip in the system's media controls: the notification shade, the lock
 * screen, and on some phones the capsule around the camera.
 */
class PlaybackService : Service() {
    private lateinit var session: MediaSession

    /** Pulling out headphones must not send a private clip to the speaker. */
    private val unplugged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = ClipPlayer.pause()
    }

    /** The app's own picture, so the system controls show more than a blank note. */
    private val artwork by lazy {
        Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888).also { bitmap ->
            getDrawable(R.drawable.ic_launcher)?.apply {
                setBounds(0, 0, 256, 256)
                draw(Canvas(bitmap))
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.playback_channel), NotificationManager.IMPORTANCE_LOW)
        )
        session = MediaSession(this, "Lakelight clips").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = ClipPlayer.resume()
                override fun onPause() = ClipPlayer.pause()
                override fun onStop() = ClipPlayer.stop()
                override fun onSeekTo(pos: Long) = ClipPlayer.seekTo(pos.toInt())
                override fun onCustomAction(action: String, extras: android.os.Bundle?) {
                    if (action == STOP) ClipPlayer.stop()
                }
            })
            setSessionActivity(openApp())
            isActive = true
        }
        registerReceiver(unplugged, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), RECEIVER_NOT_EXPORTED)
        ClipPlayer.onChange = ::update
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Android requires the notification to appear straight away, whatever happens next.
        startForeground(NOTIFICATION, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        when (intent?.action) {
            TOGGLE -> ClipPlayer.toggle()
            STOP -> ClipPlayer.stop()
        }
        update()
        return START_NOT_STICKY
    }

    /** Swiping the app away ends playback. */
    override fun onTaskRemoved(rootIntent: Intent?) = ClipPlayer.stop()

    override fun onDestroy() {
        ClipPlayer.onChange = null
        unregisterReceiver(unplugged)
        session.release()
        super.onDestroy()
    }

    private fun update() {
        val now = ClipPlayer.now
        if (now == null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        // Only the goal's name is shown, never the words: this appears on the lock screen.
        session.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, now.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, getString(R.string.voice_clip))
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, now.durationMs.toLong())
                .build()
        )
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_STOP or PlaybackState.ACTION_SEEK_TO
                )
                .addCustomAction(PlaybackState.CustomAction.Builder(STOP, getString(R.string.stop), R.drawable.ic_stop).build())
                .setState(
                    if (now.playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    ClipPlayer.positionMs.toLong(),
                    if (now.playing) 1f else 0f
                )
                .build()
        )
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION, notification())
    }

    private fun openApp() = PendingIntent.getActivity(
        this, 0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE
    )

    private fun action(name: String, icon: Int, label: String) = Notification.Action.Builder(
        Icon.createWithResource(this, icon), label,
        PendingIntent.getService(
            this, 0, Intent(this, PlaybackService::class.java).setAction(name), PendingIntent.FLAG_IMMUTABLE
        )
    ).build()

    private fun notification(): Notification {
        val now = ClipPlayer.now
        val playing = now?.playing == true
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_play)
            .setContentTitle(now?.title ?: "Lakelight")
            .setContentText(getString(R.string.voice_clip))
            .setContentIntent(openApp())
            .setOnlyAlertOnce(true)
            .setOngoing(playing)
            .addAction(action(TOGGLE, if (playing) R.drawable.ic_pause else R.drawable.ic_play, getString(if (playing) R.string.pause else R.string.play)))
            .addAction(action(STOP, R.drawable.ic_stop, getString(R.string.stop)))
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1))
            .build()
    }
}
