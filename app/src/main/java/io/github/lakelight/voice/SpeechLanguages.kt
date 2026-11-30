package io.github.lakelight.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.speech.ModelDownloadListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** How a download asked for in this session is going. */
sealed interface Download {
    /** Asked for; older Android versions report nothing further. */
    data object Requested : Download
    data class Percent(val done: Int) : Download
    data object Scheduled : Download
    data object Failed : Download
}

/**
 * Asks the phone's on-device recognizer which languages it has and can fetch, and asks it to
 * download them. The phone's speech service does the downloading; this app stays offline.
 * Used from the main thread only.
 */
class SpeechLanguages(private val context: Context) {
    val available = SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

    var support by mutableStateOf<SpeechSupport?>(null)
        private set
    var checkFailed by mutableStateOf(false)
        private set
    val downloads = mutableStateMapOf<String, Download>()

    private var checker: SpeechRecognizer? = null
    // Answers from a check that has since been replaced are ignored.
    private var checks = 0
    private val downloaders = mutableMapOf<String, SpeechRecognizer>()

    private fun intent(tag: String?) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .apply { if (tag != null) putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag) }

    fun refresh() {
        if (!available) return
        checkFailed = false
        checker?.destroy()
        val check = ++checks
        val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        checker = recognizer
        recognizer.checkRecognitionSupport(intent(null), context.mainExecutor, object : RecognitionSupportCallback {
            override fun onSupportResult(result: RecognitionSupport) {
                checkFailed = false
                support = SpeechSupport(
                    result.installedOnDeviceLanguages.toSet(),
                    result.pendingOnDeviceLanguages.toSet(),
                    result.supportedOnDeviceLanguages.toSet()
                )
                support?.installed?.forEach { downloads.remove(it) }
            }

            override fun onError(error: Int) {
                // An earlier answer still stands.
                if (check == checks && support == null) checkFailed = true
            }
        })
    }

    fun download(tag: String) {
        if (!available) return
        downloaders.remove(tag)?.destroy()
        val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        downloaders[tag] = recognizer
        downloads[tag] = Download.Requested
        // Progress reports arrived with Android 14.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            recognizer.triggerModelDownload(intent(tag))
            return
        }
        recognizer.triggerModelDownload(intent(tag), context.mainExecutor, object : ModelDownloadListener {
            override fun onProgress(completedPercent: Int) {
                downloads[tag] = Download.Percent(completedPercent)
            }

            override fun onSuccess() {
                downloads.remove(tag)
                refresh()
            }

            override fun onScheduled() {
                downloads[tag] = Download.Scheduled
            }

            override fun onError(error: Int) {
                downloads[tag] = Download.Failed
            }
        })
    }

    fun release() {
        checker?.destroy()
        checker = null
        downloaders.values.forEach { it.destroy() }
        downloaders.clear()
    }
}
