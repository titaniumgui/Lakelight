package io.github.lakelight.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Plays the background loop and effects. The background never interrupts other audio: it
 * stays quiet if something else is already playing, and stops if something else starts.
 * All functions are called on the main thread.
 */
class SoundPlayer(context: Context) {
    private val manager = context.getSystemService(AudioManager::class.java)
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val loops = ConcurrentHashMap<Ambience, ShortArray>()
    private val effects = ConcurrentHashMap<Effect, ShortArray>()

    var musicVolume = preferences.getInt("musicVolume", 40)
        private set
    var effectsVolume = preferences.getInt("effectsVolume", 70)
        private set

    /** What the home screen plays: empty for its own loop, or as for a goal. */
    var homeSound = preferences.getString("homeSound", "").orEmpty()
        private set

    private var wanted: Ambience? = null
    private var playing: Ambience? = null
    private var background: AudioTrack? = null
    private var onScreen = false
    private var hasFocus = false
    private var interrupted = false
    private var ownSoundUntil = 0L
    private val lookAgain = Runnable { refresh() }

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener({ change ->
            when (change) {
                AudioManager.AUDIOFOCUS_LOSS -> {
                    hasFocus = false
                    interrupted = true
                    stopBackground()
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    interrupted = true
                    stopBackground()
                }
                AudioManager.AUDIOFOCUS_GAIN -> {
                    interrupted = false
                    refresh()
                }
            }
        }, main)
        .build()

    init {
        // Made ahead of time so the first tap is not late.
        worker.execute { Effect.entries.forEach { effects[it] = Synth.effect(it) } }
    }

    fun setVolumes(music: Int, effects: Int) {
        musicVolume = music
        effectsVolume = effects
        preferences.edit().putInt("musicVolume", music).putInt("effectsVolume", effects).apply()
        background?.setVolume(music / 100f)
        refresh()
    }

    fun chooseHomeSound(choice: String) {
        homeSound = choice
        preferences.edit().putString("homeSound", choice).apply()
    }

    /** Asks for a background loop, or silence with null. */
    fun setBackground(which: Ambience?) {
        wanted = which
        refresh()
    }

    fun onForeground() {
        onScreen = true
        // Coming back is a fresh chance, in case the other audio has finished.
        interrupted = false
        refresh()
    }

    fun onBackground() {
        onScreen = false
        stopBackground()
        releaseFocus()
    }

    private fun refresh() {
        val target = wanted
        if (!onScreen || target == null || musicVolume == 0 || interrupted) {
            stopBackground()
            return
        }
        if (target == playing) return
        val samples = loops[target]
        if (samples == null) {
            worker.execute {
                // Each loop is large, so only a few are kept.
                if (loops.size >= 4) loops.keys.filter { it != playing }.forEach(loops::remove)
                loops.getOrPut(target) { Synth.ambience(target) }
                main.post { refresh() }
            }
            return
        }
        if (!hasFocus) {
            // Someone else is playing, perhaps a language lesson. Leave them be.
            if (manager.isMusicActive) {
                // It may only be the tail of our own effect or clip, so look once more.
                if (SystemClock.elapsedRealtime() < ownSoundUntil) {
                    main.removeCallbacks(lookAgain)
                    main.postDelayed(lookAgain, 600)
                }
                return
            }
            hasFocus = manager.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            if (!hasFocus) return
        }
        stopBackground()
        background = track(samples).apply {
            setLoopPoints(0, samples.size, -1)
            setVolume(musicVolume / 100f)
            play()
        }
        playing = target
    }

    fun play(effect: Effect) {
        if (!onScreen || effectsVolume == 0) return
        val samples = effects[effect] ?: return
        val track = track(samples)
        track.setVolume(effectsVolume / 100f)
        track.play()
        val length = samples.size * 1000L / Synth.RATE
        noteOwnSound(length)
        main.postDelayed({ track.release() }, length + 200)
    }

    /** The system reports audio as active for a little while after it ends. */
    private fun noteOwnSound(length: Long) {
        ownSoundUntil = maxOf(ownSoundUntil, SystemClock.elapsedRealtime() + length + 2500)
    }

    /** Silences the background at once, before the microphone opens or a clip plays. */
    fun hush() {
        wanted = null
        stopBackground()
        // Focus is kept until the app leaves the screen, so the background can simply resume.
        noteOwnSound(0)
    }

    fun release() {
        onBackground()
        worker.shutdown()
    }

    private fun track(samples: ShortArray) = AudioTrack.Builder()
        .setAudioAttributes(attributes)
        .setAudioFormat(
            AudioFormat.Builder().setSampleRate(Synth.RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
        )
        .setBufferSizeInBytes(samples.size * 2)
        .setTransferMode(AudioTrack.MODE_STATIC)
        .build()
        .apply { write(samples, 0, samples.size) }

    private fun stopBackground() {
        background?.release()
        background = null
        playing = null
    }

    private fun releaseFocus() {
        if (hasFocus) manager.abandonAudioFocusRequest(focus)
        hasFocus = false
    }
}
