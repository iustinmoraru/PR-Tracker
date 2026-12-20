package com.iustinmoraru.prtracker.sensors

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

/** A spoken command for the deadhang timer. */
enum class VoiceCommand { START, STOP }

/**
 * Listens continuously for "Start timer" and "Stop timer" with Android's [SpeechRecognizer].
 *
 * The recognizer only handles one utterance at a time, so it is restarted after every result
 * or error until [stop] is called. Partial results are checked too, so the timer reacts while
 * the words are still being spoken. Romanian equivalents ("pornește", "oprește") work as well.
 * Needs the RECORD_AUDIO permission and must be used from the main thread.
 */
class VoiceCommandListener(
    context: Context,
    private val onCommand: (VoiceCommand) -> Unit,
) {
    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var listening = false

    /** A command was already handled in the current utterance (partial + final results). */
    private var handledInUtterance = false

    /** False when the device has no speech recognition service. */
    val isAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(appContext)

    private val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        // The commands are in English, as said in the gym ("Start timer", "Stop timer").
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.US.toLanguageTag())
        .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)

    fun start() {
        if (listening || !isAvailable) return
        listening = true
        recognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply { setRecognitionListener(listener) }
        listenAgain(0L)
    }

    fun stop() {
        listening = false
        handler.removeCallbacksAndMessages(null)
        recognizer?.run {
            cancel()
            destroy()
        }
        recognizer = null
    }

    private fun listenAgain(delayMs: Long) {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({
            if (!listening) return@postDelayed
            handledInUtterance = false
            runCatching { recognizer?.startListening(intent) }
        }, delayMs)
    }

    private fun handle(results: Bundle?) {
        if (handledInUtterance) return
        val texts = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        val command = texts.firstNotNullOfOrNull(::parse) ?: return
        handledInUtterance = true
        onCommand(command)
    }

    private val listener = object : RecognitionListener {
        override fun onPartialResults(partialResults: Bundle?) = handle(partialResults)

        override fun onResults(results: Bundle?) {
            handle(results)
            listenAgain(RESTART_DELAY_MS)
        }

        override fun onError(error: Int) {
            // "No match" and timeouts are normal while nobody speaks; a busy recognizer needs a moment.
            val delay = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY || error == SpeechRecognizer.ERROR_CLIENT) {
                BUSY_RETRY_DELAY_MS
            } else {
                RESTART_DELAY_MS
            }
            if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                stop()
                return
            }
            listenAgain(delay)
        }

        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    companion object {
        private const val RESTART_DELAY_MS = 250L
        private const val BUSY_RETRY_DELAY_MS = 1_000L

        private val STOP_WORDS = listOf("stop", "oprește", "opreste", "pauză", "pauza")
        private val START_WORDS = listOf("start", "pornește", "porneste")

        /** The word "timer" must be said too, so a "stop" spoken to someone else in the gym is ignored. */
        private val TIMER_WORDS = listOf("timer", "timers", "time", "timerul", "cronometrul", "cronometru")

        /** "Stop timer" → [VoiceCommand.STOP], "Start timer" → [VoiceCommand.START], anything else → null. */
        fun parse(text: String): VoiceCommand? {
            val words = text.lowercase(Locale.ROOT).split(Regex("[^\\p{L}]+")).filter { it.isNotBlank() }
            if (words.none { it in TIMER_WORDS }) return null
            return when {
                words.any { it in STOP_WORDS } -> VoiceCommand.STOP
                words.any { it in START_WORDS } -> VoiceCommand.START
                else -> null
            }
        }
    }
}
