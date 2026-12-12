package com.sovetchik.platform

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

class SystemAsr(private val context: Context) : AsrPort {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var onResultCb: ((String) -> Unit)? = null
    @Volatile private var running = false

    override fun start(onPartial: (String) -> Unit): Boolean {
        onResultCb = onPartial
        running = true
        mainHandler.post { startInternal() }
        return true
    }

    private fun startInternal() {
        if (!running) return
        try {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) return
            recognizer?.destroy()
            val sr = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = sr
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (text.isNotBlank()) onResultCb?.invoke(text)
                }
                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (text.isNotBlank()) onResultCb?.invoke(text)
                    scheduleRestart(150L)
                }
                override fun onError(error: Int) { scheduleRestart(400L) }
            })
            sr.startListening(intent)
        } catch (_: Throwable) { scheduleRestart(1000L) }
    }

    private fun scheduleRestart(delayMs: Long) {
        if (running) mainHandler.postDelayed({ startInternal() }, delayMs)
    }

    override fun feed(pcm: ShortArray) {}

    override fun stop() {
        running = false
        mainHandler.post {
            try { recognizer?.stopListening(); recognizer?.destroy() } catch (_: Throwable) {}
            recognizer = null
        }
    }
}
