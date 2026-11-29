package io.github.lakelight.playback

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.io.IOException

data class NowPlaying(val clip: String, val title: String, val playing: Boolean, val durationMs: Int)

/**
 * The one clip player, shared by the screens and the playback service so that a clip keeps
 * playing, and can be stopped, after leaving the app. Used from the main thread only.
 */
object ClipPlayer {
    var now by mutableStateOf<NowPlaying?>(null)
        private set

    /** Lets the service mirror changes into the system's media controls. */
    var onChange: (() -> Unit)? = null

    private var player: MediaPlayer? = null
    private var focus: AudioFocusRequest? = null
    private var manager: AudioManager? = null

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    val positionMs: Int get() = player?.currentPosition ?: 0

    /** Returns false if the clip could not be played. */
    fun play(context: Context, file: File, title: String): Boolean {
        release()
        val next = MediaPlayer()
        try {
            next.setAudioAttributes(attributes)
            next.setDataSource(file.path)
            next.prepare()
        } catch (e: IOException) {
            next.release()
            publish(null)
            return false
        }
        next.setOnCompletionListener { stop() }
        next.setOnSeekCompleteListener { onChange?.invoke() }
        player = next
        manager = context.applicationContext.getSystemService(AudioManager::class.java)
        publish(NowPlaying(file.name, title, false, next.duration))
        resume()
        context.startForegroundService(Intent(context, PlaybackService::class.java))
        return true
    }

    fun resume() {
        val current = now ?: return
        val request = focus ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes)
            // A call or another app taking over pauses the clip.
            .setOnAudioFocusChangeListener { change -> if (change < 0) pause() }
            .build()
        if (manager?.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        focus = request
        player?.start()
        publish(current.copy(playing = true))
    }

    fun pause() {
        val current = now ?: return
        player?.pause()
        publish(current.copy(playing = false))
    }

    fun toggle() = if (now?.playing == true) pause() else resume()

    fun seekTo(positionMs: Int) {
        player?.seekTo(positionMs.coerceIn(0, now?.durationMs ?: 0))
    }

    fun stop() {
        release()
        publish(null)
    }

    private fun release() {
        player?.release()
        player = null
        focus?.let { manager?.abandonAudioFocusRequest(it) }
        focus = null
    }

    private fun publish(value: NowPlaying?) {
        now = value
        onChange?.invoke()
    }
}
