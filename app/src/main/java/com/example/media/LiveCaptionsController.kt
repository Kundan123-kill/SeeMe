package com.example.media

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class LiveCaptionsController(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var active = false
    private var paused = false

    private val _captionText = MutableStateFlow("")
    val captionText: StateFlow<String> = _captionText.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _finalCaptionFlow = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val finalCaptionFlow: SharedFlow<String> = _finalCaptionFlow.asSharedFlow()

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun start() {
        mainHandler.post {
            if (!isAvailable()) {
                _statusMessage.value = "Speech recognition is not available on this device."
                return@post
            }
            active = true
            _statusMessage.value = null
            beginListening()
        }
    }

    fun setPaused(shouldPause: Boolean) {
        mainHandler.post {
            if (paused == shouldPause) return@post
            paused = shouldPause
            if (!active) return@post
            if (shouldPause) {
                mainHandler.removeCallbacksAndMessages(null)
                runCatching { recognizer?.stopListening() }
                runCatching { recognizer?.cancel() }
                runCatching { recognizer?.destroy() }
                recognizer = null
            } else {
                beginListening()
            }
        }
    }

    fun stop() {
        mainHandler.post {
            active = false
            paused = false
            mainHandler.removeCallbacksAndMessages(null)
            runCatching { recognizer?.stopListening() }
            runCatching { recognizer?.cancel() }
            runCatching { recognizer?.destroy() }
            recognizer = null
            _captionText.value = ""
        }
    }

    private fun beginListening() {
        if (!active || paused) return
        runCatching { recognizer?.destroy() }
        val instance = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = instance
        instance.setRecognitionListener(
            object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (text.isNotEmpty()) _captionText.value = text
                }

                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (text.isNotEmpty()) {
                        _captionText.value = text
                        _finalCaptionFlow.tryEmit(text)
                    }
                    scheduleRestart(250L)
                }

                override fun onError(error: Int) {
                    if (!active) return
                    when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            _statusMessage.value = "Microphone permission is required for local captions."
                            stop()
                        }
                        SpeechRecognizer.ERROR_AUDIO -> {
                            _statusMessage.value = "Microphone is busy on this device. Shared host captions will still appear."
                            scheduleRestart(4_000L)
                        }
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                        -> scheduleRestart(400L)
                        else -> scheduleRestart(1_500L)
                    }
                }
            },
        )
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching { instance.startListening(intent) }.onFailure {
            _statusMessage.value = "Could not start live captions on this device."
            stop()
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        if (!active) return
        mainHandler.postDelayed({ beginListening() }, delayMs)
    }
}
