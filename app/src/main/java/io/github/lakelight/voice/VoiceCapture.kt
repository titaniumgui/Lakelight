package io.github.lakelight.voice

import io.github.lakelight.R
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.LinkedBlockingQueue
import kotlin.concurrent.thread

private const val RATE = 16000
private const val MAX_BYTES = RATE * 2 * 60 * 5 // five minutes
private const val WAIT_FOR_TEXT_MS = 4000L
private const val WAIT_FOR_ONLINE_MS = 15000L

/**
 * Records a voice clip and transcribes it at the same time: on the phone, or by the phone's
 * online speech service if the user has turned that on. The app owns the microphone and feeds
 * a copy of the audio to the recognizer. The clip is kept even when transcription fails. All public functions are called on the main thread.
 */
class VoiceCapture(private val context: Context, private val folder: File) {
    enum class Phase { IDLE, RECORDING, FINISHING, DONE }

    var phase by mutableStateOf(Phase.IDLE)
        private set
    var transcript by mutableStateOf("")
        private set
    var problem by mutableStateOf<String?>(null)
        private set
    var languageMissing by mutableStateOf(false)
        private set
    var clip by mutableStateOf<File?>(null)
        private set

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private val segments = mutableListOf<String>()
    private var partial = ""
    private var language = "en-US"
    private var session = 0
    private var online = false
    private var audioDone = false
    private var textDone = false
    @Volatile private var capturing = false

    private fun intent(tag: String) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
        .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        // Asks for punctuation and capitals. Recognizers that cannot do it ignore this.
        .putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY)

    private fun newRecognizer(): SpeechRecognizer? {
        recognizer?.destroy()
        recognizer = when {
            // The phone's usual speech service, which does its work on its maker's servers.
            online -> if (SpeechRecognizer.isRecognitionAvailable(context)) SpeechRecognizer.createSpeechRecognizer(context) else null
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context) -> SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            else -> null
        }
        return recognizer
    }

    /** The caller must already hold the microphone permission. */
    @SuppressLint("MissingPermission")
    fun start(tag: String, useOnline: Boolean = false) {
        if (phase == Phase.RECORDING || phase == Phase.FINISHING) return
        discard()
        language = tag
        online = useOnline

        val bufferSize = maxOf(
            AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT),
            RATE
        )
        val microphone = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufferSize
        )
        if (microphone.state != AudioRecord.STATE_INITIALIZED) {
            microphone.release()
            problem = context.getString(R.string.voice_no_mic)
            return
        }
        microphone.startRecording()

        val id = ++session
        val file = File(folder, "${System.currentTimeMillis()}.wav")
        capturing = true
        audioDone = false
        phase = Phase.RECORDING

        // Bounded, so a recognizer that stops listening cannot fill the memory.
        val queue = LinkedBlockingQueue<ByteArray>(600)
        textDone = !listen(id, tag, queue)

        thread {
            var written = 0
            try {
                RandomAccessFile(file, "rw").use { out ->
                    out.write(wavHeader(0))
                    val buffer = ByteArray(3200)
                    while (capturing && written < MAX_BYTES) {
                        val count = microphone.read(buffer, 0, buffer.size)
                        if (count <= 0) break
                        out.write(buffer, 0, count)
                        written += count
                        queue.offer(buffer.copyOf(count))
                    }
                    out.seek(0)
                    out.write(wavHeader(written))
                }
            } catch (e: IOException) {
                written = 0
            } finally {
                microphone.release()
                // An empty chunk tells the recognizer's side that the audio has ended.
                while (!queue.offer(ByteArray(0))) queue.poll()
                main.post { audioFinished(id, file, written) }
            }
        }
    }

    /** Starts transcription. Returns false if this phone cannot transcribe at all. */
    private fun listen(id: Int, tag: String, queue: LinkedBlockingQueue<ByteArray>): Boolean {
        val active = newRecognizer()
        if (active == null) {
            problem = context.getString(if (online) R.string.voice_online_failed else R.string.voice_no_transcription)
            return false
        }
        val (readEnd, writeEnd) = ParcelFileDescriptor.createPipe()
        active.setRecognitionListener(Listener(id))
        active.startListening(
            intent(tag)
                .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, readEnd)
                .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, RATE)
                .putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_AUDIO_SOURCE)
        )
        // Its own thread, so a slow recognizer never stalls the recording.
        thread {
            try {
                ParcelFileDescriptor.AutoCloseOutputStream(writeEnd).use { out ->
                    while (true) {
                        val chunk = queue.take()
                        if (chunk.isEmpty()) break
                        out.write(chunk)
                    }
                }
            } catch (e: IOException) {
                // The recognizer stopped reading. The recording carries on without it.
            } finally {
                readEnd.close()
            }
        }
        return true
    }

    private val waitForText get() = if (online) WAIT_FOR_ONLINE_MS else WAIT_FOR_TEXT_MS

    fun stop() {
        if (phase != Phase.RECORDING) return
        capturing = false
        phase = Phase.FINISHING
        val id = session
        main.postDelayed({
            if (id == session && phase == Phase.FINISHING) {
                textDone = true
                finishIfReady()
            }
        }, waitForText)
    }

    private fun audioFinished(id: Int, file: File, written: Int) {
        if (id != session) {
            file.delete()
            return
        }
        capturing = false
        audioDone = true
        if (written > 0) {
            clip = file
        } else {
            file.delete()
            problem = context.getString(R.string.voice_nothing)
        }
        phase = Phase.FINISHING
        finishIfReady()
        // Covers the five minute limit, where nobody pressed Stop.
        main.postDelayed({
            if (id == session && phase == Phase.FINISHING) {
                textDone = true
                finishIfReady()
            }
        }, waitForText)
    }

    private fun finishIfReady() {
        if (phase != Phase.FINISHING || !audioDone || !textDone) return
        transcript = TranscriptTidier.tidy(segments + partial, language)
        phase = Phase.DONE
    }

    /** Hands the clip to the caller, who now owns the file. */
    fun keepClip(): String? {
        val name = clip?.name
        clip = null
        discard()
        return name
    }

    /** Throws away anything not saved, including the clip file. */
    fun discard() {
        session++
        capturing = false
        recognizer?.destroy()
        recognizer = null
        clip?.delete()
        clip = null
        segments.clear()
        partial = ""
        transcript = ""
        problem = null
        languageMissing = false
        phase = Phase.IDLE
    }

    private fun wavHeader(size: Int): ByteArray {
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray()).putInt(36 + size).put("WAVE".toByteArray())
        header.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
        header.putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16)
        header.put("data".toByteArray()).putInt(size)
        return header.array()
    }

    private inner class Listener(private val id: Int) : RecognitionListener {
        private fun best(results: Bundle?) =
            results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()

        private fun showLive() {
            transcript = TranscriptTidier.tidy(segments + partial, language)
        }

        private fun add(text: String) {
            segments.add(text)
            partial = ""
            showLive()
        }

        private fun end() {
            textDone = true
            finishIfReady()
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (id != session) return
            partial = best(partialResults)
            showLive()
        }

        override fun onSegmentResults(segmentResults: Bundle) {
            if (id == session) add(best(segmentResults))
        }

        override fun onEndOfSegmentedSession() {
            if (id == session) end()
        }

        override fun onResults(results: Bundle?) {
            if (id != session) return
            add(best(results))
            end()
        }

        override fun onError(error: Int) {
            if (id != session) return
            when (error) {
                SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> {
                    languageMissing = true
                    problem = context.getString(R.string.voice_language_missing)
                }
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    if (segments.isEmpty()) problem = context.getString(R.string.voice_no_words)
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                SpeechRecognizer.ERROR_SERVER, SpeechRecognizer.ERROR_SERVER_DISCONNECTED ->
                    problem = context.getString(if (online) R.string.voice_online_failed else R.string.voice_stopped, error.toString())
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED -> problem = context.getString(R.string.voice_language_unsupported)
                else -> problem = context.getString(R.string.voice_stopped, error.toString())
            }
            end()
        }

        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }
}
