package io.github.lakelight.voice

import android.content.Context
import android.content.Intent
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer

/**
 * Keeps the speech recognizers between recordings. Destroying one and creating the next straight
 * away loses the new one: the service shuts down underneath it. All calls are on the main thread.
 */
class Recognizers(private val context: Context) {
    /** One for online transcription and one for on-device, keyed by "is online". */
    private val kept = mutableMapOf<Boolean, SpeechRecognizer>()
    private var active: SpeechRecognizer? = null

    private fun create(online: Boolean): SpeechRecognizer? = when {
        // The phone's usual speech service, which does its work on its maker's servers.
        online -> if (SpeechRecognizer.isRecognitionAvailable(context)) SpeechRecognizer.createSpeechRecognizer(context) else null
        SpeechRecognizer.isOnDeviceRecognitionAvailable(context) -> SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        else -> null
    }

    /** Returns false if this phone has no such recognizer. */
    fun start(online: Boolean, listener: RecognitionListener, intent: Intent): Boolean {
        cancel()
        val recognizer = kept[online] ?: create(online)?.also { kept[online] = it } ?: return false
        active = recognizer
        recognizer.setRecognitionListener(listener)
        recognizer.startListening(intent)
        return true
    }

    /** The running session has delivered everything. */
    fun ended() {
        active = null
    }

    /** Stops a session that is still running. */
    fun cancel() {
        active?.cancel()
        active = null
    }

    /** Forgets a recognizer whose service went away, so the next recording gets a new one. */
    fun drop(online: Boolean) {
        kept.remove(online)?.let {
            if (it === active) active = null
            it.destroy()
        }
    }

    fun release() {
        kept.values.forEach { it.destroy() }
        kept.clear()
        active = null
    }
}
