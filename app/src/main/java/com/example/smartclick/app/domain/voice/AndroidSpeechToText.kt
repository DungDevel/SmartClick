package com.example.smartclick.app.domain.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.example.smartclick.R
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

class AndroidSpeechToText @Inject constructor(
    @ApplicationContext private val context: Context
) : SpeechToTextEngine {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow<SpeechState>(SpeechState.Idle)
    override val state: StateFlow<SpeechState> = _state.asStateFlow()
    override val isAvailable: Boolean get() {
        val available = SpeechRecognizer.isRecognitionAvailable(context)
        Log.d("VoiceDebug", "isRecognitionAvailable = $available")
        return available
    }

    private var recognizer: SpeechRecognizer? = null
    private var sessionId = 0L
    private var timeout: Runnable? = null
    private var hasRetried = false

    override fun startListening() {
        Log.d("VoiceDebug", "startListening requested")
        mainHandler.post { beginSession() }
    }

    private fun beginSession() {
        destroyRecognizer()
        _state.value = SpeechState.Idle
        val id = ++sessionId
        hasRetried = false
        Log.d("VoiceDebug", "beginSession id=$id")

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            Log.e("VoiceDebug", "Speech recognition service unavailable")
            _state.value = SpeechState.Error(context.getString(R.string.voice_error_service_unavailable))
            return
        }

        try {
            val listener = SessionListener(id)
            recognizer = SpeechRecognizer.createSpeechRecognizer(context).also {
                it.setRecognitionListener(listener)
            }
            val locale = SpeechLocaleSelector.forLanguageTag(
                context.resources.configuration.locales[0]?.toLanguageTag().orEmpty()
            )
            Log.d("VoiceDebug", "Using locale tag: $locale")
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }
            _state.value = SpeechState.Listening
            scheduleTimeout(id)
            recognizer?.startListening(intent)
            Log.d("VoiceDebug", "recognizer.startListening called")
        } catch (e: SecurityException) {
            Log.e("VoiceDebug", "SecurityException starting speech: ${e.message}")
            finishSession(id, SpeechState.Error(context.getString(R.string.voice_error_permission_denied)))
        } catch (e: Exception) {
            Log.e("VoiceDebug", "Exception starting speech: ${e.message}")
            finishSession(id, SpeechState.Error(context.getString(R.string.voice_error_generic)))
        }
    }

    override fun stopListening() {
        Log.d("VoiceDebug", "stopListening requested")
        mainHandler.post {
            val current = recognizer ?: return@post
            try {
                current.stopListening()
                scheduleTimeout(sessionId, STOP_TIMEOUT_MS)
            } catch (e: Exception) {
                Log.e("VoiceDebug", "Exception in stopListening: ${e.message}")
                finishSession(sessionId, SpeechState.Error(context.getString(R.string.voice_error_generic)))
            }
        }
    }

    override fun destroy() {
        Log.d("VoiceDebug", "destroy requested / cancel called")
        mainHandler.post {
            sessionId++
            destroyRecognizer()
            _state.value = SpeechState.Idle
        }
    }

    private fun scheduleTimeout(id: Long, delayMs: Long = LISTENING_TIMEOUT_MS) {
        timeout?.let(mainHandler::removeCallbacks)
        timeout = Runnable {
            if (id == sessionId) {
                Log.w("VoiceDebug", "Listening timeout reached (delayMs=$delayMs)")
                finishSession(id, SpeechState.Error(context.getString(R.string.voice_error_no_speech)))
            }
        }.also { mainHandler.postDelayed(it, delayMs) }
    }

    private fun finishSession(id: Long, finalState: SpeechState) {
        if (id != sessionId) return
        Log.d("VoiceDebug", "finishSession id=$id, state=$finalState")
        destroyRecognizer()
        _state.value = finalState
    }

    private fun destroyRecognizer() {
        Log.d("VoiceDebug", "destroyRecognizer called")
        timeout?.let(mainHandler::removeCallbacks)
        timeout = null
        recognizer?.setRecognitionListener(null)
        try {
            recognizer?.destroy()
        } catch (_: Exception) {}
        recognizer = null
    }

    private inner class SessionListener(private val id: Long) : RecognitionListener {
        private fun active() = id == sessionId

        override fun onReadyForSpeech(params: Bundle?) {
            Log.d("VoiceDebug", "onReadyForSpeech")
            if (active()) _state.value = SpeechState.Listening
        }

        override fun onBeginningOfSpeech() {
            Log.d("VoiceDebug", "onBeginningOfSpeech")
            if (active()) {
                _state.value = SpeechState.Listening
            }
        }

        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() {
            Log.d("VoiceDebug", "onEndOfSpeech")
        }

        override fun onError(error: Int) {
            if (!active()) return
            val errName = errorToString(error)
            Log.e("VoiceDebug", "onError code=$error ($errName)")

            val isBusyOrClient = error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY || error == SpeechRecognizer.ERROR_CLIENT
            if (isBusyOrClient && !hasRetried) {
                hasRetried = true
                Log.d("VoiceDebug", "Retrying session after short delay due to $errName")
                destroyRecognizer()
                mainHandler.postDelayed({
                    if (active()) {
                        beginSession()
                    }
                }, 500L)
                return
            }

            val messageRes = when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> R.string.voice_error_permission_denied
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                SpeechRecognizer.ERROR_SERVER -> R.string.voice_error_network
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                SpeechRecognizer.ERROR_AUDIO -> R.string.voice_error_no_speech
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> R.string.voice_error_busy
                else -> R.string.voice_error_generic
            }
            finishSession(id, SpeechState.Error(context.getString(messageRes)))
        }

        override fun onResults(results: Bundle?) {
            if (!active()) return
            val result = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            Log.d("VoiceDebug", "onResults: $result")
            val state = if (result.isNullOrBlank()) {
                SpeechState.Error(context.getString(R.string.voice_error_no_speech))
            } else {
                SpeechState.Result(result)
            }
            finishSession(id, state)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (!active()) return
            val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            Log.d("VoiceDebug", "onPartialResults: $partial")
            partial?.let { _state.value = SpeechState.Processing(it) }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun errorToString(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "ERROR_NETWORK_TIMEOUT (1)"
        SpeechRecognizer.ERROR_NETWORK -> "ERROR_NETWORK (2)"
        SpeechRecognizer.ERROR_AUDIO -> "ERROR_AUDIO (3)"
        SpeechRecognizer.ERROR_SERVER -> "ERROR_SERVER (4)"
        SpeechRecognizer.ERROR_CLIENT -> "ERROR_CLIENT (5)"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "ERROR_SPEECH_TIMEOUT (6)"
        SpeechRecognizer.ERROR_NO_MATCH -> "ERROR_NO_MATCH (7)"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "ERROR_RECOGNIZER_BUSY (8)"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "ERROR_INSUFFICIENT_PERMISSIONS (9)"
        else -> "ERROR_UNKNOWN ($code)"
    }

    private companion object {
        const val LISTENING_TIMEOUT_MS = 15_000L
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
